package com.flower.shop.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class PageEntryController {

    @GetMapping("/")
    public String root() {
        return "forward:/index.html";
    }

    @GetMapping("/client")
    public String client() {
        return "redirect:/client/";
    }

    @GetMapping("/client/")
    public String clientIndex() {
        return "forward:/client/index.html";
    }

    @GetMapping("/admin")
    public String admin() {
        return "redirect:/admin/";
    }

    @GetMapping("/admin/")
    public String adminIndex() {
        return "forward:/admin/index.html";
    }
}
