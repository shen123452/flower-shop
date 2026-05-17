package com.flower.shop.controller.admin;

import com.flower.shop.model.AdminLoginRequest;
import com.flower.shop.model.AdminSessionStatus;
import com.flower.shop.model.ApiResponse;
import com.flower.shop.service.AdminAuthService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/auth")
public class AdminAuthController {

    private final AdminAuthService adminAuthService;

    public AdminAuthController(AdminAuthService adminAuthService) {
        this.adminAuthService = adminAuthService;
    }

    @PostMapping("/login")
    public ApiResponse<AdminSessionStatus> login(@Valid @RequestBody AdminLoginRequest request, HttpSession session) {
        return ApiResponse.ok("登录成功", adminAuthService.login(request, session));
    }

    @GetMapping("/session")
    public ApiResponse<AdminSessionStatus> session(HttpSession session) {
        return ApiResponse.ok(adminAuthService.getOptionalSessionStatus(session));
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(HttpSession session) {
        adminAuthService.logout(session);
        return ApiResponse.ok("已退出登录", null);
    }
}
