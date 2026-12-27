package com.warehouse.inventory.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.warehouse.inventory.entity.Role;
import jakarta.validation.constraints.NotBlank;

public class LoginRequest {

    @NotBlank(message = "Email or username is required")
    @JsonAlias({"username", "email"})
    private String usernameOrEmail;

    @NotBlank(message = "Password is required")
    private String password;

    private boolean rememberMe;

    private Role portal;

    public String getUsernameOrEmail() {
        return usernameOrEmail;
    }

    public void setUsernameOrEmail(String usernameOrEmail) {
        this.usernameOrEmail = usernameOrEmail;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public boolean isRememberMe() {
        return rememberMe;
    }

    public void setRememberMe(boolean rememberMe) {
        this.rememberMe = rememberMe;
    }

    public Role getPortal() {
        return portal;
    }

    public void setPortal(Role portal) {
        this.portal = portal;
    }
}
