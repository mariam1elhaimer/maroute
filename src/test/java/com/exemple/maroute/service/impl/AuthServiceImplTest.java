package com.exemple.maroute.service.impl;

import com.exemple.maroute.dto.RegisterConducteurRequestDTO;
import com.exemple.maroute.dto.RegisterPassagerRequestDTO;
import com.exemple.maroute.entity.Conducteur;
import com.exemple.maroute.entity.Passager;
import com.exemple.maroute.entity.Utilisateur;
import com.exemple.maroute.enums.Role;
import com.exemple.maroute.exception.BusinessException;
import com.exemple.maroute.mapper.ConducteurMapper;
import com.exemple.maroute.mapper.PassagerMapper;
import com.exemple.maroute.repository.ConducteurRepository;
import com.exemple.maroute.repository.PassagerRepository;
import com.exemple.maroute.repository.UtilisateurRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock private UtilisateurRepository utilisateurRepository;
    @Mock private ConducteurRepository conducteurRepository;
    @Mock private PassagerRepository passagerRepository;
    @Mock private ConducteurMapper conducteurMapper;
    @Mock private PassagerMapper passagerMapper;
    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private AuthServiceImpl service;

    private final RegisterConducteurRequestDTO conducteurRequest = new RegisterConducteurRequestDTO(
            "Alaoui", "Hamid", " Hamid@Maroute.MA ", "0612345601", "P-1001", "motdepasse1");
    private final RegisterPassagerRequestDTO passagerRequest = new RegisterPassagerRequestDTO(
            "Amrani", "Salma", "salma@mail.ma", "0662000001", "motdepasse1");

    @Test
    void inscrireConducteur_hacheLeMotDePasseEtAttribueLeRole() {
        when(utilisateurRepository.existsByEmailIgnoreCase("hamid@maroute.ma")).thenReturn(false);
        when(conducteurRepository.existsByEmailIgnoreCase("hamid@maroute.ma")).thenReturn(false);
        when(conducteurRepository.existsByNumeroPermis("P-1001")).thenReturn(false);
        when(passwordEncoder.encode("motdepasse1")).thenReturn("$2a$10$hashbcrypt");
        when(conducteurRepository.save(any(Conducteur.class))).thenAnswer(i -> i.getArgument(0));

        service.inscrireConducteur(conducteurRequest);

        ArgumentCaptor<Utilisateur> captor = ArgumentCaptor.forClass(Utilisateur.class);
        verify(utilisateurRepository).save(captor.capture());
        Utilisateur compte = captor.getValue();
        assertThat(compte.getMotDePasse()).isEqualTo("$2a$10$hashbcrypt").isNotEqualTo("motdepasse1");
        assertThat(compte.getRole()).isEqualTo(Role.CONDUCTEUR);
        assertThat(compte.getEmail()).isEqualTo("hamid@maroute.ma");
        assertThat(compte.getPassager()).isNull();
    }

    @Test
    void inscrireConducteur_refuseUnEmailDejaUtiliseParUnCompte() {
        when(utilisateurRepository.existsByEmailIgnoreCase("hamid@maroute.ma")).thenReturn(true);

        assertThatThrownBy(() -> service.inscrireConducteur(conducteurRequest))
                .isInstanceOf(BusinessException.class);

        verify(utilisateurRepository, never()).save(any());
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    void inscrireConducteur_refuseUnEmailDejaUtiliseParUnProfil() {
        when(utilisateurRepository.existsByEmailIgnoreCase("hamid@maroute.ma")).thenReturn(false);
        when(conducteurRepository.existsByEmailIgnoreCase("hamid@maroute.ma")).thenReturn(true);

        assertThatThrownBy(() -> service.inscrireConducteur(conducteurRequest))
                .isInstanceOf(BusinessException.class);

        verify(utilisateurRepository, never()).save(any());
    }

    @Test
    void inscrireConducteur_refuseUnPermisDejaUtilise() {
        when(utilisateurRepository.existsByEmailIgnoreCase("hamid@maroute.ma")).thenReturn(false);
        when(conducteurRepository.existsByEmailIgnoreCase("hamid@maroute.ma")).thenReturn(false);
        when(conducteurRepository.existsByNumeroPermis("P-1001")).thenReturn(true);

        assertThatThrownBy(() -> service.inscrireConducteur(conducteurRequest))
                .isInstanceOf(BusinessException.class);

        verify(conducteurRepository, never()).save(any());
    }

    @Test
    void inscrirePassager_hacheLeMotDePasseEtAttribueLeRole() {
        when(utilisateurRepository.existsByEmailIgnoreCase("salma@mail.ma")).thenReturn(false);
        when(passagerRepository.existsByEmailIgnoreCase("salma@mail.ma")).thenReturn(false);
        when(passwordEncoder.encode("motdepasse1")).thenReturn("$2a$10$hashbcrypt");
        when(passagerRepository.save(any(Passager.class))).thenAnswer(i -> i.getArgument(0));

        service.inscrirePassager(passagerRequest);

        ArgumentCaptor<Utilisateur> captor = ArgumentCaptor.forClass(Utilisateur.class);
        verify(utilisateurRepository).save(captor.capture());
        assertThat(captor.getValue().getMotDePasse()).isNotEqualTo("motdepasse1");
        assertThat(captor.getValue().getRole()).isEqualTo(Role.PASSAGER);
        assertThat(captor.getValue().getConducteur()).isNull();
    }

    @Test
    void inscrirePassager_refuseUnEmailDejaUtilise() {
        when(utilisateurRepository.existsByEmailIgnoreCase("salma@mail.ma")).thenReturn(true);

        assertThatThrownBy(() -> service.inscrirePassager(passagerRequest))
                .isInstanceOf(BusinessException.class);

        verify(utilisateurRepository,  never()).save(any());
    }
}