package com.flower.shop.mapper;

import com.flower.shop.model.OrderStatus;
import com.flower.shop.model.SaleOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface OrderMapper {

    List<SaleOrder> findAll();

    List<SaleOrder> findRecent(@Param("limit") int limit);

    SaleOrder findById(@Param("id") Long id);

    List<SaleOrder> findByCustomerUserId(@Param("customerUserId") Long customerUserId);

    int insert(SaleOrder order);

    int updateStatus(@Param("orderId") Long orderId, @Param("status") OrderStatus status);
}
