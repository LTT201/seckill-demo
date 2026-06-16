package cn.wolfcode.service.impl;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.Date;
import java.util.Map;

import cn.wolfcode.common.exception.BusinessException;
import cn.wolfcode.common.web.CommonCodeMsg;
import cn.wolfcode.common.web.Result;
import cn.wolfcode.domain.*;
import cn.wolfcode.mapper.OrderInfoMapper;
import cn.wolfcode.mapper.PayLogMapper;
import cn.wolfcode.mapper.RefundLogMapper;
import cn.wolfcode.mq.OrderMessage;
import cn.wolfcode.redis.SeckillRedisKey;
import cn.wolfcode.service.IOrderInfoService;
import cn.wolfcode.service.ISeckillProductService;
import cn.wolfcode.util.IdGenerateUtil;
import cn.wolfcode.web.feign.IntegralFeignApi;
import cn.wolfcode.web.feign.PayFeignApi;
import cn.wolfcode.web.msg.SeckillCodeMsg;
import io.seata.spring.annotation.GlobalTransactional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;

/**
 * Created by wolfcode-lanxw
 */
@Service
public class OrderInfoSeviceImpl implements IOrderInfoService {
    @Autowired
    private ISeckillProductService seckillProductService;
    @Autowired(required = false)
    private OrderInfoMapper orderInfoMapper;
    @Autowired
    private StringRedisTemplate redisTemplate;
    @Autowired(required = false)
    private PayLogMapper payLogMapper;
    @Autowired(required = false)
    private RefundLogMapper refundLogMapper;

    @Value("${pay.returnUrl}")
    private String returnUrl;

    @Value("${pay.notifyUrl}")
    private String notifyUrl;

    @Value("${pay.frontEndPayUrl}")
    private String frontEndPayUrl;



    @Resource
    private PayFeignApi payFeignApi;

    @Resource
    private IntegralFeignApi integralFeignApi;


    @Override
    @Transactional
    public String order(OrderMessage orderMessage) {
        //1 判断是否是重复订单
        OrderInfo orderInfo=orderInfoMapper
                .queryByUidAndSeckillId(orderMessage.getUserPhone(),orderMessage.getSeckillId());
        if (!StringUtils.isEmpty(orderInfo)){
            throw new BusinessException(SeckillCodeMsg.REPEAT_SECKILL);
        }
        //2 判断真实库存是否还有商品  从mysql中获取,不走redis
        SeckillProductVo vo= seckillProductService.queryOneById(orderMessage.getSeckillId());
        if (vo.getStockCount()<=0){
            throw new BusinessException(SeckillCodeMsg.SECKILL_STOCK_OVER);
        }
        //1 插入一个订单信息,状态是未支付
        OrderInfo order=new OrderInfo();
        String orderNo= String.valueOf(IdGenerateUtil.get().nextId());//雪花算法生成主键
        order.setOrderNo(orderNo);
        order.setUserId(orderMessage.getUserPhone());
        order.setProductId(vo.getProductId());
        //order.setDeliveryAddrId(0L);
        order.setProductName(vo.getProductName());
        order.setProductImg(vo.getProductImg());
        order.setProductCount(1);
        order.setProductPrice(vo.getProductPrice());
        order.setSeckillPrice(vo.getSeckillPrice());
        order.setIntergral(vo.getIntergral());
        order.setStatus(OrderInfo.STATUS_ARREARAGE);
        order.setCreateDate(new Date());
        //order.setPayDate(new Date());
        //order.setPayType(0);
        order.setSeckillDate(new Date());
        order.setSeckillTime(orderMessage.getTime());
        order.setSeckillId(orderMessage.getSeckillId());
        int m=orderInfoMapper.insert(order);
        if (m<=0){
            throw new BusinessException(SeckillCodeMsg.SECKILL_ERROR);
        }
        //2 秒杀商品的库存- -操作
        m=seckillProductService.decrStoreCountOne(orderMessage.getSeckillId());
        if (m<=0){
            throw new BusinessException(SeckillCodeMsg.SECKILL_ERROR);
        }
       // System.out.println(1 / 0);



        return orderNo;
    }

    @Override
    public OrderInfo queryByPrimaryKey(String orderNo) {
        return orderInfoMapper.find(orderNo);
    }

    @Override
    public int changeStatusTimeOut(String orderNo) {
        return orderInfoMapper.updateCancelStatus(orderNo,OrderInfo.STATUS_TIMEOUT);
    }

    @Override
    public OrderInfo find(String orderNo) {
        return orderInfoMapper.find(orderNo);
    }

