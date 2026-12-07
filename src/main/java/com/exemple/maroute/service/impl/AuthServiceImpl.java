package com.exemple.maroute.service.impl;

import com.exemple.maroute.dto.ConducteurResponseDTO;
import com.exemple.maroute.dto.PassagerResponseDTO;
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
import com.exemple.maroute.service.AuthService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;



@Service
@Transactional
public class AuthServiceImpl implements AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);

    private final UtilisateurRepository utilisateurRepository;
    private final ConducteurRepository conducteurRepository;
    private final PassagerRepository passagerRepository;
    private final ConducteurMapper conducteurMapper;
    private final PassagerMapper passagerMapper;
    private final PasswordEncoder passwordEncoder;

    public AuthServiceImpl(UtilisateurRepository utilisateurRepository,
                           ConducteurRepository conducteurRepository,
                           PassagerRepository passagerRepository,
                           ConducteurMapper conducteurMapper,
                           PassagerMapper passagerMapper,
                           PasswordEncoder passwordEncoder) {
        this.utilisateurRepository = utilisateurRepository;
        this.conducteurRepository = conducteurRepository;
        this.passagerRepository = passagerRepository;
        this.conducteurMapper = conducteurMapper;
        this.passagerMapper = passagerMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public ConducteurResponseDTO inscrireConducteur(RegisterConducteurRequestDTO request) {

        String email = request.email().trim().toLowerCase();

        if (utilisateurRepository.existsByEmailIgnoreCase(email)
                || conducteurRepository.existsByEmailIgnoreCase(email)) {
            log.warn("inscription conducteur refusée : email déjà utilisé");
            throw new BusinessException("cet email est déjà utilisé");
        }
        if (conducteurRepository.existsByNumeroPermis(request.numeroPermis())) {
            log.warn("inscription conducteur refusée : permis déjà utilisé");
            throw new BusinessException("ce numéro de permis est déjà utilisé");
        }

        Conducteur conducteur = conducteurRepository.save(new Conducteur(
                request.nom(), request.prenom(), email,
                request.telephone(), request.numeroPermis()));

        utilisateurRepository.save(new Utilisateur(
                email, passwordEncoder.encode(request.motDePasse()),
                Role.CONDUCTEUR, conducteur, null));

        log.info("compte conducteur créé (conducteur {})", conducteur.getId());
        return conducteurMapper.toResponseDTO(conducteur);

    }

    @Override
    public PassagerResponseDTO inscrirePassager(RegisterPassagerRequestDTO request) {

        String email = request.email().trim().toLowerCase();

        if (utilisateurRepository.existsByEmailIgnoreCase(email)
                || passagerRepository.existsByEmailIgnoreCase(email)) {
            log.warn("inscription passager refusée : email déjà utilisé");
            throw new BusinessException("cet email est déjà utilisé");
        }

        Passager passager = passagerRepository.save(new Passager(
                request.nom(), request.prenom(), email, request.telephone()));

        utilisateurRepository.save(new Utilisateur(
                email, passwordEncoder.encode(request.motDePasse()),
                Role.PASSAGER, null, passager));

        log.info("compte passager créé (passager {})", passager.getId());
        return passagerMapper.toResponseDTO(passager);
    }

}
