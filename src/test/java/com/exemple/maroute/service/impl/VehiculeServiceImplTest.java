package com.exemple.maroute.service.impl;

import com.exemple.maroute.dto.VehiculeRequestDTO;
import com.exemple.maroute.dto.VehiculeResponseDTO;
import com.exemple.maroute.entity.Conducteur;
import com.exemple.maroute.entity.Vehicule;
import com.exemple.maroute.exception.BusinessException;
import com.exemple.maroute.exception.ForbiddenException;
import com.exemple.maroute.exception.ResourceNotFoundException;
import com.exemple.maroute.mapper.VehiculeMapper;
import com.exemple.maroute.repository.ConducteurRepository;
import com.exemple.maroute.repository.VehiculeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VehiculeServiceImplTest {

    @Mock
    private VehiculeRepository vehiculeRepository;
    @Mock
    private ConducteurRepository conducteurRepository;
    @Mock
    private VehiculeMapper vehiculeMapper;

    @InjectMocks
    private VehiculeServiceImpl service;

    private Conducteur conducteur;
    private Vehicule vehicule;
    private VehiculeRequestDTO request;
    private VehiculeResponseDTO reponse;

    @BeforeEach
    void setUp() {
        conducteur = new Conducteur("Alaoui", "Hamid", "hamid@maroute.ma", "0612345601", "P-1001");
        ReflectionTestUtils.setField(conducteur, "id", 1L);

        vehicule = new Vehicule("Dacia", "Logan", "1234-a-1", "Blanc", 3, conducteur);
        ReflectionTestUtils.setField(vehicule, "id", 5L);

        request = new VehiculeRequestDTO("Dacia", "Logan", " 1234-a-1 ", "Blanc", 3, 1L);
        reponse = new VehiculeResponseDTO(5L, "Dacia", "Logan", "1234-A-1", "Blanc", 3, 1L);
    }

    @Test
    void ajouterVehicule_normaliseLImmatriculationEtLieLeConducteur() {
        when(conducteurRepository.findById(1L)).thenReturn(Optional.of(conducteur));
        when(vehiculeRepository.existsByImmatriculationIgnoreCase("1234-A-1")).thenReturn(false);
        when(vehiculeMapper.toEntity(request)).thenReturn(new Vehicule());
        when(vehiculeRepository.save(any(Vehicule.class))).thenAnswer(i -> i.getArgument(0));
        when(vehiculeMapper.toResponseDTO(any(Vehicule.class))).thenReturn(reponse);

        VehiculeResponseDTO resultat = service.ajouterVehicule(request);

        ArgumentCaptor<Vehicule> captor = ArgumentCaptor.forClass(Vehicule.class);
        verify(vehiculeRepository).save(captor.capture());
        assertThat(captor.getValue().getImmatriculation()).isEqualTo("1234-A-1");
        assertThat(captor.getValue().getConducteur()).isSameAs(conducteur);
        assertThat(resultat).isEqualTo(reponse);
    }

    @Test
    void ajouterVehicule_leveUne404SiLeConducteurEstInconnu() {
        when(conducteurRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.ajouterVehicule(request))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(vehiculeRepository, never()).save(any());
    }

    @Test
    void ajouterVehicule_refuseUneImmatriculationDejaUtilisee() {
        when(conducteurRepository.findById(1L)).thenReturn(Optional.of(conducteur));
        when(vehiculeRepository.existsByImmatriculationIgnoreCase("1234-A-1")).thenReturn(true);

        assertThatThrownBy(() -> service.ajouterVehicule(request))
                .isInstanceOf(BusinessException.class);

        verify(vehiculeRepository, never()).save(any());
    }

    @Test
    void modifierVehicule_metAJourPourLeProprietaire() {
        when(vehiculeRepository.findById(5L)).thenReturn(Optional.of(vehicule));
        when(vehiculeRepository.existsByImmatriculationIgnoreCaseAndIdNot("1234-A-1", 5L)).thenReturn(false);
        when(vehiculeMapper.toResponseDTO(vehicule)).thenReturn(reponse);

        VehiculeResponseDTO resultat = service.modifierVehicule(5L, request);

        verify(vehiculeMapper).updateEntity(request, vehicule);
        assertThat(vehicule.getImmatriculation()).isEqualTo("1234-A-1");
        assertThat(resultat).isEqualTo(reponse);
    }

    @Test
    void modifierVehicule_refuseUnConducteurQuiNEstPasProprietaire() {
        VehiculeRequestDTO autre = new VehiculeRequestDTO("Dacia", "Logan", "1234-A-1", "Blanc", 3, 999L);
        when(vehiculeRepository.findById(5L)).thenReturn(Optional.of(vehicule));

        assertThatThrownBy(() -> service.modifierVehicule(5L, autre))
                .isInstanceOf(ForbiddenException.class);

        verify(vehiculeMapper, never()).updateEntity(any(), any());
    }

    @Test
    void modifierVehicule_refuseUneImmatriculationDUnAutreVehicule() {
        when(vehiculeRepository.findById(5L)).thenReturn(Optional.of(vehicule));
        when(vehiculeRepository.existsByImmatriculationIgnoreCaseAndIdNot("1234-A-1", 5L)).thenReturn(true);

        assertThatThrownBy(() -> service.modifierVehicule(5L, request))
                .isInstanceOf(BusinessException.class);

        verify(vehiculeMapper, never()).updateEntity(any(), any());
    }

    @Test
    void modifierVehicule_leveUne404SiInconnu() {
        when(vehiculeRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.modifierVehicule(99L, request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void trouverVehiculeParId_retourneLeVehicule() {
        when(vehiculeRepository.findById(5L)).thenReturn(Optional.of(vehicule));
        when(vehiculeMapper.toResponseDTO(vehicule)).thenReturn(reponse);

        assertThat(service.trouverVehiculeParId(5L)).isEqualTo(reponse);
    }

    @Test
    void trouverVehiculeParId_leveUne404SiInconnu() {
        when(vehiculeRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.trouverVehiculeParId(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void trouverVehiculesParConducteur_retourneSesVehicules() {
        when(conducteurRepository.existsById(1L)).thenReturn(true);
        when(vehiculeRepository.findByConducteurId(1L)).thenReturn(List.of(vehicule));
        when(vehiculeMapper.toResponseDTO(vehicule)).thenReturn(reponse);

        assertThat(service.trouverVehiculesParConducteur(1L)).containsExactly(reponse);
    }

    @Test
    void trouverVehiculesParConducteur_leveUne404SiLeConducteurEstInconnu() {
        when(conducteurRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> service.trouverVehiculesParConducteur(99L))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(vehiculeRepository, never()).findByConducteurId(any());
    }
}
