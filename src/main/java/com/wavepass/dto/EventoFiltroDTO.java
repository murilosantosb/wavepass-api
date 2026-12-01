package com.wavepass.dto;

import java.math.BigDecimal;

public record EventoFiltroDTO(
        String nome,
        String genero,
        String categoria,
        String localizacao,
        BigDecimal precoMin,
        BigDecimal precoMax
){
}
