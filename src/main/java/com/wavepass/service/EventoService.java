
package com.wavepass.service;

import com.wavepass.dto.EventoEntradaDTO;
import com.wavepass.dto.EventoFiltroDTO;
import com.wavepass.dto.EventoAiDTO;
import com.wavepass.dto.BuscaEventosAiDTO;
import com.wavepass.dto.EventoConsultaAiDTO;
import com.wavepass.dto.EventoDetalhesAiDTO;
import com.wavepass.exception.RecursoNaoEncontradoException;
import com.wavepass.model.*;
import com.wavepass.repository.EventoRepository;
import com.wavepass.repository.UsuarioRepository;
import com.wavepass.specification.EventoSpecification;
import com.wavepass.specification.EventoAiSpecification;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Comparator;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
@RequiredArgsConstructor
public class EventoService {
    private static final Logger log = LoggerFactory.getLogger(EventoService.class);

    private final EventoRepository eventoRepository;
    private final Clock clock;
    private final UsuarioRepository usuarioRepository;

    @Transactional
    public Evento cadastrar(EventoEntradaDTO dto) {
        Evento evento = new Evento();
        evento.setCriadoPor(getUsuarioLogado());
        preencherDados(evento, dto);

        return eventoRepository.save(evento);
    }

    @Transactional
    public Evento atualizar(Long id, EventoEntradaDTO dto) {
        Evento eventoExistente = buscarPorId(id);
        validarPermissaoSobreEvento(eventoExistente);
        preencherDados(eventoExistente, dto);

        return eventoRepository.save(eventoExistente);
    }

    @Transactional(readOnly = true)
    public Page<Evento> listarTodos(EventoFiltroDTO filtro, Pageable pageable) {
        return eventoRepository.findAll(
                EventoSpecification.comFiltros(filtro), pageable);
    }

    @Transactional(readOnly = true)
    public List<EventoAiDTO> listarProximosEventos() {
        return buscarEventos(null, null, null, null, null, null);
    }

    @Transactional(readOnly = true)
    public List<EventoAiDTO> buscarEventos(
            String categoria,
            LocalDate dataInicial,
            LocalDate dataFinal,
            Boolean nesteFimDeSemana,
            BigDecimal precoMaximo,
            Boolean incluirPrecoMaximo) {
        return buscarEventos(categoria, dataInicial, dataFinal, nesteFimDeSemana,
                precoMaximo, incluirPrecoMaximo, null);
    }

    @Transactional(readOnly = true)
    public List<EventoAiDTO> buscarEventos(
            String categoria,
            LocalDate dataInicial,
            LocalDate dataFinal,
            Boolean nesteFimDeSemana,
            BigDecimal precoMaximo,
            Boolean incluirPrecoMaximo,
            String localizacao) {

        var uf = EstadoBrasil.porNomeOuSigla(localizacao);
        return consultarEventos(new EventoConsultaAiDTO(null, null, categoria,
                uf == null ? localizacao : null, uf == null ? null : uf.name(),
                dataInicial, dataFinal, nesteFimDeSemana, precoMaximo, incluirPrecoMaximo,
                false, 0, 20)).eventos();
    }

    @Transactional(readOnly = true)
    public BuscaEventosAiDTO consultarEventos(EventoConsultaAiDTO filtro) {
        int pagina = filtro.pagina() == null ? 0 : filtro.pagina();
        int tamanho = filtro.tamanho() == null ? 10 : filtro.tamanho();
        if (pagina < 0 || pagina > 10000 || tamanho < 1 || tamanho > 20) {
            throw new IllegalArgumentException("Informe página entre 0 e 10000 e tamanho entre 1 e 20.");
        }
        LocalDateTime agora = LocalDateTime.now(clock);
        var periodo = EventoAiSpecification.periodo(filtro, agora);
        var especificacao = EventoAiSpecification.comFiltros(filtro, periodo);
        var resultado = eventoRepository.findAll(especificacao, PageRequest.of(pagina, tamanho));
        var ids = resultado.getContent().stream().map(Evento::getId).toList();
        var eventosPorId = ids.isEmpty() ? Map.<Long, Evento>of()
                : eventoRepository.findByIdIn(ids).stream()
                        .collect(Collectors.toMap(Evento::getId, evento -> evento));
        var eventos = ids.stream().map(eventosPorId::get).map(evento -> new EventoAiDTO(
                evento.getId(), evento.getNome(), evento.getArtistas(), evento.getCategoria(),
                evento.getSessoes().stream().map(SessaoEvento::getDataHora).filter(periodo::contem)
                        .min(Comparator.naturalOrder()).orElse(null),
                evento.getLocal(), evento.getPrecoMinimo(), evento.getFaixaEtaria(), evento.getCidade(),
                evento.getEstado(), situacao(evento, agora))).toList();
        log.info("Busca de eventos: pagina={} retornados={} total={}", pagina, eventos.size(), resultado.getTotalElements());
        return new BuscaEventosAiDTO(eventos, resultado.getTotalElements(), pagina,
                tamanho, resultado.hasNext(), null);
    }

    @Transactional(readOnly = true)
    public EventoDetalhesAiDTO obterDetalhesEvento(Long id) {
        return obterDetalhesEvento(id, 0);
    }

