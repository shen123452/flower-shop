package com.flower.shop.model;

public class ClientSessionUser {

    private Long id;
    private String username;
    private String displayName;
    private String phone;

    public ClientSessionUser() {
    }

    public ClientSessionUser(Long id, String username, String displayName, String phone) {
        this.id = id;
        this.username = username;
        this.displayName = displayName;
        this.phone = phone;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }
}
