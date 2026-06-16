package cn.wolfcode.mapper;

import cn.wolfcode.domain.SeckillProduct;

import java.util.List;


public interface SeckillProductMapper {
    /**
     * 根据time时间场次查询对应的秒杀商品集合
     * @param time
     * @return
     */
    List<SeckillProduct> queryCurrentlySeckillProduct(Integer time);

    /**
     * 对秒杀商品库存进行递减操作
     * @param seckillId
     * @return
     */
    int decrStock(Long seckillId);

    /**
     * 对秒杀商品库存进行增加操作
     * @param seckillId
     * @return
     */
    int incrStock(Long seckillId);

    /**
     * 获取数据库中商品库存的数量
     * @param seckillId
     * @return
     */
    int getStockCount(Long seckillId);
    /**
     * 获取当天的秒杀商品信息
     * @return
     */
    List<SeckillProduct> queryAllCurrentlySeckillProduct();
    /**
     * 根据秒杀 id获取秒杀商品信息
     * @return
     */
    SeckillProduct selectByPrimaryKey(Long seckillId);

}
