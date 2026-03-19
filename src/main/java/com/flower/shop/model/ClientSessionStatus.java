package com.flower.shop.model;

public class ClientSessionStatus {

    private boolean authenticated;
    private ClientSessionUser user;

    public ClientSessionStatus() {
    }

    public ClientSessionStatus(boolean authenticated, ClientSessionUser user) {
        this.authenticated = authenticated;
        this.user = user;
    }

    public boolean isAuthenticated() {
        return authenticated;
    }

    public void setAuthenticated(boolean authenticated) {
        this.authenticated = authenticated;
    }

    public ClientSessionUser getUser() {
        return user;
    }

    public void setUser(ClientSessionUser user) {
        this.user = user;
    }
}
