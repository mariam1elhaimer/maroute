package com.exemple.maroute.paiement.dto;

import com.exemple.maroute.paiement.entity.ModePaiement;
import com.exemple.maroute.paiement.entity.StatutPaiement;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaiementResponseDTO(
        Long id,
        Long reservationId,
        Long passagerId,
        BigDecimal montant,
        ModePaiement mode,
        StatutPaiement statut,
        String derniersChiffresCarte,
        LocalDateTime datePaiement,
        LocalDateTime dateRemboursement
) {}
