package com.exemple.maroute.paiement.controller;

import com.exemple.maroute.dto.PageResponseDTO;
import com.exemple.maroute.exception.InvalidRequestException;
import com.exemple.maroute.paiement.dto.PaiementRequestDTO;
import com.exemple.maroute.paiement.dto.PaiementResponseDTO;
import com.exemple.maroute.paiement.service.PaiementService;
import com.exemple.maroute.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/paiements")
@PreAuthorize("hasRole('PASSAGER')")
public class PaiementController {

    private final PaiementService paiementService;

    public PaiementController(PaiementService paiementService) {
        this.paiementService = paiementService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PaiementResponseDTO payer(@AuthenticationPrincipal AuthenticatedUser user,
                                     @Valid @RequestBody PaiementRequestDTO request) {
        return paiementService.payer(request, user.requirePassagerId());
    }

    @GetMapping("/{id}")
    public PaiementResponseDTO consulter(@PathVariable Long id,
                                         @AuthenticationPrincipal AuthenticatedUser user) {
        return paiementService.consulterPaiement(id, user.requirePassagerId());
    }

    @GetMapping("/mes-paiements")
    public PageResponseDTO<PaiementResponseDTO> mesPaiements(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        if (size < 1 || size > 50) {
            throw new InvalidRequestException("La taille de page doit être comprise entre 1 et 50");
        }
        if (page < 0 || (long) page * size > Integer.MAX_VALUE) {
            throw new InvalidRequestException("Le numéro de page est invalide");
        }
        return PageResponseDTO.of(paiementService.consulterMesPaiements(
                user.requirePassagerId(), PageRequest.of(page, size)));
    }

    @PostMapping("/{id}/remboursement")
    public PaiementResponseDTO rembourser(@PathVariable Long id,
                                          @AuthenticationPrincipal AuthenticatedUser user) {
        return paiementService.rembourser(id, user.requirePassagerId());
    }
}
