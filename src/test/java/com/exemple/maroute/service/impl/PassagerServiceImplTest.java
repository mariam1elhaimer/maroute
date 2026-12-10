package com.exemple.maroute.service.impl;

import com.exemple.maroute.dto.PassagerRequestDTO;
import com.exemple.maroute.dto.PassagerResponseDTO;
import com.exemple.maroute.entity.Passager;
import com.exemple.maroute.entity.Utilisateur;
import com.exemple.maroute.enums.Role;
import com.exemple.maroute.repository.UtilisateurRepository;
import com.exemple.maroute.exception.BusinessException;
import com.exemple.maroute.exception.ResourceNotFoundException;
import com.exemple.maroute.mapper.PassagerMapper;
import com.exemple.maroute.repository.PassagerRepository;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PassagerServiceImplTest {

    @Mock
    private PassagerRepository passagerRepository;
    @Mock
    private PassagerMapper passagerMapper;

    @InjectMocks
    private PassagerServiceImpl service;

    @Mock
    private UtilisateurRepository utilisateurs;

    private Utilisateur compteSansProfil() {
        Utilisateur compte = new Utilisateur("salma@mail.ma", "hash", Role.PASSAGER, null, null);
        when(utilisateurs.findByIdForUpdate(10L)).thenReturn(Optional.of(compte));
        return compte;
    }

    private PassagerRequestDTO request;
    private Passager passager;
    private PassagerResponseDTO reponse;

    @BeforeEach
    void setUp() {
        request = new PassagerRequestDTO("Amrani", "Salma", " Salma@Mail.MA ", "0662000001");
        passager = new Passager("Amrani", "Salma", " Salma@Mail.MA ", "0662000001");
        reponse = new PassagerResponseDTO(1L, "Amrani", "Salma", "salma@mail.ma", "0662000001");
    }

    @Test
    void creerPassager_normaliseLEmailEtEnregistre() {
        when(passagerRepository.existsByEmailIgnoreCase("salma@mail.ma")).thenReturn(false);
        when(passagerMapper.toEntity(request)).thenReturn(passager);
        when(passagerRepository.save(passager)).thenReturn(passager);
        when(passagerMapper.toResponseDTO(passager)).thenReturn(reponse);

        Utilisateur compte = compteSansProfil();
        PassagerResponseDTO resultat = service.creerPassager(10L, request);
        assertThat(compte.getPassager()).isSameAs(passager);

        ArgumentCaptor<Passager> captor = ArgumentCaptor.forClass(Passager.class);
        verify(passagerRepository).save(captor.capture());
        assertThat(captor.getValue().getEmail()).isEqualTo("salma@mail.ma");
        assertThat(resultat).isEqualTo(reponse);
    }

    @Test
    void creerPassager_refuseUnEmailDejaUtilise() {
        when(passagerRepository.existsByEmailIgnoreCase("salma@mail.ma")).thenReturn(true);

        compteSansProfil();
        assertThatThrownBy(() -> service.creerPassager(10L, request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("email");

        verify(passagerRepository, never()).save(any());
    }

    @Test
    void trouverPassagerParId_retourneLePassager() {
        when(passagerRepository.findById(1L)).thenReturn(Optional.of(passager));
        when(passagerMapper.toResponseDTO(passager)).thenReturn(reponse);

        assertThat(service.trouverPassagerParId(1L)).isEqualTo(reponse);
    }

    @Test
    void trouverPassagerParId_leveUne404SiInconnu() {
        when(passagerRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.trouverPassagerParId(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void trouverTousLesPassagers_convertitChaquePassager() {
        when(passagerRepository.findAll()).thenReturn(List.of(passager));
        when(passagerMapper.toResponseDTO(passager)).thenReturn(reponse);

        assertThat(service.trouverTousLesPassagers()).containsExactly(reponse);
    }

    @Test
    void rechercherParEmail_normaliseLEmailRecherche() {
        when(passagerRepository.findByEmailIgnoreCase("salma@mail.ma")).thenReturn(Optional.of(passager));
        when(passagerMapper.toResponseDTO(passager)).thenReturn(reponse);

        assertThat(service.rechercherParEmail("  SALMA@mail.ma ")).isEqualTo(reponse);
    }

    @Test
    void rechercherParEmail_leveUne404SiAucunPassager() {
        when(passagerRepository.findByEmailIgnoreCase("inconnu@mail.ma")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.rechercherParEmail("inconnu@mail.ma"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void modifierPassager_metAJourEtNormaliseLEmail() {
        when(passagerRepository.findById(1L)).thenReturn(Optional.of(passager));
        when(passagerRepository.existsByEmailIgnoreCaseAndIdNot("salma@mail.ma", 1L)).thenReturn(false);
        when(passagerMapper.toResponseDTO(passager)).thenReturn(reponse);

        PassagerResponseDTO resultat = service.modifierPassager(1L, request);

        verify(passagerMapper).updateEntity(request, passager);
        assertThat(passager.getEmail()).isEqualTo("salma@mail.ma");
        assertThat(resultat).isEqualTo(reponse);
    }

    @Test
    void modifierPassager_refuseLEmailDUnAutrePassager() {
        when(passagerRepository.findById(1L)).thenReturn(Optional.of(passager));
        when(passagerRepository.existsByEmailIgnoreCaseAndIdNot("salma@mail.ma", 1L)).thenReturn(true);

        assertThatThrownBy(() -> service.modifierPassager(1L, request))
                .isInstanceOf(BusinessException.class);

        verify(passagerMapper, never()).updateEntity(any(), any());
    }

    @Test
    void modifierPassager_leveUne404SiInconnu() {
        when(passagerRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.modifierPassager(99L, request))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
