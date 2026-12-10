package com.exemple.maroute.service.impl;

import com.exemple.maroute.dto.ConducteurRequestDTO;
import com.exemple.maroute.dto.ConducteurResponseDTO;
import com.exemple.maroute.entity.Conducteur;
import com.exemple.maroute.entity.Utilisateur;
import com.exemple.maroute.enums.Role;
import com.exemple.maroute.repository.UtilisateurRepository;
import com.exemple.maroute.exception.BusinessException;
import com.exemple.maroute.exception.ResourceNotFoundException;
import com.exemple.maroute.mapper.ConducteurMapper;
import com.exemple.maroute.repository.ConducteurRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConducteurServiceImplTest {

    @Mock
    private ConducteurRepository conducteurRepository;
    @Mock
    private ConducteurMapper conducteurMapper;

    @InjectMocks
    private ConducteurServiceImpl service;

    @Mock
    private UtilisateurRepository utilisateurs;

    private Utilisateur compteSansProfil() {
        Utilisateur compte = new Utilisateur("hamid@maroute.ma", "hash", Role.CONDUCTEUR, null, null);
        when(utilisateurs.findByIdForUpdate(10L)).thenReturn(Optional.of(compte));
        return compte;
    }

    private ConducteurRequestDTO request;
    private Conducteur conducteur;
    private ConducteurResponseDTO reponse;

    @BeforeEach
    void setUp() {
        request = new ConducteurRequestDTO("Alaoui", "Hamid", "  Hamid@Maroute.MA ",
                "0612345601", "P-1001");
        conducteur = new Conducteur("Alaoui", "Hamid", "  Hamid@Maroute.MA ",
                "0612345601", "P-1001");
        reponse = mock(ConducteurResponseDTO.class);
    }

    @Test
    void creerConducteur_normaliseLEmailEtEnregistre() {
        when(conducteurRepository.existsByEmailIgnoreCase("hamid@maroute.ma")).thenReturn(false);
        when(conducteurRepository.existsByNumeroPermis("P-1001")).thenReturn(false);
        when(conducteurMapper.toEntity(request)).thenReturn(conducteur);
        when(conducteurRepository.save(conducteur)).thenReturn(conducteur);
        when(conducteurMapper.toResponseDTO(conducteur)).thenReturn(reponse);

        Utilisateur compte = compteSansProfil();
        ConducteurResponseDTO resultat = service.creerConducteur(10L, request);
        assertThat(compte.getConducteur()).isSameAs(conducteur);

        ArgumentCaptor<Conducteur> captor = ArgumentCaptor.forClass(Conducteur.class);
        verify(conducteurRepository).save(captor.capture());
        assertThat(captor.getValue().getEmail()).isEqualTo("hamid@maroute.ma");
        assertThat(resultat).isSameAs(reponse);
    }

    @Test
    void creerConducteur_refuseUnEmailDejaUtilise() {
        when(conducteurRepository.existsByEmailIgnoreCase("hamid@maroute.ma")).thenReturn(true);

        compteSansProfil();
        assertThatThrownBy(() -> service.creerConducteur(10L, request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("email");

        verify(conducteurRepository, never()).save(any());
    }

    @Test
    void creerConducteur_refuseUnPermisDejaUtilise() {
        when(conducteurRepository.existsByEmailIgnoreCase("hamid@maroute.ma")).thenReturn(false);
        when(conducteurRepository.existsByNumeroPermis("P-1001")).thenReturn(true);

        compteSansProfil();
        assertThatThrownBy(() -> service.creerConducteur(10L, request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("permis");

        verify(conducteurRepository, never()).save(any());
    }

    @Test
    void trouverConducteurParId_retourneLeConducteur() {
        when(conducteurRepository.findById(1L)).thenReturn(Optional.of(conducteur));
        when(conducteurMapper.toResponseDTO(conducteur)).thenReturn(reponse);

        assertThat(service.trouverConducteurParId(1L)).isSameAs(reponse);
    }

    @Test
    void trouverConducteurParId_leveUne404SiInconnu() {
        when(conducteurRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.trouverConducteurParId(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void trouverTousLesConducteurs_convertitChaqueConducteur() {
        when(conducteurRepository.findAll()).thenReturn(List.of(conducteur));
        when(conducteurMapper.toResponseDTO(conducteur)).thenReturn(reponse);

        assertThat(service.trouverTousLesConducteurs()).containsExactly(reponse);
    }

    @Test
    void rechercherParEmail_normaliseLEmailRecherche() {
        when(conducteurRepository.findByEmailIgnoreCase("hamid@maroute.ma"))
                .thenReturn(Optional.of(conducteur));
        when(conducteurMapper.toResponseDTO(conducteur)).thenReturn(reponse);

        assertThat(service.rechercherParEmail("  HAMID@maroute.ma ")).isSameAs(reponse);
    }

    @Test
    void rechercherParEmail_leveUne404SiAucunConducteur() {
        when(conducteurRepository.findByEmailIgnoreCase("inconnu@maroute.ma"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.rechercherParEmail("inconnu@maroute.ma"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void rechercherParNom_chercheSurLeNomEtLePrenom() {
        when(conducteurRepository.findByNomContainingIgnoreCaseOrPrenomContainingIgnoreCase("ham", "ham"))
                .thenReturn(List.of(conducteur));
        when(conducteurMapper.toResponseDTO(conducteur)).thenReturn(reponse);

        assertThat(service.rechercherParNom("ham")).containsExactly(reponse);
    }

    @Test
    void modifierConducteur_metAJourEtNormaliseLEmail() {
        when(conducteurRepository.findById(1L)).thenReturn(Optional.of(conducteur));
        when(conducteurRepository.existsByEmailIgnoreCaseAndIdNot("hamid@maroute.ma", 1L)).thenReturn(false);
        when(conducteurRepository.existsByNumeroPermisAndIdNot("P-1001", 1L)).thenReturn(false);
        when(conducteurMapper.toResponseDTO(conducteur)).thenReturn(reponse);

        ConducteurResponseDTO resultat = service.modifierConducteur(1L, request);

        verify(conducteurMapper).updateEntity(request, conducteur);
        assertThat(conducteur.getEmail()).isEqualTo("hamid@maroute.ma");
        assertThat(resultat).isSameAs(reponse);
    }

    @Test
    void modifierConducteur_refuseLEmailDUnAutreConducteur() {
        when(conducteurRepository.findById(1L)).thenReturn(Optional.of(conducteur));
        when(conducteurRepository.existsByEmailIgnoreCaseAndIdNot("hamid@maroute.ma", 1L)).thenReturn(true);

        assertThatThrownBy(() -> service.modifierConducteur(1L, request))
                .isInstanceOf(BusinessException.class);

        verify(conducteurMapper, never()).updateEntity(any(), any());
    }

    @Test
    void modifierConducteur_refuseLePermisDUnAutreConducteur() {
        when(conducteurRepository.findById(1L)).thenReturn(Optional.of(conducteur));
        when(conducteurRepository.existsByEmailIgnoreCaseAndIdNot("hamid@maroute.ma", 1L)).thenReturn(false);
        when(conducteurRepository.existsByNumeroPermisAndIdNot("P-1001", 1L)).thenReturn(true);

        assertThatThrownBy(() -> service.modifierConducteur(1L, request))
                .isInstanceOf(BusinessException.class);

        verify(conducteurMapper, never()).updateEntity(any(), any());
    }

    @Test
    void modifierConducteur_leveUne404SiInconnu() {
        when(conducteurRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.modifierConducteur(99L, request))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
