package com.exemple.maroute.security;

import com.exemple.maroute.entity.Utilisateur;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

public class AuthenticatedUser implements UserDetails {

    private final Long id;
    private final String email;
    private final String motDePasse;
    private final String role;
    private final Long conducteurId;
    private final Long passagerId;

    public AuthenticatedUser(Utilisateur utilisateur) {
        this.id = utilisateur.getId();
        this.email = utilisateur.getEmail();
        this.motDePasse = utilisateur.getMotDePasse();
        this.role = utilisateur.getRole().name();
        this.conducteurId = utilisateur.getConducteur() != null ? utilisateur.getConducteur().getId() : null;
        this.passagerId = utilisateur.getPassager() != null ? utilisateur.getPassager().getId() : null;
    }

    public Long getId() {
        return id;
    }

    public String getRole() {
        return role;
    }

    public Long getConducteurId() {
        return conducteurId;
    }

    public Long getPassagerId() {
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
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }
}
