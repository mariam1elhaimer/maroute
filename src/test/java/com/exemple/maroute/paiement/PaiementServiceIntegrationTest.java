package com.exemple.maroute.paiement;

import com.exemple.maroute.MarouteIntegrationTest;
import com.exemple.maroute.dto.PointArretRequestDTO;
import com.exemple.maroute.dto.ReservationRequestDTO;
import com.exemple.maroute.dto.TrajetRequestDTO;
import com.exemple.maroute.dto.VehiculeRequestDTO;
import com.exemple.maroute.entity.Conducteur;
import com.exemple.maroute.entity.Passager;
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
import jakarta.persistence.EntityManager;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@MarouteIntegrationTest
@Transactional
class PaiementServiceIntegrationTest {

    @Autowired PaiementService paiements;
    @Autowired ReservationService reservations;
    @Autowired TrajetService trajets;
    @Autowired VehiculeService vehicules;
    @Autowired ConducteurRepository conducteurs;
    @Autowired PassagerRepository passagers;
    @Autowired EntityManager entityManager;

    private Long passagerId;
    private Long autrePassagerId;
    private Long reservationId;

    @BeforeEach
    void reserverTrajet() {
        var conducteur = conducteurs.save(
                new Conducteur("Alaoui", "Hamid", "hamid-paiement@maroute.ma", "06", "P-PAIEMENT"));
        passagerId = passagers.save(new Passager("Amrani", "Salma", "salma-paiement@maroute.ma", "08")).getId();
        autrePassagerId = passagers.save(new Passager("Amrani", "Imane", "imane-paiement@maroute.ma", "09")).getId();
        var vehicule = vehicules.ajouterVehicule(new VehiculeRequestDTO(
                "Dacia", "Logan", "123-P", "bleu", 4, conducteur.getId()));
        LocalDateTime depart = LocalDateTime.now().plusDays(4);
        var trajet = trajets.publierTrajet(new TrajetRequestDTO(conducteur.getId(), vehicule.id(), 3, List.of(
                new PointArretRequestDTO("Settat", depart, BigDecimal.ZERO),
                new PointArretRequestDTO("Marrakech", depart.plusHours(2), new BigDecimal("50.00")))));
        reservationId = reservations.reserver(new ReservationRequestDTO(
                passagerId, trajet.id(), trajet.pointsArret().get(0).id(), trajet.pointsArret().get(1).id(), 1)).id();
    }

    @Test
    void payerPuisRembourserApresAnnulation() {
        var paiement = paiements.payer(new PaiementRequestDTO(
                reservationId, ModePaiement.CARTE, "4111 1111 1111 1234"), passagerId);
        assertThat(paiement.montant()).isEqualTo(new BigDecimal("50.00"));
        assertThat(paiement.statut()).isEqualTo(StatutPaiement.PAYE);
        assertThat(paiement.derniersChiffresCarte()).isEqualTo("1234");

        reservations.annulerReservation(reservationId, passagerId);
        entityManager.flush();
        entityManager.clear();
        var remboursement = paiements.rembourser(paiement.id(), passagerId);

        entityManager.flush();
        entityManager.clear();
        var enregistre = paiements.consulterPaiement(paiement.id(), passagerId);
        assertThat(enregistre.statut()).isEqualTo(StatutPaiement.REMBOURSE);
        assertThat(enregistre.dateRemboursement()).isNotNull();
        assertThat(enregistre.montant()).isEqualTo(remboursement.montant());
        assertThat(paiements.consulterMesPaiements(passagerId, PageRequest.of(0, 1)).getContent())
                .extracting(PaiementResponseDTO::id).containsExactly(paiement.id());
        assertThat(paiements.consulterMesPaiements(autrePassagerId, PageRequest.of(0, 1))).isEmpty();
        assertThatThrownBy(() -> paiements.rembourser(paiement.id(), passagerId))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void refuserUnDeuxiemePaiementEtUnRemboursementAvantAnnulation() {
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
        assertThatThrownBy(() -> paiements.payer(new PaiementRequestDTO(null, ModePaiement.CARTE, null), passagerId))
                .isInstanceOf(ConstraintViolationException.class);
        var request = new PaiementRequestDTO(reservationId, ModePaiement.CARTE, null);
        assertThatThrownBy(() -> paiements.payer(request, autrePassagerId)).isInstanceOf(ForbiddenException.class);
    }
}
