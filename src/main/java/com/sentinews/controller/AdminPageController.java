package com.sentinews.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class AdminPageController {

    @GetMapping("/admin/login")
    public String adminLogin() {
        return "forward:/admin/login.html";
    }

    @GetMapping("/admin/dashboard")
    public String adminDashboard() {
        return "forward:/admin/dashboard.html";
    }

    @GetMapping("/admin/users")
    public String adminUsers() {
        return "forward:/admin/users.html";
    }

    @GetMapping("/admin/audit")
    public String adminAudit() {
        return "forward:/admin/audit.html";
    }

    @GetMapping("/admin/forbidden")
    public String adminForbidden() {
        return "forward:/admin/forbidden.html";
    }
}
