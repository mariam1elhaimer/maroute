package com.exemple.maroute.service;

import com.exemple.maroute.dto.ConducteurResponseDTO;
import com.exemple.maroute.dto.PassagerResponseDTO;

public interface AuthService {
    ConducteurResponseDTO inscrireConducteur(RegisterConducteurRequestDTO request);
    PassagerResponseDTO inscrirePassager(RegisterPassagerRequestDTO request);
}
