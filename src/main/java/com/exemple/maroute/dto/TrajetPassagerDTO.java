package com.exemple.maroute.dto;

import com.exemple.maroute.enums.StatutTrajet;

import java.time.LocalDateTime;
import java.util.List;

public record TrajetPassagerDTO(Long id, ProfilPublicDTO conducteur, String villeDepart,
                                String villeArrivee, LocalDateTime dateDepart, int placesProposees,
                                int placesRestantes, StatutTrajet statut, List<PointArretResponseDTO> pointsArret) {

    public static TrajetPassagerDTO of(TrajetResponseDTO trajet) {
        return new TrajetPassagerDTO(trajet.id(), ProfilPublicDTO.of(trajet.conducteur()), trajet.villeDepart(),
                trajet.villeArrivee(), trajet.dateDepart(), trajet.placesProposees(),
                trajet.placesRestantes(), trajet.statut(), trajet.pointsArret());
    }
}
