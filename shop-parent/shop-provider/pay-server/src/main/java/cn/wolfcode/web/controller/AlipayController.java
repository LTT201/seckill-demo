package cn.wolfcode.web.controller;

import cn.wolfcode.common.exception.BusinessException;
import cn.wolfcode.common.web.CommonCodeMsg;
import cn.wolfcode.common.web.Result;
import cn.wolfcode.config.AlipayConfig;
import cn.wolfcode.config.AlipayProperties;
import cn.wolfcode.domain.PayVo;
import cn.wolfcode.domain.RefundVo;
import com.alipay.api.AlipayApiException;
import com.alipay.api.AlipayClient;
import com.alipay.api.DefaultAlipayClient;
import com.alipay.api.domain.AlipayTradeRefundModel;
import com.alipay.api.domain.AlipayTradeWapPayModel;
import com.alipay.api.internal.util.AlipaySignature;

import com.alipay.api.request.AlipayTradePagePayRequest;
import com.alipay.api.request.AlipayTradeRefundRequest;
import com.alipay.api.request.AlipayTradeWapPayRequest;
import com.alipay.api.response.AlipayTradeRefundResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;


@RestController
@RequestMapping("/alipay")
public class AlipayController {
    @Autowired
    private AlipayClient alipayClient;
    @Autowired
    private AlipayProperties alipayProperties;

    @RequestMapping("/alipayOnLine")
    public Result<String> alipayOnLine(@RequestBody PayVo payVo){
        if(StringUtils.isEmpty(payVo)){
            throw new BusinessException(CommonCodeMsg.PARAM_EMPTY_ERROR);
        }
        // 商户订单号，商户网站订单系统中唯一订单号，必填
        String out_trade_no = payVo.getOutTradeNo();
        // 订单名称，必填
        String subject = payVo.getSubject();
        // 付款金额，必填
        String total_amount=payVo.getTotalAmount();
        // 商品描述，可空
        String body = payVo.getBody();
        // 超时时间 可空
        String timeout_express="2m";
        // 销售产品码 必填
        String product_code="QUICK_WAP_WAY";
        /**********************/
        // SDK 公共请求类，包含公共请求参数，以及封装了签名与验签，开发者无需关注签名与验签
        //调用RSA签名方式
         AlipayTradeWapPayRequest alipay_request=new AlipayTradeWapPayRequest();

        // 封装请求支付信息
        AlipayTradeWapPayModel model=new AlipayTradeWapPayModel();
        model.setOutTradeNo(out_trade_no);
        model.setSubject(subject);
        model.setTotalAmount(total_amount);
        model.setBody(body);
        model.setTimeoutExpress(timeout_express);
        model.setProductCode(product_code);
        alipay_request.setBizModel(model);
        // 设置异步通知地址
        alipay_request.setNotifyUrl(payVo.getNotifyUrl());
        // 设置同步地址
        alipay_request.setReturnUrl(payVo.getReturnUrl());

        // form表单生产
        String form = "";
        try {
            // 调用SDK生成表单
            form = alipayClient.pageExecute(alipay_request).getBody();
        } catch (AlipayApiException e) {
            e.printStackTrace();
        }
        return Result.success(form);
    }

    @RequestMapping("/rsaCheckV1")
   public Result<Boolean> rsaCheckV1(@RequestParam Map<String, String> params){
        if(StringUtils.isEmpty(params)){
            throw new BusinessException(CommonCodeMsg.PARAM_EMPTY_ERROR);
        }
        boolean verify_result = false;
        try {
            verify_result = AlipaySignature.rsaCheckV1(params,
                    alipayProperties.getAlipayPublicKey(),
                    alipayProperties.getCharset(),
                    "RSA2");
        } catch (AlipayApiException e) {
            e.printStackTrace();
        }
        return Result.success(verify_result);
    }

    @RequestMapping("/refundOnLine")
    public Result<Boolean> refundOnLine(@RequestBody RefundVo refundVo){
        if(StringUtils.isEmpty(refundVo)){
            throw new BusinessException(CommonCodeMsg.PARAM_EMPTY_ERROR);
        }
        //商户订单号，和支付宝交易号二选一
        String out_trade_no =refundVo.getOutTradeNo();
        //支付宝交易号，和商户订单号二选一
        //退款金额，不能大于订单总金额
        String refund_amount=refundVo.getRefundAmount();
        //退款的原因说明
        String refund_reason=refundVo.getRefundReason();
        /**********************/
        // SDK 公共请求类，包含公共请求参数，以及封装了签名与验签，开发者无需关注签名与验签
        AlipayTradeRefundRequest alipay_request = new AlipayTradeRefundRequest();

        AlipayTradeRefundModel model=new AlipayTradeRefundModel();
        model.setOutTradeNo(out_trade_no);
        model.setRefundAmount(refund_amount);
        model.setRefundReason(refund_reason);
        alipay_request.setBizModel(model);
        AlipayTradeRefundResponse alipay_response = null;
        try {
            alipay_response = alipayClient.execute(alipay_request);
        } catch (AlipayApiException e) {
            e.printStackTrace();
        }
        boolean flag = alipay_response.isSuccess();
        return Result.success(flag);
    }

}
