package com.wavepass.dto;

import java.util.List;

public record BuscaEventosAiDTO(List<EventoAiDTO> eventos, long total, int pagina,
                                int tamanho, boolean temMais, String erro) {
    public static BuscaEventosAiDTO invalida(String erro) {
        return new BuscaEventosAiDTO(List.of(), 0, 0, 0, false, erro);
    }
}
