package com.wavepass.service;

import com.wavepass.exception.AssistenteIndisponivelException;
import com.wavepass.tool.EventoTools;
import com.wavepass.tool.OrientacaoTools;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import tools.jackson.databind.json.JsonMapper;

@Service
public class ChatConsultaExecutor {
    private static final Logger log = LoggerFactory.getLogger(ChatConsultaExecutor.class);
    private static final int MAX_RODADAS = 6;
    private static final int MAX_FERRAMENTAS = 10;
    private final ChatModel chatModel;
    private final SystemMessage instrucoes;
    private final List<ToolCallback> callbacks;
    private final ToolCallingManager toolCallingManager = ToolCallingManager.builder().build();
    private final JsonMapper json = JsonMapper.builder().build();
    private final int tokensConsulta;
    private final int tokensResposta;

    public ChatConsultaExecutor(ChatModel chatModel, SystemMessage instrucoes,
                                EventoTools eventoTools, OrientacaoTools orientacaoTools,
                                @Value("${wavepass.chat.max-tokens-consulta:512}") int tokensConsulta,
                                @Value("${wavepass.chat.max-tokens-resposta:1200}") int tokensResposta) {
        if (tokensConsulta < 128 || tokensResposta < 128) {
            throw new IllegalArgumentException("Os limites de saída do assistente devem ser de pelo menos 128 tokens.");
        }
        this.chatModel = chatModel;
        this.instrucoes = instrucoes;
        this.callbacks = List.of(ToolCallbacks.from(eventoTools, orientacaoTools));
        this.tokensConsulta = tokensConsulta;
        this.tokensResposta = tokensResposta;
    }

    public String responder(List<Message> entrada) {
        String consultaId = UUID.randomUUID().toString();
        List<Message> mensagens = new ArrayList<>();
        mensagens.add(instrucoes);
        mensagens.addAll(entrada);
        int ferramentas = 0;
        boolean fonteValida = false;
        Set<Long> eventosConsultados = new HashSet<>();
        for (int rodada = 0; rodada < MAX_RODADAS; rodada++) {
            var builder = chatModel.getOptions() instanceof OpenAiChatOptions padrao
                    ? padrao.mutate() : OpenAiChatOptions.builder();
            int limiteSaida = fonteValida ? tokensResposta : tokensConsulta;
            if (chatModel.getOptions() instanceof OpenAiChatOptions padrao && padrao.getMaxCompletionTokens() != null) {
                limiteSaida = Math.min(limiteSaida, padrao.getMaxCompletionTokens());
            }
            var options = builder.toolCallbacks(callbacks).toolContext(Map.of("eventosConsultados", eventosConsultados))
                    .toolChoice(fonteValida ? "auto" : "required")
                    .maxCompletionTokens(limiteSaida)
                    .parallelToolCalls(false).replayReasoningContent(false).reasoningEffort("low").build();
            long inicio = System.nanoTime();
            ChatResponse resposta;
            try {
                resposta = chatModel.call(new Prompt(mensagens, options));
            } catch (RuntimeException exception) {
                log.warn("consulta={} etapa=modelo falha={}", consultaId, exception.getClass().getSimpleName());
                throw exception;
            }
            log.info("consulta={} rodada={} duracaoMs={}", consultaId, rodada,
                    (System.nanoTime() - inicio) / 1_000_000);
            if (resposta == null || resposta.getResult() == null) throw new AssistenteIndisponivelException();
            var uso = resposta.getMetadata().getUsage();
            log.info("consulta={} tokensEntrada={} tokensSaida={} limiteSaida={}", consultaId,
                    uso.getPromptTokens(), uso.getCompletionTokens(), limiteSaida);
            var mensagem = resposta.getResult().getOutput();
            if ("length".equalsIgnoreCase(resposta.getResult().getMetadata().getFinishReason())) {
                mensagens.add(new SystemMessage("A resposta excedeu o limite. Responda de forma mais curta, "
                        + "usando os dados já consultados e informando se a listagem é parcial. "
                        + "Se for uma chamada de ferramenta, envie somente os parâmetros necessários."));
                continue;
            }
            if (!mensagem.hasToolCalls()) {
                if (fonteValida && mensagem.getText() != null && !mensagem.getText().isBlank()) {
                    return mensagem.getText();
                }
                mensagens.add(new SystemMessage("Você precisa consultar uma ferramenta antes de responder. "
                        + "Para qualquer nome de evento ou cidade, use buscarEventos com os filtros específicos. "
                        + "Para saudação, funcionalidades ou assunto externo use consultarOrientacoesWavePass."));
                continue;
            }
            ferramentas += mensagem.getToolCalls().size();
            if (ferramentas > MAX_FERRAMENTAS) throw new AssistenteIndisponivelException();
            for (var chamada : mensagem.getToolCalls()) {
                log.info("consulta={} ferramenta={} chamada={}", consultaId, chamada.name(), chamada.id());
                log.debug("consulta={} ferramenta={} argumentos={}", consultaId, chamada.name(),
                        chamada.arguments().replaceAll("[\\r\\n\\t]", " "));
            }
            long inicioFerramentas = System.nanoTime();
            var execucao = toolCallingManager.executeToolCalls(new Prompt(mensagens, options), resposta);
            mensagens = new ArrayList<>(execucao.conversationHistory());
            if (mensagens.getLast() instanceof ToolResponseMessage resultados) {
                for (var resultado : resultados.getResponses()) {
                    var dados = json.readTree(resultado.responseData());
                    fonteValida = !dados.hasNonNull("erro");
                    if (fonteValida && dados.has("eventos")) {
                        for (var evento : dados.path("eventos")) eventosConsultados.add(evento.path("id").asLong());
                    }
                    log.info("consulta={} ferramenta={} sucesso={} total={}", consultaId,
                            resultado.name(), fonteValida, dados.path("total").asText("-"));
                }
            }
            log.info("consulta={} ferramentasExecutadas={} duracaoMs={}", consultaId,
                    mensagem.getToolCalls().size(), (System.nanoTime() - inicioFerramentas) / 1_000_000);
        }
        log.warn("consulta={} limiteDeConsultasAtingido=true", consultaId);
        throw new AssistenteIndisponivelException();
    }
}
