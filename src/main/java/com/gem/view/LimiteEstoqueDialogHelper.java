package com.gem.view;

import java.util.Optional;

import com.gem.model.Medicamento;
import com.gem.model.Usuario;
import com.gem.service.AlertaEstoqueBaixoService;

import javafx.geometry.Insets;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

/**
 * Diálogos reutilizáveis para o coordenador definir/ajustar o limite de estoque baixo
 * por medicamento ou o limite padrão do sistema.
 */
final class LimiteEstoqueDialogHelper {

    private LimiteEstoqueDialogHelper() {
    }

    static boolean abrirDialogoLimiteMedicamento(
            AlertaEstoqueBaixoService service,
            Usuario usuario,
            Medicamento medicamento,
            int quantidadeAtual) {

        if (medicamento == null || medicamento.getId() == null) {
            mostrarErro("Selecione um medicamento vinculado ao catálogo para ajustar o limite.");
            return false;
        }

        int limitePadrao = service.obterLimitePadrao();
        boolean usaPadrao = medicamento.getEstoqueMinimo() == null;
        int limiteAtual = service.obterLimiteEfetivo(medicamento);

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Ajustar Limite de Estoque Baixo");
        dialog.setHeaderText(formatarNome(medicamento));

        ButtonType btnSalvar = new ButtonType("Salvar", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(btnSalvar, ButtonType.CANCEL);

        Label infoLabel = new Label("Quantidade utilizável atual: " + quantidadeAtual + " un.");
        infoLabel.setStyle("-fx-text-fill: #475569; -fx-font-size: 12px;");

        CheckBox checkPadrao = new CheckBox("Usar limite padrão do sistema (" + limitePadrao + " un.)");
        checkPadrao.setSelected(usaPadrao);

        Label campoLabel = new Label("Limite mínimo para este medicamento (unidades):");
        TextField campoLimite = new TextField(String.valueOf(limiteAtual));
        campoLimite.setDisable(usaPadrao);

        checkPadrao.selectedProperty().addListener((obs, ant, marcado) -> {
            campoLimite.setDisable(marcado);
            if (marcado) {
                campoLimite.setText(String.valueOf(limitePadrao));
            }
        });

        VBox content = new VBox(10, infoLabel, checkPadrao, campoLabel, campoLimite);
        content.setPadding(new Insets(12));
        content.setPrefWidth(360);
        dialog.getDialogPane().setContent(content);

        Optional<ButtonType> resultado = dialog.showAndWait();
        if (resultado.isEmpty() || resultado.get() != btnSalvar) {
            return false;
        }

        Integer novoLimite = null;
        if (!checkPadrao.isSelected()) {
            try {
                novoLimite = Integer.parseInt(campoLimite.getText().trim());
                if (novoLimite < 0) {
                    mostrarErro("O limite de estoque baixo não pode ser negativo.");
                    return false;
                }
            } catch (NumberFormatException e) {
                mostrarErro("Informe um número inteiro válido para o limite.");
                return false;
            }
        }

        try {
            service.definirLimitePorMedicamento(usuario, medicamento.getId(), novoLimite);
            return true;
        } catch (Exception e) {
            mostrarErro(e.getMessage() != null ? e.getMessage() : "Não foi possível atualizar o limite.");
            return false;
        }
    }

    static boolean abrirDialogoLimitePadrao(
            AlertaEstoqueBaixoService service,
            Usuario usuario) {

        int limiteAtual = service.obterLimitePadrao();

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Configurar Limite Padrão de Estoque Baixo");
        dialog.setHeaderText("Definir limite mínimo padrão do sistema");

        ButtonType btnSalvar = new ButtonType("Salvar", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(btnSalvar, ButtonType.CANCEL);

        Label campoLabel = new Label("Novo limite padrão (unidades):");
        TextField campoLimite = new TextField(String.valueOf(limiteAtual));

        CheckBox checkAplicarTodos = new CheckBox(
                "Aplicar também aos medicamentos que possuem limite personalizado"
        );
        checkAplicarTodos.setWrapText(true);

        VBox content = new VBox(10, campoLabel, campoLimite, checkAplicarTodos);
        content.setPadding(new Insets(12));
        content.setPrefWidth(380);
        dialog.getDialogPane().setContent(content);

        Optional<ButtonType> resultado = dialog.showAndWait();
        if (resultado.isEmpty() || resultado.get() != btnSalvar) {
            return false;
        }

        int novoLimite;
        try {
            novoLimite = Integer.parseInt(campoLimite.getText().trim());
            if (novoLimite < 0) {
                mostrarErro("O limite padrão não pode ser negativo.");
                return false;
            }
        } catch (NumberFormatException e) {
            mostrarErro("Informe um número inteiro válido para o limite.");
            return false;
        }

        try {
            service.definirLimitePadrao(usuario, novoLimite, checkAplicarTodos.isSelected());
            return true;
        } catch (Exception e) {
            mostrarErro(e.getMessage() != null ? e.getMessage() : "Não foi possível atualizar o limite padrão.");
            return false;
        }
    }

    private static String formatarNome(Medicamento medicamento) {
        String nome = medicamento.getPrincipioAtivo() != null ? medicamento.getPrincipioAtivo() : "Medicamento";
        if (medicamento.getDose() != null && !medicamento.getDose().isBlank()) {
            nome += " " + medicamento.getDose();
        }
        return nome;
    }

    private static void mostrarErro(String mensagem) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("GEM");
        alert.setHeaderText(null);
        alert.setContentText(mensagem);
        alert.showAndWait();
    }
}
