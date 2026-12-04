package com.gem.view;

import com.gem.model.CargoProfissional;
import com.gem.model.Estoque;
import com.gem.model.Medicamento;
import com.gem.model.TipoMed;
import com.gem.model.Usuario;
import com.gem.reps.EstoqueRepository;
import com.gem.security.SessaoUsuario;
import com.gem.service.AlertaEstoqueBaixoService;
import com.gem.service.AlertaEstoqueBaixoService.AlertaEstoqueBaixo;
import com.gem.service.EstoqueService;

import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Component
public class EstoqueViewController {

    private static final DateTimeFormatter FORMATO_DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @FXML
    private Label usuarioLabel;

    @FXML
    private Label headerNomeLabel;

    @FXML
    private Label headerCargoLabel;

    @FXML
    private Label headerAvatarLabel;

    @FXML
    private Label sidebarAvatarLabel;

    @FXML
    private Label totalMedicamentosLabel;

    @FXML
    private TextField campoBusca;

    /** Container onde são criados os checkboxes de classe terapêutica (US-19). */
    @FXML
    private HBox filtroClasseBox;

    @FXML
    private Button btnLimparFiltros;

    @FXML
    private CheckBox checkApenasVencidos;

    @FXML
    private CheckBox checkApenasEstoqueBaixo;

    @FXML
    private VBox alertaVencidosBanner;

    @FXML
    private Label alertaVencidosBadge;

    @FXML
    private Label alertaVencidosResumoLabel;

    @FXML
    private Button btnVerVencidos;

    @FXML
    private VBox alertaEstoqueBaixoBanner;

    @FXML
    private Label alertaEstoqueBaixoBadge;

    @FXML
    private Label alertaEstoqueBaixoResumoLabel;

    @FXML
    private Button btnVerEstoqueBaixo;

    @FXML
    private TableView<Estoque> estoqueTable;

    @FXML
    private TableColumn<Estoque, String> medicamentoColumn;

    @FXML
    private TableColumn<Estoque, String> categoriaColumn;

    @FXML
    private TableColumn<Estoque, String> estoqueColumn;

    @FXML
    private TableColumn<Estoque, String> limiteColumn;

    @FXML
    private TableColumn<Estoque, String> loteColumn;

    @FXML
    private TableColumn<Estoque, String> validadeColumn;

    @FXML
    private TableColumn<Estoque, Estoque> statusColumn;

    @FXML
    private TableColumn<Estoque, Estoque> acoesColumn;

    @FXML
    private Button btnConfigurarLimitePadrao;

    @FXML
    private Button btnCadastrarMedicamento;

    @FXML
    private Button btnHistorico;

    private final EstoqueRepository estoqueRepository;
    private final EstoqueService estoqueService;
    private final AlertaEstoqueBaixoService alertaEstoqueBaixoService;
    private final SessaoUsuario sessaoUsuario;
    private final ViewManager viewManager;

    private final ObservableList<Estoque> listaEstoque = FXCollections.observableArrayList();
    private FilteredList<Estoque> listaFiltrada;

    private final Set<TipoMed> classesSelecionadas = EnumSet.noneOf(TipoMed.class);
    private final List<CheckBox> checkboxesClasse = new ArrayList<>();
    private final Label placeholderLabel = new Label();

    public EstoqueViewController(
            EstoqueRepository estoqueRepository,
            EstoqueService estoqueService,
            AlertaEstoqueBaixoService alertaEstoqueBaixoService,
            SessaoUsuario sessaoUsuario,
            ViewManager viewManager) {
        this.estoqueRepository = estoqueRepository;
        this.estoqueService = estoqueService;
        this.alertaEstoqueBaixoService = alertaEstoqueBaixoService;
        this.sessaoUsuario = sessaoUsuario;
        this.viewManager = viewManager;
    }

    @FXML
    private void initialize() {
        carregarUsuario();
        configurarColunas();
        configurarFiltroClasse();
        carregarDados();
        configurarFiltroBusca();
    }

