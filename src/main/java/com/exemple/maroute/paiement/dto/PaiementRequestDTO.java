package com.exemple.maroute.paiement.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.exemple.maroute.paiement.entity.ModePaiement;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

public record PaiementRequestDTO(

        @NotNull(message = "la réservation est obligatoire")
        @Positive(message = "l'identifiant de la réservation doit être positif")
        Long reservationId,

        @NotNull(message = "le mode de paiement est obligatoire")
        ModePaiement mode,

        @Pattern(regexp = "^$|^[0-9 -]{4,25}$", message = "le numéro de carte est invalide")
        String numeroCarte

) {
    // Le client ne peut pas fixer le montant, le propriétaire ou le statut du paiement.
    @JsonAnySetter
    public void refuserChampInconnu(String champ, Object valeur) {
        throw new IllegalArgumentException("Champ de paiement non autorisé");
    }

    @Override
    public String toString() {
        String masque = null;
        if (numeroCarte != null && !numeroCarte.isBlank()) {
            String chiffres = numeroCarte.replaceAll("[^0-9]", "");
            masque = chiffres.length() <= 4
                    ? chiffres
                    : "****" + chiffres.substring(chiffres.length() - 4);
        }
        return "PaiementRequestDTO[reservationId=" + reservationId
                + ", mode=" + mode
                + ", numeroCarte=" + masque + "]";
    }
}
