package com.flower.shop.mapper;

import com.flower.shop.model.AdminUser;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AdminUserMapper {

    long countAll();

    AdminUser findByUsername(@Param("username") String username);

    int updatePasswordHash(@Param("id") Long id, @Param("passwordHash") String passwordHash);
}
