package com.wavepass.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record EventoConsultaAiDTO(
        String nome, String artista, String categoria, String cidade, String estado,
        LocalDate dataInicial, LocalDate dataFinal, Boolean nesteFimDeSemana,
        BigDecimal precoMaximo, Boolean incluirPrecoMaximo, Boolean incluirEncerrados,
        Integer pagina, Integer tamanho) {
}
