package com.flower.shop.controller.admin;

import com.flower.shop.model.ApiResponse;
import com.flower.shop.model.OrderStatusRequest;
import com.flower.shop.model.SaleOrder;
import com.flower.shop.service.FlowerShopService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/orders")
public class AdminOrderController {

    private final FlowerShopService flowerShopService;

    public AdminOrderController(FlowerShopService flowerShopService) {
        this.flowerShopService = flowerShopService;
    }

    @GetMapping
    public ApiResponse<List<SaleOrder>> listOrders() {
        return ApiResponse.ok(flowerShopService.listAdminOrders());
    }

    @PostMapping("/{id}/status")
    public ApiResponse<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody OrderStatusRequest request) {
        flowerShopService.updateOrderStatus(id, request.getStatus());
        return ApiResponse.ok("订单状态更新成功", null);
    }
}
