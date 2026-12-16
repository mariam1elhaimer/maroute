package com.exemple.maroute.paiement.service.impl;

import com.exemple.maroute.dto.ReservationPourPaiementDTO;
import com.exemple.maroute.enums.StatutReservation;
import com.exemple.maroute.exception.BusinessException;
import com.exemple.maroute.paiement.dto.PaiementRequestDTO;
import com.exemple.maroute.paiement.entity.ModePaiement;
import com.exemple.maroute.paiement.entity.Paiement;
import com.exemple.maroute.paiement.entity.StatutPaiement;
import com.exemple.maroute.paiement.mapper.PaiementMapper;
import com.exemple.maroute.paiement.repository.PaiementRepository;
import com.exemple.maroute.service.ReservationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaiementServiceImplTest {

    private static final long RESERVATION_ID = 10L;
    private static final long PASSAGER_ID = 20L;
    private static final long PAIEMENT_ID = 30L;
    private static final BigDecimal MONTANT = new BigDecimal("50.00");
    private static final PaiementRequestDTO DEMANDE_ESPECES =
            new PaiementRequestDTO(RESERVATION_ID, ModePaiement.ESPECES, null);

    @Mock PaiementRepository paiements;
    @Mock ReservationService reservations;

    private PaiementServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new PaiementServiceImpl(paiements, reservations, Mappers.getMapper(PaiementMapper.class));
    }

    @Test
    void enregistreLeMontantDeLaReservationEtLesQuatreDerniersChiffres() {
        reservation(StatutReservation.CONFIRMEE);
        when(paiements.save(any(Paiement.class))).thenAnswer(invocation -> {
            Paiement paiement = invocation.getArgument(0);
            paiement.setId(PAIEMENT_ID);
            return paiement;
        });
        var demande = new PaiementRequestDTO(RESERVATION_ID, ModePaiement.CARTE, "4111 1111-1111 1234");

        var reponse = service.payer(demande, PASSAGER_ID);

        var capture = ArgumentCaptor.forClass(Paiement.class);
        verify(paiements).save(capture.capture());
        var paiement = capture.getValue();
        assertThat(paiement.getMontant()).isEqualTo(MONTANT);
        assertThat(paiement.getDerniersChiffresCarte()).isEqualTo("1234");
        assertThat(reponse.id()).isEqualTo(PAIEMENT_ID);
        assertThat(reponse.reservationId()).isEqualTo(RESERVATION_ID);
        assertThat(reponse.passagerId()).isEqualTo(PASSAGER_ID);
        assertThat(reponse.statut()).isEqualTo(StatutPaiement.PAYE);
    }

    @Test
    void refuseUneReservationAnnuleeMemeSansPaiementExistant() {
        reservation(StatutReservation.ANNULEE);

        assertThatThrownBy(() -> service.payer(DEMANDE_ESPECES, PASSAGER_ID))
                .isInstanceOf(BusinessException.class);
        verifyNoInteractions(paiements);
    }

    @Test
    void refuseUnDeuxiemePaiementSansNouvelEnregistrement() {
        reservation(StatutReservation.CONFIRMEE);
        when(paiements.existsByReservationId(RESERVATION_ID)).thenReturn(true);

        assertThatThrownBy(() -> service.payer(DEMANDE_ESPECES, PASSAGER_ID))
                .isInstanceOf(BusinessException.class);
        verify(paiements, never()).save(any(Paiement.class));
    }

    @Test
    void refuseLeRemboursementAvantAnnulationSansModifierLePaiement() {
        var paiement = paiementPaye();
        reservation(StatutReservation.CONFIRMEE);

        assertThatThrownBy(() -> service.rembourser(PAIEMENT_ID, PASSAGER_ID))
                .isInstanceOf(BusinessException.class);
        assertThat(paiement.getStatut()).isEqualTo(StatutPaiement.PAYE);
        assertThat(paiement.getDateRemboursement()).isNull();
    }

    @Test
    void rembourseApresAnnulationSansModifierLeMontantEtRefuseUneNouvelleTentative() {
        var paiement = paiementPaye();
        var datePaiement = paiement.getDatePaiement();
        reservation(StatutReservation.ANNULEE);

        var remboursement = service.rembourser(PAIEMENT_ID, PASSAGER_ID);

        assertThat(remboursement.statut()).isEqualTo(StatutPaiement.REMBOURSE);
        assertThat(remboursement.montant()).isEqualTo(MONTANT);
        assertThat(remboursement.datePaiement()).isEqualTo(datePaiement);
        assertThat(remboursement.dateRemboursement()).isAfter(datePaiement);
        assertThatThrownBy(() -> service.rembourser(PAIEMENT_ID, PASSAGER_ID))
                .isInstanceOf(BusinessException.class);
        assertThat(paiement.getDateRemboursement()).isEqualTo(remboursement.dateRemboursement());
    }

    private void reservation(StatutReservation statut) {
        when(reservations.consulterPourPaiement(RESERVATION_ID))
                .thenReturn(new ReservationPourPaiementDTO(PASSAGER_ID, MONTANT, statut));
    }

    private Paiement paiementPaye() {
        var paiement = new Paiement(RESERVATION_ID, PASSAGER_ID, MONTANT, ModePaiement.ESPECES,
                StatutPaiement.PAYE, null, LocalDateTime.now().minusDays(1));
        paiement.setId(PAIEMENT_ID);
        when(paiements.findByIdForUpdate(PAIEMENT_ID)).thenReturn(Optional.of(paiement));
        return paiement;
    }
}
