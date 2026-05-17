package com.flower.shop.service;

import com.flower.shop.exception.UnauthorizedException;
import com.flower.shop.mapper.AdminUserMapper;
import com.flower.shop.model.AdminLoginRequest;
import com.flower.shop.model.AdminSessionStatus;
import com.flower.shop.model.AdminSessionUser;
import com.flower.shop.model.AdminUser;
import com.flower.shop.util.PasswordUtils;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminAuthService {

    public static final String ADMIN_SESSION_KEY = "ADMIN_SESSION_USER";

    private final AdminUserMapper adminUserMapper;

    public AdminAuthService(AdminUserMapper adminUserMapper) {
        this.adminUserMapper = adminUserMapper;
    }

    @Transactional
    public AdminSessionStatus login(AdminLoginRequest request, HttpSession session) {
        String username = trim(request.getUsername());
        String password = trim(request.getPassword());

        AdminUser user = adminUserMapper.findByUsername(username);
        if (user == null) {
            if (adminUserMapper.countAll() == 0) {
                throw new IllegalStateException("当前还没有管理员账号，请先初始化数据库和管理员数据");
            }
            throw new UnauthorizedException("账号或密码错误");
        }
        if (!Boolean.TRUE.equals(user.getEnabled())) {
            throw new UnauthorizedException("当前账号已被停用");
        }
        if (!PasswordUtils.matches(password, user.getPasswordHash())) {
            throw new UnauthorizedException("账号或密码错误");
        }
        if (PasswordUtils.needsRehash(user.getPasswordHash())) {
            adminUserMapper.updatePasswordHash(user.getId(), PasswordUtils.hash(password));
        }

        AdminSessionUser sessionUser = new AdminSessionUser(user.getId(), user.getUsername(), user.getDisplayName());
        session.setAttribute(ADMIN_SESSION_KEY, sessionUser);
        return new AdminSessionStatus(true, sessionUser);
    }

    public AdminSessionStatus getSessionStatus(HttpSession session) {
        return new AdminSessionStatus(true, getRequiredSessionUser(session));
    }

    public AdminSessionStatus getOptionalSessionStatus(HttpSession session) {
        Object value = session.getAttribute(ADMIN_SESSION_KEY);
        if (value instanceof AdminSessionUser sessionUser) {
            return new AdminSessionStatus(true, sessionUser);
        }
        return new AdminSessionStatus(false, null);
    }

    public void logout(HttpSession session) {
        session.removeAttribute(ADMIN_SESSION_KEY);
    }

    public static AdminSessionUser getRequiredSessionUser(HttpSession session) {
        Object value = session.getAttribute(ADMIN_SESSION_KEY);
        if (value instanceof AdminSessionUser sessionUser) {
            return sessionUser;
        }
        throw new UnauthorizedException("请先登录管理端");
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
