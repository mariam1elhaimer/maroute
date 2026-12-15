package com.exemple.maroute.paiement.mapper;

import com.exemple.maroute.paiement.dto.PaiementResponseDTO;
import com.exemple.maroute.paiement.entity.Paiement;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface PaiementMapper {

    PaiementResponseDTO toResponseDTO(Paiement paiement);
}
