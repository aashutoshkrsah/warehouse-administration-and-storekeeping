package com.warehouse.inventory.config;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Forwards Angular client-side routes to index.html so refresh/deep-links work. */
@Controller
public class SpaController {

    @GetMapping({
            "/login", "/admin/login", "/register",
            "/forgot-password", "/reset-password", "/change-password",
            "/dashboard", "/items", "/categories", "/warehouses",
            "/suppliers", "/receipts", "/issues", "/movements", "/reports",
            "/users", "/profile"
    })
    public String forwardToIndex() {
        return "forward:/index.html";
    }
}