    private void carregarUsuario() {
        if (!sessaoUsuario.estaAutenticado()) {
            return;
        }

        Usuario usuario = sessaoUsuario.getUsuarioAtual();
        if (usuario == null || usuario.getCargo() == null) {
            return;
        }

        CargoProfissional cargoEnum = usuario.getCargo();
        String cargo = cargoEnum.name();

        if (usuarioLabel != null) {
            usuarioLabel.setText(cargo);
        }

        if (headerNomeLabel != null) {
            headerNomeLabel.setText(formatarCargo(cargo));
        }

        if (headerCargoLabel != null) {
            headerCargoLabel.setText(switch (cargoEnum) {
                case COORDENADOR -> "Coordenação Geral";
                case FUNCIONARIO_CAF -> "Farmácia Hospitalar";
                case FUNCIONARIO_SAT -> "Técnico de Enfermagem";
            });
        }

        if (headerAvatarLabel != null) {
            headerAvatarLabel.setText(obterIniciais(cargo));
        }

        if (sidebarAvatarLabel != null) {
            sidebarAvatarLabel.setText(obterIniciais(cargo));
        }

        // Se o usuário não for Coordenador, oculta ações de cadastro, configuração de limite, remoção e histórico
        boolean isCoordenador = cargoEnum == CargoProfissional.COORDENADOR;

        if (btnConfigurarLimitePadrao != null) {
            btnConfigurarLimitePadrao.setVisible(isCoordenador);
            btnConfigurarLimitePadrao.setManaged(isCoordenador);
        }

        if (btnCadastrarMedicamento != null) {
            btnCadastrarMedicamento.setVisible(isCoordenador);
            btnCadastrarMedicamento.setManaged(isCoordenador);
        }

        if (btnHistorico != null) {
            btnHistorico.setVisible(isCoordenador);
            btnHistorico.setManaged(isCoordenador);
        }

        if (acoesColumn != null) {
            acoesColumn.setVisible(isCoordenador);
        }
    }

