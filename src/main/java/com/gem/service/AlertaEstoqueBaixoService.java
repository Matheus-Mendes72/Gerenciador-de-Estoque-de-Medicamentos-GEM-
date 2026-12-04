package com.gem.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gem.model.Estoque;
import com.gem.model.Medicamento;
import com.gem.model.Permissao;
import com.gem.model.Usuario;
import com.gem.reps.EstoqueRepository;
import com.gem.reps.MedicamentoRepository;

/**
 * Serviço responsável por identificar medicamentos com estoque baixo e gerenciar
 * os limites mínimos configuráveis (padrão do sistema e individual por medicamento).
 */
@Service
public class AlertaEstoqueBaixoService {

    public static final int LIMITE_PADRAO_INICIAL = 20;

    private final EstoqueRepository estoqueRepository;
    private final MedicamentoRepository medicamentoRepository;
    private final PermissaoService permissaoService;

    private volatile int limitePadrao = LIMITE_PADRAO_INICIAL;

    public record AlertaEstoqueBaixo(
            Medicamento medicamento,
            Estoque estoqueReferencia,
            String nomeMedicamento,
            int quantidadeAtual,
            int limiteMinimo
    ) {
    }

    public AlertaEstoqueBaixoService(
            EstoqueRepository estoqueRepository,
            MedicamentoRepository medicamentoRepository,
            PermissaoService permissaoService) {
        this.estoqueRepository = estoqueRepository;
        this.medicamentoRepository = medicamentoRepository;
        this.permissaoService = permissaoService;
    }

    public int obterLimitePadrao() {
        return limitePadrao;
    }

    /**
     * Retorna o limite efetivo para o medicamento informado: seu limite individual,
     * se configurado, ou o limite padrão atual do sistema.
     */
    public int obterLimiteEfetivo(Medicamento medicamento) {
        if (medicamento != null && medicamento.getEstoqueMinimo() != null) {
            return medicamento.getEstoqueMinimo();
        }
        return limitePadrao;
    }

    /**
     * Retorna o limite efetivo associado a um registro de estoque.
     */
    public int obterLimiteEfetivo(Estoque estoque) {
        return obterLimiteEfetivo(estoque != null ? estoque.getMedicamento() : null);
    }

    /**
     * Identifica todos os medicamentos ativos cuja quantidade utilizável
     * (não vencida) está estritamente abaixo do limite definido.
     */
    @Transactional(readOnly = true)
    public List<AlertaEstoqueBaixo> buscarMedicamentosComEstoqueBaixo() {
        List<Estoque> estoquesAtivos = estoqueRepository.findAllAtivos();
        List<Medicamento> medicamentosAtivos = medicamentoRepository.findByAtivoTrue();

        Map<String, GrupoEstoque> grupos = new LinkedHashMap<>();

        if (estoquesAtivos != null) {
            for (Estoque estoque : estoquesAtivos) {
                if (estoque == null) {
                    continue;
                }
                String chave = chaveAgrupamento(estoque);
                GrupoEstoque grupo = grupos.computeIfAbsent(
                        chave,
                        k -> new GrupoEstoque(estoque.getMedicamento(), estoque)
                );
                grupo.adicionarQuantidadeUtil(quantidadeUtil(estoque));
            }
        }

        if (medicamentosAtivos != null) {
            for (Medicamento med : medicamentosAtivos) {
                if (med == null) {
                    continue;
                }
                String chave = chaveMedicamento(med);
                grupos.computeIfAbsent(chave, k -> new GrupoEstoque(med, null));
            }
        }

        List<AlertaEstoqueBaixo> alertas = new ArrayList<>();
        for (GrupoEstoque grupo : grupos.values()) {
            int limite = obterLimiteEfetivo(grupo.medicamento);
            if (grupo.quantidadeTotal < limite) {
                String nome = grupo.medicamento != null
                        ? formatarNome(grupo.medicamento)
                        : formatarNome(grupo.referencia);
                alertas.add(new AlertaEstoqueBaixo(
                        grupo.medicamento,
                        grupo.referencia,
                        nome,
                        grupo.quantidadeTotal,
                        limite
                ));
            }
        }

        alertas.sort(Comparator
                .comparingInt(AlertaEstoqueBaixo::quantidadeAtual)
                .thenComparing(AlertaEstoqueBaixo::nomeMedicamento, String.CASE_INSENSITIVE_ORDER));

        return alertas;
    }

    /**
     * Calcula a quantidade total utilizável (não vencida) do medicamento ao qual o lote pertence.
     */
    public int calcularQuantidadeUtilDoMedicamento(Estoque item, List<Estoque> todosItens) {
        if (item == null) {
            return 0;
        }
        if (todosItens == null || todosItens.isEmpty()) {
            return quantidadeUtil(item);
        }

        Medicamento med = item.getMedicamento();
        if (med == null) {
            return quantidadeUtil(item);
        }

        return todosItens.stream()
                .filter(Objects::nonNull)
                .filter(e -> mesmoMedicamento(med, e.getMedicamento()))
                .mapToInt(this::quantidadeUtil)
                .sum();
    }

