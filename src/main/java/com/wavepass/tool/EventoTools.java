package com.wavepass.tool;

import com.wavepass.dto.BuscaEventosAiDTO;
import com.wavepass.dto.EventoAiDTO;
import com.wavepass.dto.EventoConsultaAiDTO;
import com.wavepass.dto.EventoDetalhesAiDTO;
import com.wavepass.exception.RecursoNaoEncontradoException;
import com.wavepass.service.EventoService;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Component
public class EventoTools {
    private final EventoService eventoService;

    public EventoTools(EventoService eventoService) {
        this.eventoService = eventoService;
    }

    @Tool(description = "Lista a primeira página dos próximos eventos, sem filtros. Retorna total, eventos e temMais. "
            + "Para nomes, artistas, localização, outros filtros ou páginas seguintes, use buscarEventos.")
    public BuscaEventosAiDTO listarProximosEventos() {
        return buscarEventos(null, null, null, null, null, null, null, null, null, null, null, null, null);
    }

    @Tool(description = "Pesquisa eventos no banco combinando TODOS os critérios solicitados. "
            + "Use nomes de eventos (ex.: Numanice), artistas e cidades como filtros, nunca filtre a lista mentalmente. "
            + "Retorna eventos, total exato, página e temMais. Uma página não representa todos os resultados. "
            + "Por padrão busca somente eventos futuros. Para informações sobre um evento pelo nome, "
            + "use incluirEncerrados=true e depois obterDetalhesEvento com o ID retornado. "
            + "Se erro estiver preenchido, corrija os parâmetros; isso NÃO significa ausência de eventos.")
    public BuscaEventosAiDTO buscarEventos(
            @ToolParam(required = false, description = "Trecho do NOME do evento, sem frases como informações sobre. Ex.: numanice.") String nome,
            @ToolParam(required = false, description = "Nome ou trecho do nome do artista solicitado.") String artista,
            @ToolParam(required = false, description = "SHOW, FILMES, TEATRO, FESTA, EXPOSICAO, ESPORTES, GASTRONOMIA, GAMES ou OUTROS.") String categoria,
            @ToolParam(required = false, description = "Nome completo da CIDADE. Itu corresponde somente a Itu, não Itupeva. Não envie estado neste campo.") String cidade,
            @ToolParam(required = false, description = "Sigla ou nome do ESTADO brasileiro. Não preencha se somente a cidade foi solicitada.") String estado,
            @ToolParam(required = false, description = "Data inicial inclusiva AAAA-MM-DD em America/Sao_Paulo.") LocalDate dataInicial,
            @ToolParam(required = false, description = "Data final inclusiva AAAA-MM-DD em America/Sao_Paulo.") LocalDate dataFinal,
            @ToolParam(required = false, description = "true para sábado e domingo da semana atual, apenas sessões ainda futuras.") Boolean nesteFimDeSemana,
            @ToolParam(required = false, description = "Preço mínimo cadastrado máximo em reais. Gratuitos: 0 com incluirPrecoMaximo=true.") BigDecimal precoMaximo,
            @ToolParam(required = false, description = "true para até; false ou omitido para menos de.") Boolean incluirPrecoMaximo,
            @ToolParam(required = false, description = "true para consultar também eventos passados e sem sessões. Use para informações pelo nome ou períodos passados explícitos; não para recomendações futuras.") Boolean incluirEncerrados,
            @ToolParam(required = false, description = "Página a partir de 0. Mantenha os mesmos filtros nas páginas seguintes.") Integer pagina,
            @ToolParam(required = false, description = "Eventos por página: 1 a 20, padrão 10.") Integer tamanho) {
        try {
            return eventoService.consultarEventos(new EventoConsultaAiDTO(nome, artista, categoria, cidade, estado,
                    dataInicial, dataFinal, nesteFimDeSemana, precoMaximo, incluirPrecoMaximo, incluirEncerrados, pagina, tamanho));
        } catch (IllegalArgumentException exception) {
            return BuscaEventosAiDTO.invalida(exception.getMessage());
        }
    }

    public record DetalhesResultado(EventoDetalhesAiDTO evento, String erro) {
    }

    @Tool(description = "Obtém detalhes atuais de um evento pelo ID retornado pela pesquisa: descrições, gênero, "
            + "sessões, setores e preços, cidade e estado, além da situação FUTURO, ENCERRADO ou SEM_SESSOES. "
            + "Não invente IDs. Se vários eventos tiverem o mesmo nome, peça qual edição antes de escolher. "
            + "Eventos encerrados não são recomendações futuras. Campos ausentes não podem ser deduzidos.")
    public DetalhesResultado obterDetalhesEvento(
            @ToolParam(description = "ID do evento retornado pela busca.") Long id,
            @ToolParam(required = false, description = "Página de sessões e setores, a partir de 0, 20 por página. Consulte as seguintes se temMaisSessoes ou temMaisSetores.") Integer pagina,
            ToolContext contexto) {
        if (contexto != null && contexto.getContext().get("eventosConsultados") instanceof java.util.Set<?> ids
                && !ids.contains(id)) {
            return new DetalhesResultado(null, "Pesquise o evento e use um ID retornado nesta consulta antes de obter detalhes.");
        }
        try {
            return new DetalhesResultado(eventoService.obterDetalhesEvento(id, pagina), null);
        } catch (IllegalArgumentException | RecursoNaoEncontradoException exception) {
            return new DetalhesResultado(null, exception.getMessage());
        }
    }

    public DetalhesResultado obterDetalhesEvento(Long id, Integer pagina) {
        return obterDetalhesEvento(id, pagina, null);
    }

    public List<EventoAiDTO> buscarEventos(String categoria, LocalDate dataInicial, LocalDate dataFinal,
                                          Boolean nesteFimDeSemana, BigDecimal precoMaximo,
                                          Boolean incluirPrecoMaximo, String localizacao) {
        return eventoService.buscarEventos(categoria, dataInicial, dataFinal, nesteFimDeSemana,
                precoMaximo, incluirPrecoMaximo, localizacao);
    }

    public List<EventoAiDTO> buscarEventos(String categoria, LocalDate dataInicial, LocalDate dataFinal,
                                          Boolean nesteFimDeSemana, BigDecimal precoMaximo, Boolean incluirPrecoMaximo) {
        return buscarEventos(categoria, dataInicial, dataFinal, nesteFimDeSemana, precoMaximo, incluirPrecoMaximo, null);
    }
}
