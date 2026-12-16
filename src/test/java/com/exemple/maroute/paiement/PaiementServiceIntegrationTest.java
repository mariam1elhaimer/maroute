package com.exemple.maroute.paiement;

import com.exemple.maroute.MarouteIntegrationTest;
import com.exemple.maroute.dto.PointArretRequestDTO;
import com.exemple.maroute.dto.ReservationRequestDTO;
import com.exemple.maroute.dto.ReservationResponseDTO;
import com.exemple.maroute.dto.TrajetRequestDTO;
import com.exemple.maroute.dto.TrajetResponseDTO;
import com.exemple.maroute.dto.VehiculeRequestDTO;
import com.exemple.maroute.entity.Conducteur;
import com.exemple.maroute.entity.Passager;
import com.exemple.maroute.enums.StatutReservation;
import com.exemple.maroute.enums.StatutTrajet;
import com.exemple.maroute.exception.BusinessException;
import com.exemple.maroute.exception.ForbiddenException;
import com.exemple.maroute.paiement.dto.PaiementRequestDTO;
import com.exemple.maroute.paiement.dto.PaiementResponseDTO;
import com.exemple.maroute.paiement.entity.ModePaiement;
import com.exemple.maroute.paiement.entity.StatutPaiement;
import com.exemple.maroute.paiement.service.PaiementService;
import com.exemple.maroute.repository.ConducteurRepository;
import com.exemple.maroute.repository.PassagerRepository;
import com.exemple.maroute.service.ReservationService;
import com.exemple.maroute.service.TrajetService;
import com.exemple.maroute.service.VehiculeService;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@MarouteIntegrationTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:maroute-paiement;MODE=PostgreSQL",
        "spring.datasource.username=sa",
        "spring.datasource.password="
})
@Transactional
class PaiementServiceIntegrationTest {

    @Autowired PaiementService paiements;
    @Autowired ReservationService reservations;
    @Autowired TrajetService trajets;
    @Autowired VehiculeService vehicules;
    @Autowired ConducteurRepository conducteurs;
    @Autowired PassagerRepository passagers;

    private Long passagerId;
    private Long autrePassagerId;
    private TrajetResponseDTO trajet;

    @BeforeEach
    void preparerTrajet() {
        var conducteur = conducteurs.save(
                new Conducteur("Alaoui", "Hamid", "hamid-paiement@maroute.ma", "06", "P-PAIEMENT"));
        passagerId = passagers.save(new Passager("Amrani", "Salma", "salma-paiement@maroute.ma", "08")).getId();
        autrePassagerId = passagers.save(new Passager("Amrani", "Imane", "imane-paiement@maroute.ma", "09")).getId();
        var vehicule = vehicules.ajouterVehicule(new VehiculeRequestDTO(
                "Dacia", "Logan", "123-P", "bleu", 4, conducteur.getId()));
        LocalDateTime depart = LocalDateTime.now().plusDays(4);
        trajet = trajets.publierTrajet(new TrajetRequestDTO(conducteur.getId(), vehicule.id(), 1, List.of(
                new PointArretRequestDTO("Settat", depart, BigDecimal.ZERO),
                new PointArretRequestDTO("Marrakech", depart.plusHours(2), new BigDecimal("50.00")))));
    }

    private ReservationResponseDTO reserver() {
        return reservations.reserver(new ReservationRequestDTO(
                passagerId, trajet.id(), trajet.pointsArret().get(0).id(), trajet.pointsArret().get(1).id(), 1));
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @DirtiesContext(methodMode = DirtiesContext.MethodMode.AFTER_METHOD)
    void reserverPayerAnnulerPuisRembourserDansDesTransactionsDistinctes() {
        var reservation = reserver();
        assertThat(reservation.statut()).isEqualTo(StatutReservation.CONFIRMEE);
        assertThat(reservation.montantTotal()).isEqualTo(new BigDecimal("50.00"));
        assertThat(trajets.consulterTrajet(trajet.id()).statut()).isEqualTo(StatutTrajet.COMPLET);

        var paiement = paiements.payer(new PaiementRequestDTO(
                reservation.id(), ModePaiement.CARTE, "4111 1111 1111 1234"), passagerId);
        var paiementEnregistre = paiements.consulterPaiement(paiement.id(), passagerId);
        assertThat(paiementEnregistre.reservationId()).isEqualTo(reservation.id());
        assertThat(paiementEnregistre.montant()).isEqualTo(reservation.montantTotal());
        assertThat(paiementEnregistre.statut()).isEqualTo(StatutPaiement.PAYE);
        assertThat(paiementEnregistre.derniersChiffresCarte()).isEqualTo("1234");
        assertThat(paiementEnregistre.dateRemboursement()).isNull();

        reservations.annulerReservation(reservation.id(), passagerId);
        assertThat(reservations.consulterReservationsPassager(passagerId)).singleElement().satisfies(annulee -> {
            assertThat(annulee.id()).isEqualTo(reservation.id());
            assertThat(annulee.statut()).isEqualTo(StatutReservation.ANNULEE);
        });
        assertThat(trajets.consulterTrajet(trajet.id()).statut()).isEqualTo(StatutTrajet.PUBLIE);

        var remboursement = paiements.rembourser(paiement.id(), passagerId);
        assertThat(remboursement.statut()).isEqualTo(StatutPaiement.REMBOURSE);

        var enregistre = paiements.consulterPaiement(paiement.id(), passagerId);
        assertThat(enregistre.statut()).isEqualTo(StatutPaiement.REMBOURSE);
        assertThat(enregistre.dateRemboursement()).isAfterOrEqualTo(paiementEnregistre.datePaiement());
        assertThat(enregistre.montant()).isEqualTo(paiementEnregistre.montant());
        assertThat(paiements.consulterMesPaiements(passagerId, PageRequest.of(0, 1)).getContent())
                .extracting(PaiementResponseDTO::id).containsExactly(paiement.id());
        assertThat(paiements.consulterMesPaiements(autrePassagerId, PageRequest.of(0, 1))).isEmpty();
        assertThatThrownBy(() -> paiements.rembourser(paiement.id(), passagerId))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void refuserUnDeuxiemePaiementEtUnRemboursementAvantAnnulation() {
        Long reservationId = reserver().id();
        var request = new PaiementRequestDTO(reservationId, ModePaiement.ESPECES, null);
        var paiement = paiements.payer(request, passagerId);
        assertThat(paiement.derniersChiffresCarte()).isNull();
        assertThatThrownBy(() -> paiements.payer(request, passagerId)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> paiements.rembourser(paiement.id(), passagerId))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> paiements.consulterPaiement(paiement.id(), autrePassagerId))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void refuserUneRequeteInvalideEtUnPaiementParUnAutrePassager() {
        Long reservationId = reserver().id();
        assertThatThrownBy(() -> paiements.payer(new PaiementRequestDTO(null, ModePaiement.CARTE, null), passagerId))
                .isInstanceOf(ConstraintViolationException.class);
        var request = new PaiementRequestDTO(reservationId, ModePaiement.CARTE, null);
        assertThatThrownBy(() -> paiements.payer(request, autrePassagerId)).isInstanceOf(ForbiddenException.class);
    }
}
