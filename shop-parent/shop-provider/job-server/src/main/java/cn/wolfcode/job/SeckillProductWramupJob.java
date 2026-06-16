package cn.wolfcode.job;

import cn.wolfcode.common.exception.BusinessException;
import cn.wolfcode.common.web.CommonCodeMsg;
import cn.wolfcode.common.web.Result;
import cn.wolfcode.domain.SeckillProductVo;
import cn.wolfcode.redis.JobRedisKey;
import cn.wolfcode.redis.SeckillRedisKey;
import cn.wolfcode.web.feign.SeckillFeignApi;
import com.alibaba.fastjson.JSON;
import com.dangdang.ddframe.job.api.ShardingContext;
import com.dangdang.ddframe.job.api.simple.SimpleJob;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.annotation.Resource;
import java.util.*;


@Component
@Setter@Getter
@RefreshScope
@Slf4j
public class SeckillProductWramupJob implements SimpleJob {
    @Value("${jobCron.seckillProductWramup}")
    private String cron;
    @Autowired
    private StringRedisTemplate redisTemplate;

    @Resource
    private SeckillFeignApi seckillFeignApi;


    @Override
    public void execute(ShardingContext shardingContext) {
        doWork();
    }
    private void doWork() {
        //System.out.println(new Date());
        //1 删除历史秒杀商品信息
        //删除秒杀商品库存信息
        int[] times={10,12,14};
        List<String> seckillProductKeyList=new ArrayList<>();
        List<String> seckillProductStoreCountKeyList=new ArrayList<>();
        Arrays.stream(times).forEach(v->{
            String seckillProductBigKey= SeckillRedisKey.SECKILL_PRODUCT_HASH.getRealKey(String.valueOf(v));
            seckillProductKeyList.add(seckillProductBigKey);
            String seckillProductStoreCountBigKey = SeckillRedisKey.SECKILL_STOCK_COUNT_HASH
                    .getRealKey(String.valueOf(v));
            seckillProductStoreCountKeyList.add(seckillProductStoreCountBigKey);
        });
        redisTemplate.delete(seckillProductKeyList);
        redisTemplate.delete(seckillProductStoreCountKeyList);
        //2 查询当天的秒杀商品列表
        Result<List<SeckillProductVo>> result= seckillFeignApi.queryAllSeckillProductVo();
        if(StringUtils.isEmpty(result) // SeckillServer 不可用 服务降级
                ||result.hasError()){  // 服务可用,但是有错误
            throw new BusinessException(CommonCodeMsg.FEIGN_RESULT_ERROR);  //ctrl+shift+u
        }
        //3 把秒杀商品信息放入到redis中
        //把秒杀商品库存信息放入到redis中
        //mysql中没有 秒杀商品
        if(StringUtils.isEmpty(result.getData())||result.getData().size()==0){
            return ;
        }
        result.getData().stream().forEach(v->{
            String smallKey=String.valueOf(v.getId());
            //秒杀商品信息
            String seckillProductBigKey=
                    SeckillRedisKey.SECKILL_PRODUCT_HASH.getRealKey(String.valueOf(v.getTime()));
            redisTemplate.opsForHash().put(seckillProductBigKey,smallKey, JSON.toJSONString(v));
            //库存信息
            String seckillProductStoreCountBigKey = SeckillRedisKey.SECKILL_STOCK_COUNT_HASH
                    .getRealKey(String.valueOf(v.getTime()));
            redisTemplate.opsForHash()
                    .put(seckillProductStoreCountBigKey,smallKey,String.valueOf(v.getStockCount()));
        });

    }
}
