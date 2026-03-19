package com.flower.shop.controller.admin;

import com.flower.shop.model.ApiResponse;
import com.flower.shop.model.Flower;
import com.flower.shop.model.FlowerForm;
import com.flower.shop.model.StockAdjustRequest;
import com.flower.shop.service.FlowerShopService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/flowers")
public class AdminFlowerController {

    private final FlowerShopService flowerShopService;

    public AdminFlowerController(FlowerShopService flowerShopService) {
        this.flowerShopService = flowerShopService;
    }

    @GetMapping
    public ApiResponse<List<Flower>> listFlowers(@RequestParam(required = false) String keyword) {
        return ApiResponse.ok(flowerShopService.listAdminFlowers(keyword));
    }

    @PostMapping
    public ApiResponse<Flower> addFlower(@RequestBody FlowerForm flowerForm) {
        return ApiResponse.ok("花卉商品新增成功", flowerShopService.addFlower(flowerForm));
    }

    @PostMapping("/{id}/stock")
    public ApiResponse<Void> adjustStock(@PathVariable Long id, @RequestBody StockAdjustRequest request) {
        flowerShopService.adjustStock(id, request.getDelta());
        return ApiResponse.ok("库存调整成功", null);
    }
}
