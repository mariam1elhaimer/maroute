package com.exemple.maroute.entity;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "refresh_token")
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String empreinte;

    @Column(nullable = false)
    private Instant expiration;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "utilisateur_id", nullable = false)
    private Utilisateur utilisateur;

    protected RefreshToken() {
    }

    public RefreshToken(Utilisateur utilisateur, String empreinte, Instant expiration) {
        this.utilisateur = utilisateur;
        this.empreinte = empreinte;
        this.expiration = expiration;
    }

    public Utilisateur getUtilisateur() {
        return utilisateur;
    }

    public boolean isExpired() {
        return !expiration.isAfter(Instant.now());
    }
}
