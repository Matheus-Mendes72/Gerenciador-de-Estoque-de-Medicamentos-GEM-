package com.gem;

import com.gem.model.CargoProfissional;
import com.gem.model.Estoque;
import com.gem.model.Medicamento;
import com.gem.model.Permissao;
import com.gem.model.TipoMed;
import com.gem.model.Usuario;
import com.gem.reps.EstoqueRepository;
import com.gem.reps.MedicamentoRepository;
import com.gem.service.AlertaEstoqueBaixoService;
import com.gem.service.AlertaEstoqueBaixoService.AlertaEstoqueBaixo;
import com.gem.service.PermissaoService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AlertaEstoqueBaixoServiceTest {

    private EstoqueRepository estoqueRepository;
    private MedicamentoRepository medicamentoRepository;
    private PermissaoService permissaoService;
    private AlertaEstoqueBaixoService service;

    private Usuario coordenador;
    private Usuario farmaceutico;
    private Usuario tecnico;

    @BeforeEach
    void setUp() {
        estoqueRepository = mock(EstoqueRepository.class);
        medicamentoRepository = mock(MedicamentoRepository.class);
        permissaoService = new PermissaoService();
        service = new AlertaEstoqueBaixoService(estoqueRepository, medicamentoRepository, permissaoService);

        coordenador = new Usuario(CargoProfissional.COORDENADOR, "hash");
        farmaceutico = new Usuario(CargoProfissional.FUNCIONARIO_CAF, "hash");
        tecnico = new Usuario(CargoProfissional.FUNCIONARIO_SAT, "hash");
    }

    @Test
    @DisplayName("Deve identificar medicamento cuja quantidade está abaixo do limite padrão (20)")
    void deveIdentificarMedicamentoComEstoqueBaixo() {
        Medicamento dipirona = medicamento(1, "Dipirona", "500mg", null);
        Estoque lote = estoque(10, dipirona, 8, LocalDate.now().plusMonths(6));

        when(estoqueRepository.findAllAtivos()).thenReturn(List.of(lote));
        when(medicamentoRepository.findByAtivoTrue()).thenReturn(List.of(dipirona));

        List<AlertaEstoqueBaixo> alertas = service.buscarMedicamentosComEstoqueBaixo();

        assertEquals(1, alertas.size());
        AlertaEstoqueBaixo alerta = alertas.get(0);
        assertEquals("Dipirona 500mg", alerta.nomeMedicamento());
        assertEquals(8, alerta.quantidadeAtual());
        assertEquals(AlertaEstoqueBaixoService.LIMITE_PADRAO_INICIAL, alerta.limiteMinimo());
    }

    @Test
    @DisplayName("Não deve gerar alerta quando quantidade for igual ou maior que o limite")
    void naoDeveAlertar_QuandoQuantidadeIgualOuAcimaDoLimite() {
        Medicamento dipirona = medicamento(1, "Dipirona", "500mg", 20);
        Medicamento paracetamol = medicamento(2, "Paracetamol", "750mg", 20);

        when(estoqueRepository.findAllAtivos()).thenReturn(List.of(
                estoque(10, dipirona, 20, null),
                estoque(11, paracetamol, 35, null)
        ));
        when(medicamentoRepository.findByAtivoTrue()).thenReturn(List.of(dipirona, paracetamol));

        assertTrue(service.buscarMedicamentosComEstoqueBaixo().isEmpty());
    }

    @Test
    @DisplayName("Deve somar múltiplos lotes do mesmo medicamento e ignorar lotes vencidos no saldo utilizável")
    void deveSomarLotesDoMesmoMedicamentoEIgnorarVencidos() {
        Medicamento amoxicilina = medicamento(1, "Amoxicilina", "500mg", 20);
        Estoque loteVencido = estoque(10, amoxicilina, 50, LocalDate.now().minusDays(1));
        Estoque loteValido1 = estoque(11, amoxicilina, 5, LocalDate.now().plusDays(30));
        Estoque loteValido2 = estoque(12, amoxicilina, 10, LocalDate.now().plusDays(60));

        when(estoqueRepository.findAllAtivos()).thenReturn(List.of(loteVencido, loteValido1, loteValido2));
        when(medicamentoRepository.findByAtivoTrue()).thenReturn(List.of(amoxicilina));

        List<AlertaEstoqueBaixo> alertas = service.buscarMedicamentosComEstoqueBaixo();

        assertEquals(1, alertas.size());
        assertEquals(15, alertas.get(0).quantidadeAtual());
    }

    @Test
    @DisplayName("Deve detectar medicamento ativo sem nenhum lote em estoque com quantidade atual 0")
    void deveDetectarMedicamentoAtivoSemEstoque() {
        Medicamento clonazepam = medicamento(3, "Clonazepam", "2mg", 10);

        when(estoqueRepository.findAllAtivos()).thenReturn(List.of());
        when(medicamentoRepository.findByAtivoTrue()).thenReturn(List.of(clonazepam));

        List<AlertaEstoqueBaixo> alertas = service.buscarMedicamentosComEstoqueBaixo();

        assertEquals(1, alertas.size());
        assertEquals(0, alertas.get(0).quantidadeAtual());
        assertEquals(10, alertas.get(0).limiteMinimo());
    }

    @Test
    @DisplayName("Deve respeitar o limite individual configurado por medicamento")
    void deveRespeitarLimiteConfiguradoPorMedicamento() {
        Medicamento altoMinimo = medicamento(1, "Insulina", "100UI", 50);
        Medicamento baixoMinimo = medicamento(2, "Morfina", "10mg", 5);

        when(estoqueRepository.findAllAtivos()).thenReturn(List.of(
                estoque(10, altoMinimo, 35, null),
                estoque(11, baixoMinimo, 8, null)
        ));
        when(medicamentoRepository.findByAtivoTrue()).thenReturn(List.of(altoMinimo, baixoMinimo));

        List<AlertaEstoqueBaixo> alertas = service.buscarMedicamentosComEstoqueBaixo();

        assertEquals(1, alertas.size());
        assertEquals("Insulina 100UI", alertas.get(0).nomeMedicamento());
        assertEquals(35, alertas.get(0).quantidadeAtual());
        assertEquals(50, alertas.get(0).limiteMinimo());
    }

    @Test
    @DisplayName("Coordenador deve conseguir definir e ajustar o limite de estoque baixo por medicamento")
    void devePermitirCoordenadorDefinirLimitePorMedicamento() {
        Medicamento dipirona = medicamento(1, "Dipirona", "500mg", null);
        when(medicamentoRepository.findById(1)).thenReturn(Optional.of(dipirona));
        when(medicamentoRepository.save(any(Medicamento.class))).thenAnswer(inv -> inv.getArgument(0));

        Medicamento atualizado = service.definirLimitePorMedicamento(coordenador, 1, 45);

        assertEquals(45, atualizado.getEstoqueMinimo());
        assertEquals(45, service.obterLimiteEfetivo(atualizado));
        verify(medicamentoRepository).save(dipirona);
    }

    @Test
    @DisplayName("Coordenador deve conseguir configurar o limite padrão e aplicar a todos os medicamentos")
    void devePermitirCoordenadorDefinirLimitePadraoEAplicarATodos() {
        Medicamento med1 = medicamento(1, "Dipirona", "500mg", 15);
        when(medicamentoRepository.findByAtivoTrue()).thenReturn(List.of(med1));

        int novoPadrao = service.definirLimitePadrao(coordenador, 35, true);

        assertEquals(35, novoPadrao);
        assertEquals(35, service.obterLimitePadrao());
        assertNull(med1.getEstoqueMinimo());
        assertEquals(35, service.obterLimiteEfetivo(med1));
        verify(medicamentoRepository).saveAll(List.of(med1));
    }

    @Test
    @DisplayName("Farmacêutico e Técnico não podem alterar limites de estoque baixo")
    void deveBloquearConfiguracaoDeLimiteParaNaoCoordenador() {
        assertThrows(IllegalArgumentException.class,
                () -> service.definirLimitePorMedicamento(farmaceutico, 1, 30));
        assertThrows(IllegalArgumentException.class,
                () -> service.definirLimitePorMedicamento(tecnico, 1, 30));
        assertThrows(IllegalArgumentException.class,
                () -> service.definirLimitePadrao(farmaceutico, 30, false));
        assertThrows(IllegalArgumentException.class,
                () -> service.definirLimitePadrao(null, 30, false));

        verify(medicamentoRepository, never()).save(any());
        verify(medicamentoRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("Deve rejeitar limite negativo ao configurar padrão ou medicamento")
    void deveRejeitarLimiteNegativo() {
        assertThrows(IllegalArgumentException.class,
                () -> service.definirLimitePorMedicamento(coordenador, 1, -1));
        assertThrows(IllegalArgumentException.class,
                () -> service.definirLimitePadrao(coordenador, -5, false));
    }

    @Test
    @DisplayName("Permissao CONFIGURAR_ESTOQUE_MINIMO é exclusiva do Coordenador")
    void deveGarantirPermissaoExclusivaDoCoordenador() {
        assertTrue(permissaoService.possuiPermissao(coordenador, Permissao.CONFIGURAR_ESTOQUE_MINIMO));
        assertFalse(permissaoService.possuiPermissao(farmaceutico, Permissao.CONFIGURAR_ESTOQUE_MINIMO));
        assertFalse(permissaoService.possuiPermissao(tecnico, Permissao.CONFIGURAR_ESTOQUE_MINIMO));
    }

    private Medicamento medicamento(int id, String principio, String dose, Integer estoqueMinimo) {
        Medicamento m = new Medicamento();
        m.setId(id);
        m.setPrincipioAtivo(principio);
        m.setDose(dose);
        m.setTipoMed(TipoMed.ANTIBIOTICO);
        m.setLaboratorio("EMS");
        m.setAtivo(true);
        m.setEstoqueMinimo(estoqueMinimo);
        return m;
    }

    private Estoque estoque(int id, Medicamento med, int qtd, LocalDate validade) {
        Estoque e = new Estoque();
        e.setMedicamento(med);
        e.setQuantidade(qtd);
        e.setDataValidade(validade);
        e.setLote("L" + id);
        return e;
    }
}
