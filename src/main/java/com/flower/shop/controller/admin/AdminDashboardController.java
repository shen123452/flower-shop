package com.flower.shop.controller.admin;

import com.flower.shop.model.ApiResponse;
import com.flower.shop.service.FlowerShopService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/dashboard")
public class AdminDashboardController {

    private final FlowerShopService flowerShopService;

    public AdminDashboardController(FlowerShopService flowerShopService) {
        this.flowerShopService = flowerShopService;
    }

    @GetMapping
    public ApiResponse<Map<String, Object>> dashboard() {
        return ApiResponse.ok(flowerShopService.getAdminDashboard());
    }
}
