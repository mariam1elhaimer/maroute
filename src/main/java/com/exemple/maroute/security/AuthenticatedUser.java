package com.exemple.maroute.security;

import com.exemple.maroute.entity.Utilisateur;
import com.exemple.maroute.enums.Role;
import com.exemple.maroute.exception.ForbiddenException;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

public class AuthenticatedUser implements UserDetails, CredentialsContainer {

    private final Long id;
    private final String email;
    private String motDePasse;
    private final Role role;
    private final boolean actif;
    private final Long conducteurId;
    private final Long passagerId;

    public AuthenticatedUser(Utilisateur utilisateur) {
        this.id = utilisateur.getId();
        this.email = utilisateur.getEmail();
        this.motDePasse = utilisateur.getMotDePasse();
        this.role = utilisateur.getRole();
        this.actif = utilisateur.isActif();
        this.conducteurId = utilisateur.getConducteur() != null ? utilisateur.getConducteur().getId() : null;
        this.passagerId = utilisateur.getPassager() != null ? utilisateur.getPassager().getId() : null;
    }

    public Long getId() {
        return id;
    }

    public Role getRole() {
        return role;
    }

    public Long requireConducteurId(Long fourni) {
        if (role != Role.CONDUCTEUR || conducteurId == null || (fourni != null && !conducteurId.equals(fourni))) {
            throw new ForbiddenException("Accès interdit à ce profil conducteur");
        }
        return conducteurId;
    }

    public Long requirePassagerId() {
        return requirePassagerId(null);
    }

    public Long requirePassagerId(Long fourni) {
        if (role != Role.PASSAGER || passagerId == null || (fourni != null && !passagerId.equals(fourni))) {
            throw new ForbiddenException("Accès interdit à ce profil passager");
        }
        return passagerId;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Override
    public String getPassword() {
        return motDePasse;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public void eraseCredentials() {
        motDePasse = null;
    }

    @Override
    public boolean isEnabled() {
        return actif;
    }
}
