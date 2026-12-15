package com.exemple.maroute.paiement.repository;

import com.exemple.maroute.paiement.entity.Paiement;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PaiementRepository extends JpaRepository<Paiement, Long> {

    boolean existsByReservationId(Long reservationId);

    Page<Paiement> findByPassagerIdOrderByDatePaiementDescIdDesc(Long passagerId, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Paiement p where p.id = :id")
    Optional<Paiement> findByIdForUpdate(@Param("id") Long id);
}
