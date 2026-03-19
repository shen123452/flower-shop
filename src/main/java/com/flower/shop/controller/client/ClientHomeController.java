package com.flower.shop.controller.client;

import com.flower.shop.model.ApiResponse;
import com.flower.shop.service.ClientAuthService;
import com.flower.shop.service.FlowerShopService;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/client/home")
public class ClientHomeController {

    private final FlowerShopService flowerShopService;
    private final ClientAuthService clientAuthService;

    public ClientHomeController(FlowerShopService flowerShopService, ClientAuthService clientAuthService) {
        this.flowerShopService = flowerShopService;
        this.clientAuthService = clientAuthService;
    }

    @GetMapping
    public ApiResponse<Map<String, Object>> home(HttpSession session) {
        clientAuthService.refreshSessionUser(session);
        return ApiResponse.ok(flowerShopService.getClientHomeData());
    }
}
