package cn.wolfcode.mq.listener;

import cn.wolfcode.mq.MQConstant;
import cn.wolfcode.web.controller.OrderInfoController;
import org.apache.rocketmq.spring.annotation.MessageModel;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Component;

@Component
@RocketMQMessageListener(
        topic = MQConstant.CANCEL_SECKILL_OVER_SIGE_TOPIC
        ,consumerGroup = "CancelSeckillOverSignGroup",
        messageModel= MessageModel.BROADCASTING
)
public class CancelSeckillOverSignListener implements RocketMQListener<Long> {
    @Override
    public void onMessage(Long seckillId) {
        System.out.println("Controller 本地标识 回滚中...");
        OrderInfoController.LOCAL_FLAG.put(seckillId,true);
    }
}
