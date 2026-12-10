package com.exemple.maroute.controller;

import com.exemple.maroute.dto.ConducteurRequestDTO;
import com.exemple.maroute.dto.ConducteurResponseDTO;
import com.exemple.maroute.dto.ProfilPublicDTO;
import com.exemple.maroute.security.AuthenticatedUser;
import com.exemple.maroute.service.ConducteurService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/conducteurs")
public class ConducteurController {

    private final ConducteurService conducteurService;

    public ConducteurController(ConducteurService conducteurService) {
        this.conducteurService = conducteurService;
    }

    @PostMapping
    public ResponseEntity<ConducteurResponseDTO> creer(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody ConducteurRequestDTO request) {
        ConducteurResponseDTO cree = conducteurService.creerConducteur(user.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(cree);
    }

    @GetMapping
    public List<ProfilPublicDTO> lister() {
        return conducteurService.trouverTousLesConducteurs().stream().map(ProfilPublicDTO::of).toList();
    }

    @GetMapping("/{id}")
    public ConducteurResponseDTO consulter(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return conducteurService.trouverConducteurParId(user.requireConducteurId(id));
    }

    @PutMapping("/{id}")
    public ConducteurResponseDTO modifier(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user,
                                        @Valid @RequestBody ConducteurRequestDTO request) {
        return conducteurService.modifierConducteur(user.requireConducteurId(id), request);
    }

    @GetMapping("/recherche/email")
    public ProfilPublicDTO rechercherParEmail(@RequestParam String email) {
        return ProfilPublicDTO.of(conducteurService.rechercherParEmail(email));
    }

    @GetMapping("/recherche/nom")
    public List<ProfilPublicDTO> rechercherParNom(@RequestParam String nom) {
        return conducteurService.rechercherParNom(nom).stream().map(ProfilPublicDTO::of).toList();
    }
}
