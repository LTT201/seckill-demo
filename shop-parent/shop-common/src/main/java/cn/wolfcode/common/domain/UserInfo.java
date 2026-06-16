package cn.wolfcode.common.domain;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;



public class UserInfo implements Serializable {
    private Long  phone;
    private String nickName;
    private String heead;
    private String birthDay;
    private String info;
    private String loginIp;

    public Long getPhone() {
        return phone;
    }

    public void setPhone(Long phone) {
        this.phone = phone;
    }

    public String getNickName() {
        return nickName;
    }

    public void setNickName(String nickName) {
        this.nickName = nickName;
    }

    public String getHeead() {
        return heead;
    }

    public void setHeead(String heead) {
        this.heead = heead;
    }

    public String getBirthDay() {
        return birthDay;
    }

    public void setBirthDay(String birthDay) {
        this.birthDay = birthDay;
    }

    public String getInfo() {
        return info;
    }

    public void setInfo(String info) {
        this.info = info;
    }

    public String getLoginIp() {
        return loginIp;
    }

    public void setLoginIp(String loginIp) {
        this.loginIp = loginIp;
    }
}
