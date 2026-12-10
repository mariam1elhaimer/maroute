package com.exemple.maroute.dto;

public record ProfilPublicDTO(Long id, String nom, String prenom) {

    public static ProfilPublicDTO of(ConducteurResponseDTO profil) {
        return new ProfilPublicDTO(profil.id(), profil.nom(), profil.prenom());
    }

    public static ProfilPublicDTO of(PassagerResponseDTO profil) {
        return new ProfilPublicDTO(profil.id(), profil.nom(), profil.prenom());
    }
}
