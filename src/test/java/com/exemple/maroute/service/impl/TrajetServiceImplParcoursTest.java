package com.exemple.maroute.service.impl;

import com.exemple.maroute.dto.PointArretRequestDTO;
import com.exemple.maroute.dto.TrajetRequestDTO;
import com.exemple.maroute.entity.Conducteur;
import com.exemple.maroute.entity.Trajet;
import com.exemple.maroute.entity.Vehicule;
import com.exemple.maroute.enums.StatutTrajet;
import com.exemple.maroute.exception.InvalidRequestException;
import com.exemple.maroute.exception.ResourceNotFoundException;
import com.exemple.maroute.mapper.TrajetMapper;
import com.exemple.maroute.repository.ConducteurRepository;
import com.exemple.maroute.repository.ReservationRepository;
import com.exemple.maroute.repository.TrajetRepository;
import com.exemple.maroute.repository.VehiculeRepository;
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

// complète TrajetServiceImplTest : règles de validation du parcours à la publication
@ExtendWith(MockitoExtension.class)
class TrajetServiceImplParcoursTest {

    @Mock
    private TrajetRepository trajetRepository;
    @Mock
    private ConducteurRepository conducteurRepository;
    @Mock
    private VehiculeRepository vehiculeRepository;
    @Mock
    private TrajetMapper trajetMapper;
    @Mock
    private ReservationRepository reservationRepository;

    @InjectMocks
    private TrajetServiceImpl service;

    private Conducteur conducteur;
    private Vehicule vehicule;
    private LocalDateTime depart;

    @BeforeEach
    void setUp() {
        conducteur = new Conducteur();
        ReflectionTestUtils.setField(conducteur, "id", 1L);
        vehicule = new Vehicule("Peugeot", "308", "AA-123-BB", "gris", 4, conducteur);
        ReflectionTestUtils.setField(vehicule, "id", 5L);
        depart = LocalDateTime.now().plusDays(2);
    }

    private PointArretRequestDTO point(String ville, LocalDateTime heure, String prix) {
        return new PointArretRequestDTO(ville, heure, new BigDecimal(prix));
    }

    private TrajetRequestDTO requete(int places, List<PointArretRequestDTO> points) {
        return new TrajetRequestDTO(1L, 5L, places, points);
    }

    private void preparerConducteurEtVehicule() {
        when(conducteurRepository.findById(1L)).thenReturn(Optional.of(conducteur));
        when(vehiculeRepository.findById(5L)).thenReturn(Optional.of(vehicule));
    }

    @Test
    void publierTrajet_accepteUnParcoursMultiEtapes() {
        preparerConducteurEtVehicule();
        when(trajetRepository.save(any(Trajet.class))).thenAnswer(i -> i.getArgument(0));

        service.publierTrajet(requete(3, List.of(
                point("Rabat", depart, "0"),
                point("Casablanca", depart.plusMinutes(75), "40"),
                point("Settat", depart.plusMinutes(135), "70"),
                point("Marrakech", depart.plusMinutes(270), "120"))));

        ArgumentCaptor<Trajet> captor = ArgumentCaptor.forClass(Trajet.class);
        verify(trajetRepository).save(captor.capture());
        Trajet trajet = captor.getValue();
        assertThat(trajet.getPointsArret()).hasSize(4);
        assertThat(trajet.getVilleDepart()).isEqualTo("Rabat");
        assertThat(trajet.getVilleArrivee()).isEqualTo("Marrakech");
        assertThat(trajet.getDateDepart()).isEqualTo(depart);
        assertThat(trajet.getStatut()).isEqualTo(StatutTrajet.PUBLIE);
    }

    @Test
    void publierTrajet_accepteUnNombreDePlacesEgalALaCapacite() {
        preparerConducteurEtVehicule();
        when(trajetRepository.save(any(Trajet.class))).thenAnswer(i -> i.getArgument(0));

        service.publierTrajet(requete(4, List.of(
                point("Rabat", depart, "0"),
                point("Casablanca", depart.plusHours(1), "25"))));

        verify(trajetRepository).save(any(Trajet.class));
    }

    @Test
    void publierTrajet_refuseUnPremierPrixDifferentDeZero() {
        preparerConducteurEtVehicule();

        assertThatThrownBy(() -> service.publierTrajet(requete(3, List.of(
                point("Rabat", depart, "10"),
                point("Casablanca", depart.plusHours(1), "40")))))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("0");

        verify(trajetRepository, never()).save(any());
    }

    @Test
    void publierTrajet_refuseDesPrixNonCroissants() {
        preparerConducteurEtVehicule();

        assertThatThrownBy(() -> service.publierTrajet(requete(3, List.of(
                point("Rabat", depart, "0"),
                point("Casablanca", depart.plusHours(1), "40"),
                point("Settat", depart.plusHours(2), "30")))))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("prix");

        verify(trajetRepository, never()).save(any());
    }

    @Test
    void publierTrajet_refuseDeuxPrixIdentiques() {
        preparerConducteurEtVehicule();

        assertThatThrownBy(() -> service.publierTrajet(requete(3, List.of(
                point("Rabat", depart, "0"),
                point("Casablanca", depart.plusHours(1), "40"),
                point("Settat", depart.plusHours(2), "40")))))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("prix");

        verify(trajetRepository, never()).save(any());
    }

    @Test
    void publierTrajet_refuseDesHeuresNonCroissantes() {
        preparerConducteurEtVehicule();

        assertThatThrownBy(() -> service.publierTrajet(requete(3, List.of(
                point("Rabat", depart, "0"),
                point("Casablanca", depart.plusHours(2), "40"),
                point("Settat", depart.plusHours(1), "70")))))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("heures");

        verify(trajetRepository, never()).save(any());
    }

    @Test
    void publierTrajet_refuseUneVilleEnDoubleMemeAvecUneCasseDifferente() {
        preparerConducteurEtVehicule();

        assertThatThrownBy(() -> service.publierTrajet(requete(3, List.of(
                point("Rabat", depart, "0"),
                point("Casablanca", depart.plusHours(1), "40"),
                point(" rabat ", depart.plusHours(2), "70")))))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("plusieurs fois");

        verify(trajetRepository, never()).save(any());
    }

    @Test
    void publierTrajet_leveUne404SiLeConducteurEstInconnu() {
        when(conducteurRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.publierTrajet(requete(3, List.of(
                point("Rabat", depart, "0"),
                point("Casablanca", depart.plusHours(1), "40")))))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(trajetRepository, never()).save(any());
    }

    @Test
    void publierTrajet_leveUne404SiLeVehiculeEstInconnu() {
        when(conducteurRepository.findById(1L)).thenReturn(Optional.of(conducteur));
        when(vehiculeRepository.findById(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.publierTrajet(requete(3, List.of(
                point("Rabat", depart, "0"),
                point("Casablanca", depart.plusHours(1), "40")))))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(trajetRepository, never()).save(any());
    }
}
