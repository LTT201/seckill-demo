package cn.wolfcode.mq.listener;

import cn.wolfcode.mq.MQConstant;
import cn.wolfcode.mq.OrderMQResult;
import cn.wolfcode.mq.OrderMessage;
import cn.wolfcode.service.IOrderInfoService;
import cn.wolfcode.web.msg.SeckillCodeMsg;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

@Component
@RocketMQMessageListener(
        consumerGroup = "OrderpeddingGroup",
        topic = MQConstant.ORDER_PEDDING_TOPIC
)
public class OrderpeddingListener implements RocketMQListener<OrderMessage> {

    @Autowired
    private IOrderInfoService orderInfoService;
    @Autowired
    private RocketMQTemplate rocketMQTemplate;

    @Override
    public void onMessage(OrderMessage orderMessage) {
        OrderMQResult result=new OrderMQResult();
        result.setTime(orderMessage.getTime());
        result.setSeckillId(orderMessage.getSeckillId());
        result.setToken(orderMessage.getToken());

        //1 进行mysql的表操作
        String tag=MQConstant.ORDER_RESULT_SUCCESS_TAG;
        try { //ctrl+alt+t
            //2 如果操作成功,发送一个延时消息
            String orderNo=orderInfoService.order(orderMessage);
            result.setOrderNo(orderNo);
            Message<OrderMQResult> message = MessageBuilder.withPayload(result).build();
            rocketMQTemplate.syncSend(MQConstant.ORDER_PAY_TIMEOUT_TOPIC
                    ,message,
                    50000L
                    ,MQConstant.ORDER_PAY_TIMEOUT_DELAY_LEVEL); //13 9m
        } catch (Exception e) {
            //3 如果失败,发送一个失败标记的消息
            result.setMsg(SeckillCodeMsg.SECKILL_ERROR.getMsg());
            result.setCode(SeckillCodeMsg.SECKILL_ERROR.getCode());
            tag=MQConstant.ORDER_RESULT_FAIL_TAG;
            e.printStackTrace();
        } finally {
            //4 无论成功还是失败,发送一个结果消息给消息服务
            rocketMQTemplate.syncSend(MQConstant.ORDER_RESULT_TOPIC+":"+tag,result);
        }
    }
}
