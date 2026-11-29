package br.com.arreda.backend.controllers;


import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@Tag(name = "Admin", description = "Endpoints do painel administrativo")

public class AdminController {
    @GetMapping("/status")
    public ResponseEntity<Map<String, String>> status(){
        return ResponseEntity.ok(Map.of("status", "Acesso adminstrativo confirmado"));
    }
}
