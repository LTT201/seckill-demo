package cn.wolfcode.web.controller;


import cn.wolfcode.common.exception.BusinessException;
import cn.wolfcode.common.web.CommonCodeMsg;
import cn.wolfcode.common.web.Result;
import cn.wolfcode.common.web.anno.RequireLogin;
import cn.wolfcode.service.IOrderInfoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Date;
import java.util.Map;


@RestController
@RequestMapping("/orderPay")
@RefreshScope
public class OrderPayController {
    @Autowired
    private IOrderInfoService orderInfoService;

    @GetMapping("/alipay")
    @RequireLogin
    public Result<String> alipay(String orderNo, Integer  type) {
        if (StringUtils.isEmpty(orderNo) || StringUtils.isEmpty(type)) {
            throw new BusinessException(CommonCodeMsg.PARAM_EMPTY_ERROR);
        }
        return Result.success(orderInfoService.alipay(orderNo, type));
    }
    @RequestMapping("/notify_url")
    public String notifyUrl(@RequestParam Map<String,String> params) {
        if (StringUtils.isEmpty(params) ) {
            throw new BusinessException(CommonCodeMsg.PARAM_EMPTY_ERROR);
        }
        return orderInfoService.notifyUrl(params);
    }

    @RequestMapping("/return_url")
    public  void returnUrl(@RequestParam Map<String,String> params,HttpServletResponse response) {
        if (StringUtils.isEmpty(params) ) {
            throw new BusinessException(CommonCodeMsg.PARAM_EMPTY_ERROR);
        }
        orderInfoService.returnUrl(params,response);
    }
    @GetMapping("/refund")
    @RequireLogin
    public Result<String> refund(String orderNo) {
        //
        System.out.println("====1");
        if (StringUtils.isEmpty(orderNo) ) {
            throw new BusinessException(CommonCodeMsg.PARAM_EMPTY_ERROR);
        }
        return Result.success(orderInfoService.refund(orderNo));
    }




}
