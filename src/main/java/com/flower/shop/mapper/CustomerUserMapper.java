package com.flower.shop.mapper;

import com.flower.shop.model.CustomerUser;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CustomerUserMapper {

    CustomerUser findByUsername(@Param("username") String username);

    CustomerUser findByPhone(@Param("phone") String phone);

    CustomerUser findById(@Param("id") Long id);

    int insert(CustomerUser customerUser);

    int updatePasswordHash(@Param("id") Long id, @Param("passwordHash") String passwordHash);
}
