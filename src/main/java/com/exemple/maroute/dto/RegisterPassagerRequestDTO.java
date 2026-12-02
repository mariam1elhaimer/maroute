package com.exemple.maroute.dto;

public record RegisterPassagerRequestDTO(

) {
    @Override
    public String toString() {
        return "RegisterPassagerRequestDTO[email=" + email + ", motDePasse=***]";
    }
}