    @Override
    //@Transactional
    @GlobalTransactional //当前的服务是TM
    public String alipay(String orderNo, Integer type) {
        //根据type做不同的处理
        // 1 查询订单信息
        OrderInfo orderInfo = orderInfoMapper.find(orderNo);
        // 2 根据type做不同的处理
        if(type== OrderInfo.PAYTYPE_ONLINE){//支付宝
            return alipayOnLine(orderInfo);
        }else{ //积分
            return alipayOnIntegral(orderInfo);
        }
    }
    @Override
    @Transactional
    public String notifyUrl(Map<String, String> params) {
        //1 验签操作
        Result<Boolean> result=payFeignApi.rsaCheckV1(params);
        if(StringUtils.isEmpty(result)||result.hasError()){
            return "fail";
        }
        //2 如果验签失败,抛异常
        if(!result.getData()){
            return "fail";
        }
        //3 验签成功,插入支付日志
        PayLog payLog=new PayLog();
        payLog.setTradeNo(params.get("trade_no"));
        payLog.setOutTradeNo(params.get("out_trade_no"));
        payLog.setNotifyTime(new Date().toString());
        payLog.setTotalAmount(params.get("total_amount"));
        payLog.setPayType(OrderInfo.PAYTYPE_ONLINE);
        int m = payLogMapper.insert(payLog);
        if (m<1){
            return "fail";
        }
        //4 修改订单状态为已支付
        m = orderInfoMapper.changePayStatus(params.get("out_trade_no"),
                OrderInfo.STATUS_ACCOUNT_PAID,
                OrderInfo.PAYTYPE_ONLINE);
        if (m<1){
            return "fail";
        }
        return "success";
    }

    @Override
    @GlobalTransactional
    public String refund(String orderNo) {
        // 1 查询订单信息
        OrderInfo orderInfo = orderInfoMapper.find(orderNo);
        // 2 根据type做不同的处理
        if(orderInfo.getPayType()== OrderInfo.PAYTYPE_ONLINE){//支付宝
            return refundOnLine(orderInfo);
        }else{ //积分
            return refundOnIntegral(orderInfo);
        }
    }

    private String refundOnLine(OrderInfo orderInfo) { //支付宝退款
        System.out.println("----------1");
        //1 远程调用支付服务,进行支付宝退款
        RefundVo refundVo=new RefundVo();
        refundVo.setOutTradeNo(orderInfo.getOrderNo());
        refundVo.setRefundAmount(orderInfo.getSeckillPrice().toString());
        refundVo.setRefundReason("成考,太难了!");
        Result<Boolean> result=payFeignApi.refundOnLine(refundVo);
        if(StringUtils.isEmpty(result)||result.hasError()){
            throw new BusinessException(CommonCodeMsg.FEIGN_RESULT_ERROR);
        }
        if(!result.getData()){
            throw new BusinessException(SeckillCodeMsg.REFUND_ERROR);
        }
        //2 如果支付宝退款成功,添加一个退款日志
        RefundLog refundLog=new RefundLog();
        refundLog.setOutTradeNo(orderInfo.getOrderNo());
        refundLog.setRefundAmount(orderInfo.getSeckillPrice().toString());
        refundLog.setRefundReason(refundVo.getRefundReason());
        refundLog.setRefundType(OrderInfo.PAYTYPE_ONLINE);
        refundLog.setRefundTime(new Date());
        int m = refundLogMapper.insert(refundLog);
        if (m < 1){
            throw new BusinessException(SeckillCodeMsg.REFUND_ERROR);
        }
        //3 修改订单状态为已退款
        m = orderInfoMapper.changeRefundStatus(orderInfo.getOrderNo(), OrderInfo.STATUS_REFUND);
        if (m < 1){
            throw new BusinessException(SeckillCodeMsg.REFUND_ERROR);
        }
        return "支付宝退款成功!";
    }

