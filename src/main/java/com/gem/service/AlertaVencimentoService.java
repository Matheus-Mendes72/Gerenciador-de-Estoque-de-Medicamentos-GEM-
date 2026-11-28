package com.gem.service;

import java.time.LocalDate;
import java.util.List;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gem.model.Estoque;
import com.gem.reps.EstoqueRepository;

/**
 * Serviço responsável por identificar lotes de medicamentos que vencem
 * exatamente em 60 dias a partir da data atual.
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
     * Conveniência: usa a data atual como referência.
     */
    @Transactional(readOnly = true)
    public List<Estoque> buscarLotesProximosDoVencimento() {
        return buscarLotesProximosDoVencimento(LocalDate.now());
    }

    /**
     * Verificação diária agendada (executa todo dia à meia-noite).
     * Em uma arquitetura desktop, este método garante que o cache de alertas
     * seja renovado automaticamente caso a aplicação permaneça aberta por
     * vários dias consecutivos.
     */
    @Scheduled(cron = "0 0 0 * * *")
    public void verificarVencimentosDiariamente() {
        buscarLotesProximosDoVencimento();
    }
}
