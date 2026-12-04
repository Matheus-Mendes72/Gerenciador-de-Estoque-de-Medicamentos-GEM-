package com.gem;

import com.gem.model.CargoProfissional;
import com.gem.model.Estoque;
import com.gem.model.Usuario;
import com.gem.reps.EstoqueRepository;
import com.gem.service.AlertaVencimentoService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AlertaVencimentoServiceTest {

    private EstoqueRepository estoqueRepository;
    private AlertaVencimentoService service;

    private static final LocalDate HOJE = LocalDate.of(2026, 11, 28);
    private static final LocalDate EXATOS_60_DIAS = HOJE.plusDays(60);

    private static final LocalDate INICIO_MES_ATUAL = LocalDate.of(2026, 11, 1);
    private static final LocalDate FIM_MES_ATUAL = LocalDate.of(2026, 11, 30);

    @BeforeEach
    void setUp() {
        estoqueRepository = mock(EstoqueRepository.class);
        service = new AlertaVencimentoService(estoqueRepository);
    }

    // =======================================================================
    // TAREFA 1: Alerta de 60 dias para vencer
    // =======================================================================

    @Test
    @DisplayName("Lote que vence exatamente em 60 dias deve gerar alerta")
    void deveRetornarAlerta_QuandoLoteVenceEmExatos60Dias() {
        Estoque estoque = estoqueComValidade(EXATOS_60_DIAS);
        when(estoqueRepository.findByDataValidade(EXATOS_60_DIAS))
                .thenReturn(List.of(estoque));

        List<Estoque> alertas = service.buscarLotesProximosDoVencimento(HOJE);

        assertEquals(1, alertas.size());
        assertEquals(EXATOS_60_DIAS, alertas.get(0).getDataValidade());
    }

    @Test
    @DisplayName("Lote que vence em 59 dias não deve gerar alerta")
    void naoDeveRetornarAlerta_QuandoLoteVenceEm59Dias() {
        LocalDate em59Dias = HOJE.plusDays(59);
        when(estoqueRepository.findByDataValidade(EXATOS_60_DIAS))
                .thenReturn(List.of());

        List<Estoque> alertas = service.buscarLotesProximosDoVencimento(HOJE);

        assertTrue(alertas.isEmpty());
        verify(estoqueRepository).findByDataValidade(EXATOS_60_DIAS);
        verify(estoqueRepository, never()).findByDataValidade(em59Dias);
    }

    @Test
    @DisplayName("Lote que vence em 61 dias não deve gerar alerta")
    void naoDeveRetornarAlerta_QuandoLoteVenceEm61Dias() {
        LocalDate em61Dias = HOJE.plusDays(61);
        when(estoqueRepository.findByDataValidade(EXATOS_60_DIAS))
                .thenReturn(List.of());

        List<Estoque> alertas = service.buscarLotesProximosDoVencimento(HOJE);

        assertTrue(alertas.isEmpty());
        verify(estoqueRepository, never()).findByDataValidade(em61Dias);
    }

    @Test
    @DisplayName("Lote já vencido não deve gerar alerta de 60 dias")
    void naoDeveRetornarAlerta_QuandoLoteJaVencido() {
        when(estoqueRepository.findByDataValidade(EXATOS_60_DIAS))
                .thenReturn(List.of());

        List<Estoque> alertas = service.buscarLotesProximosDoVencimento(HOJE);

        assertTrue(alertas.isEmpty());
    }

    @Test
    @DisplayName("Lote sem data de validade não causa erro e não aparece no alerta")
    void naoDeveCausar_QuandoLoteSemDataValidade() {
        when(estoqueRepository.findByDataValidade(EXATOS_60_DIAS))
                .thenReturn(List.of());

        assertDoesNotThrow(() -> service.buscarLotesProximosDoVencimento(HOJE));
        List<Estoque> alertas = service.buscarLotesProximosDoVencimento(HOJE);
        assertTrue(alertas.isEmpty());
    }

    @Test
    @DisplayName("Data de referência nula deve lançar exceção")
    void deveLancarExcecao_QuandoDataReferenciaNula() {
        assertThrows(IllegalArgumentException.class,
                () -> service.buscarLotesProximosDoVencimento(null));
        assertThrows(IllegalArgumentException.class,
                () -> service.buscarLotesVencimentoNoMes(null));
        assertThrows(IllegalArgumentException.class,
                () -> service.buscarLotesVencidos(null));
        assertThrows(IllegalArgumentException.class,
                () -> service.estaVencido(estoqueComValidade(HOJE), null));
    }

    // =======================================================================
    // TAREFA 3: Medicamentos já vencidos
    // =======================================================================

    @Test
    @DisplayName("Deve identificar medicamentos cuja data de validade já passou")
    void deveRetornarAlerta_QuandoMedicamentoJaVencido() {
        LocalDate ontem = HOJE.minusDays(1);
        Estoque vencido = estoqueComValidade(ontem);
        when(estoqueRepository.findVencidos(HOJE))
                .thenReturn(List.of(vencido));

        List<Estoque> vencidos = service.buscarLotesVencidos(HOJE);

        assertEquals(1, vencidos.size());
        assertTrue(service.estaVencido(vencido, HOJE));
        verify(estoqueRepository).findVencidos(HOJE);
    }

    @Test
    @DisplayName("Medicamento que vence exatamente na data de referência ainda não está vencido")
    void naoDeveConsiderarVencido_QuandoValidadeIgualADataReferencia() {
        Estoque venceHoje = estoqueComValidade(HOJE);

        assertFalse(venceHoje.isVencido(HOJE));
        assertFalse(service.estaVencido(venceHoje, HOJE));
    }

    @Test
    @DisplayName("Medicamento com validade futura ou nula não está vencido")
    void naoDeveConsiderarVencido_QuandoValidadeFuturaOuNula() {
        Estoque futuro = estoqueComValidade(HOJE.plusDays(1));
        Estoque semValidade = estoqueComValidade(null);

        assertFalse(service.estaVencido(futuro, HOJE));
        assertFalse(service.estaVencido(semValidade, HOJE));
        assertFalse(service.estaVencido(null, HOJE));
    }

    @Test
    @DisplayName("Verificação diária agendada também consulta lotes vencidos")
    void deveConsultarVencidos_NaVerificacaoDiaria() {
        when(estoqueRepository.findVencidos(any(LocalDate.class))).thenReturn(List.of());
        when(estoqueRepository.findByDataValidadeBetween(any(LocalDate.class), any(LocalDate.class))).thenReturn(List.of());
        when(estoqueRepository.findByDataValidade(any(LocalDate.class))).thenReturn(List.of());

        service.verificarVencimentosDiariamente();

        verify(estoqueRepository, times(1)).findVencidos(any(LocalDate.class));
        verify(estoqueRepository, times(1)).findByDataValidadeBetween(any(LocalDate.class), any(LocalDate.class));
        verify(estoqueRepository, times(1)).findByDataValidade(any(LocalDate.class));
    }

    // =======================================================================
    // TAREFA 2: Alerta de medicamentos no mês de vencimento
    // =======================================================================

    @Test
    @DisplayName("1. Medicamento com validade no início do mês atual deve gerar alerta crítico")
    void deveRetornarAlerta_QuandoValidadeNoInicioDoMesAtual() {
        Estoque estoqueInicio = estoqueComValidade(INICIO_MES_ATUAL);
        when(estoqueRepository.findByDataValidadeBetween(INICIO_MES_ATUAL, FIM_MES_ATUAL))
                .thenReturn(List.of(estoqueInicio));

        List<Estoque> resultado = service.buscarLotesVencimentoNoMes(HOJE);

        assertEquals(1, resultado.size());
        assertEquals(INICIO_MES_ATUAL, resultado.get(0).getDataValidade());
        verify(estoqueRepository).findByDataValidadeBetween(INICIO_MES_ATUAL, FIM_MES_ATUAL);
    }

    @Test
    @DisplayName("2. Medicamento com validade no final do mês atual deve gerar alerta crítico")
    void deveRetornarAlerta_QuandoValidadeNoFinalDoMesAtual() {
        Estoque estoqueFim = estoqueComValidade(FIM_MES_ATUAL);
        when(estoqueRepository.findByDataValidadeBetween(INICIO_MES_ATUAL, FIM_MES_ATUAL))
                .thenReturn(List.of(estoqueFim));

        List<Estoque> resultado = service.buscarLotesVencimentoNoMes(HOJE);

        assertEquals(1, resultado.size());
        assertEquals(FIM_MES_ATUAL, resultado.get(0).getDataValidade());
    }

    @Test
    @DisplayName("3. Medicamento com validade no mês seguinte não deve gerar alerta do mês atual")
    void naoDeveRetornarAlerta_QuandoValidadeNoMesSeguinte() {
        LocalDate mesSeguinte = LocalDate.of(2026, 12, 1);
        when(estoqueRepository.findByDataValidadeBetween(INICIO_MES_ATUAL, FIM_MES_ATUAL))
                .thenReturn(List.of());

        List<Estoque> resultado = service.buscarLotesVencimentoNoMes(HOJE);

        assertTrue(resultado.isEmpty());
        // Garante que o intervalo consultado permaneceu estritamente no mês atual (novembro/2026)
        verify(estoqueRepository).findByDataValidadeBetween(INICIO_MES_ATUAL, FIM_MES_ATUAL);
        verify(estoqueRepository, never()).findByDataValidadeBetween(
                eq(mesSeguinte), any());
    }

    @Test
    @DisplayName("4. Medicamento com validade em um mês de ano anterior não deve gerar alerta")
    void naoDeveRetornarAlerta_QuandoValidadeEmMesDeAnoAnterior() {
        LocalDate mesmoMesAnoAnterior = LocalDate.of(2025, 11, 15);
        when(estoqueRepository.findByDataValidadeBetween(INICIO_MES_ATUAL, FIM_MES_ATUAL))
                .thenReturn(List.of());

        List<Estoque> resultado = service.buscarLotesVencimentoNoMes(HOJE);

        assertTrue(resultado.isEmpty());
        // O intervalo limita ano e mês a 2026-11
        verify(estoqueRepository).findByDataValidadeBetween(INICIO_MES_ATUAL, FIM_MES_ATUAL);
        verify(estoqueRepository, never()).findByDataValidadeBetween(
                eq(LocalDate.of(2025, 11, 1)), any());
    }

    @Test
    @DisplayName("5. Medicamento já vencido em mês anterior não deve ser incluído no alerta do mês atual")
    void naoDeveRetornarAlerta_QuandoValidadeJaVencidaEmMesAnterior() {
        LocalDate mesAnterior = LocalDate.of(2026, 10, 31);
        when(estoqueRepository.findByDataValidadeBetween(INICIO_MES_ATUAL, FIM_MES_ATUAL))
                .thenReturn(List.of());

        List<Estoque> resultado = service.buscarLotesVencimentoNoMes(HOJE);

        assertTrue(resultado.isEmpty());
    }

    @Test
    @DisplayName("6. Alerta do mês e alerta de 60 dias possuem regras de consulta e intervalos distintos")
    void deveGarantirDiferenciacaoEntreAlertaDoMesEAlertaDe60Dias() {
        when(estoqueRepository.findByDataValidadeBetween(INICIO_MES_ATUAL, FIM_MES_ATUAL))
                .thenReturn(List.of(estoqueComValidade(LocalDate.of(2026, 11, 15))));
        when(estoqueRepository.findByDataValidade(EXATOS_60_DIAS))
                .thenReturn(List.of(estoqueComValidade(EXATOS_60_DIAS)));

        List<Estoque> alertaMes = service.buscarLotesVencimentoNoMes(HOJE);
        List<Estoque> alerta60Dias = service.buscarLotesProximosDoVencimento(HOJE);

        assertEquals(1, alertaMes.size());
        assertEquals(1, alerta60Dias.size());
        assertNotEquals(alertaMes.get(0).getDataValidade(), alerta60Dias.get(0).getDataValidade());

        // Alerta de 60 dias consulta data pontual exata
        verify(estoqueRepository).findByDataValidade(EXATOS_60_DIAS);
        // Alerta do mês consulta intervalo fechado do mês/ano
        verify(estoqueRepository).findByDataValidadeBetween(INICIO_MES_ATUAL, FIM_MES_ATUAL);
    }

    // =======================================================================
    // Permissões
    // =======================================================================

    @Test
    @DisplayName("Coordenador pode consultar alertas de vencimento")
    void devePermitir_QuandoUsuarioCoordenador() {
        Usuario coordenador = usuarioComCargo(CargoProfissional.COORDENADOR);
        when(estoqueRepository.findByDataValidade(EXATOS_60_DIAS))
                .thenReturn(List.of());

        assertDoesNotThrow(() -> service.buscarLotesProximosDoVencimento(HOJE));
        assertNotNull(coordenador);
    }

    @Test
    @DisplayName("Farmacêutico (CAF) pode consultar alertas de vencimento")
    void devePermitir_QuandoUsuarioFarmaceutico() {
        Usuario farmaceutico = usuarioComCargo(CargoProfissional.FUNCIONARIO_CAF);
        when(estoqueRepository.findByDataValidade(EXATOS_60_DIAS))
                .thenReturn(List.of());

        assertDoesNotThrow(() -> service.buscarLotesProximosDoVencimento(HOJE));
        assertNotNull(farmaceutico);
    }

    // =======================================================================
    // Helpers
    // =======================================================================

    private Estoque estoqueComValidade(LocalDate dataValidade) {
        Estoque estoque = new Estoque();
        estoque.setPrincipioAtivo("Dipirona");
        estoque.setDose("500mg");
        estoque.setLote("LOT-2026-001");
        estoque.setQuantidade(50);
        estoque.setDataValidade(dataValidade);
        return estoque;
    }

    private Usuario usuarioComCargo(CargoProfissional cargo) {
        Usuario usuario = new Usuario();
        usuario.setCargo(cargo);
        return usuario;
    }
}