    /**
     * Indica se o item pertence a um medicamento atualmente em situação de estoque baixo.
     */
    public boolean estaEmEstoqueBaixo(Estoque item, List<Estoque> todosItens) {
        if (item == null || item.isVencido()) {
            return false;
        }
        int limite = obterLimiteEfetivo(item);
        int saldoUtil = calcularQuantidadeUtilDoMedicamento(item, todosItens);
        return saldoUtil < limite;
    }

    /**
     * Permite que o coordenador defina ou ajuste o limite de estoque baixo de um medicamento específico.
     * Passar {@code null} em {@code novoLimite} restaura o uso do limite padrão do sistema.
     */
    @Transactional
    public Medicamento definirLimitePorMedicamento(
            Usuario usuario,
            Integer medicamentoId,
            Integer novoLimite) {

        permissaoService.exigirPermissao(usuario, Permissao.CONFIGURAR_ESTOQUE_MINIMO);

        if (medicamentoId == null) {
            throw new IllegalArgumentException("Identificador do medicamento é obrigatório.");
        }

        if (novoLimite != null && novoLimite < 0) {
            throw new IllegalArgumentException("O limite de estoque baixo não pode ser negativo.");
        }

        Medicamento medicamento = medicamentoRepository.findById(medicamentoId)
                .orElseThrow(() -> new IllegalArgumentException("Medicamento não encontrado."));

        medicamento.setEstoqueMinimo(novoLimite);
        return medicamentoRepository.save(medicamento);
    }

    /**
     * Permite que o coordenador configure o limite padrão de estoque baixo do sistema
     * e, opcionalmente, redefina todos os medicamentos ativos para utilizarem esse novo padrão.
     */
    @Transactional
    public int definirLimitePadrao(
            Usuario usuario,
            int novoLimitePadrao,
            boolean aplicarEmTodos) {

        permissaoService.exigirPermissao(usuario, Permissao.CONFIGURAR_ESTOQUE_MINIMO);

        if (novoLimitePadrao < 0) {
            throw new IllegalArgumentException("O limite padrão de estoque baixo não pode ser negativo.");
        }

        this.limitePadrao = novoLimitePadrao;

        if (aplicarEmTodos) {
            List<Medicamento> ativos = medicamentoRepository.findByAtivoTrue();
            if (ativos != null && !ativos.isEmpty()) {
                for (Medicamento med : ativos) {
                    med.setEstoqueMinimo(null);
                }
                medicamentoRepository.saveAll(ativos);
            }
        }

        return this.limitePadrao;
    }

    // ------------------------------------------------------------------
    // Auxiliares
    // ------------------------------------------------------------------

    private int quantidadeUtil(Estoque estoque) {
        if (estoque == null || estoque.isVencido() || estoque.getQuantidade() == null) {
            return 0;
        }
        return Math.max(0, estoque.getQuantidade());
    }

    private boolean mesmoMedicamento(Medicamento a, Medicamento b) {
        if (a == null || b == null) {
            return false;
        }
        if (a.getId() != null && b.getId() != null) {
            return a.getId().equals(b.getId());
        }
        return a == b;
    }

    private String chaveAgrupamento(Estoque estoque) {
        Medicamento med = estoque.getMedicamento();
        if (med != null) {
            return chaveMedicamento(med);
        }
        return estoque.getId() != null
                ? "EST_" + estoque.getId()
                : "EST_OBJ_" + System.identityHashCode(estoque);
    }

    private String chaveMedicamento(Medicamento med) {
        return med.getId() != null
                ? "MED_" + med.getId()
                : "MED_OBJ_" + System.identityHashCode(med);
    }

    private String formatarNome(Medicamento med) {
        String nome = med.getPrincipioAtivo() != null ? med.getPrincipioAtivo() : "Medicamento #" + med.getId();
        if (med.getDose() != null && !med.getDose().isBlank()) {
            nome += " " + med.getDose();
        }
        return nome;
    }

    private String formatarNome(Estoque est) {
        if (est == null) {
            return "Medicamento";
        }
        String nome = est.getPrincipioAtivo() != null ? est.getPrincipioAtivo() : "Item #" + est.getId();
        if (est.getDose() != null && !est.getDose().isBlank()) {
            nome += " " + est.getDose();
        }
        return nome;
    }

    private static final class GrupoEstoque {
        private final Medicamento medicamento;
        private final Estoque referencia;
        private int quantidadeTotal;

        private GrupoEstoque(Medicamento medicamento, Estoque referencia) {
            this.medicamento = medicamento;
            this.referencia = referencia;
        }

        private void adicionarQuantidadeUtil(int qtd) {
            this.quantidadeTotal += qtd;
        }
    }
}
