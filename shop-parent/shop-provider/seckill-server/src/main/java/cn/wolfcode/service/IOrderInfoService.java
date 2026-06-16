package cn.wolfcode.service;


import cn.wolfcode.domain.OrderInfo;
import cn.wolfcode.mq.OrderMessage;

import javax.servlet.http.HttpServletResponse;
import java.util.Map;

/**
 * Created by wolfcode-lanxw
 */
public interface IOrderInfoService {

    /**
     * 秒杀下单操作
     * @param orderMessage
     * @return
     */
    String order(OrderMessage orderMessage);

    OrderInfo queryByPrimaryKey(String orderNo);

    int changeStatusTimeOut(String orderNo);

    OrderInfo find(String orderNo);

    String alipay(String orderNo, Integer type);

    void returnUrl(Map<String, String> params, HttpServletResponse response);

    String notifyUrl(Map<String, String> params);

    String refund(String orderNo);

}
