package com.gem.view;

import java.util.List;

import com.gem.model.CargoProfissional;
import com.gem.model.Estoque;
import com.gem.model.Usuario;
import com.gem.security.SessaoUsuario;
import com.gem.service.AlertaEstoqueBaixoService;
import com.gem.service.AlertaEstoqueBaixoService.AlertaEstoqueBaixo;
import com.gem.service.AlertaVencimentoService;

import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import org.springframework.stereotype.Component;

@Component
public class CoordenadorViewController {

    @FXML
    private BorderPane root;

    // Componentes de alerta máximo: medicamentos já vencidos
    @FXML
    private VBox alertasVencidosContainer;

    @FXML
    private VBox alertasVencidosLista;

    @FXML
    private Label alertasVencidosBadge;

    // Componentes de alerta de vencimento (60 dias)
    @FXML
    private VBox alertasContainer;

    @FXML
    private VBox alertasLista;

    @FXML
    private Label alertasBadge;

    // Componentes de alerta crítico: mês de vencimento
    @FXML
    private VBox alertasMesContainer;

    @FXML
    private VBox alertasMesLista;

    @FXML
    private Label alertasMesBadge;

    // Componentes de alerta de estoque baixo
    @FXML
    private VBox alertasEstoqueBaixoContainer;

    @FXML
    private VBox alertasEstoqueBaixoLista;

    @FXML
    private Label alertasEstoqueBaixoBadge;

    private final SessaoUsuario sessaoUsuario;
    private final ViewManager viewManager;
    private final AlertaVencimentoService alertaVencimentoService;
    private final AlertaEstoqueBaixoService alertaEstoqueBaixoService;

    public CoordenadorViewController(
            SessaoUsuario sessaoUsuario,
            ViewManager viewManager,
            AlertaVencimentoService alertaVencimentoService,
            AlertaEstoqueBaixoService alertaEstoqueBaixoService) {
        this.sessaoUsuario = sessaoUsuario;
        this.viewManager = viewManager;
        this.alertaVencimentoService = alertaVencimentoService;
        this.alertaEstoqueBaixoService = alertaEstoqueBaixoService;
    }

    @FXML
    private void initialize() {
        validarCoordenador();
        carregarAlertas();
    }

    /**
     * Carrega os alertas de validade:
     * 1. Alertas máximos de medicamentos já vencidos (prioridade máxima).
     * 2. Alertas críticos de medicamentos no mês atual de vencimento.
     * 3. Alertas preventivos de lotes a 60 dias do vencimento.
     */
    private void carregarAlertas() {
        carregarAlertasVencidos();
        carregarAlertasMes();
        carregarAlertas60Dias();
        carregarAlertasEstoqueBaixo();
    }

    private void carregarAlertasVencidos() {
        List<Estoque> lotesVencidos = alertaVencimentoService.buscarLotesVencidos();
        AlertaVencimentoCardHelper.atualizarSecaoAlerta(
                alertasVencidosContainer,
                alertasVencidosLista,
                alertasVencidosBadge,
                lotesVencidos,
                estoque -> AlertaVencimentoCardHelper.criarItemAlertaVencido(estoque, null)
        );
    }

    private void carregarAlertasMes() {
        List<Estoque> lotesMes = alertaVencimentoService.buscarLotesVencimentoNoMes().stream()
                .filter(estoque -> !alertaVencimentoService.estaVencido(estoque))
                .toList();
        AlertaVencimentoCardHelper.atualizarSecaoAlerta(
                alertasMesContainer,
                alertasMesLista,
                alertasMesBadge,
                lotesMes,
                AlertaVencimentoCardHelper::criarItemAlertaMes
        );
    }

    private void carregarAlertas60Dias() {
        List<Estoque> lotes60Dias = alertaVencimentoService.buscarLotesProximosDoVencimento();
        AlertaVencimentoCardHelper.atualizarSecaoAlerta(
                alertasContainer,
                alertasLista,
                alertasBadge,
                lotes60Dias,
                AlertaVencimentoCardHelper::criarItemAlerta60Dias
        );
    }

    private void carregarAlertasEstoqueBaixo() {
        List<AlertaEstoqueBaixo> itensBaixos = alertaEstoqueBaixoService.buscarMedicamentosComEstoqueBaixo();
        AlertaVencimentoCardHelper.atualizarSecaoAlerta(
                alertasEstoqueBaixoContainer,
                alertasEstoqueBaixoLista,
                alertasEstoqueBaixoBadge,
                itensBaixos,
                alerta -> AlertaVencimentoCardHelper.criarItemAlertaEstoqueBaixo(alerta, null)
        );
    }

    @FXML
    private void abrirMovimentacao() {

        if (!validarCoordenadorSilenciosamente()) {
            return;
        }

        try {

            Stage stage = (Stage) root.getScene().getWindow();

            viewManager.mostrarMovimentacao(stage);

        } catch (Exception e) {

            e.printStackTrace();

            mostrarErro(
                    "Não foi possível abrir a movimentação.");
        }
    }

    @FXML
    private void abrirHistorico() {

        if (!validarCoordenadorSilenciosamente()) {
            return;
        }

        try {

            Stage stage =
                    (Stage) root.getScene().getWindow();

            viewManager.mostrarHistorico(stage);

        } catch (Exception e) {

            e.printStackTrace();

            mostrarErro(
                    "Não foi possível abrir o histórico."
            );
        }
    }

    @FXML
    private void sair() {

        sessaoUsuario.encerrar();

        try {

            Stage stage = (Stage) root.getScene().getWindow();

            viewManager.mostrarLogin(stage);

        } catch (Exception e) {

            e.printStackTrace();
        }
    }

    // Métodos de controle de janela (herdados do padrão da branch)
    @FXML
    private void voltar() {
        try {
            Stage stage = (Stage) root.getScene().getWindow();
            viewManager.voltar(stage);
        } catch (Exception e) {
            e.printStackTrace();
            mostrarErro("Não foi possível voltar à tela anterior.");
        }
    }

    @FXML
    private void minimizarJanela() {
        Stage stage = (Stage) root.getScene().getWindow();
        viewManager.minimizar(stage);
    }

    @FXML
    private void maximizarJanela() {
        Stage stage = (Stage) root.getScene().getWindow();
        viewManager.alternarMaximizar(stage);
    }

    @FXML
    private void fecharJanela() {
        Stage stage = (Stage) root.getScene().getWindow();
        viewManager.fechar(stage);
    }

    private void validarCoordenador() {

        Usuario usuario = sessaoUsuario.getUsuarioAtual();

        if (usuario == null
                || usuario.getCargo() != CargoProfissional.COORDENADOR) {

            throw new SecurityException(
                    "Acesso permitido somente ao coordenador.");
        }
    }

    private boolean validarCoordenadorSilenciosamente() {

        try {

            validarCoordenador();

            return true;

        } catch (SecurityException e) {

            mostrarErro(e.getMessage());

            return false;
        }
    }

    private void mostrarErro(
            String mensagem) {

        Alert alert = new Alert(Alert.AlertType.ERROR);

        alert.setTitle("GEM");
        alert.setHeaderText(null);
        alert.setContentText(mensagem);

        alert.showAndWait();
    }
}
