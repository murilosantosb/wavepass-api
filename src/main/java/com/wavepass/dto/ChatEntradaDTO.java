package com.wavepass.dto;

import jakarta.validation.Valid;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ChatEntradaDTO(
        @NotBlank(message = "A pergunta é obrigatória")
        @Size(max = 1000, message = "A pergunta deve ter no máximo 1000 caracteres")
        String pergunta,

        @Size(max = 20, message = "O histórico deve ter no máximo 20 mensagens")
        List<@NotNull @Valid ChatMensagemDTO> historico,

        @Positive(message = "O ID do chat deve ser positivo")
        Long chatId
) {
    public ChatEntradaDTO {
        historico = historico == null ? List.of() : historico;
    }

    public ChatEntradaDTO(String pergunta, List<ChatMensagemDTO> historico) {
        this(pergunta, historico, null);
    }

    @AssertTrue(message = "O histórico deve ter no máximo 40000 caracteres")
    @JsonIgnore
    @Schema(hidden = true)
    public boolean isHistoricoDentroDoLimite() {
        return historico.stream()
                .filter(mensagem -> mensagem != null && mensagem.conteudo() != null)
                .mapToLong(mensagem -> mensagem.conteudo().length())
                .sum() <= 40000;
    }
}
