package cn.wolfcode.service;


import cn.wolfcode.domain.UserResponse;

/**
 * Created by wolfcode-lanxw
 */
public interface IUserService {
    /**
     * 登录功能
     * @param phone 用户的账号/用户的手机号码
     * @param password 用户的密码
     * @param ip 客户端IP
     * @param token 客户的身份
     * @return  返回的对象中包括token和UserInfo内容
     */
    UserResponse login(Long phone, String password, String ip, String token);
}
