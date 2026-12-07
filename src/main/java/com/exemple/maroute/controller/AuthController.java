package com.exemple.maroute.controller;

import com.exemple.maroute.dto.ConducteurResponseDTO;
import com.exemple.maroute.dto.PassagerResponseDTO;
import com.exemple.maroute.dto.RegisterConducteurRequestDTO;
import com.exemple.maroute.dto.RegisterPassagerRequestDTO;
import com.exemple.maroute.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register/conducteur")
    public ResponseEntity<ConducteurResponseDTO> inscrireConducteur(
            @Valid @RequestBody RegisterConducteurRequestDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.inscrireConducteur(request));
    }

    @PostMapping("/register/passager")
    public ResponseEntity<PassagerResponseDTO> inscrirePassager(
            @Valid @RequestBody RegisterPassagerRequestDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.inscrirePassager(request));
    }
}