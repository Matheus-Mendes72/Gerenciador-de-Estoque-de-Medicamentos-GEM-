package com.gem.service;

import java.time.LocalDate;
import java.util.List;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gem.model.Estoque;
import com.gem.reps.EstoqueRepository;

/**
 * Serviço responsável por identificar lotes de medicamentos com alertas de validade:
 * 1. Lotes que vencem exatamente em 60 dias a partir da data de referência.
 * 2. Lotes no mês atual de vencimento (mesmo mês e mesmo ano da data de referência).
 * 3. Lotes já vencidos (data de validade anterior à data de referência).
 *
 * A verificação é realizada automaticamente uma vez ao dia (meia-noite),
 * usando @Scheduled do Spring Boot.
 */
@Service
public class AlertaVencimentoService {

    static final int DIAS_ALERTA = 60;

    private final EstoqueRepository estoqueRepository;

    public AlertaVencimentoService(EstoqueRepository estoqueRepository) {
        this.estoqueRepository = estoqueRepository;
    }

    /**
     * Retorna os lotes cuja data de validade é exatamente hoje + 60 dias.
     * Lotes vencidos, lotes sem data de validade ou com vencimento em outro
     * prazo não são incluídos.
     *
     * @param dataReferencia data base para o cálculo (normalmente LocalDate.now())
     */
    @Transactional(readOnly = true)
    public List<Estoque> buscarLotesProximosDoVencimento(LocalDate dataReferencia) {
        if (dataReferencia == null) {
            throw new IllegalArgumentException("Data de referência não pode ser nula.");
        }
        LocalDate dataAlvo = dataReferencia.plusDays(DIAS_ALERTA);
        return estoqueRepository.findByDataValidade(dataAlvo);
    }

    /**
     * Conveniência: usa a data atual como referência para o alerta de 60 dias.
     */
    @Transactional(readOnly = true)
    public List<Estoque> buscarLotesProximosDoVencimento() {
        return buscarLotesProximosDoVencimento(LocalDate.now());
    }

    /**
     * Retorna os lotes cuja data de validade pertence ao mesmo mês e ano da data de referência.
     * Exemplo: para data de referência 28/11/2026, retorna lotes com vencimento entre
     * 01/11/2026 e 30/11/2026 (inclusive).
     *
     * Medicamentos com vencimento em anos anteriores ou meses subsequentes não são incluídos.
     *
     * @param dataReferencia data base para extração do mês/ano
     */
    @Transactional(readOnly = true)
    public List<Estoque> buscarLotesVencimentoNoMes(LocalDate dataReferencia) {
        if (dataReferencia == null) {
            throw new IllegalArgumentException("Data de referência não pode ser nula.");
        }
        LocalDate inicioMes = dataReferencia.withDayOfMonth(1);
        LocalDate fimMes = dataReferencia.withDayOfMonth(dataReferencia.lengthOfMonth());
        return estoqueRepository.findByDataValidadeBetween(inicioMes, fimMes);
    }

    /**
     * Conveniência: usa a data atual como referência para lotes no mês de vencimento.
     */
    @Transactional(readOnly = true)
    public List<Estoque> buscarLotesVencimentoNoMes() {
        return buscarLotesVencimentoNoMes(LocalDate.now());
    }

    /**
     * Retorna os lotes ativos com saldo cuja data de validade já passou
     * (estritamente anterior à data de referência).
     *
     * @param dataReferencia data base para comparação (normalmente LocalDate.now())
     */
    @Transactional(readOnly = true)
    public List<Estoque> buscarLotesVencidos(LocalDate dataReferencia) {
        if (dataReferencia == null) {
            throw new IllegalArgumentException("Data de referência não pode ser nula.");
        }
        return estoqueRepository.findVencidos(dataReferencia);
    }

    /**
     * Conveniência: usa a data atual como referência para lotes já vencidos.
     */
    @Transactional(readOnly = true)
    public List<Estoque> buscarLotesVencidos() {
        return buscarLotesVencidos(LocalDate.now());
    }

    /**
     * Indica se o lote informado já está vencido em relação à data de referência.
     */
    public boolean estaVencido(Estoque estoque, LocalDate dataReferencia) {
        if (dataReferencia == null) {
            throw new IllegalArgumentException("Data de referência não pode ser nula.");
        }
        return estoque != null && estoque.isVencido(dataReferencia);
    }

    /**
     * Conveniência: verifica se o lote está vencido na data atual.
     */
    public boolean estaVencido(Estoque estoque) {
        return estaVencido(estoque, LocalDate.now());
    }

    /**
     * Verificação diária agendada (executa todo dia à meia-noite).
     * Em uma arquitetura desktop, este método garante que os alertas
     * sejam renovados automaticamente caso a aplicação permaneça aberta por
     * vários dias consecutivos.
     */
    @Scheduled(cron = "0 0 0 * * *")
    public void verificarVencimentosDiariamente() {
        buscarLotesVencidos();
        buscarLotesVencimentoNoMes();
        buscarLotesProximosDoVencimento();
    }
}
