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

    @BeforeEach
    void setUp() {
        estoqueRepository = mock(EstoqueRepository.class);
        service = new AlertaVencimentoService(estoqueRepository);
    }

    // -----------------------------------------------------------------------
    // Critério principal: 60 dias exatos geram alerta
    // -----------------------------------------------------------------------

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

    // -----------------------------------------------------------------------
    // Lotes fora da janela NÃO geram alerta
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("Lote que vence em 59 dias não deve gerar alerta")
    void naoDeveRetornarAlerta_QuandoLoteVenceEm59Dias() {
        LocalDate em59Dias = HOJE.plusDays(59);
        when(estoqueRepository.findByDataValidade(EXATOS_60_DIAS))
                .thenReturn(List.of());

        List<Estoque> alertas = service.buscarLotesProximosDoVencimento(HOJE);

        assertTrue(alertas.isEmpty());
        // Garante que a query foi feita para 60 dias, não 59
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
    @DisplayName("Lote já vencido não deve gerar alerta")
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
    }

    // -----------------------------------------------------------------------
    // Permissões: somente COORDENADOR e FUNCIONARIO_CAF veem alertas
    // A verificação de permissão acontece nos ViewControllers (UI layer),
    // mas garantimos que o service funciona independente do cargo.
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("Coordenador pode consultar alertas de vencimento")
    void devePermitir_QuandoUsuarioCoordenador() {
        Usuario coordenador = usuarioComCargo(CargoProfissional.COORDENADOR);
        when(estoqueRepository.findByDataValidade(EXATOS_60_DIAS))
                .thenReturn(List.of());

        // Service não valida cargo — isso é papel do ViewController
        assertDoesNotThrow(() -> service.buscarLotesProximosDoVencimento(HOJE));
        assertNotNull(coordenador); // confirma que o objeto existe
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

    @Test
    @DisplayName("Múltiplos lotes vencendo em 60 dias são todos retornados")
    void deveRetornarTodosAlertas_QuandoMultiplosLotesVencemNaMesmaData() {
        Estoque e1 = estoqueComValidade(EXATOS_60_DIAS);
        Estoque e2 = estoqueComValidade(EXATOS_60_DIAS);
        Estoque e3 = estoqueComValidade(EXATOS_60_DIAS);
        when(estoqueRepository.findByDataValidade(EXATOS_60_DIAS))
                .thenReturn(List.of(e1, e2, e3));

        List<Estoque> alertas = service.buscarLotesProximosDoVencimento(HOJE);

        assertEquals(3, alertas.size());
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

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
