package cn.wolfcode.service.impl;

import cn.wolfcode.common.exception.BusinessException;
import cn.wolfcode.domain.AccountLog;
import cn.wolfcode.domain.AccountTransaction;
import cn.wolfcode.domain.OperateIntergralVo;
import cn.wolfcode.mapper.AccountLogMapper;
import cn.wolfcode.mapper.AccountTransactionMapper;
import cn.wolfcode.mapper.UsableIntegralMapper;
import cn.wolfcode.service.IUsableIntegralService;
import cn.wolfcode.web.msg.IntergralCodeMsg;
import com.alibaba.fastjson.JSON;
import io.seata.rm.tcc.api.BusinessActionContext;
import io.seata.rm.tcc.api.BusinessActivityContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Date;


@Service
public class UsableIntegralServiceImpl implements IUsableIntegralService {
    @Autowired(required = false)
    private UsableIntegralMapper usableIntegralMapper;
    @Autowired(required = false)
    private AccountTransactionMapper accountTransactionMapper;
    @Autowired(required = false)
    private AccountLogMapper accountLogMapper;

    @Override
    @Transactional //RM的注解
    public Boolean alipayOnIntegral(OperateIntergralVo vo) {
        // 1添加积分变更日志
        AccountLog accountLog=new AccountLog();
        accountLog.setPkValue(vo.getPk());
        accountLog.setType(AccountLog.TYPE_DECR);
        accountLog.setAmount(vo.getValue());
        accountLog.setGmtTime(new Date());
        accountLog.setInfo(vo.getInfo());
        accountLogMapper.insert(accountLog); // void  失败 抛异常   int 需要自己判断, 自己抛异常
        // 2扣减积分
        usableIntegralMapper.decrIntergral(vo.getUserId(),vo.getValue());
        return true;
    }

    @Override
    @Transactional

    public Boolean refundOnIntegralTry(OperateIntergralVo vo, BusinessActionContext context) {
        //1 查询事务日志,
        String txid=context.getXid();
        String aid=String.valueOf(context.getBranchId());
        AccountTransaction accountTransaction = accountTransactionMapper.get(txid, aid);
        if(StringUtils.isEmpty(accountTransaction)){
            //2 如果结果为null ,表示第一次执行,
            //插入一个事务日志,状态为try,执行try里面的业务逻辑
            AccountTransaction transaction=new AccountTransaction();
            transaction.setTxId(txid);
            transaction.setActionId(aid);
            transaction.setUserId(vo.getUserId());
            transaction.setGmtCreated(new Date());
            //transaction.setGmtModified(new Date());
            transaction.setAmount(vo.getValue());
            transaction.setType(AccountLog.TYPE_INCR+"");
            transaction.setState(AccountTransaction.STATE_TRY);
            accountTransactionMapper.insert(transaction);
            //try中的业务逻辑  (空操作)

        }else if(accountTransaction.getState()==AccountTransaction.STATE_TRY){
            //3 如果结果为try, try执行过了, 实现幂等性(啥也不做)
        }else if(accountTransaction.getState()==AccountTransaction.STATE_COMMIT){
            //4 如果结果为confirm, 抛异常
            throw new BusinessException(IntergralCodeMsg.OP_INTERGRAL_ERROR);
        }else{
            //5 如果结果为cancel, 防悬挂, try啥也不做
        }
        return true;
    }

    @Override
    @Transactional
    public Boolean refundOnIntegralConfirm(BusinessActionContext context) {
        //1 查询事务日志,
        String txid=context.getXid();
        String aid=String.valueOf(context.getBranchId());
        AccountTransaction accountTransaction = accountTransactionMapper.get(txid, aid);

        String json = context.getActionContext().get("operateIntergralVo").toString();
        OperateIntergralVo vo = JSON.parseObject(json, OperateIntergralVo.class);
        if(StringUtils.isEmpty(accountTransaction)){
              //2 如果结果为null ,try没执行,就执行confirm,抛异常
            throw new BusinessException(IntergralCodeMsg.OP_INTERGRAL_ERROR);
        }else if(accountTransaction.getState()==AccountTransaction.STATE_TRY){
            //3 如果结果为try, 修改事务日志,状态从try改为Confirm,
            int m=accountTransactionMapper.updateAccountTransactionState(
                    txid,
                    aid,
                    AccountTransaction.STATE_COMMIT,
                    AccountTransaction.STATE_TRY);

            System.out.println(m);

            if(m<1){
                throw new BusinessException(IntergralCodeMsg.OP_INTERGRAL_ERROR);
            }
            //执行confirm方法的业务逻辑
            return this.refundOnIntegral(vo);
        }else if(accountTransaction.getState()==AccountTransaction.STATE_COMMIT){
            //4 如果结果为confirm, 实现幂等(啥也不做)
        }else{
            //5 如果结果为cancel, 抛异常
            throw new BusinessException(IntergralCodeMsg.OP_INTERGRAL_ERROR);
        }
        return true;
    }

    @Override
    @Transactional
    public Boolean refundOnIntegralCancel(BusinessActionContext context) {
        //1 查询事务日志,
        String txid=context.getXid();
        String aid=String.valueOf(context.getBranchId());
        AccountTransaction accountTransaction = accountTransactionMapper.get(txid, aid);

        String json = context.getActionContext().get("operateIntergralVo").toString();
        OperateIntergralVo vo = JSON.parseObject(json, OperateIntergralVo.class);
        if(StringUtils.isEmpty(accountTransaction)){
            //2 如果结果为null ,插入一个事务日志,状态为cancel, 实现空回滚(允许)
            AccountTransaction transaction=new AccountTransaction();
            transaction.setTxId(txid);
            transaction.setActionId(aid);
            transaction.setUserId(vo.getUserId());
            transaction.setGmtCreated(new Date());
            //transaction.setGmtModified(new Date());
            transaction.setAmount(vo.getValue());
            transaction.setType(AccountLog.TYPE_INCR+"");
            transaction.setState(AccountTransaction.STATE_CANCEL);
            accountTransactionMapper.insert(transaction);
        }else if(accountTransaction.getState()==AccountTransaction.STATE_TRY){
            //3 如果结果为try, 修改事务日志状态从try变为cancel, 执行回滚逻辑
            int m=accountTransactionMapper.updateAccountTransactionState(
                    txid,
                    aid,
                    AccountTransaction.STATE_CANCEL,
                    AccountTransaction.STATE_TRY);
            if(m<1){
                throw new BusinessException(IntergralCodeMsg.OP_INTERGRAL_ERROR);
            }
            //业务逻辑 啥也不做
        }else if(accountTransaction.getState()==AccountTransaction.STATE_COMMIT){
            //4 如果结果为confirm, 抛异常
            throw new BusinessException(IntergralCodeMsg.OP_INTERGRAL_ERROR);
        }else{
            //5 如果结果为cancel, 实现幂等(啥也不做)
        }
        return false;
    }

    //@Override
    //@Transactional
    private Boolean refundOnIntegral(OperateIntergralVo vo) {
        // 1添加积分变更日志
        AccountLog accountLog=new AccountLog();
        accountLog.setPkValue(vo.getPk());
        accountLog.setType(AccountLog.TYPE_INCR);
        accountLog.setAmount(vo.getValue());
        accountLog.setGmtTime(new Date());
        accountLog.setInfo(vo.getInfo());
        accountLogMapper.insert(accountLog); // void  失败 抛异常   int 需要自己判断, 自己抛异常
        // 2增加积分
        usableIntegralMapper.addIntergral(vo.getUserId(),vo.getValue());
        return true;
    }
}
