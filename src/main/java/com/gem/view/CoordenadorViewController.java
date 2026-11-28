package com.gem.view;

import java.time.format.DateTimeFormatter;
import java.util.List;

import com.gem.model.CargoProfissional;
import com.gem.model.Estoque;
import com.gem.model.Usuario;
import com.gem.security.SessaoUsuario;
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

    // Componentes de alerta de vencimento
    @FXML
    private VBox alertasContainer;

    @FXML
    private VBox alertasLista;

    @FXML
    private Label alertasBadge;

    private static final DateTimeFormatter FORMATO_DATA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final SessaoUsuario sessaoUsuario;
    private final ViewManager viewManager;
    private final AlertaVencimentoService alertaVencimentoService;

    public CoordenadorViewController(
            SessaoUsuario sessaoUsuario,
            ViewManager viewManager,
            AlertaVencimentoService alertaVencimentoService) {
        this.sessaoUsuario = sessaoUsuario;
        this.viewManager = viewManager;
        this.alertaVencimentoService = alertaVencimentoService;
    }

    @FXML
    private void initialize() {
        validarCoordenador();
        carregarAlertas();
    }

    /**
     * Carrega os lotes que vencem em exatamente 60 dias e exibe os alertas
     * no painel do coordenador. O painel só aparece quando há alertas.
     */
    private void carregarAlertas() {
        if (alertasContainer == null || alertasLista == null) {
            return;
        }

        List<Estoque> lotes = alertaVencimentoService.buscarLotesProximosDoVencimento();

        if (lotes.isEmpty()) {
            alertasContainer.setVisible(false);
            alertasContainer.setManaged(false);
            return;
        }

        alertasLista.getChildren().clear();

        for (Estoque estoque : lotes) {
            alertasLista.getChildren().add(criarItemAlerta(estoque));
        }

        if (alertasBadge != null) {
            alertasBadge.setText(String.valueOf(lotes.size()));
        }

        alertasContainer.setVisible(true);
        alertasContainer.setManaged(true);
    }

    private VBox criarItemAlerta(Estoque estoque) {
        VBox item = new VBox(2);
        item.getStyleClass().add("alerta-vencimento-item");

        // Nome do medicamento
        String nomeMed = estoque.getPrincipioAtivo() != null
                ? estoque.getPrincipioAtivo()
                : "Medicamento #" + estoque.getId();
        if (estoque.getDose() != null && !estoque.getDose().isBlank()) {
            nomeMed += " " + estoque.getDose();
        }
        Label labelMed = new Label(nomeMed);
        labelMed.getStyleClass().add("alerta-vencimento-medicamento");

        // Detalhe: lote + validade + quantidade
        StringBuilder detalhe = new StringBuilder();
        if (estoque.getLote() != null && !estoque.getLote().isBlank()) {
            detalhe.append("Lote: ").append(estoque.getLote()).append("  |  ");
        }
        if (estoque.getDataValidade() != null) {
            detalhe.append("Vence em: ").append(estoque.getDataValidade().format(FORMATO_DATA));
        }
        if (estoque.getQuantidade() != null) {
            detalhe.append("  |  Qtd disponível: ").append(estoque.getQuantidade());
        }

        Label labelDetalhe = new Label(detalhe.toString());
        labelDetalhe.getStyleClass().add("alerta-vencimento-detalhe");

        item.getChildren().addAll(labelMed, labelDetalhe);
        return item;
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
