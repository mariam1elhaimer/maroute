package com.exemple.maroute.paiement.service;

import com.exemple.maroute.paiement.dto.PaiementRequestDTO;
import com.exemple.maroute.paiement.dto.PaiementResponseDTO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

// Le passagerId fourni par l'appelant doit provenir du profil authentifié.
public interface PaiementService {

    PaiementResponseDTO payer(@NotNull @Valid PaiementRequestDTO request, Long passagerId);

    PaiementResponseDTO consulterPaiement(Long id, Long passagerId);

    Page<PaiementResponseDTO> consulterMesPaiements(Long passagerId, Pageable pageable);

    PaiementResponseDTO rembourser(Long id, Long passagerId);
}
