package com.exemple.maroute.paiement.service.impl;

import com.exemple.maroute.dto.ReservationPourPaiementDTO;
import com.exemple.maroute.enums.StatutReservation;
import com.exemple.maroute.exception.BusinessException;
import com.exemple.maroute.paiement.dto.PaiementRequestDTO;
import com.exemple.maroute.paiement.entity.ModePaiement;
import com.exemple.maroute.paiement.mapper.PaiementMapper;
import com.exemple.maroute.paiement.repository.PaiementRepository;
import com.exemple.maroute.service.ReservationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaiementServiceImplTest {

    @Mock PaiementRepository paiements;
    @Mock ReservationService reservations;
    @Mock PaiementMapper mapper;
    @InjectMocks PaiementServiceImpl service;

    @Test
    void refuseUneReservationAnnuleeMemeSansPaiementExistant() {
        var demande = new PaiementRequestDTO(10L, ModePaiement.ESPECES, null);
        when(reservations.consulterPourPaiement(10L))
                .thenReturn(new ReservationPourPaiementDTO(20L, new BigDecimal("50.00"), StatutReservation.ANNULEE));

        assertThatThrownBy(() -> service.payer(demande, 20L)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(paiements);
    }
}
