package cn.wolfcode.service.impl;

import cn.wolfcode.common.domain.UserInfo;
import cn.wolfcode.domain.UserResponse;
import cn.wolfcode.common.exception.BusinessException;
import cn.wolfcode.domain.LoginLog;
import cn.wolfcode.domain.UserLogin;
import cn.wolfcode.mapper.UserMapper;
import cn.wolfcode.mq.MQConstant;
import cn.wolfcode.redis.CommonRedisKey;
import cn.wolfcode.redis.UaaRedisKey;
import cn.wolfcode.service.IUserService;
import cn.wolfcode.util.MD5Util;
import cn.wolfcode.web.msg.UAACodeMsg;
import com.alibaba.fastjson.JSON;

import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Date;
import java.util.UUID;

/**
 * Created by wolfcode-lanxw
 */
@Service
public class UserServiceImpl implements IUserService {

    @Autowired(required = false)
    private UserMapper userMapper;
    @Autowired
    private StringRedisTemplate redisTemplate;
    @Autowired
    private RocketMQTemplate rocketMQTemplate;

    /**
     *  传递一个手机号, 返回用户的登录信息(手机号,密码)
     * @param phone
     * @return
     */
    private UserLogin getUser(Long phone){
        UserLogin userLogin;//返回值

        String hashKey = UaaRedisKey.USER_HASH.getRealKey("");
        String zSetKey = UaaRedisKey.USER_ZSET.getRealKey("");

        String userKey = String.valueOf(phone);
        //从redis中获取UserLogin信息
        String objStr = (String) redisTemplate.opsForHash().get(hashKey, String.valueOf(phone));

        if(StringUtils.isEmpty(objStr)){//超过了7天
            //缓存中并没有，从数据库中查询
            userLogin = userMapper.selectUserLoginByPhone(phone);
            //把用户的登录信息存储到Hash结构中.
            redisTemplate.opsForHash().put(hashKey,userKey,JSON.toJSONString(userLogin));
            //使用zSet结构,value存用户手机号码，分数为登录时间，在定时器中找出7天前登录的用户，然后再缓存中删除.
            //我们缓存中的只存储7天的用户登录信息(热点用户)
        }else{
            //缓存中有这个key
            userLogin = JSON.parseObject(objStr,UserLogin.class);
        }
        redisTemplate.opsForZSet().add(zSetKey,userKey,new Date().getTime());
        return userLogin;
    }
    //  1  0  没有这个用户,密码不正确
    //  1  1  7天之后再次登录用户
    //  1     7天之内再次登录
    @Override
    public UserResponse login(Long phone, String password, String ip, String token) {
         //无论登录成功还是登录失败,都需要进行日志记录
        LoginLog loginLog = new LoginLog(phone, ip, new Date()); //1
        rocketMQTemplate.sendOneWay(MQConstant.LOGIN_TOPIC, loginLog);

        //根据用户手机号码查询用户对象
        UserLogin userLogin = this.getUser(phone);
        //进行密码加盐比对
        if (userLogin == null //redis穿透
                ||
                !userLogin.getPassword().equals(MD5Util.encode(password, userLogin.getSalt()))) {
            //进入这里说明登录失败
            loginLog.setState(LoginLog.LOGIN_FAIL);
            //往MQ中发送消息,登录失败
            rocketMQTemplate.sendOneWay(MQConstant.LOGIN_TOPIC + ":" + LoginLog.LOGIN_FAIL, loginLog);
            //同事抛出异常，提示前台账号密码有误
            throw new BusinessException(UAACodeMsg.LOGIN_ERROR);
        }

        //如果token还在有效期之内就不在进行登录操作了.
        UserInfo userInfo = getByToken(token);
        if(userInfo == null){ //redis中没有
            //查询
            userInfo = userMapper.selectUserInfoByPhone(phone);
            userInfo.setLoginIp(ip);
            token = createToken(userInfo);
            rocketMQTemplate.sendOneWay(MQConstant.LOGIN_TOPIC, loginLog);
        }

        return new UserResponse(token, userInfo);
    }

    /**
     * 根据UserInfo 创建一个新的token
     * 把userInfo对象放入到redis中
     * @param userInfo
     * @return
     */
    private String createToken(UserInfo userInfo) {
        //token创建
        String token = UUID.randomUUID().toString().replace("-","");
        //把user对象存储到redis中
        CommonRedisKey redisKey = CommonRedisKey.USER_TOKEN;
        redisTemplate.opsForValue()
                .set(redisKey.getRealKey(token),
                        JSON.toJSONString(userInfo),
                        redisKey.getExpireTime(),
                        redisKey.getUnit());
        return token;
    }
    /**
     * 根据传入的token获取Redis中的UserInfo对象
     * @param token
     * @return  没有 null 有 UserInfo对象
     */
    private UserInfo getByToken(String token){
        String strObj = redisTemplate.opsForValue()
                .get(CommonRedisKey.USER_TOKEN.getRealKey(token));
        if(StringUtils.isEmpty(strObj)){
            return null;
        }
        return JSON.parseObject(strObj,UserInfo.class);
    }
}
