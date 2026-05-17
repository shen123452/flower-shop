package com.flower.shop.controller.admin;

import com.flower.shop.model.ApiResponse;
import com.flower.shop.model.Flower;
import com.flower.shop.model.FlowerForm;
import com.flower.shop.model.StockAdjustRequest;
import com.flower.shop.service.FlowerShopService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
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
    public ApiResponse<Flower> addFlower(@Valid @RequestBody FlowerForm flowerForm) {
        return ApiResponse.ok("花材商品新增成功", flowerShopService.addFlower(flowerForm));
    }

    @PutMapping("/{id}")
    public ApiResponse<Flower> updateFlower(@PathVariable Long id, @Valid @RequestBody FlowerForm flowerForm) {
        return ApiResponse.ok("花材商品更新成功", flowerShopService.updateFlower(id, flowerForm));
    }

    @PostMapping("/{id}/stock")
    public ApiResponse<Void> adjustStock(@PathVariable Long id, @Valid @RequestBody StockAdjustRequest request) {
        flowerShopService.adjustStock(id, request.getDelta());
        return ApiResponse.ok("库存调整成功", null);
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteFlower(@PathVariable Long id) {
        flowerShopService.deleteFlower(id);
        return ApiResponse.ok("花材商品删除成功", null);
    }
}
