package com.exemple.maroute.controller;


import com.exemple.maroute.dto.VehiculeRequestDTO;
import com.exemple.maroute.dto.VehiculeResponseDTO;
import com.exemple.maroute.security.AuthenticatedUser;
import com.exemple.maroute.service.VehiculeService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class VehiculeController {

    private final VehiculeService vehiculeService;

    public VehiculeController(VehiculeService vehiculeService) {
        this.vehiculeService = vehiculeService;
    }


    @PostMapping("/vehicules")
    public ResponseEntity<VehiculeResponseDTO> ajouter(
            @AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody VehiculeRequestDTO request) {
        VehiculeResponseDTO cree = vehiculeService.ajouterVehicule(pourConducteur(user, request));
        return ResponseEntity.status(HttpStatus.CREATED).body(cree);
    }


    @PutMapping("/vehicules/{id}")
    public ResponseEntity<VehiculeResponseDTO> modifier(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long id,
            @Valid @RequestBody VehiculeRequestDTO request) {
        return ResponseEntity.ok(vehiculeService.modifierVehicule(id, pourConducteur(user, request)));
    }

    @GetMapping("/vehicules/{id}")
    public ResponseEntity<VehiculeResponseDTO> consulter(
            @PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        VehiculeResponseDTO vehicule = vehiculeService.trouverVehiculeParId(id);
        user.requireConducteurId(vehicule.conducteurId());
        return ResponseEntity.ok(vehicule);
    }

    @GetMapping("/conducteurs/{conducteurId}/vehicules")
    public ResponseEntity<List<VehiculeResponseDTO>> listerParConducteur(
            @PathVariable Long conducteurId, @AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok(vehiculeService.trouverVehiculesParConducteur(user.requireConducteurId(conducteurId)));
    }

    private VehiculeRequestDTO pourConducteur(AuthenticatedUser user, VehiculeRequestDTO request) {
        return new VehiculeRequestDTO(request.marque(), request.modele(), request.immatriculation(),
                request.couleur(), request.capacite(), user.requireConducteurId(request.conducteurId()));
    }
}
