package com.flower.shop.service;

import com.flower.shop.exception.UnauthorizedException;
import com.flower.shop.mapper.CustomerUserMapper;
import com.flower.shop.model.ClientLoginRequest;
import com.flower.shop.model.ClientRegisterRequest;
import com.flower.shop.model.ClientSessionStatus;
import com.flower.shop.model.ClientSessionUser;
import com.flower.shop.model.CustomerUser;
import com.flower.shop.util.PasswordUtils;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class ClientAuthService {

    public static final String CLIENT_SESSION_KEY = "CLIENT_SESSION_USER";

    private final CustomerUserMapper customerUserMapper;

    public ClientAuthService(CustomerUserMapper customerUserMapper) {
        this.customerUserMapper = customerUserMapper;
    }

    @Transactional
    public void register(ClientRegisterRequest request) {
        String username = requireText(request == null ? null : request.getUsername(), "用户名不能为空");
        String password = requireText(request == null ? null : request.getPassword(), "密码不能为空");
        String displayName = requireText(request == null ? null : request.getDisplayName(), "昵称不能为空");
        String phone = normalizePhone(request == null ? null : request.getPhone());

        if (username.length() < 4 || username.length() > 20) {
            throw new IllegalArgumentException("用户名长度需在 4 到 20 位之间");
        }
        if (password.length() < 6) {
            throw new IllegalArgumentException("密码至少需要 6 位");
        }
        if (customerUserMapper.findByUsername(username) != null) {
            throw new IllegalArgumentException("用户名已存在");
        }
        if (customerUserMapper.findByPhone(phone) != null) {
            throw new IllegalArgumentException("手机号已被注册");
        }

        CustomerUser customerUser = new CustomerUser();
        customerUser.setUsername(username);
        customerUser.setPasswordHash(PasswordUtils.sha256(password));
        customerUser.setDisplayName(displayName);
        customerUser.setPhone(phone);
        customerUser.setEnabled(true);
        customerUser.setCreatedAt(LocalDateTime.now());
        customerUserMapper.insert(customerUser);
    }

    public ClientSessionStatus login(ClientLoginRequest request, HttpSession session) {
        String username = requireText(request == null ? null : request.getUsername(), "用户名不能为空");
        String password = requireText(request == null ? null : request.getPassword(), "密码不能为空");

        CustomerUser user = customerUserMapper.findByUsername(username);
        if (user == null || !PasswordUtils.matches(password, user.getPasswordHash())) {
            throw new UnauthorizedException("用户名或密码错误");
        }
        if (!Boolean.TRUE.equals(user.getEnabled())) {
            throw new UnauthorizedException("当前账号已被停用");
        }

        ClientSessionUser sessionUser = toSessionUser(user);
        session.setAttribute(CLIENT_SESSION_KEY, sessionUser);
        return new ClientSessionStatus(true, sessionUser);
    }

    public ClientSessionStatus getOptionalSessionStatus(HttpSession session) {
        Object value = session.getAttribute(CLIENT_SESSION_KEY);
        if (value instanceof ClientSessionUser sessionUser) {
            return new ClientSessionStatus(true, sessionUser);
        }
        return new ClientSessionStatus(false, null);
    }

    public ClientSessionStatus getSessionStatus(HttpSession session) {
        return new ClientSessionStatus(true, getRequiredSessionUser(session));
    }

    public void logout(HttpSession session) {
        session.removeAttribute(CLIENT_SESSION_KEY);
    }

    public static ClientSessionUser getRequiredSessionUser(HttpSession session) {
        Object value = session.getAttribute(CLIENT_SESSION_KEY);
        if (value instanceof ClientSessionUser sessionUser) {
            return sessionUser;
        }
        throw new UnauthorizedException("请先登录客户端账号");
    }

    public ClientSessionUser refreshSessionUser(HttpSession session) {
        ClientSessionUser sessionUser = getRequiredSessionUser(session);
        CustomerUser latest = customerUserMapper.findById(sessionUser.getId());
        if (latest == null || !Boolean.TRUE.equals(latest.getEnabled())) {
            throw new UnauthorizedException("当前账号不可用，请重新登录");
        }
        ClientSessionUser refreshed = toSessionUser(latest);
        session.setAttribute(CLIENT_SESSION_KEY, refreshed);
        return refreshed;
    }

    private ClientSessionUser toSessionUser(CustomerUser user) {
        return new ClientSessionUser(user.getId(), user.getUsername(), user.getDisplayName(), user.getPhone());
    }

    private String requireText(String value, String message) {
        String trimmed = value == null ? "" : value.trim();
        if (trimmed.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return trimmed;
    }

    private String normalizePhone(String value) {
        String phone = requireText(value, "手机号不能为空")
                .replace(" ", "")
                .replace("-", "");
        if (phone.startsWith("+86")) {
            phone = phone.substring(3);
        } else if (phone.startsWith("86") && phone.length() == 13) {
            phone = phone.substring(2);
        }
        if (!phone.matches("^1\\d{10}$")) {
            throw new IllegalArgumentException("请输入有效的 11 位手机号");
        }
        return phone;
    }
}
