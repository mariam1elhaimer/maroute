package com.exemple.maroute.service.impl;

import com.exemple.maroute.dto.ReservationRequestDTO;
import com.exemple.maroute.dto.ReservationResponseDTO;
import com.exemple.maroute.entity.Conducteur;
import com.exemple.maroute.entity.Passager;
import com.exemple.maroute.entity.PointArret;
import com.exemple.maroute.entity.Reservation;
import com.exemple.maroute.entity.Trajet;
import com.exemple.maroute.enums.StatutReservation;
import com.exemple.maroute.enums.StatutTrajet;
import com.exemple.maroute.exception.BusinessException;
import com.exemple.maroute.exception.ForbiddenException;
import com.exemple.maroute.exception.InvalidRequestException;
import com.exemple.maroute.exception.ResourceNotFoundException;
import com.exemple.maroute.mapper.ReservationMapper;
import com.exemple.maroute.repository.PassagerRepository;
import com.exemple.maroute.repository.ReservationRepository;
import com.exemple.maroute.repository.TrajetRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// complète ReservationServiceImplTest : cas limites et règles métier supplémentaires
// parcours : Rabat 0 (id 1) - Casablanca 40 (id 2) - Settat 70 (id 3) - Marrakech 120 (id 4)
@ExtendWith(MockitoExtension.class)
class ReservationServiceImplReglesTest {

    private static final long TRAJET_ID = 10L;

    @Mock
    private ReservationRepository reservationRepository;
    @Mock
    private PassagerRepository passagerRepository;
    @Mock
    private TrajetRepository trajetRepository;
    @Mock
    private ReservationMapper reservationMapper;

    @InjectMocks
    private ReservationServiceImpl service;

    private Passager passager;
    private Trajet trajet;
    private PointArret rabat;
    private PointArret casablanca;
    private PointArret settat;
    private PointArret marrakech;

    @BeforeEach
    void setUp() {
        passager = new Passager("Fassi", "Karim", "karim@mail.ma", "0662000002");
        ReflectionTestUtils.setField(passager, "id", 1L);

        trajet = new Trajet();
        ReflectionTestUtils.setField(trajet, "id", TRAJET_ID);
        trajet.setStatut(StatutTrajet.PUBLIE);
        trajet.setPlacesProposees(3);
        trajet.setDateDepart(LocalDateTime.now().plusDays(3));

        rabat = point(1L, "Rabat", 0, "0");
        casablanca = point(2L, "Casablanca", 1, "40");
        settat = point(3L, "Settat", 2, "70");
        marrakech = point(4L, "Marrakech", 3, "120");
        trajet.ajouterPointArret(rabat);
        trajet.ajouterPointArret(casablanca);
        trajet.ajouterPointArret(settat);
        trajet.ajouterPointArret(marrakech);
    }

    private PointArret point(Long id, String ville, int ordre, String prix) {
        PointArret p = new PointArret(ville, ordre, LocalDateTime.now().plusDays(3), new BigDecimal(prix));
        ReflectionTestUtils.setField(p, "id", id);
        return p;
    }

    private Reservation reservation(Long id, StatutReservation statut) {
        Reservation r = new Reservation(passager, trajet, settat, marrakech, 1,
                new BigDecimal("50.00"), LocalDateTime.now(), statut);
        ReflectionTestUtils.setField(r, "id", id);
        return r;
    }

