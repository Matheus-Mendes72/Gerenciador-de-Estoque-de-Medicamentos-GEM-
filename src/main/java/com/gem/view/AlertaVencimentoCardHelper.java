package com.gem.view;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import com.gem.model.Estoque;
import com.gem.service.AlertaEstoqueBaixoService.AlertaEstoqueBaixo;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Helper compartilhado entre os painéis de alertas para renderização uniforme
 * dos cards de medicamentos vencidos, no mês de vencimento e próximos de vencer.
 */
final class AlertaVencimentoCardHelper {

    private static final DateTimeFormatter FORMATO_DATA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private AlertaVencimentoCardHelper() {
    }

    static <T> void atualizarSecaoAlerta(
            VBox container,
            VBox lista,
            Label badge,
            List<T> itens,
            Function<T, VBox> criadorItem) {

        if (container == null || lista == null) {
            return;
        }

        if (itens == null || itens.isEmpty()) {
            container.setVisible(false);
            container.setManaged(false);
            return;
        }

        lista.getChildren().clear();
        for (T item : itens) {
            lista.getChildren().add(criadorItem.apply(item));
        }

        if (badge != null) {
            badge.setText(String.valueOf(itens.size()));
        }

        container.setVisible(true);
        container.setManaged(true);
    }

    static VBox criarItemAlertaEstoqueBaixo(
            AlertaEstoqueBaixo alerta,
            Consumer<AlertaEstoqueBaixo> acaoAjustarLimite) {

        VBox item = new VBox(4);
        item.getStyleClass().add("alerta-estoque-baixo-item");

        HBox headerItem = new HBox(10);
        headerItem.setAlignment(Pos.CENTER_LEFT);

        Label labelMed = new Label(alerta.nomeMedicamento());
        labelMed.getStyleClass().add("alerta-estoque-baixo-medicamento");

        String tagTexto = alerta.quantidadeAtual() == 0 ? "ESGOTADO" : "ESTOQUE BAIXO";
        Label tag = new Label(tagTexto);
        tag.getStyleClass().add("alerta-estoque-baixo-tag");

        headerItem.getChildren().addAll(labelMed, tag);

        if (acaoAjustarLimite != null && alerta.medicamento() != null) {
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);

            Button btnAjustar = new Button("Ajustar limite");
            btnAjustar.getStyleClass().add("alerta-estoque-baixo-btn");
            btnAjustar.setOnAction(event -> acaoAjustarLimite.accept(alerta));

            headerItem.getChildren().addAll(spacer, btnAjustar);
        }

        Label labelDetalhe = new Label(
                "Quantidade atual: " + alerta.quantidadeAtual() + " un."
                + "  |  Limite mínimo: " + alerta.limiteMinimo() + " un."
        );
        labelDetalhe.getStyleClass().add("alerta-estoque-baixo-detalhe");

        item.getChildren().addAll(headerItem, labelDetalhe);
        return item;
    }

    static VBox criarItemAlertaVencido(Estoque estoque, Consumer<Estoque> acaoDescarte) {
        VBox item = criarCardAlertaCritico(
                estoque,
                "alerta-vencido-item",
                "alerta-vencido-medicamento",
                "VENCIDO",
                "alerta-vencido-tag",
                "Vencido em: ",
                "alerta-vencido-detalhe",
                acaoDescarte
        );
        return item;
    }

    static VBox criarItemAlertaMes(Estoque estoque) {
        return criarCardAlertaCritico(
                estoque,
                "alerta-mes-item",
                "alerta-mes-medicamento",
                "VENCE NESTE MÊS",
                "alerta-mes-tag",
                "Data exata de vencimento: ",
                "alerta-mes-detalhe",
                null
        );
    }

    static VBox criarItemAlerta60Dias(Estoque estoque) {
        VBox item = new VBox(2);
        item.getStyleClass().add("alerta-vencimento-item");

        Label labelMed = new Label(formatarNomeMedicamento(estoque));
        labelMed.getStyleClass().add("alerta-vencimento-medicamento");

        Label labelDetalhe = new Label(formatarDetalheAlerta(estoque, "Vence em: ", false));
        labelDetalhe.getStyleClass().add("alerta-vencimento-detalhe");

        item.getChildren().addAll(labelMed, labelDetalhe);
        return item;
    }

    private static VBox criarCardAlertaCritico(
            Estoque estoque,
            String itemStyleClass,
            String medicamentoStyleClass,
            String tagTexto,
            String tagStyleClass,
            String prefixoData,
            String detalheStyleClass,
            Consumer<Estoque> acaoDescarte) {

        VBox item = new VBox(4);
        item.getStyleClass().add(itemStyleClass);

        HBox headerItem = new HBox(10);
        headerItem.setAlignment(Pos.CENTER_LEFT);

        Label labelMed = new Label(formatarNomeMedicamento(estoque));
        labelMed.getStyleClass().add(medicamentoStyleClass);

        Label tag = new Label(tagTexto);
        tag.getStyleClass().add(tagStyleClass);

        headerItem.getChildren().addAll(labelMed, tag);

        if (acaoDescarte != null && estoque.getMedicamento() != null) {
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);

            Button btnDescartar = new Button("Descartar");
            btnDescartar.getStyleClass().add("alerta-vencido-btn");
            btnDescartar.setOnAction(event -> acaoDescarte.accept(estoque));

            headerItem.getChildren().addAll(spacer, btnDescartar);
        }

        Label labelDetalhe = new Label(formatarDetalheAlerta(estoque, prefixoData, true));
        labelDetalhe.getStyleClass().add(detalheStyleClass);

        item.getChildren().addAll(headerItem, labelDetalhe);
        return item;
    }

    private static String formatarNomeMedicamento(Estoque estoque) {
        String nomeMed = estoque.getPrincipioAtivo() != null
                ? estoque.getPrincipioAtivo()
                : "Medicamento #" + estoque.getId();
        if (estoque.getDose() != null && !estoque.getDose().isBlank()) {
            nomeMed += " " + estoque.getDose();
        }
        return nomeMed;
    }

    private static String formatarDetalheAlerta(
            Estoque estoque,
            String prefixoData,
            boolean incluirPrincipioAtivo) {

        StringBuilder detalhe = new StringBuilder();
        if (incluirPrincipioAtivo && estoque.getPrincipioAtivo() != null) {
            detalhe.append("Princípio Ativo: ").append(estoque.getPrincipioAtivo()).append("  |  ");
        }
        if (estoque.getLote() != null && !estoque.getLote().isBlank()) {
            detalhe.append("Lote: ").append(estoque.getLote()).append("  |  ");
        }
        if (estoque.getDataValidade() != null) {
            detalhe.append(prefixoData).append(estoque.getDataValidade().format(FORMATO_DATA));
        }
        if (estoque.getQuantidade() != null) {
            detalhe.append("  |  Qtd disponível: ").append(estoque.getQuantidade());
        }
        return detalhe.toString();
    }
}
