package cn.wolfcode.mq.listener;

import cn.wolfcode.mq.MQConstant;
import cn.wolfcode.mq.OrderMQResult;
import cn.wolfcode.server.WebSocketServer;
import com.alibaba.fastjson.JSON;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

@Component
@RocketMQMessageListener(
        consumerGroup = "OrderResultGroup",
        topic = MQConstant.ORDER_RESULT_TOPIC
)
public class OrderResultListener implements RocketMQListener<OrderMQResult> {
    @Override
    public void onMessage(OrderMQResult orderMQResult) {
        System.out.println("订单结果监听器收到消息：" + orderMQResult);
        //1 接收到结果后,访问ConcurrentHashMap,通过token,获取到handler对象
        WebSocketServer server =null;
        int n=5;
        for (int i = 0;
             StringUtils.isEmpty((server = WebSocketServer.clients.get(orderMQResult.getToken())))
                     &&i <n ; i++) {
            try {
                TimeUnit.SECONDS.sleep(1);
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }
        //如果5秒内,没有获取到server对象,则直接返回 ,等待超时取消
        if(StringUtils.isEmpty(server)){
            return ;
        }
        //2 通过handler对象,把结果消息发送给前端
        try {
            server.getSession().getBasicRemote().sendText(JSON.toJSONString(orderMQResult));
        } catch (IOException e) {
            e.printStackTrace();
        }finally{
            if(!StringUtils.isEmpty(server)){
                try {
                    server.getSession().close();
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }
    }
}
