package com.flower.shop.mapper;

import com.flower.shop.model.OrderItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface OrderItemMapper {

    List<OrderItem> findByOrderIds(@Param("orderIds") List<Long> orderIds);

    int batchInsert(@Param("items") List<OrderItem> items);

    long countByFlowerId(@Param("flowerId") Long flowerId);
}
