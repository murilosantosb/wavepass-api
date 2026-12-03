package com.wavepass.dto;

import com.wavepass.model.CategoriaEvento;
import com.wavepass.model.TipoSetor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record EventoDetalhesAiDTO(
        Long id, String nome, String artistas, CategoriaEvento categoria, String genero,
        String local, String cidade, String estado, BigDecimal precoMinimo, int faixaEtaria,
        String descricaoCurta, String descricaoCompleta, List<LocalDateTime> sessoes,
        List<SetorAiDTO> setores, String situacao, int pagina, int tamanho,
        long totalSessoes, long totalSetores, boolean temMaisSessoes, boolean temMaisSetores,
        boolean descricaoTruncada) {
    public record SetorAiDTO(TipoSetor tipo, BigDecimal preco) {
    }
}
