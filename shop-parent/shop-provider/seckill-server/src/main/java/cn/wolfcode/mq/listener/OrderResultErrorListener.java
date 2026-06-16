package cn.wolfcode.mq.listener;

import cn.wolfcode.domain.SeckillProduct;
import cn.wolfcode.mq.MQConstant;
import cn.wolfcode.mq.OrderMQResult;
import cn.wolfcode.redis.SeckillRedisKey;
import cn.wolfcode.service.ISeckillProductService;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.annotation.SelectorType;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
@RocketMQMessageListener(
        consumerGroup = "OrderResultErrorGroup",
        topic= MQConstant.ORDER_RESULT_TOPIC,
        selectorType= SelectorType.TAG,
        selectorExpression=MQConstant.ORDER_RESULT_FAIL_TAG
)
public class OrderResultErrorListener implements RocketMQListener<OrderMQResult> {
    @Autowired
    private ISeckillProductService seckillProductService;
    @Autowired
    private StringRedisTemplate redisTemplate;
    @Autowired
    private RocketMQTemplate rocketMQTemplate;
    @Override
    public void onMessage(OrderMQResult orderMQResult) {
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
