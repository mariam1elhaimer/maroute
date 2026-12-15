package com.exemple.maroute.paiement.service.impl;

import com.exemple.maroute.dto.ReservationPourPaiementDTO;
import com.exemple.maroute.enums.StatutReservation;
import com.exemple.maroute.exception.BusinessException;
import com.exemple.maroute.exception.ForbiddenException;
import com.exemple.maroute.exception.InvalidRequestException;
import com.exemple.maroute.exception.ResourceNotFoundException;
import com.exemple.maroute.paiement.dto.PaiementRequestDTO;
import com.exemple.maroute.paiement.dto.PaiementResponseDTO;
import com.exemple.maroute.paiement.entity.ModePaiement;
import com.exemple.maroute.paiement.entity.Paiement;
import com.exemple.maroute.paiement.entity.StatutPaiement;
import com.exemple.maroute.paiement.mapper.PaiementMapper;
import com.exemple.maroute.paiement.repository.PaiementRepository;
import com.exemple.maroute.paiement.service.PaiementService;
import com.exemple.maroute.service.ReservationService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.time.LocalDateTime;

@Service
@Validated
@Transactional
public class PaiementServiceImpl implements PaiementService {

    private final PaiementRepository paiementRepository;
    private final ReservationService reservationService;
    private final PaiementMapper paiementMapper;

    public PaiementServiceImpl(PaiementRepository paiementRepository,
                               ReservationService reservationService,
                               PaiementMapper paiementMapper) {
        this.paiementRepository = paiementRepository;
        this.reservationService = reservationService;
        this.paiementMapper = paiementMapper;
    }

    @Override
    public PaiementResponseDTO payer(PaiementRequestDTO request, Long passagerId) {
        Long reservationId = request.reservationId();
        ReservationPourPaiementDTO reservation = reservationService.consulterPourPaiement(reservationId);
        verifierProprietaire(reservation.passagerId(), passagerId, "cette réservation");

        if (reservation.statut() != StatutReservation.CONFIRMEE) {
            throw new BusinessException("seule une réservation confirmée peut être payée");
        }
        if (paiementRepository.existsByReservationId(reservationId)) {
            throw new BusinessException("cette réservation a déjà été payée");
        }

        Paiement paiement = new Paiement(reservationId, passagerId, reservation.montantTotal(),
                request.mode(), StatutPaiement.PAYE, derniersChiffresCarte(request), LocalDateTime.now());
        return paiementMapper.toResponseDTO(paiementRepository.save(paiement));
    }

    @Override
    @Transactional(readOnly = true)
    public PaiementResponseDTO consulterPaiement(Long id, Long passagerId) {
        Paiement paiement = paiementRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("paiement introuvable avec l'id " + id));
        verifierProprietaire(paiement.getPassagerId(), passagerId, "ce paiement");
        return paiementMapper.toResponseDTO(paiement);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PaiementResponseDTO> consulterMesPaiements(Long passagerId, Pageable pageable) {
        return paiementRepository.findByPassagerIdOrderByDatePaiementDescIdDesc(passagerId, pageable)
                .map(paiementMapper::toResponseDTO);
    }

    @Override
    public PaiementResponseDTO rembourser(Long id, Long passagerId) {
        Paiement paiement = paiementRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("paiement introuvable avec l'id " + id));
        verifierProprietaire(paiement.getPassagerId(), passagerId, "ce paiement");

        if (paiement.getStatut() != StatutPaiement.PAYE) {
            throw new BusinessException("seul un paiement payé peut être remboursé");
        }
        ReservationPourPaiementDTO reservation = reservationService.consulterPourPaiement(paiement.getReservationId());
        if (reservation.statut() != StatutReservation.ANNULEE) {
            throw new BusinessException("seul le paiement d'une réservation annulée peut être remboursé");
        }

        paiement.setStatut(StatutPaiement.REMBOURSE);
        paiement.setDateRemboursement(LocalDateTime.now());
        return paiementMapper.toResponseDTO(paiement);
    }

    private void verifierProprietaire(Long proprietaireId, Long passagerId, String ressource) {
        if (!proprietaireId.equals(passagerId)) {
            throw new ForbiddenException(ressource + " appartient à un autre passager");
        }
    }

    private String derniersChiffresCarte(PaiementRequestDTO request) {
        String numero = request.numeroCarte();
        if (request.mode() != ModePaiement.CARTE || numero == null || numero.isBlank()) {
            return null;
        }

        String chiffres = numero.replaceAll("[ -]", "");
        if (chiffres.length() < 4) {
            throw new InvalidRequestException("le numéro de carte doit contenir au moins quatre chiffres");
        }
        return chiffres.substring(chiffres.length() - 4);
    }
}
