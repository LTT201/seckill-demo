package cn.wolfcode.mq.listener;

import cn.wolfcode.common.exception.BusinessException;
import cn.wolfcode.domain.OrderInfo;
import cn.wolfcode.domain.SeckillProduct;
import cn.wolfcode.mq.MQConstant;
import cn.wolfcode.mq.OrderMQResult;
import cn.wolfcode.redis.SeckillRedisKey;
import cn.wolfcode.service.IOrderInfoService;
import cn.wolfcode.service.ISeckillProductService;
import cn.wolfcode.web.msg.SeckillCodeMsg;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RocketMQMessageListener(
        consumerGroup = "OrderPayTimeoutGroup",
        topic = MQConstant.ORDER_PAY_TIMEOUT_TOPIC
)
public class OrderPayTimeoutListener implements RocketMQListener<OrderMQResult> {
    @Autowired
    private IOrderInfoService orderInfoService;
    @Autowired
    private ISeckillProductService seckillProductService;
    @Autowired
    private StringRedisTemplate redisTemplate;
    @Autowired
    private RocketMQTemplate rocketMQTemplate;
    @Override
    @Transactional
    public void onMessage(OrderMQResult orderMQResult) {
        //1 判断当前订单是否是未支付
       OrderInfo orderInfo= orderInfoService.queryByPrimaryKey(orderMQResult.getOrderNo());
        //1 如果不是,就啥也不做
       if(orderInfo.getStatus()!=OrderInfo.STATUS_ARREARAGE){
           return;
       }
        //如果是未支付, 修改订单状态为超时取消
        int m=orderInfoService.changeStatusTimeOut(orderMQResult.getOrderNo());
        if (m<=0){
           throw new BusinessException(SeckillCodeMsg.SECKILL_ERROR);
        }
        //2 真实库存+1
        m=seckillProductService.incrStoreCountOne(orderMQResult.getSeckillId());
        if (m<=0){
            throw new BusinessException(SeckillCodeMsg.SECKILL_ERROR);
        }
        //1 同步预库存
        SeckillProduct seckillProduct=seckillProductService.queryByPrimaryKey(orderMQResult.getSeckillId());
        String smallKey=String.valueOf(orderMQResult.getSeckillId());
        String seckillProductStoreCountBigKey = SeckillRedisKey.SECKILL_STOCK_COUNT_HASH
                .getRealKey(String.valueOf(orderMQResult.getTime()));
        redisTemplate.opsForHash()
                .put(seckillProductStoreCountBigKey,smallKey,String.valueOf(seckillProduct.getStockCount()));
        //2 广播消息,本地标识设置为true
        rocketMQTemplate.sendOneWay(MQConstant.CANCEL_SECKILL_OVER_SIGE_TOPIC,orderMQResult.getSeckillId());

    }
}
