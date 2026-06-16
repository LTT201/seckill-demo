package cn.wolfcode.web.feign;

import cn.wolfcode.common.web.Result;
import cn.wolfcode.domain.SeckillProductVo;
import cn.wolfcode.web.feign.fallback.SeckillFeignFallback;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.List;

@FeignClient(name = "seckill-service",fallback = SeckillFeignFallback.class )
public interface SeckillFeignApi {
    @RequestMapping("/seckillProduct/queryAllSeckillProductVo")
    Result<List<SeckillProductVo>> queryAllSeckillProductVo();
}