    private String refundOnIntegral(OrderInfo orderInfo) {
        // 1 远程调用积分服务,积分增加
        OperateIntergralVo vo=new OperateIntergralVo();
        vo.setPk(orderInfo.getOrderNo());
        vo.setValue(orderInfo.getIntergral());
        vo.setInfo(orderInfo.getProductName());
        vo.setUserId(orderInfo.getUserId());
        Result<Boolean> result=integralFeignApi.refundOnIntegral(vo);
        if(StringUtils.isEmpty(result)||result.hasError()){
            throw new BusinessException(CommonCodeMsg.FEIGN_RESULT_ERROR);
        }
        //2 如果失败, 抛异常
        if(!result.getData()){
            throw new BusinessException(SeckillCodeMsg.REFUND_ERROR);
        }
        //3 如果成功,退款日志
        RefundLog refundLog=new RefundLog();
        refundLog.setOutTradeNo(orderInfo.getOrderNo());
        refundLog.setRefundAmount(orderInfo.getIntergral().toString());
        refundLog.setRefundReason("昨晚睡的晚,困");
        refundLog.setRefundType(OrderInfo.PAYTYPE_INTERGRAL);
        refundLog.setRefundTime(new Date());
        int m=refundLogMapper.insert(refundLog);
        if(m<1){
            throw new BusinessException(SeckillCodeMsg.REFUND_ERROR);
        }
        //4 修改订单状态为已退款
        m=orderInfoMapper.changeRefundStatus(orderInfo.getOrderNo(),OrderInfo.STATUS_REFUND);
        if(m<1){
            throw new BusinessException(SeckillCodeMsg.REFUND_ERROR);
        }
        //System.out.println(1 / 0);
        return "积分退款成功!";
    }

    @Override
    public void returnUrl(Map<String, String> params, HttpServletResponse response) {
        //1 验签操作
        Result<Boolean> result=payFeignApi.rsaCheckV1(params);
        if(StringUtils.isEmpty(result)||result.hasError()){
            throw new BusinessException(CommonCodeMsg.FEIGN_RESULT_ERROR);
        }
        //2 如果验签失败,抛异常
        if(!result.getData()){
            throw new BusinessException(SeckillCodeMsg.PAY_SERVER_ERROR);
        }
        //3 验签成功,判断是否有支付日志
        PayLog payLog=payLogMapper.queryByNo(params.get("out_trade_no"));
        //4 如果没有,抛异常或转向错误页面
        if(StringUtils.isEmpty(payLog)){
            throw new BusinessException(SeckillCodeMsg.SECKILL_ERROR);
        }
        //5 如果有, 转向到订单详情页面  http://localhost/order_detail.html?orderNo=00000
        try {
            response.sendRedirect(frontEndPayUrl+params.get("out_trade_no"));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }



    //支付宝付款
    private String alipayOnLine(OrderInfo orderInfo) {
        //调用支付服务,进行支付操作
        PayVo  payVo=new PayVo();
        payVo.setOutTradeNo(orderInfo.getOrderNo());
        payVo.setTotalAmount(orderInfo.getSeckillPrice().toString());
        payVo.setSubject(orderInfo.getProductName());
        payVo.setBody(orderInfo.getProductName());
        payVo.setReturnUrl(returnUrl);
        payVo.setNotifyUrl(notifyUrl);

        Result<String> result= payFeignApi.alipayOnLine(payVo);
        if(StringUtils.isEmpty(result)||result.hasError()){
            throw new BusinessException(CommonCodeMsg.FEIGN_RESULT_ERROR);
        }
        return result.getData();
    }

    private String alipayOnIntegral(OrderInfo orderInfo) {
        //1 调用积分服务,进行积分扣款操作
        OperateIntergralVo vo=new OperateIntergralVo();
        vo.setPk(orderInfo.getOrderNo());
        vo.setValue(orderInfo.getIntergral());
        vo.setInfo(orderInfo.getProductName());
        vo.setUserId(orderInfo.getUserId());
        Result<Boolean> result=integralFeignApi.alipayOnIntegral(vo);
        if(StringUtils.isEmpty(result)||result.hasError()){
            throw new BusinessException(CommonCodeMsg.FEIGN_RESULT_ERROR);
        }
        //2 如果失败,抛异常
        if(!result.getData()){
            throw new BusinessException(SeckillCodeMsg.INTERGRAL_SERVER_ERROR);
        }
        //3 如果成功,插入支付日志
        PayLog payLog=new PayLog();
        payLog.setTradeNo(orderInfo.getOrderNo());
        payLog.setOutTradeNo(orderInfo.getOrderNo());
        payLog.setNotifyTime(new Date().toString());
        payLog.setTotalAmount(orderInfo.getIntergral().toString());
        payLog.setPayType(OrderInfo.PAYTYPE_INTERGRAL);
        int m = payLogMapper.insert(payLog);
        if (m != 1){
            throw new BusinessException(SeckillCodeMsg.INTERGRAL_SERVER_ERROR);
        }
        //4 修改订单状态为已付款
        m =orderInfoMapper.changePayStatus(
                orderInfo.getOrderNo(),OrderInfo.STATUS_ACCOUNT_PAID,OrderInfo.PAYTYPE_INTERGRAL);
        if (m != 1){
            throw new BusinessException(SeckillCodeMsg.INTERGRAL_SERVER_ERROR);
        }
        //System.out.println(1 / 0);
        return "积分付款成功";
    }
}
