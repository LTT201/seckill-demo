package cn.wolfcode.web.feign.fallback;

import cn.wolfcode.common.web.Result;
import cn.wolfcode.domain.OperateIntergralVo;
import cn.wolfcode.web.feign.IntegralFeignApi;
import org.springframework.stereotype.Component;

@Component
public class IntegralFeignFallback implements IntegralFeignApi {
    @Override
    public Result<Boolean> alipayOnIntegral(OperateIntergralVo vo) {
        return null;
    }

    @Override
    public Result<Boolean> refundOnIntegral(OperateIntergralVo vo) {
        return null;
    }
}
