package cn.wolfcode.service.impl;

import cn.wolfcode.common.exception.BusinessException;
import cn.wolfcode.common.web.CommonCodeMsg;
import cn.wolfcode.common.web.Result;
import cn.wolfcode.domain.Product;
import cn.wolfcode.domain.SeckillProduct;
import cn.wolfcode.domain.SeckillProductVo;
import cn.wolfcode.mapper.SeckillProductMapper;
import cn.wolfcode.redis.SeckillRedisKey;
import cn.wolfcode.service.ISeckillProductService;
import cn.wolfcode.web.feign.ProductFeignApi;
import com.alibaba.fastjson.JSON;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;


@Service
public class SeckillProductServiceImpl implements ISeckillProductService {
    @Autowired(required = false)
    private SeckillProductMapper seckillProductMapper;
    @Autowired
    private StringRedisTemplate redisTemplate;
    @Autowired
    private RocketMQTemplate rocketMQTemplate;

    @Resource
    private ProductFeignApi productFeignApi;

    @Override
    public List<SeckillProductVo> queryAllSeckillProductVo() {
        //1 查询秒杀商品列表
        List<SeckillProduct> seckillProductList=seckillProductMapper.queryAllCurrentlySeckillProduct();
        return getSeckillProductVos(seckillProductList);  //idea ctrl+alt+m  eclipse alt+shift+m
    }

    private List<SeckillProductVo> getSeckillProductVos(List<SeckillProduct> seckillProductList) {
        if(StringUtils.isEmpty(seckillProductList)|| seckillProductList.size()==0){
            return new ArrayList<>();
        }
        //2 分离出来产品id集合
        List<Long> productList =
                seckillProductList.stream().map(v->v.getProductId()).collect(Collectors.toList());
        //3 远程调用产品服务,获取产品列表
        Result<List<Product>> result=productFeignApi.queryAllByIds(productList);
        if(StringUtils.isEmpty(result)||result.hasError()){
            throw new BusinessException(CommonCodeMsg.FEIGN_RESULT_ERROR);  //ctrl+shift+u
        }
        //4 产品列表转换为产品map
        Map<Long, Product> productMap =
                result.getData().stream().collect(Collectors.toMap(Product::getId, v -> v));
        //5 组合VoList
        List<SeckillProductVo> voList=new ArrayList<>();
        seckillProductList.stream().forEach(seckillProduct -> {
            Product product = productMap.get(seckillProduct.getProductId());
            SeckillProductVo vo=new SeckillProductVo();
            BeanUtils.copyProperties(product,vo);
            BeanUtils.copyProperties(seckillProduct,vo);
            voList.add(vo);
        });
        //6 返回这个list给调度服务
        return voList;
    }

    @Override
    public List<SeckillProductVo> queryByTime(Integer time) {
        //1 先查询redis ,如果有,返回数据
        String seckillProductBigKey= SeckillRedisKey.SECKILL_PRODUCT_HASH.getRealKey(String.valueOf(time));
        Map<Object, Object> maps = redisTemplate.opsForHash().entries(seckillProductBigKey);
        //redis中查询到数据
        if(!StringUtils.isEmpty(maps)&&maps.size()>0){
            return maps.values().stream().map(v -> {
                String json=(String)v;
                return JSON.parseObject(json,SeckillProductVo.class);
            }).collect(Collectors.toList());
        }
        //2 如果redis中没有, 从msyql中查询
             //2.1 查询秒杀商品信息列表
        List<SeckillProduct> seckillProductList = seckillProductMapper.queryCurrentlySeckillProduct(time);
        List<SeckillProductVo> voList = getSeckillProductVos(seckillProductList);
        //3 查询之后,放入到redis中, 返回数据
        if(voList.size()==0){
            return voList;
        }
        voList.stream().forEach(v->{
            String smallKey=String.valueOf(v.getId());
            //秒杀商品信息
            String seckillProduct1BigKey=
                    SeckillRedisKey.SECKILL_PRODUCT_HASH.getRealKey(String.valueOf(v.getTime()));
            redisTemplate.opsForHash().put(seckillProduct1BigKey,smallKey, JSON.toJSONString(v));
            //库存信息
            String seckillProductStoreCountBigKey = SeckillRedisKey.SECKILL_STOCK_COUNT_HASH
                    .getRealKey(String.valueOf(v.getTime()));
            redisTemplate.opsForHash()
                    .put(seckillProductStoreCountBigKey,smallKey,String.valueOf(v.getStockCount()));
        });
        return voList;
    }

    @Override
    public SeckillProductVo find(Integer time, Long seckillId) {
        //1 先查询redis ,如果有,返回数据
        String seckillProductBigKey= SeckillRedisKey.SECKILL_PRODUCT_HASH.getRealKey(String.valueOf(time));
        String smallKey=String.valueOf(seckillId);
        String json = (String)redisTemplate.opsForHash().get(seckillProductBigKey, smallKey);
        if (!StringUtils.isEmpty(json)) {
            return JSON.parseObject(json, SeckillProductVo.class);
        }
        //2 如果redis中没有, 从msyql中查询
        SeckillProduct seckillProduct = seckillProductMapper.selectByPrimaryKey(seckillId);
        if (seckillProduct == null) {
            return null;
        }
        List<SeckillProduct> seckillProductList = Arrays.asList(seckillProduct);
        List<SeckillProductVo> seckillProductVos = getSeckillProductVos(seckillProductList);
        SeckillProductVo vo = seckillProductVos.get(0);
        //3 查询之后,放入到redis中, 返回数据
        //String smallKey=String.valueOf(v.getId());
        //秒杀商品信息
        String seckillProduct1BigKey=
                SeckillRedisKey.SECKILL_PRODUCT_HASH.getRealKey(String.valueOf(vo.getTime()));
        redisTemplate.opsForHash().put(seckillProduct1BigKey,smallKey, JSON.toJSONString(vo));
        //库存信息
        String seckillProductStoreCountBigKey = SeckillRedisKey.SECKILL_STOCK_COUNT_HASH
                .getRealKey(String.valueOf(vo.getTime()));
        redisTemplate.opsForHash()
                .put(seckillProductStoreCountBigKey,smallKey,String.valueOf(vo.getStockCount()));
        return vo;
    }

    @Override
    public SeckillProductVo queryOneById(Long seckillId) {
        SeckillProduct seckillProduct = seckillProductMapper.selectByPrimaryKey(seckillId);
        List<SeckillProduct> seckillProductList = Arrays.asList(seckillProduct);
        List<SeckillProductVo> seckillProductVos = getSeckillProductVos(seckillProductList);
        SeckillProductVo vo = seckillProductVos.get(0);
        return vo;
    }

    @Override
    public int decrStoreCountOne(Long seckillId) {
        return seckillProductMapper.decrStock(seckillId);
    }

    @Override
    public SeckillProduct queryByPrimaryKey(Long seckillId) {
        return seckillProductMapper.selectByPrimaryKey(seckillId);
    }

    @Override
    public int incrStoreCountOne(Long seckillId) {
        return seckillProductMapper.incrStock(seckillId);
    }
}
