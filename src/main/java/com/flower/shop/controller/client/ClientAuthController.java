package com.flower.shop.controller.client;

import com.flower.shop.model.ApiResponse;
import com.flower.shop.model.ClientLoginRequest;
import com.flower.shop.model.ClientRegisterRequest;
import com.flower.shop.model.ClientSessionStatus;
import com.flower.shop.service.ClientAuthService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/client/auth")
public class ClientAuthController {

    private final ClientAuthService clientAuthService;

    public ClientAuthController(ClientAuthService clientAuthService) {
        this.clientAuthService = clientAuthService;
    }

    @PostMapping("/register")
    public ApiResponse<Void> register(@Valid @RequestBody ClientRegisterRequest request) {
        clientAuthService.register(request);
        return ApiResponse.ok("注册成功，请登录", null);
    }

    @PostMapping("/login")
    public ApiResponse<ClientSessionStatus> login(@Valid @RequestBody ClientLoginRequest request, HttpSession session) {
        return ApiResponse.ok("登录成功", clientAuthService.login(request, session));
    }

    @GetMapping("/session")
    public ApiResponse<ClientSessionStatus> session(HttpSession session) {
        return ApiResponse.ok(clientAuthService.getOptionalSessionStatus(session));
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(HttpSession session) {
        clientAuthService.logout(session);
        return ApiResponse.ok("已退出登录", null);
    }
}
