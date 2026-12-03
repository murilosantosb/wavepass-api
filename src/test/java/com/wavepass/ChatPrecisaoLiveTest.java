package com.wavepass;

import com.wavepass.model.CategoriaEvento;
import com.wavepass.model.EstadoBrasil;
import com.wavepass.model.Evento;
import com.wavepass.model.SessaoEvento;
import com.wavepass.repository.EventoRepository;
import com.wavepass.service.ChatService;
import com.wavepass.service.EventoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@EnabledIfEnvironmentVariable(named = "WAVEPASS_LIVE_AI_TESTS", matches = "true")
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:chatprecisionlive;DB_CLOSE_DELAY=-1",
        "spring.ai.openai.api-key=${GROQ_API_KEY}",
        "spring.ai.openai.chat.timeout=30s"
})
@Transactional
class ChatPrecisaoLiveTest {
    @Autowired
    private ChatService chatService;

    @Autowired
    private EventoRepository eventoRepository;

    @MockitoSpyBean
    private EventoService eventoService;

    @MockitoBean
    private Clock clock;

    @BeforeEach
    void preparar() {
        when(clock.getZone()).thenReturn(ZoneId.of("America/Sao_Paulo"));
        when(clock.instant()).thenReturn(Instant.parse("2026-12-03T15:00:00Z"));
        eventoRepository.deleteAll();
        eventoRepository.saveAllAndFlush(List.of(
                evento("Numanice", "Itu", "Ludmilla", CategoriaEvento.SHOW),
                evento("Palco Central", "Itu", "Banda Central", CategoriaEvento.SHOW),
                evento("Festival do Interior", "Itupeva", "Banda do Interior", CategoriaEvento.SHOW),
                evento("Cinema na Praça", "Itu", "Estúdio da Praça", CategoriaEvento.FILMES)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"informações sobre numanice", "numanice"})
    void interpretaNomeEConsultaDetalhesNoProvedorReal(String pergunta) {
        String resposta = chatService.responderPergunta(pergunta);
        assertThat(resposta).containsIgnoringCase("Numanice").containsIgnoringCase("Ludmilla")
                .doesNotContain("Palco Central", "Festival do Interior", "Cinema na Praça");
        verify(eventoService, atLeastOnce()).consultarEventos(argThat(filtro ->
                EstadoBrasil.normalizar(filtro.nome()).contains("numanice")));
        verify(eventoService, atLeastOnce()).obterDetalhesEvento(org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.nullable(Integer.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"shows em itu", "Quais shows têm na cidade de Itu?"})
    void interpretaCidadeECategoriaNoProvedorReal(String pergunta) {
        String resposta = chatService.responderPergunta(pergunta);
        assertThat(resposta).containsIgnoringCase("Numanice").containsIgnoringCase("Palco Central")
                .doesNotContain("Festival do Interior", "Cinema na Praça");
        verify(eventoService, atLeastOnce()).consultarEventos(argThat(filtro ->
                "itu".equals(EstadoBrasil.normalizar(filtro.cidade())) && "SHOW".equals(filtro.categoria())));
    }

    private Evento evento(String nome, String cidade, String artista, CategoriaEvento categoria) {
        return Evento.builder().nome(nome).cidade(cidade).estado("SP").artistas(artista)
                .categoria(categoria).genero("Música").local("Praça Central")
                .precoMinimo(new BigDecimal("80.00")).faixaEtaria(16)
                .descricaoCurta("Apresentação cadastrada no WavePass.")
                .descricaoCompleta("Abertura dos portões às 14h.")
                .sessoes(List.of(SessaoEvento.builder().dataHora(LocalDateTime.of(2027, 1, 16, 18, 0)).build()))
                .build();
    }
}
