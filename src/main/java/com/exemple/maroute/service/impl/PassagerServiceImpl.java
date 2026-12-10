package com.exemple.maroute.service.impl;


import com.exemple.maroute.dto.PassagerRequestDTO;
import com.exemple.maroute.dto.PassagerResponseDTO;
import com.exemple.maroute.entity.Passager;
import com.exemple.maroute.entity.Utilisateur;
import com.exemple.maroute.enums.Role;
import com.exemple.maroute.exception.BusinessException;
import com.exemple.maroute.exception.ForbiddenException;
import com.exemple.maroute.exception.ResourceNotFoundException;
import com.exemple.maroute.mapper.PassagerMapper;
import com.exemple.maroute.repository.PassagerRepository;
import com.exemple.maroute.repository.UtilisateurRepository;
import com.exemple.maroute.service.PassagerService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

@Service
@Transactional
public class PassagerServiceImpl implements PassagerService {

    private static final Logger log = LoggerFactory.getLogger(PassagerServiceImpl.class);

    private final PassagerRepository passagerRepository;
    private final PassagerMapper passagerMapper;
    private final UtilisateurRepository utilisateurs;

    public PassagerServiceImpl(
            PassagerRepository passagerRepository,
            PassagerMapper passagerMapper,
            UtilisateurRepository utilisateurs) {
        this.utilisateurs = utilisateurs;
        this.passagerRepository = passagerRepository;
        this.passagerMapper = passagerMapper;
    }
    @Override
    public PassagerResponseDTO creerPassager(Long utilisateurId, PassagerRequestDTO request) {

        String email = normaliserEmail(request.email());
        Utilisateur compte = utilisateurs.findByIdForUpdate(utilisateurId)
                .orElseThrow(() -> new ForbiddenException("Compte introuvable"));
        if (!compte.isActif() || compte.getRole() != Role.PASSAGER || compte.getPassager() != null
                || !compte.getEmail().equalsIgnoreCase(email)) {
            throw new ForbiddenException("Création de profil interdite pour ce compte");
        }

        if (passagerRepository.existsByEmailIgnoreCase(email)) {
            log.warn("création refusée : email déjà utilisé ({})", email);
            throw new BusinessException("cet email est déjà utilisé");
        }

        Passager passager = passagerMapper.toEntity(request);
        passager.setEmail(email);

        Passager passagerEnregistre = passagerRepository.save(passager);
        compte.setPassager(passagerEnregistre);
        log.info("passager créé avec l'id {}", passagerEnregistre.getId());

        return passagerMapper.toResponseDTO(passagerEnregistre);
    }

    private String normaliserEmail(String email) {
        return email.trim().toLowerCase();
    }

    @Override
    @Transactional(readOnly = true)
    public PassagerResponseDTO trouverPassagerParId(Long id) {

        Passager passager = passagerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "passager introuvable avec l'id " + id));

        return passagerMapper.toResponseDTO(passager);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PassagerResponseDTO> trouverTousLesPassagers() {

        return passagerRepository.findAll()
                .stream()
                .map(passagerMapper::toResponseDTO)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PassagerResponseDTO rechercherParEmail(String email) {

        Passager passager = passagerRepository
                .findByEmailIgnoreCase(normaliserEmail(email))
                .orElseThrow(() -> new ResourceNotFoundException(
                        "aucun passager avec l'email " + email));

        return passagerMapper.toResponseDTO(passager);
    }

    @Override
    public PassagerResponseDTO modifierPassager(Long id, PassagerRequestDTO request) {

        Passager passager = passagerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "passager introuvable avec l'id " + id));

        String email = normaliserEmail(request.email());

        if (passagerRepository.existsByEmailIgnoreCaseAndIdNot(email, id)) {
            log.warn("modification refusée : email déjà utilisé ({})", email);
            throw new BusinessException("cet email est déjà utilisé");
        }

        passagerMapper.updateEntity(request, passager);
        passager.setEmail(email);

        log.info("passager {} modifié", id);
        return passagerMapper.toResponseDTO(passager);
    }



}
