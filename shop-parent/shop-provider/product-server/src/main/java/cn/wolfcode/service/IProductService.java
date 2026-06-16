package cn.wolfcode.service;

import cn.wolfcode.domain.Product;

import java.util.List;


public interface IProductService {
    /**
     * 根据产品id的集合获取产品集合
     * @param productIdList
     * @return
     */
    List<Product> queryAllByIds(List<Long> productIdList);

}
