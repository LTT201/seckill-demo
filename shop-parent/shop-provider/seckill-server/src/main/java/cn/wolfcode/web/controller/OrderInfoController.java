package cn.wolfcode.web.controller;

import cn.wolfcode.common.constants.CommonConstants;
import cn.wolfcode.common.domain.UserInfo;
import cn.wolfcode.common.exception.BusinessException;
import cn.wolfcode.common.web.CommonCodeMsg;
import cn.wolfcode.common.web.Result;
import cn.wolfcode.common.web.anno.RequireLogin;
import cn.wolfcode.domain.OrderInfo;
import cn.wolfcode.domain.SeckillProductVo;
import cn.wolfcode.mq.MQConstant;
import cn.wolfcode.mq.OrderMessage;
import cn.wolfcode.redis.CommonRedisKey;
import cn.wolfcode.redis.SeckillRedisKey;
import cn.wolfcode.service.IOrderInfoService;
import cn.wolfcode.service.ISeckillProductService;
import cn.wolfcode.web.msg.SeckillCodeMsg;
import com.alibaba.fastjson.JSON;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.client.producer.SendStatus;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import java.util.concurrent.ConcurrentHashMap;


@RestController
@RequestMapping("/order")
@Slf4j
public class OrderInfoController {
    @Autowired
    private ISeckillProductService seckillProductService;
    @Autowired
    private StringRedisTemplate redisTemplate;
    @Autowired
    private RocketMQTemplate rocketMQTemplate;
    @Autowired
    private IOrderInfoService orderInfoService;

    public static final ConcurrentHashMap<Long,Boolean> LOCAL_FLAG=new ConcurrentHashMap<>();

    @PostMapping("/doSeckill")
    @RequireLogin
    public Result<String> doSeckill(Integer time, Long seckillId, HttpServletRequest request){
        if (StringUtils.isEmpty(time)||StringUtils.isEmpty(seckillId)) {
            throw new BusinessException(CommonCodeMsg.PARAM_EMPTY_ERROR);
        }
        //异步请求
        //1 通过redis分布式锁实现幂等性 ,防止误点击   String  前缀:uid=seckillId  20s
        //20s之内一个用户针对一个秒杀商品只允许一个有效请求
        //获取redis中的用户信息
        String token = request.getHeader(CommonConstants.TOKEN_NAME);
        String key = CommonRedisKey.USER_TOKEN.getRealKey(token);
        String json = redisTemplate.opsForValue().get(key);
        UserInfo userInfo = JSON.parseObject(json, UserInfo.class);

        key= SeckillRedisKey.USER_CLICK_REPEATE.getRealKey(String.valueOf(userInfo.getPhone()));
        //面试题: setIfAbsent 相当于 redis setNx(幂等) + expire(设置过期时间)方法
        if(!redisTemplate.opsForValue().setIfAbsent(key
                ,String.valueOf(seckillId)
                ,SeckillRedisKey.USER_CLICK_REPEATE.getExpireTime()
                ,SeckillRedisKey.USER_CLICK_REPEATE.getUnit())){
            throw new BusinessException(SeckillCodeMsg.USER_REPEATE_CLICK_ERROR);
        }
        //2 判断本地标识是否是false,如果是false,秒杀结束, 拒绝访问
        if(StringUtils.isEmpty(LOCAL_FLAG.get(seckillId))){
            LOCAL_FLAG.put(seckillId,true);
        }else if(!LOCAL_FLAG.get(seckillId)){
            throw new BusinessException(SeckillCodeMsg.SECKILL_STOCK_OVER);
        }
        //3 判断是否是重复订单(redis)   uid+seckillid 唯一  对应的值是否存在, Set  前缀:uid=seckillid
        key=SeckillRedisKey.SECKILL_USER_ORDER_REPEAT.getRealKey(String.valueOf(userInfo.getPhone()));
        if (redisTemplate.opsForSet().isMember(key,String.valueOf(seckillId))) {
            throw new BusinessException(SeckillCodeMsg.REPEAT_SECKILL);
        }
        //4 判断redis库存是否<0 如果<=0 本地标识设置为false,抛异常
        key = SeckillRedisKey.SECKILL_STOCK_COUNT_HASH.getRealKey(String.valueOf(time));
        int count=Integer.parseInt(
                (String)redisTemplate.opsForHash().get(key,String.valueOf(seckillId)));
        if(count<=0){
            LOCAL_FLAG.put(seckillId,false);
            throw new BusinessException(SeckillCodeMsg.SECKILL_STOCK_OVER);
        }
        //1 redis 预库存 - -操作 , 在redis中进行, 单线程  //判断减一后的结果是否等于0 如果是本地标识设置为false
        if (redisTemplate.opsForHash().increment(key,String.valueOf(seckillId),-1L)==0) {
            LOCAL_FLAG.put(seckillId,false);
        }
        //2 发送一个同步的mq消息
        OrderMessage message=new OrderMessage();
        message.setTime(time);
        message.setSeckillId(seckillId);
        message.setToken(token);
        message.setUserPhone(userInfo.getPhone());
        SendResult sendResult = rocketMQTemplate.syncSend(MQConstant.ORDER_PEDDING_TOPIC, message);
        if (sendResult.getSendStatus()== SendStatus.SEND_OK) {
            return Result.success("秒杀排队中,请耐心等待!");
        }
        //1 如果mq消息发送失败,redis库存++
        redisTemplate.opsForHash().increment(key,String.valueOf(seckillId),1L);
        //2 广播消息,本地标识设置为true`
        rocketMQTemplate.sendOneWay(MQConstant.CANCEL_SECKILL_OVER_SIGE_TOPIC,seckillId);
        throw new BusinessException(SeckillCodeMsg.SECKILL_STOCK_OVER);
    }
    @GetMapping("/find")
    @RequireLogin
    public Result<OrderInfo> find(String orderNo){
        if (StringUtils.isEmpty(orderNo)) {
            throw new BusinessException(CommonCodeMsg.PARAM_EMPTY_ERROR);
        }
        return Result.success(orderInfoService.find(orderNo));

    }


}
