package com.wavepass.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDateTime;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErroRespostaDTO(
        LocalDateTime timestamp,
        Integer status,
        String mensagem,
        String caminho,
        List<CampoErroDTO> erros,
        Long tentarNovamenteEmSegundos
) {
    public ErroRespostaDTO(LocalDateTime timestamp, Integer status, String mensagem,
                          String caminho, List<CampoErroDTO> erros) {
        this(timestamp, status, mensagem, caminho, erros, null);
    }

    public record CampoErroDTO(String campo, String mensagem) {}
}
