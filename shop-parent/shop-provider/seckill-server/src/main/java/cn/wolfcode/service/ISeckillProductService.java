package cn.wolfcode.service;

import cn.wolfcode.domain.SeckillProduct;
import cn.wolfcode.domain.SeckillProductVo;

import java.util.List;


public interface ISeckillProductService {
    /**
     * 查询每天的秒杀商品Vo信息列表
     * @return
     */
    List<SeckillProductVo> queryAllSeckillProductVo();

    /**
     * 按照场次,查询秒杀商品vo集合
     * @param time  秒杀场次
     * @return
     */
    List<SeckillProductVo> queryByTime(Integer time);

    /**
     * 根据场次和秒杀id获取redis中的vo信息
     * @param time
     * @param seckillId
     * @return
     */
    SeckillProductVo find(Integer time, Long seckillId);

    SeckillProductVo queryOneById(Long seckillId);

    int decrStoreCountOne(Long seckillId);

    SeckillProduct queryByPrimaryKey(Long seckillId);

    int incrStoreCountOne(Long seckillId);

}
