package cn.wolfcode.web.feign.fallback;

import cn.wolfcode.common.web.Result;
import cn.wolfcode.domain.SeckillProductVo;
import cn.wolfcode.web.feign.SeckillFeignApi;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class SeckillFeignFallback implements SeckillFeignApi {
    @Override
    public Result<List<SeckillProductVo>> queryAllSeckillProductVo() {
        return null;
    }
}