    @Transactional(readOnly = true)
    public EventoDetalhesAiDTO obterDetalhesEvento(Long id, Integer paginaSolicitada) {
        if (id == null || id <= 0) throw new IllegalArgumentException("Informe um ID de evento positivo retornado pela busca.");
        int pagina = paginaSolicitada == null ? 0 : paginaSolicitada;
        if (pagina < 0 || pagina > 10000) throw new IllegalArgumentException("Informe uma página entre 0 e 10000.");
        int tamanho = 20;
        Evento evento = buscarPorId(id);
        return new EventoDetalhesAiDTO(evento.getId(), evento.getNome(), evento.getArtistas(),
                evento.getCategoria(), evento.getGenero(), evento.getLocal(), evento.getCidade(), evento.getEstado(),
                evento.getPrecoMinimo(), evento.getFaixaEtaria(), limitarDescricao(evento.getDescricaoCurta()),
                limitarDescricao(evento.getDescricaoCompleta()),
                evento.getSessoes().stream().map(SessaoEvento::getDataHora).sorted()
                        .skip((long) pagina * tamanho).limit(tamanho).toList(),
                evento.getSetores().stream().sorted(Comparator.comparing(Setor::getId))
                        .skip((long) pagina * tamanho).limit(tamanho)
                        .map(setor -> new EventoDetalhesAiDTO.SetorAiDTO(setor.getTipo(), setor.getPreco())).toList(),
                situacao(evento, LocalDateTime.now(clock)), pagina, tamanho, evento.getSessoes().size(), evento.getSetores().size(),
                (long) (pagina + 1) * tamanho < evento.getSessoes().size(),
                (long) (pagina + 1) * tamanho < evento.getSetores().size(),
                descricaoLonga(evento.getDescricaoCurta()) || descricaoLonga(evento.getDescricaoCompleta()));
    }

    private boolean descricaoLonga(String descricao) {
        return descricao != null && descricao.length() > 4000;
    }

    private String limitarDescricao(String descricao) {
        return descricaoLonga(descricao) ? descricao.substring(0, 4000) : descricao;
    }

    private String situacao(Evento evento, LocalDateTime agora) {
        if (evento.getSessoes().isEmpty()) return "SEM_SESSOES";
        return evento.getSessoes().stream().anyMatch(sessao -> !sessao.getDataHora().isBefore(agora))
                ? "FUTURO" : "ENCERRADO";
    }
    @Transactional(readOnly = true)
    public Page<Evento> listarMeusEventos(Pageable pageable) {
        Usuario usuarioLogado = getUsuarioLogado();

        return eventoRepository.findByCriadoPorId(
                usuarioLogado.getId(), pageable);
    }

    @Transactional(readOnly = true)
    public Evento buscarPorId(Long id) {
        return eventoRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Evento não encontrado com o ID: " + id));
    }

    @Transactional
    public void deletar(Long id) {
        Evento evento = buscarPorId(id);
        validarPermissaoSobreEvento(evento);
        eventoRepository.delete(evento);
    }

    private void preencherDados(Evento evento, EventoEntradaDTO dto) {
        evento.setNome(dto.nome());
        evento.setArtistas(dto.artistas());
        evento.setGenero(dto.genero());
        evento.setCategoria(dto.categoria());
        evento.setFaixaEtaria(dto.faixaEtaria());
        evento.setLocal(dto.local());
        evento.setCidade(dto.cidade());
        evento.setEstado(dto.estado());
        evento.setPrecoMinimo(dto.precoMinimo());
        evento.setCorTema(dto.corTema());
        evento.setImagemBanner(dto.imagemBanner());
        evento.setImagemCard(dto.imagemCard());
        evento.setDescricaoCurta(dto.descricaoCurta());
        evento.setDescricaoCompleta(dto.descricaoCompleta());

        evento.getSetores().clear();

        if (dto.setores() != null) {
            dto.setores().forEach(setorEntradaDTO -> {
                Setor setor = new Setor();
                setor.setTipo(setorEntradaDTO.tipo());
                setor.setPreco(setorEntradaDTO.preco());
                setor.setEvento(evento);
                evento.getSetores().add(setor);
            });
        }

        evento.getSessoes().clear();

        if (dto.datas() != null) {
            dto.datas().forEach(dataHora -> {
                SessaoEvento sessao = SessaoEvento.builder()
                        .dataHora(dataHora)
                        .build();

                evento.getSessoes().add(sessao);
            });
        }
    }

    private void validarPermissaoSobreEvento(Evento evento) {
        Usuario usuarioLogado = getUsuarioLogado();

        if (usuarioLogado.getPerfil() == PerfilUsuario.ADMIN) {
            boolean eDono = evento.getCriadoPor() != null
                    && evento.getCriadoPor().getId().equals(usuarioLogado.getId());

            if (!eDono) {
                throw new AccessDeniedException(
                        "Você só pode alterar ou excluir seus eventos cadastrados.");
            }
        }
    }

    private Usuario getUsuarioLogado() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();

        if (auth == null || !auth.isAuthenticated()
                || "anonymousUser".equals(auth.getPrincipal())) {
            throw new AccessDeniedException("Usuário não autenticado.");
        }

        if (auth.getPrincipal() instanceof Usuario usuario) {
            return usuario;
        }

        return usuarioRepository.findUsuarioByEmail(auth.getName())
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Usuário logado não encontrado."));
    }
}
