package com.wavepass.specification;

import com.wavepass.dto.EventoConsultaAiDTO;
import com.wavepass.model.CategoriaEvento;
import com.wavepass.model.Evento;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Objects;
import java.util.stream.Stream;

public class EventoAiSpecification {
    public record Periodo(LocalDateTime inicio, LocalDateTime fim, boolean exigeSessao) {
        public boolean contem(LocalDateTime data) {
            return (inicio == null || !data.isBefore(inicio)) && (fim == null || data.isBefore(fim));
        }
    }

    public static Periodo periodo(EventoConsultaAiDTO filtro, LocalDateTime agora) {
        if (filtro.dataInicial() != null && filtro.dataFinal() != null
                && filtro.dataInicial().isAfter(filtro.dataFinal())) {
            throw new IllegalArgumentException("A data inicial não pode ser posterior à data final.");
        }
        LocalDateTime inicio = Boolean.TRUE.equals(filtro.incluirEncerrados()) ? null : agora;
        if (filtro.dataInicial() != null && (inicio == null || filtro.dataInicial().atStartOfDay().isAfter(inicio))) {
            inicio = filtro.dataInicial().atStartOfDay();
        }
        LocalDateTime fim = filtro.dataFinal() == null ? null : filtro.dataFinal().plusDays(1).atStartOfDay();
        if (Boolean.TRUE.equals(filtro.nesteFimDeSemana())) {
            LocalDateTime sabado = agora.toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    .plusDays(5).atStartOfDay();
            if (inicio == null || agora.isAfter(inicio)) inicio = agora;
            if (sabado.isAfter(inicio)) inicio = sabado;
            if (fim == null || sabado.plusDays(2).isBefore(fim)) fim = sabado.plusDays(2);
        }
        return new Periodo(inicio, fim, inicio != null || fim != null);
    }

    public static Specification<Evento> comFiltros(EventoConsultaAiDTO filtro, Periodo periodo) {
        CategoriaEvento categoria;
        try {
            categoria = filtro.categoria() == null || filtro.categoria().isBlank()
                    ? null : CategoriaEvento.porDescricao(filtro.categoria());
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Categoria inválida. Use SHOW, FILMES, TEATRO, FESTA, EXPOSICAO, ESPORTES, GASTRONOMIA, GAMES ou OUTROS.");
        }
        if (filtro.precoMaximo() != null && filtro.precoMaximo().signum() < 0) {
            throw new IllegalArgumentException("O preço máximo não pode ser negativo.");
        }
        Specification<Evento> base = (root, query, cb) -> {
            var criterios = new ArrayList<Predicate>();
            var dataSessao = query.subquery(LocalDateTime.class);
            var sessoes = dataSessao.correlate(root).join("sessoes");
            var datas = new ArrayList<Predicate>();
            if (periodo.inicio() != null) datas.add(cb.greaterThanOrEqualTo(sessoes.get("dataHora"), periodo.inicio()));
            if (periodo.fim() != null) datas.add(cb.lessThan(sessoes.get("dataHora"), periodo.fim()));
            dataSessao.select(cb.least(sessoes.<LocalDateTime>get("dataHora")))
                    .where(datas.toArray(Predicate[]::new));
            if (periodo.exigeSessao()) criterios.add(cb.isNotNull(dataSessao));
            if (categoria != null) criterios.add(cb.equal(root.get("categoria"), categoria));
            if (filtro.precoMaximo() != null) {
                criterios.add(Boolean.TRUE.equals(filtro.incluirPrecoMaximo())
                        ? cb.lessThanOrEqualTo(root.get("precoMinimo"), filtro.precoMaximo())
                        : cb.lessThan(root.get("precoMinimo"), filtro.precoMaximo()));
            }
            if (query.getResultType() != Long.class && query.getResultType() != long.class) {
                query.orderBy(cb.asc(cb.<Integer>selectCase().when(cb.isNull(dataSessao), 1).otherwise(0)),
                        cb.asc(dataSessao), cb.asc(root.get("id")));
            }
            return cb.and(criterios.toArray(Predicate[]::new));
        };
        return Stream.of(EventoSpecification.comNome(filtro.nome()),
                        EventoSpecification.comArtista(filtro.artista()), EventoSpecification.naCidade(filtro.cidade()),
                        EventoSpecification.noEstado(filtro.estado()))
                .filter(Objects::nonNull).reduce(base, Specification::and);
    }
}
