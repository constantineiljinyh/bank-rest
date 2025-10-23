package com.paatom.bankrest.sequrity;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ping")
class TestPingController {
    @GetMapping("/secure")
    public String secure() { return "ok"; }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/admin")
    public String admin() { return "admin-ok"; }
}