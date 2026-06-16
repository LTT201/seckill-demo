package cn.wolfcode.common.web.interceptor;

import cn.wolfcode.common.constants.CommonConstants;
import cn.wolfcode.common.domain.UserInfo;
import cn.wolfcode.common.web.CommonCodeMsg;
import cn.wolfcode.common.web.Result;
import cn.wolfcode.common.web.anno.RequireLogin;
import cn.wolfcode.redis.CommonRedisKey;
import com.alibaba.fastjson.JSON;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.util.StringUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;


public class RequireLoginInterceptor implements HandlerInterceptor {

    private StringRedisTemplate redisTemplate;
    public RequireLoginInterceptor(StringRedisTemplate redisTemplate){
        this.redisTemplate = redisTemplate;
    }
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {

        // 静态页面,动态页面(controller), 跨域访问
        if(!(handler instanceof HandlerMethod)) {
            return true;
        }
        //是Controller 类型 转换 controller 方法中具有feignRequest注解的有可能拦截
        HandlerMethod handlerMethod = (HandlerMethod) handler;
        //
        String feignRequest = request.getHeader(CommonConstants.FEIGN_REQUEST_KEY);
        // 放行的情况, FEIGN_REQUEST=null ,FEIGN_REQUEST=true , 没有RequireLogin注解
        if(StringUtils.isEmpty(feignRequest)
                || CommonConstants.FEIGN_REQUEST_TRUE.equals(feignRequest)
                || handlerMethod.getMethodAnnotation(RequireLogin.class)==null){
            return true;
        }

        response.setContentType("application/json;charset=utf-8");
        String token = request.getHeader(CommonConstants.TOKEN_NAME);
        // 一次也没有登录过,或者登录失败过
        if(StringUtils.isEmpty(token)){
            response.getWriter().write(JSON.toJSONString(Result.error(CommonCodeMsg.TOKEN_INVALID)));
            return false;
        }
        // 通过token从redis中获取对应的UserInfo信息
        UserInfo userInfo = JSON.parseObject(redisTemplate.opsForValue().get(CommonRedisKey.USER_TOKEN.getRealKey(token)),UserInfo.class);
        //最大时间间隔超过了30M
        if(userInfo==null){
            response.getWriter().write(JSON.toJSONString(Result.error(CommonCodeMsg.TOKEN_INVALID)));
            return false;
        }
        //获取前端本次访问的IP地址
        String ip = request.getHeader(CommonConstants.REAL_IP);
        if(!userInfo.getLoginIp().equals(ip)){ //userInfo.getLoginIp() 用户登录的ip地址
            response.getWriter().write(JSON.toJSONString(Result.error(CommonCodeMsg.LOGIN_IP_CHANGE)));
            return false;
        }
        return true;
    }
}

