package com.exemple.maroute.repository;

import com.exemple.maroute.entity.Utilisateur;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UtilisateurRepository extends JpaRepository<Utilisateur, Long> {

    @EntityGraph(attributePaths = {"conducteur", "passager"})
    Optional<Utilisateur> findWithProfilesById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Utilisateur u where u.id = :id")
    Optional<Utilisateur> findByIdForUpdate(@Param("id") Long id);

    Optional<Utilisateur> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    @Query("""
            select u from Utilisateur u
            left join fetch u.conducteur
            left join fetch u.passager
            where lower(u.email) = lower(:email)
            """)
    Optional<Utilisateur> findByEmailIgnoreCaseWithProfiles(@Param("email") String email);
}
