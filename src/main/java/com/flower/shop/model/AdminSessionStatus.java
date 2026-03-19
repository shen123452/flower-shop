package com.flower.shop.model;

public class AdminSessionStatus {

    private boolean authenticated;
    private AdminSessionUser user;

    public AdminSessionStatus() {
    }

    public AdminSessionStatus(boolean authenticated, AdminSessionUser user) {
        this.authenticated = authenticated;
        this.user = user;
    }

    public boolean isAuthenticated() {
        return authenticated;
    }

    public void setAuthenticated(boolean authenticated) {
        this.authenticated = authenticated;
    }

    public AdminSessionUser getUser() {
        return user;
    }

    public void setUser(AdminSessionUser user) {
        this.user = user;
    }
}
