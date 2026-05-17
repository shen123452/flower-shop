package com.flower.shop.controller.client;

import com.flower.shop.model.ApiResponse;
import com.flower.shop.model.ClientSessionUser;
import com.flower.shop.model.OrderForm;
import com.flower.shop.model.SaleOrder;
import com.flower.shop.service.ClientAuthService;
import com.flower.shop.service.FlowerShopService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/client/orders")
public class ClientOrderController {

    private final FlowerShopService flowerShopService;
    private final ClientAuthService clientAuthService;

    public ClientOrderController(FlowerShopService flowerShopService, ClientAuthService clientAuthService) {
        this.flowerShopService = flowerShopService;
        this.clientAuthService = clientAuthService;
    }

    @PostMapping
    public ApiResponse<Map<String, Object>> createOrder(@Valid @RequestBody OrderForm orderForm, HttpSession session) {
        ClientSessionUser user = clientAuthService.refreshSessionUser(session);
        Long orderId = flowerShopService.createClientOrder(
                orderForm,
                user.getId(),
                user.getDisplayName(),
                user.getPhone()
        );
        SaleOrder order = flowerShopService.getClientOrderDetail(orderId, user.getId());
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("orderId", orderId);
        payload.put("order", order);
        return ApiResponse.ok("订单创建成功", payload);
    }

    @GetMapping
    public ApiResponse<List<SaleOrder>> listOrders(HttpSession session) {
        ClientSessionUser user = clientAuthService.refreshSessionUser(session);
        return ApiResponse.ok(flowerShopService.listClientOrders(user.getId()));
    }

    @GetMapping("/{id}")
    public ApiResponse<SaleOrder> getOrder(@PathVariable Long id, HttpSession session) {
        ClientSessionUser user = clientAuthService.refreshSessionUser(session);
        return ApiResponse.ok(flowerShopService.getClientOrderDetail(id, user.getId()));
    }

    @PostMapping("/{id}/cancel")
    public ApiResponse<Void> cancelOrder(@PathVariable Long id, HttpSession session) {
        ClientSessionUser user = clientAuthService.refreshSessionUser(session);
        flowerShopService.cancelClientOrder(id, user.getId());
        return ApiResponse.ok("订单已取消", null);
    }
}
