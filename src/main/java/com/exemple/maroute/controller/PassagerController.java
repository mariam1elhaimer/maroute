package com.exemple.maroute.controller;

import com.exemple.maroute.dto.PassagerRequestDTO;
import com.exemple.maroute.dto.PassagerResponseDTO;
import com.exemple.maroute.dto.ProfilPublicDTO;
import com.exemple.maroute.security.AuthenticatedUser;
import com.exemple.maroute.service.PassagerService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/passagers")
public class PassagerController {

    private final PassagerService passagerService;

    public PassagerController(PassagerService passagerService) {
        this.passagerService = passagerService;
    }

    @PostMapping
    public ResponseEntity<PassagerResponseDTO> creer(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody PassagerRequestDTO request) {
        PassagerResponseDTO cree = passagerService.creerPassager(user.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(cree);
    }

    @GetMapping
    public List<ProfilPublicDTO> lister() {
        return passagerService.trouverTousLesPassagers().stream().map(ProfilPublicDTO::of).toList();
    }

    @GetMapping("/{id}")
    public PassagerResponseDTO consulter(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return passagerService.trouverPassagerParId(user.requirePassagerId(id));
    }

    @PutMapping("/{id}")
    public PassagerResponseDTO modifier(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user,
                                        @Valid @RequestBody PassagerRequestDTO request) {
        return passagerService.modifierPassager(user.requirePassagerId(id), request);
    }

    @GetMapping("/recherche")
    public ProfilPublicDTO rechercherParEmail(@RequestParam String email) {
        return ProfilPublicDTO.of(passagerService.rechercherParEmail(email));
    }
}
