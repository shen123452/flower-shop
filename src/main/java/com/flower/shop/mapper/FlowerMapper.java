package com.flower.shop.mapper;

import com.flower.shop.model.Flower;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface FlowerMapper {

    long countAll();

    List<Flower> findAll(@Param("keyword") String keyword);

    List<Flower> findClientCatalog(@Param("keyword") String keyword, @Param("category") String category);

    Flower findById(@Param("id") Long id);

    List<Flower> findByIds(@Param("ids") List<Long> ids);

    List<Flower> findCategoriesPreview(@Param("limit") int limit);

    List<Flower> findHotFlowers(@Param("limit") int limit);

    List<Flower> findNewestFlowers(@Param("limit") int limit);

    List<String> findCategories();

    int insert(Flower flower);

    int update(Flower flower);

    int updateInventory(@Param("id") Long id, @Param("stock") int stock, @Param("soldCount") int soldCount);

    int decreaseStock(@Param("id") Long id, @Param("quantity") int quantity);

    int restoreStock(@Param("id") Long id, @Param("quantity") int quantity);

    int deleteById(@Param("id") Long id);
}