    private void preparerReservationPossible(long placesDejaReservees) {
        when(passagerRepository.findById(1L)).thenReturn(Optional.of(passager));
        when(trajetRepository.findByIdForUpdate(TRAJET_ID)).thenReturn(Optional.of(trajet));
        when(reservationRepository.existsByPassagerIdAndTrajetIdAndStatut(
                1L, TRAJET_ID, StatutReservation.CONFIRMEE)).thenReturn(false);
        when(reservationRepository.sommePlacesParTrajetEtStatut(TRAJET_ID, StatutReservation.CONFIRMEE))
                .thenReturn(placesDejaReservees);
        when(reservationRepository.save(any(Reservation.class))).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void reserver_calculeLePrixDUnSegmentIntermediaire() {
        preparerReservationPossible(0L);

        // Casablanca -> Marrakech, 2 places : (120 - 40) x 2 = 160
        service.reserver(new ReservationRequestDTO(1L, TRAJET_ID, 2L, 4L, 2));

        ArgumentCaptor<Reservation> captor = ArgumentCaptor.forClass(Reservation.class);
        verify(reservationRepository).save(captor.capture());
        assertThat(captor.getValue().getMontantTotal()).isEqualByComparingTo("160.00");
    }

    @Test
    void reserver_calculeLePrixDUnePlaceSurLeDernierSegment() {
        preparerReservationPossible(0L);

        // Settat -> Marrakech, 1 place : 120 - 70 = 50
        service.reserver(new ReservationRequestDTO(1L, TRAJET_ID, 3L, 4L, 1));

        ArgumentCaptor<Reservation> captor = ArgumentCaptor.forClass(Reservation.class);
        verify(reservationRepository).save(captor.capture());
        assertThat(captor.getValue().getMontantTotal()).isEqualByComparingTo("50.00");
    }

    @Test
    void reserver_passeLeTrajetEnCompletQuandLaDernierePlaceEstPrise() {
        preparerReservationPossible(1L);   // 3 places proposées, 1 déjà prise

        service.reserver(new ReservationRequestDTO(1L, TRAJET_ID, 2L, 4L, 2));

        assertThat(trajet.getStatut()).isEqualTo(StatutTrajet.COMPLET);
    }

    @Test
    void reserver_laisseLeTrajetPublieTantQuIlResteDesPlaces() {
        preparerReservationPossible(0L);

        service.reserver(new ReservationRequestDTO(1L, TRAJET_ID, 2L, 4L, 2));

        assertThat(trajet.getStatut()).isEqualTo(StatutTrajet.PUBLIE);
    }

    @Test
    void reserver_accepteExactementLeNombreDePlacesRestantes() {
        preparerReservationPossible(2L);

        service.reserver(new ReservationRequestDTO(1L, TRAJET_ID, 3L, 4L, 1));

        verify(reservationRepository).save(any(Reservation.class));
    }

    @Test
    void reserver_refuseUnPassagerQuiAdejaUneReservationConfirmee() {
        when(passagerRepository.findById(1L)).thenReturn(Optional.of(passager));
        when(trajetRepository.findByIdForUpdate(TRAJET_ID)).thenReturn(Optional.of(trajet));
        when(reservationRepository.existsByPassagerIdAndTrajetIdAndStatut(
                1L, TRAJET_ID, StatutReservation.CONFIRMEE)).thenReturn(true);

        assertThatThrownBy(() -> service.reserver(new ReservationRequestDTO(1L, TRAJET_ID, 3L, 4L, 1)))
                .isInstanceOf(BusinessException.class);

        verify(reservationRepository, never()).save(any());
    }

    @Test
    void reserver_refuseUnPointQuiNAppartientPasAuTrajet() {
        when(passagerRepository.findById(1L)).thenReturn(Optional.of(passager));
        when(trajetRepository.findByIdForUpdate(TRAJET_ID)).thenReturn(Optional.of(trajet));

        assertThatThrownBy(() -> service.reserver(new ReservationRequestDTO(1L, TRAJET_ID, 99L, 4L, 1)))
                .isInstanceOf(InvalidRequestException.class);

        verify(reservationRepository, never()).save(any());
    }

    @Test
    void reserver_refuseUneMonteeEgaleALaDescente() {
        when(passagerRepository.findById(1L)).thenReturn(Optional.of(passager));
        when(trajetRepository.findByIdForUpdate(TRAJET_ID)).thenReturn(Optional.of(trajet));

        assertThatThrownBy(() -> service.reserver(new ReservationRequestDTO(1L, TRAJET_ID, 3L, 3L, 1)))
                .isInstanceOf(InvalidRequestException.class);

        verify(reservationRepository, never()).save(any());
    }

    @Test
    void reserver_refuseUnTrajetTermine() {
        trajet.setStatut(StatutTrajet.TERMINE);
        when(passagerRepository.findById(1L)).thenReturn(Optional.of(passager));
        when(trajetRepository.findByIdForUpdate(TRAJET_ID)).thenReturn(Optional.of(trajet));

        assertThatThrownBy(() -> service.reserver(new ReservationRequestDTO(1L, TRAJET_ID, 3L, 4L, 1)))
                .isInstanceOf(BusinessException.class);

        verify(reservationRepository, never()).save(any());
    }

    @Test
    void reserver_leveUne404SiLePassagerEstInconnu() {
        when(passagerRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.reserver(new ReservationRequestDTO(99L, TRAJET_ID, 3L, 4L, 1)))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(trajetRepository, never()).findByIdForUpdate(any());
    }

    @Test
    void reserver_leveUne404SiLeTrajetEstInconnu() {
        when(passagerRepository.findById(1L)).thenReturn(Optional.of(passager));
        when(trajetRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.reserver(new ReservationRequestDTO(1L, 99L, 3L, 4L, 1)))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(reservationRepository, never()).save(any());
    }

    @Test
    void annulerReservation_refuseUneReservationDejaAnnulee() {
        Reservation r = reservation(50L, StatutReservation.ANNULEE);
        when(reservationRepository.findById(50L)).thenReturn(Optional.of(r));

        assertThatThrownBy(() -> service.annulerReservation(50L, 1L))
                .isInstanceOf(BusinessException.class);

        verify(trajetRepository, never()).findByIdForUpdate(any());
    }

    @Test
    void annulerReservation_leveUne404SiLaReservationEstInconnue() {
        when(reservationRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.annulerReservation(99L, 1L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void annulerReservation_neChangePasLeStatutDUnTrajetPublie() {
        Reservation r = reservation(50L, StatutReservation.CONFIRMEE);
        when(reservationRepository.findById(50L)).thenReturn(Optional.of(r));
        when(trajetRepository.findByIdForUpdate(TRAJET_ID)).thenReturn(Optional.of(trajet));

        service.annulerReservation(50L, 1L);

        assertThat(r.getStatut()).isEqualTo(StatutReservation.ANNULEE);
        assertThat(trajet.getStatut()).isEqualTo(StatutTrajet.PUBLIE);
    }

    @Test
    void annulerReservation_accepteJusteAvantLaLimiteDe24h() {
        Reservation r = reservation(50L, StatutReservation.CONFIRMEE);
        trajet.setDateDepart(LocalDateTime.now().plusHours(25));
        when(reservationRepository.findById(50L)).thenReturn(Optional.of(r));
        when(trajetRepository.findByIdForUpdate(TRAJET_ID)).thenReturn(Optional.of(trajet));

        service.annulerReservation(50L, 1L);

        assertThat(r.getStatut()).isEqualTo(StatutReservation.ANNULEE);
    }

    @Test
    void consulterReservationsTrajet_retourneLesReservationsDuConducteur() {
        Conducteur hamid = new Conducteur();
        ReflectionTestUtils.setField(hamid, "id", 3L);
        trajet.setConducteur(hamid);
        Reservation r = reservation(50L, StatutReservation.CONFIRMEE);
        ReservationResponseDTO dto = new ReservationResponseDTO(50L, 1L, TRAJET_ID, 3L, "Settat", 4L,
                "Marrakech", 1, new BigDecimal("50.00"), r.getDateReservation(), StatutReservation.CONFIRMEE);
        when(trajetRepository.findById(TRAJET_ID)).thenReturn(Optional.of(trajet));
        when(reservationRepository.findByTrajetIdAvecPoints(TRAJET_ID)).thenReturn(List.of(r));
        when(reservationMapper.toResponseDTO(r)).thenReturn(dto);

        assertThat(service.consulterReservationsTrajet(TRAJET_ID, 3L)).containsExactly(dto);
    }

    @Test
    void consulterReservationsTrajet_leveUne404SiLeTrajetEstInconnu() {
        when(trajetRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.consulterReservationsTrajet(99L, 3L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void consulterReservationsPassager_leveUne404SiLePassagerEstInconnu() {
        when(passagerRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> service.consulterReservationsPassager(99L))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(reservationRepository, never()).findHistoriqueByPassagerId(any());
    }

    @Test
    void annulerReservation_refuseUnAutrePassagerAvecUne403() {
        Reservation r = reservation(50L, StatutReservation.CONFIRMEE);
        when(reservationRepository.findById(50L)).thenReturn(Optional.of(r));

        assertThatThrownBy(() -> service.annulerReservation(50L, 2L))
                .isInstanceOf(ForbiddenException.class);

        assertThat(r.getStatut()).isEqualTo(StatutReservation.CONFIRMEE);
    }
}
