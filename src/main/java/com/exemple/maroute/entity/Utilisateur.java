package com.exemple.maroute.entity;

import com.exemple.maroute.enums.Role;
import jakarta.persistence.*;
import org.jspecify.annotations.Nullable;

import java.util.spi.ToolProvider;

@Entity
@Table(name = "utilisateur")
public class Utilisateur {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 150)
    private String email;

    // un hash BCrypt fait 60 caractères
    @Column(name = "mot_de_passe", nullable = false, length = 100)
    private String motDePasse;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;


    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "conducteur_id", unique = true)
    private Conducteur conducteur;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "passager_id", unique = true)
    private Passager passager;

    public Utilisateur() {
    }

    public Utilisateur(String email, String motDePasse, Role role,
                       Conducteur conducteur, Passager passager) {
        this.email = email;
        this.motDePasse = motDePasse;
        this.role = role;
        this.conducteur = conducteur;
        this.passager = passager;
    }

    public String getEmail() {
        return this.email;
    }

    public Role getRole() {
        return this.role;
    }

    public @Nullable String getMotDePasse() {
        return this.motDePasse;
    }


    public Passager getPassager() {
        return this.passager;
    }

    public Conducteur getConducteur() {
        return this.conducteur;
    }
}