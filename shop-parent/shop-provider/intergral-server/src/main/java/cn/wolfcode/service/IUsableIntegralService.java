package cn.wolfcode.service;

import cn.wolfcode.domain.OperateIntergralVo;
import io.seata.rm.tcc.api.*;


@LocalTCC
public interface IUsableIntegralService {

    Boolean alipayOnIntegral(OperateIntergralVo vo);

    @TwoPhaseBusinessAction(
            name = "refundOnIntegralTry",
            commitMethod = "refundOnIntegralConfirm",
            rollbackMethod = "refundOnIntegralCancel")
    Boolean refundOnIntegralTry(
            @BusinessActionContextParameter(paramName = "operateIntergralVo") OperateIntergralVo vo,
            BusinessActionContext context); //key operateIntergralVo  value  JSON.toJSONString(vo)
    Boolean refundOnIntegralConfirm(BusinessActionContext context);
    Boolean refundOnIntegralCancel(BusinessActionContext context);

}
