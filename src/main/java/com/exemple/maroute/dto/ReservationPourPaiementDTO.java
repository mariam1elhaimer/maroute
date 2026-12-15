package com.exemple.maroute.dto;

import com.exemple.maroute.enums.StatutReservation;

import java.math.BigDecimal;

public record ReservationPourPaiementDTO(Long passagerId, BigDecimal montantTotal, StatutReservation statut) {}