    private void configurarColunas() {
        // Coluna Medicamento (Princípio Ativo + Dose)
        medicamentoColumn.setCellValueFactory(cellData -> {
            Estoque e = cellData.getValue();
            String nome = e.getPrincipioAtivo() != null ? e.getPrincipioAtivo() : "Sem nome";
            String dose = e.getDose() != null ? e.getDose() : "";
            return new SimpleStringProperty(nome + (dose.isBlank() ? "" : " " + dose));
        });

        // Coluna Categoria
        categoriaColumn.setCellValueFactory(cellData -> {
            Estoque e = cellData.getValue();
            String cat = e.getTipoMed() != null ? formatarTipoMed(e.getTipoMed().name()) : "Geral";
            return new SimpleStringProperty(cat);
        });

        // Coluna Quantidade Estoque
        estoqueColumn.setCellValueFactory(cellData -> {
            Estoque e = cellData.getValue();
            int qtd = e.getQuantidade() != null ? e.getQuantidade() : 0;
            return new SimpleStringProperty(qtd + " un.");
        });

        // Coluna Limite Mínimo Configurado
        if (limiteColumn != null) {
            limiteColumn.setCellValueFactory(cellData -> {
                Estoque e = cellData.getValue();
                int limite = alertaEstoqueBaixoService.obterLimiteEfetivo(e);
                boolean personalizado = e.getMedicamento() != null && e.getMedicamento().getEstoqueMinimo() != null;
                return new SimpleStringProperty(limite + " un." + (personalizado ? "" : " (padrão)"));
            });
        }

        // Coluna Lote
        loteColumn.setCellValueFactory(cellData -> {
            Estoque e = cellData.getValue();
            String lote = e.getLote() != null && !e.getLote().isBlank()
                    ? "Lote " + e.getLote()
                    : "Lote Geral";
            return new SimpleStringProperty(lote);
        });

        // Coluna Validade (US-18 + destaque de vencido)
        if (validadeColumn != null) {
            validadeColumn.setCellValueFactory(cellData -> {
                LocalDate validade = cellData.getValue().getDataValidade();
                return new SimpleStringProperty(validade != null ? validade.format(FORMATO_DATA) : "—");
            });
            validadeColumn.setCellFactory(col -> new TableCell<>() {
                @Override
                protected void updateItem(String item, boolean empty) {
                    super.updateItem(item, empty);
                    getStyleClass().remove("validade-vencida-cell");

                    Estoque estoque = getTableRow() != null ? getTableRow().getItem() : null;
                    if (empty || estoque == null) {
                        setText(null);
                    } else if (estoque.isVencido()) {
                        setText((item != null ? item : "—") + " (VENCIDO)");
                        getStyleClass().add("validade-vencida-cell");
                    } else {
                        setText(item);
                    }
                }
            });
        }

        // Coluna Status com pill badges coloridos
        statusColumn.setCellValueFactory(cellData -> new SimpleObjectProperty<>(cellData.getValue()));
        statusColumn.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(Estoque item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                    setText(null);
                } else {
                    int qtd = item.getQuantidade() != null ? item.getQuantidade() : 0;
                    int limite = alertaEstoqueBaixoService.obterLimiteEfetivo(item);
                    boolean baixo = alertaEstoqueBaixoService.estaEmEstoqueBaixo(item, listaEstoque);
                    Label pill = new Label();
                    if (item.isVencido()) {
                        pill.setText("VENCIDO");
                        pill.getStyleClass().add("pill-status-vencido");
                    } else if (baixo) {
                        pill.setText("Estoque Baixo");
                        pill.getStyleClass().add("pill-status-baixo");
                    } else if (qtd > Math.max(50, limite)) {
                        pill.setText("Normal");
                        pill.getStyleClass().add("pill-status-normal");
                    } else {
                        pill.setText("Atenção");
                        pill.getStyleClass().add("pill-status-atencao");
                    }

                    HBox container = new HBox(pill);
                    container.setAlignment(Pos.CENTER);
                    setGraphic(container);
                    setText(null);
                }
            }
        });

        // Destaque visual em vermelho (vencido) ou âmbar (estoque baixo) na linha inteira
        estoqueTable.setRowFactory(tv -> new TableRow<>() {
            @Override
            protected void updateItem(Estoque item, boolean empty) {
                super.updateItem(item, empty);
                getStyleClass().removeAll("row-vencido", "row-estoque-baixo");
                if (!empty && item != null) {
                    if (item.isVencido()) {
                        getStyleClass().add("row-vencido");
                    } else if (alertaEstoqueBaixoService.estaEmEstoqueBaixo(item, listaEstoque)) {
                        getStyleClass().add("row-estoque-baixo");
                    }
                }
            }
        });

        // Coluna Ações: Ajuste de limite e Remoção (somente Coordenador)
        acoesColumn.setCellValueFactory(cellData -> new SimpleObjectProperty<>(cellData.getValue()));
        acoesColumn.setCellFactory(col -> new TableCell<>() {

            private final Button btnLimite = new Button("Limite");
            private final Button btnRemover = new Button("Remover");

            {
                btnLimite.getStyleClass().add("action-limite-link");
                btnLimite.setOnAction(event -> {
                    Estoque item = getItem();
                    abrirAjusteLimiteMedicamento(item);
                });

                btnRemover.getStyleClass().add("action-remover-link");
                btnRemover.setOnAction(event -> {
                    Estoque item = getItem();
                    abrirRemoverMedicamento(item != null ? item.getMedicamento() : null);
                });
            }

            @Override
            protected void updateItem(Estoque item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                } else {
                    btnLimite.setVisible(item.getMedicamento() != null);
                    btnLimite.setManaged(item.getMedicamento() != null);
                    HBox box = new HBox(6, btnLimite, btnRemover);
                    box.setAlignment(Pos.CENTER);
                    setGraphic(box);
                }
            }
        });

        // Mensagem exibida quando nenhum item corresponde aos filtros (US-18)
        placeholderLabel.setStyle("-fx-text-fill: #64748B; -fx-font-size: 14px;");
        estoqueTable.setPlaceholder(placeholderLabel);
    }

    /** US-19: um checkbox por classe terapêutica, permitindo selecionar uma ou mais. */
    private void configurarFiltroClasse() {
        if (filtroClasseBox == null) {
            return;
        }

        for (TipoMed tipo : TipoMed.values()) {
            CheckBox checkBox = new CheckBox(formatarTipoMed(tipo.name()));
            checkBox.setStyle("-fx-text-fill: #0F172A; -fx-font-size: 13px;");

            checkBox.selectedProperty().addListener((observable, anterior, marcado) -> {
                if (marcado) {
                    classesSelecionadas.add(tipo);
                } else {
                    classesSelecionadas.remove(tipo);
                }
                aplicarFiltros();
            });

            checkboxesClasse.add(checkBox);
            filtroClasseBox.getChildren().add(checkBox);
        }

        if (checkApenasVencidos != null) {
            checkApenasVencidos.selectedProperty().addListener((observable, anterior, marcado) -> {
                atualizarTextoBotaoVencidos(marcado);
                aplicarFiltros();
            });
        }

        if (checkApenasEstoqueBaixo != null) {
            checkApenasEstoqueBaixo.selectedProperty().addListener((observable, anterior, marcado) -> {
                atualizarTextoBotaoEstoqueBaixo(marcado);
                aplicarFiltros();
            });
        }
    }

    private void carregarDados() {
        try {
            List<Estoque> itens = estoqueRepository.findAllAtivos();
            listaEstoque.setAll(itens);

            listaFiltrada = new FilteredList<>(listaEstoque, p -> true);
            estoqueTable.setItems(listaFiltrada);

            atualizarAlertaVencidos(itens);
            atualizarAlertaEstoqueBaixo();
            aplicarFiltros();

        } catch (Exception e) {
            e.printStackTrace();
            mostrarErro("Não foi possível carregar os dados de estoque.");
        }
    }

    private void atualizarAlertaEstoqueBaixo() {
        if (alertaEstoqueBaixoBanner == null) {
            return;
        }

        List<AlertaEstoqueBaixo> alertas = alertaEstoqueBaixoService.buscarMedicamentosComEstoqueBaixo();
        if (alertas.isEmpty()) {
            alertaEstoqueBaixoBanner.setVisible(false);
            alertaEstoqueBaixoBanner.setManaged(false);
            return;
        }

        if (alertaEstoqueBaixoBadge != null) {
            int total = alertas.size();
            alertaEstoqueBaixoBadge.setText(total + (total == 1 ? " medicamento" : " medicamentos"));
        }

        if (alertaEstoqueBaixoResumoLabel != null) {
            String resumo = alertas.stream()
                    .map(a -> a.nomeMedicamento() + " (" + a.quantidadeAtual() + " un. / mín. " + a.limiteMinimo() + ")")
                    .collect(java.util.stream.Collectors.joining("  •  "));
            alertaEstoqueBaixoResumoLabel.setText(resumo);
        }

        alertaEstoqueBaixoBanner.setVisible(true);
        alertaEstoqueBaixoBanner.setManaged(true);
    }

    @FXML
    public void alternarFiltroEstoqueBaixo() {
        if (checkApenasEstoqueBaixo != null) {
            checkApenasEstoqueBaixo.setSelected(!checkApenasEstoqueBaixo.isSelected());
        }
    }

    private void atualizarTextoBotaoEstoqueBaixo(boolean apenasBaixo) {
        if (btnVerEstoqueBaixo != null) {
            btnVerEstoqueBaixo.setText(apenasBaixo ? "Mostrar todos" : "Ver estoque baixo");
        }
    }

    @FXML
    public void configurarLimitePadrao() {
        Usuario usuario = sessaoUsuario.getUsuarioAtual();
        if (LimiteEstoqueDialogHelper.abrirDialogoLimitePadrao(alertaEstoqueBaixoService, usuario)) {
            carregarDados();
            estoqueTable.refresh();
        }
    }

    private void abrirAjusteLimiteMedicamento(Estoque item) {
        if (item == null || item.getMedicamento() == null) {
            return;
        }
        Usuario usuario = sessaoUsuario.getUsuarioAtual();
        int qtdAtual = alertaEstoqueBaixoService.calcularQuantidadeUtilDoMedicamento(item, listaEstoque);
        if (LimiteEstoqueDialogHelper.abrirDialogoLimiteMedicamento(
                alertaEstoqueBaixoService,
                usuario,
                item.getMedicamento(),
                qtdAtual)) {
            carregarDados();
            estoqueTable.refresh();
        }
    }

    private void atualizarAlertaVencidos(List<Estoque> itens) {
        if (alertaVencidosBanner == null) {
            return;
        }

        long qtdVencidos = itens.stream()
                .filter(e -> e.isVencido() && (e.getQuantidade() == null || e.getQuantidade() > 0))
                .count();

        if (qtdVencidos == 0) {
            alertaVencidosBanner.setVisible(false);
            alertaVencidosBanner.setManaged(false);
            return;
        }

        if (alertaVencidosBadge != null) {
            alertaVencidosBadge.setText(qtdVencidos + (qtdVencidos == 1 ? " vencido" : " vencidos"));
        }

        if (alertaVencidosResumoLabel != null) {
            alertaVencidosResumoLabel.setText(
                    "Há " + qtdVencidos + (qtdVencidos == 1 ? " lote com data de validade vencida" : " lotes com data de validade vencida")
                    + " em estoque. A saída está bloqueada — realize o descarte ou ação corretiva.");
        }

        alertaVencidosBanner.setVisible(true);
        alertaVencidosBanner.setManaged(true);
    }

    @FXML
    public void alternarFiltroVencidos() {
        if (checkApenasVencidos != null) {
            checkApenasVencidos.setSelected(!checkApenasVencidos.isSelected());
        }
    }

    private void atualizarTextoBotaoVencidos(boolean apenasVencidos) {
        if (btnVerVencidos != null) {
            btnVerVencidos.setText(apenasVencidos ? "Mostrar todos" : "Ver apenas vencidos");
        }
    }

    /** US-18: a busca é aplicada em tempo real, a cada tecla digitada. */
    private void configurarFiltroBusca() {
        if (campoBusca != null) {
            campoBusca.textProperty().addListener((observable, anterior, novo) -> aplicarFiltros());
        }
    }

    /**
     * Combina busca (princípio ativo / dose / lote) e classes selecionadas.
     * O item só aparece se atender a TODOS os critérios ativos.
     */
    private void aplicarFiltros() {
        if (listaFiltrada == null) {
            return;
        }

        String termo = campoBusca != null ? campoBusca.getText() : "";
        Set<TipoMed> classes = EnumSet.copyOf(classesSelecionadas);
        boolean apenasVencidos = checkApenasVencidos != null && checkApenasVencidos.isSelected();
        boolean apenasEstoqueBaixo = checkApenasEstoqueBaixo != null && checkApenasEstoqueBaixo.isSelected();

        listaFiltrada.setPredicate(estoque ->
                estoqueService.corresponde(estoque, termo, classes, apenasVencidos)
                && (!apenasEstoqueBaixo || alertaEstoqueBaixoService.estaEmEstoqueBaixo(estoque, listaEstoque))
        );

        boolean filtrosAtivos = (termo != null && !termo.isBlank())
                || !classes.isEmpty()
                || apenasVencidos
                || apenasEstoqueBaixo;
        placeholderLabel.setText(filtrosAtivos
                ? "Nenhum resultado encontrado para os filtros aplicados."
                : "Nenhum medicamento em estoque.");

        atualizarContador();
    }

    @FXML
    public void limparFiltros() {
        if (campoBusca != null) {
            campoBusca.clear();
        }
        checkboxesClasse.forEach(checkBox -> checkBox.setSelected(false));
        if (checkApenasVencidos != null) {
            checkApenasVencidos.setSelected(false);
        }
        if (checkApenasEstoqueBaixo != null) {
            checkApenasEstoqueBaixo.setSelected(false);
        }
        aplicarFiltros();
    }

    private void atualizarContador() {
        if (totalMedicamentosLabel != null && listaFiltrada != null) {
            int total = listaFiltrada.size();
            totalMedicamentosLabel.setText(total + (total == 1 ? " medicamento encontrado" : " medicamentos encontrados"));
        }
    }

    // -------------------------------------------------------------------------
    // Ações de Navegação
    // -------------------------------------------------------------------------

    @FXML
    public void abrirCadastroMedicamento() {
        try {
            Stage stage = (Stage) estoqueTable.getScene().getWindow();
            viewManager.mostrarCadastroMedicamento(stage);
        } catch (Exception e) {
            e.printStackTrace();
            mostrarErro("Não foi possível abrir o cadastro de medicamentos.");
        }
    }

    @FXML
    public void abrirRemoverMedicamento() {
        abrirRemoverMedicamento(null);
    }

    private void abrirRemoverMedicamento(Medicamento medicamento) {
        try {
            Stage stage = (Stage) estoqueTable.getScene().getWindow();
            viewManager.mostrarRemoverMedicamento(stage, medicamento);
        } catch (Exception e) {
            e.printStackTrace();
            mostrarErro("Não foi possível abrir a remoção de medicamentos.");
        }
    }

    @FXML
    public void abrirMovimentacao() {
        try {
            Stage stage = (Stage) estoqueTable.getScene().getWindow();
            Usuario usuario = sessaoUsuario.getUsuarioAtual();
            if (usuario != null && usuario.getCargo() != null) {
                switch (usuario.getCargo()) {
                    case COORDENADOR -> viewManager.mostrarCoordenador(stage);
                    case FUNCIONARIO_CAF -> viewManager.mostrarMovimentacao(stage);
                    case FUNCIONARIO_SAT -> viewManager.mostrarTecnico(stage);
                }
            } else {
                viewManager.mostrarCoordenador(stage);
            }
        } catch (Exception e) {
            e.printStackTrace();
            mostrarErro("Não foi possível abrir a movimentação.");
        }
    }

    @FXML
    public void abrirHistorico() {
        try {
            Stage stage = (Stage) estoqueTable.getScene().getWindow();
            viewManager.mostrarHistorico(stage);
        } catch (Exception e) {
            e.printStackTrace();
            mostrarErro("Não foi possível abrir o histórico.");
        }
    }

    @FXML
    public void sair() {
        try {
            sessaoUsuario.encerrar();
            Stage stage = (Stage) estoqueTable.getScene().getWindow();
            viewManager.mostrarLogin(stage);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private String formatarCargo(String cargo) {
        if (cargo == null) return "Usuário";
        return switch (cargo) {
            case "COORDENADOR" -> "Coordenador";
            case "FUNCIONARIO_CAF" -> "Farmacêutico";
            case "FUNCIONARIO_SAT" -> "Técnico de Enfermagem";
            default -> cargo;
        };
    }

    private String obterIniciais(String texto) {
        if (texto == null || texto.isBlank()) return "GE";
        if (texto.contains("_")) {
            String[] partes = texto.split("_");
            return ("" + partes[0].charAt(0) + partes[1].charAt(0)).toUpperCase();
        }
        return texto.length() >= 2 ? texto.substring(0, 2).toUpperCase() : texto.toUpperCase();
    }

    private String formatarTipoMed(String tipo) {
        return switch (tipo) {
            case "CONTROLADO" -> "Controlado";
            case "ANTIBIOTICO" -> "Antibiótico";
            case "COMUM" -> "Comum";
            default -> tipo;
        };
    }

    private void mostrarErro(String mensagem) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("GEM");
        alert.setHeaderText(null);
        alert.setContentText(mensagem);
        alert.showAndWait();
    }
  
    @FXML
    public void voltar() {
        try {
            Stage stage = obterStage();
            if (stage != null) {
                viewManager.voltar(stage);
            }
        } catch (Exception e) {
            e.printStackTrace();
            mostrarErro("Não foi possível voltar à tela anterior.");
        }
    }

    @FXML
    private void minimizarJanela() {
        Stage stage = obterStage();
        if (stage != null) {
            viewManager.minimizar(stage);
        }
    }

    @FXML
    private void maximizarJanela() {
        Stage stage = obterStage();
        if (stage != null) {
            viewManager.alternarMaximizar(stage);
        }
    }

    @FXML
    private void fecharJanela() {
        Stage stage = obterStage();
        if (stage != null) {
            viewManager.fechar(stage);
        }
    }

    private Stage obterStage() {
        if (estoqueTable != null && estoqueTable.getScene() != null) {
            return (Stage) estoqueTable.getScene().getWindow();
        }
        if (usuarioLabel != null && usuarioLabel.getScene() != null) {
            return (Stage) usuarioLabel.getScene().getWindow();
        }
        return null;
    }
}