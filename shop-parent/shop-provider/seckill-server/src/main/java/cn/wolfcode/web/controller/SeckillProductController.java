package cn.wolfcode.web.controller;

import cn.wolfcode.common.exception.BusinessException;
import cn.wolfcode.common.web.CommonCodeMsg;
import cn.wolfcode.common.web.Result;
import cn.wolfcode.domain.SeckillProduct;
import cn.wolfcode.domain.SeckillProductVo;
import cn.wolfcode.service.ISeckillProductService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;


@RestController
@RequestMapping("/seckillProduct")
@Slf4j
public class SeckillProductController {
    @Autowired
    private ISeckillProductService seckillProductService;

    @RequestMapping("/queryAllSeckillProductVo")
    public Result<List<SeckillProductVo>> queryAllSeckillProductVo(){
        // 1 参数验证
        // 2 服务调用
        return Result.success(seckillProductService.queryAllSeckillProductVo());
    }

    @RequestMapping("/queryByTime")
    public Result<List<SeckillProductVo>> queryByTime(Integer time){
        // 1 参数验证
        if (StringUtils.isEmpty(time)) {
            throw new BusinessException(CommonCodeMsg.PARAM_EMPTY_ERROR);
        }
        // 2 服务调用
        return Result.success(seckillProductService.queryByTime(time));
    }

    @GetMapping("/find")
    public Result<SeckillProductVo> find(Integer time,Long seckillId){
        // 1 参数验证
        if (StringUtils.isEmpty(time)||StringUtils.isEmpty(seckillId)) {
            throw new BusinessException(CommonCodeMsg.PARAM_EMPTY_ERROR);
        }
        // 2 服务调用
        return Result.success(seckillProductService.find(time,seckillId));
    }





}
