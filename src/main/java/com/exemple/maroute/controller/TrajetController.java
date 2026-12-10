package com.exemple.maroute.controller;

import com.exemple.maroute.dto.PageResponseDTO;
import com.exemple.maroute.dto.TrajetRechercheDTO;
import com.exemple.maroute.dto.TrajetRequestDTO;
import com.exemple.maroute.dto.TrajetResponseDTO;
import com.exemple.maroute.dto.TrajetPassagerDTO;
import com.exemple.maroute.enums.Role;
import com.exemple.maroute.security.AuthenticatedUser;
import com.exemple.maroute.service.TrajetService;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/trajets")
public class TrajetController {

    private final TrajetService trajetService;

    public TrajetController(TrajetService trajetService) {
        this.trajetService = trajetService;
    }

    @PostMapping
    public ResponseEntity<TrajetResponseDTO> publier(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody TrajetRequestDTO request) {
        Long conducteurId = user.requireConducteurId(request.conducteurId());
        TrajetResponseDTO publie = trajetService.publierTrajet(new TrajetRequestDTO(
                conducteurId, request.vehiculeId(), request.placesProposees(), request.pointsArret()));
        return ResponseEntity.status(HttpStatus.CREATED).body(publie);
    }

    // GET /api/trajets/recherche?villeDepart=Settat&villeArrivee=Marrakech&date=2026-11-27
    //     &nombrePlaces=1&prixMax=60&page=0&size=10
    @GetMapping("/recherche")
    public ResponseEntity<PageResponseDTO<TrajetRechercheDTO>> rechercher(
            @RequestParam String villeDepart,
            @RequestParam String villeArrivee,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Integer nombrePlaces,
            @RequestParam(required = false) BigDecimal prixMax,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(trajetService.rechercherTrajets(
                villeDepart, villeArrivee, date, nombrePlaces, prixMax, page, size));
    }

    @PatchMapping("/{id}/terminer")
    public ResponseEntity<Void> terminer(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(required = false) Long conducteurId) {
        trajetService.terminerTrajet(id, user.requireConducteurId(conducteurId));
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/annuler")
    public ResponseEntity<Void> annuler(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(required = false) Long conducteurId) {
        trajetService.annulerTrajet(id, user.requireConducteurId(conducteurId));
        return ResponseEntity.noContent().build();
    }

    @ApiResponse(responseCode = "200", description = "Détail propriétaire ou vue passager",
            content = @Content(schema = @Schema(oneOf = {TrajetResponseDTO.class, TrajetPassagerDTO.class})))
    @GetMapping("/{id}")
    public ResponseEntity<?> consulter(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        TrajetResponseDTO trajet = trajetService.consulterTrajet(id);
        if (user.getRole() == Role.PASSAGER) {
            return ResponseEntity.ok(TrajetPassagerDTO.of(trajet));
        }
        user.requireConducteurId(trajet.conducteur().id());
        return ResponseEntity.ok(trajet);
    }
}
