package com.wavepass.tool;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

@Component
public class OrientacaoTools {
    public enum Assunto { FUNCIONALIDADES, SAUDACAO, FORA_DO_ESCOPO }

    @Tool(description = "Consulta orientações oficiais para saudação, funcionalidades do WavePass ou recusa de assuntos externos. "
            + "NUNCA use para perguntas sobre eventos, nomes próprios, artistas, cidades, datas, preços, "
            + "comparações ou referências a eventos no histórico: nesses casos use buscarEventos ou obterDetalhesEvento. "
            + "Um nome de evento desconhecido deve ser pesquisado, nunca classificado como fora do escopo.")
    public String consultarOrientacoesWavePass(@ToolParam(description = "FUNCIONALIDADES, SAUDACAO ou FORA_DO_ESCOPO.") Assunto assunto) {
        return switch (assunto) {
            case SAUDACAO -> "Olá! Posso ajudar você a encontrar eventos e consultar informações do WavePass.";
            case FORA_DO_ESCOPO -> "Posso ajudar você com informações sobre eventos e funcionalidades disponíveis no WavePass. Não consigo responder a esse tipo de pergunta.";
            case FUNCIONALIDADES -> "O WavePass permite cadastro, login com e-mail e senha, pesquisa de eventos e consulta de detalhes. "
                    + "A pesquisa aceita nome, artista, cidade, estado, categoria, período e preço mínimo cadastrado. "
                    + "Detalhes podem incluir descrições, gênero, sessões, setores e preços. O histórico recente é recuperado pelo chatId do usuário. "
                    + "Não há orientação documentada sobre compra, pagamentos, cancelamento ou reembolso. Para esses assuntos, informe que não há informações suficientes.";
        };
    }
}
