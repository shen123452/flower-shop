package com.flower.shop.controller.client;

import com.flower.shop.model.ApiResponse;
import com.flower.shop.service.ClientAuthService;
import com.flower.shop.service.FlowerShopService;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/client/flowers")
public class ClientFlowerController {

    private final FlowerShopService flowerShopService;
    private final ClientAuthService clientAuthService;

    public ClientFlowerController(FlowerShopService flowerShopService, ClientAuthService clientAuthService) {
        this.flowerShopService = flowerShopService;
        this.clientAuthService = clientAuthService;
    }

    @GetMapping
    public ApiResponse<Map<String, Object>> listFlowers(@RequestParam(required = false) String keyword,
                                                        @RequestParam(required = false) String category,
                                                        HttpSession session) {
        clientAuthService.refreshSessionUser(session);
        return ApiResponse.ok(flowerShopService.getClientCatalog(keyword, category));
    }
}
