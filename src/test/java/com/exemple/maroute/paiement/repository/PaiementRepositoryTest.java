package com.exemple.maroute.paiement.repository;

import com.exemple.maroute.paiement.entity.ModePaiement;
import com.exemple.maroute.paiement.entity.Paiement;
import com.exemple.maroute.paiement.entity.StatutPaiement;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@ActiveProfiles("test")
class PaiementRepositoryTest {

    private static final LocalDateTime DATE_BASE = LocalDateTime.of(2026, 12, 16, 10, 0);

    @Autowired
    private PaiementRepository paiementRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void enregistrerEtRelireUnPaiementAvecSesChamps() {
        Paiement sauvegarde = paiementRepository.save(
                nouveauPaiement(10L, 7L, "50.00", ModePaiement.CARTE, "1234", DATE_BASE));
        entityManager.flush();
        entityManager.clear();

        Paiement trouve = paiementRepository.findById(sauvegarde.getId()).orElseThrow();

        assertThat(trouve.getReservationId()).isEqualTo(10L);
        assertThat(trouve.getPassagerId()).isEqualTo(7L);
        assertThat(trouve.getMontant()).isEqualByComparingTo("50.00");
        assertThat(trouve.getMontant().scale()).isEqualTo(2);
        assertThat(trouve.getMode()).isEqualTo(ModePaiement.CARTE);
        assertThat(trouve.getStatut()).isEqualTo(StatutPaiement.PAYE);
        assertThat(trouve.getDerniersChiffresCarte()).isEqualTo("1234");
        assertThat(trouve.getDatePaiement()).isEqualTo(DATE_BASE);
        assertThat(trouve.getDateRemboursement()).isNull();
    }

    @Test
    void existsByReservationIdRetourneVraiUniquementSiLePaiementExiste() {
        paiementRepository.saveAndFlush(
                nouveauPaiement(25L, 7L, "80.00", ModePaiement.ESPECES, null, DATE_BASE));

        assertThat(paiementRepository.existsByReservationId(25L)).isTrue();
        assertThat(paiementRepository.existsByReservationId(999L)).isFalse();
    }

    @Test
    void refuserDeuxPaiementsPourLaMemeReservation() {
        paiementRepository.saveAndFlush(
                nouveauPaiement(30L, 7L, "50.00", ModePaiement.ESPECES, null, DATE_BASE));

        Paiement doublon = nouveauPaiement(30L, 7L, "50.00", ModePaiement.CARTE, "5678", DATE_BASE.plusMinutes(5));

        assertThatThrownBy(() -> paiementRepository.saveAndFlush(doublon))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void findByPassagerIdTrieParDatePuisIdDecroissantsEtPagine() {
        Paiement ancien = paiementRepository.save(
                nouveauPaiement(1L, 7L, "40.00", ModePaiement.ESPECES, null, DATE_BASE));
        Paiement memeDatePremier = paiementRepository.save(
                nouveauPaiement(2L, 7L, "60.00", ModePaiement.CARTE, "1111", DATE_BASE.plusHours(2)));
        Paiement memeDateSecond = paiementRepository.save(
                nouveauPaiement(3L, 7L, "90.00", ModePaiement.CARTE, "2222", DATE_BASE.plusHours(2)));
        paiementRepository.save(
                nouveauPaiement(4L, 8L, "120.00", ModePaiement.ESPECES, null, DATE_BASE.plusHours(3)));
        entityManager.flush();
        entityManager.clear();

        Page<Paiement> premierePage = paiementRepository
                .findByPassagerIdOrderByDatePaiementDescIdDesc(7L, PageRequest.of(0, 2));
        Page<Paiement> deuxiemePage = paiementRepository
                .findByPassagerIdOrderByDatePaiementDescIdDesc(7L, PageRequest.of(1, 2));
        Page<Paiement> aucunPaiement = paiementRepository
                .findByPassagerIdOrderByDatePaiementDescIdDesc(99L, PageRequest.of(0, 5));

        assertThat(premierePage.getTotalElements()).isEqualTo(3);
        assertThat(premierePage.getTotalPages()).isEqualTo(2);
        assertThat(premierePage.getContent())
                .extracting(Paiement::getId)
                .containsExactly(memeDateSecond.getId(), memeDatePremier.getId());
        assertThat(deuxiemePage.getContent())
                .extracting(Paiement::getId)
                .containsExactly(ancien.getId());
        assertThat(aucunPaiement).isEmpty();
    }

    @Test
    void findByIdForUpdateChargeLePaiementEtPersisteLeRemboursement() {
        Paiement initial = paiementRepository.saveAndFlush(
                nouveauPaiement(40L, 7L, "160.00", ModePaiement.CARTE, "4321", DATE_BASE));
        entityManager.clear();

        LocalDateTime dateRemboursement = DATE_BASE.plusHours(1);
        Paiement verrouille = paiementRepository.findByIdForUpdate(initial.getId()).orElseThrow();
        verrouille.setStatut(StatutPaiement.REMBOURSE);
        verrouille.setDateRemboursement(dateRemboursement);
        entityManager.flush();
        entityManager.clear();

        Paiement apresMiseAJour = paiementRepository.findById(initial.getId()).orElseThrow();
        assertThat(apresMiseAJour.getStatut()).isEqualTo(StatutPaiement.REMBOURSE);
        assertThat(apresMiseAJour.getDateRemboursement()).isEqualTo(dateRemboursement);
        assertThat(paiementRepository.findByIdForUpdate(999L)).isEmpty();
    }

    @Test
    void refuserUnNumeroDeCarteDepassantQuatreChiffresEnBase() {
        Paiement invalide = nouveauPaiement(
                50L, 7L, "50.00", ModePaiement.CARTE, "4111111111111234", DATE_BASE);

        assertThatThrownBy(() -> paiementRepository.saveAndFlush(invalide))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private Paiement nouveauPaiement(Long reservationId, Long passagerId, String montant,
                                     ModePaiement mode, String derniersChiffres, LocalDateTime datePaiement) {
        return new Paiement(reservationId, passagerId, new BigDecimal(montant),
                mode, StatutPaiement.PAYE, derniersChiffres, datePaiement);
    }
}
