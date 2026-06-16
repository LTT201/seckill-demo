package cn.wolfcode.redis;

import lombok.Getter;

import java.util.Arrays;
import java.util.concurrent.TimeUnit;

/**
 * Created by wolfcode-lanxw
 */
public enum CommonRedisKey {
    USER_TOKEN("userToken:",TimeUnit.SECONDS,30*60);
    CommonRedisKey(String prefix, TimeUnit unit, int expireTime){
        this.prefix = prefix;
        this.unit = unit;
        this.expireTime = expireTime;
    }
    public String getRealKey(String... key){
        String str=this.prefix;
        for (String s : key) {
            str+=s+":";
        }
        str=str.substring(0,str.length()-1);
        return str;
    }
    private String prefix;
    private TimeUnit unit;
    private int expireTime;

    public String getPrefix() {
        return prefix;
    }

    public void setPrefix(String prefix) {
        this.prefix = prefix;
    }

    public TimeUnit getUnit() {
        return unit;
    }

    public void setUnit(TimeUnit unit) {
        this.unit = unit;
    }

    public int getExpireTime() {
        return expireTime;
    }

    public void setExpireTime(int expireTime) {
        this.expireTime = expireTime;
    }
}
