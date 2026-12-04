package com.gem.view;

import com.gem.controller.MovimentacaoController;
import com.gem.model.CargoProfissional;
import com.gem.model.Estoque;
import com.gem.model.Historico;
import com.gem.model.SetorHosp;
import com.gem.model.Usuario;
import com.gem.reps.EstoqueRepository;
import com.gem.security.SessaoUsuario;
import com.gem.service.AlertaEstoqueBaixoService;
import com.gem.service.AlertaEstoqueBaixoService.AlertaEstoqueBaixo;
import com.gem.service.AlertaVencimentoService;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

@Component
public class MovimentacaoViewController {

    @FXML
    private Label usuarioLabel;

    @FXML
    private Label acessoLabel;

    @FXML
    private Label resumoDispensadorLabel;

    @FXML
    private Label resumoDataHoraLabel;

    @FXML
    private Label resumoDestinoLabel;

    @FXML
    private Label resumoItemLabel;

    @FXML
    private TextField setorField;

    @FXML
    private TextField medicamentoField;

    @FXML
    private ComboBox<Estoque> medicamentoComboBox;

    @FXML
    private TextField quantidadeField;

    @FXML
    private TextField motivoField;

    @FXML
    private ComboBox<String> setorComboBox;

    // US-22: campo de busca por princípio ativo
    @FXML
    private TextField buscaMedicamentoField;

    // US-22: label informativo quando nenhum resultado é encontrado
    @FXML
    private Label semResultadoLabel;

    // Alertas máximos: medicamentos já vencidos — somente COORDENADOR e FUNCIONARIO_CAF
    @FXML
    private VBox alertasVencidosContainer;

    @FXML
    private VBox alertasVencidosLista;

    @FXML
    private Label alertasVencidosBadge;

    // Alertas de vencimento (60 dias) — somente COORDENADOR e FUNCIONARIO_CAF
    @FXML
    private VBox alertasContainer;

    @FXML
    private VBox alertasLista;

    @FXML
    private Label alertasBadge;

    // Alertas críticos: mês de vencimento — somente COORDENADOR e FUNCIONARIO_CAF
    @FXML
    private VBox alertasMesContainer;

    @FXML
    private VBox alertasMesLista;

    @FXML
    private Label alertasMesBadge;

    // Alertas de estoque baixo — somente COORDENADOR e FUNCIONARIO_CAF
    @FXML
    private VBox alertasEstoqueBaixoContainer;

    @FXML
    private VBox alertasEstoqueBaixoLista;

    @FXML
    private Label alertasEstoqueBaixoBadge;

    // cache de todos os itens ativos do estoque para filtragem local
    private List<Estoque> todosItensEstoque = List.of();

    private final MovimentacaoController movimentacaoController;
    private final SessaoUsuario sessaoUsuario;
    private final ViewManager viewManager;
    private final EstoqueRepository estoqueRepository;
    private final AlertaVencimentoService alertaVencimentoService;
    private final AlertaEstoqueBaixoService alertaEstoqueBaixoService;

    private static final java.time.format.DateTimeFormatter FORMATO_DATA =
            java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public MovimentacaoViewController(
            MovimentacaoController movimentacaoController,
            SessaoUsuario sessaoUsuario,
            ViewManager viewManager,
            EstoqueRepository estoqueRepository,
            AlertaVencimentoService alertaVencimentoService,
            AlertaEstoqueBaixoService alertaEstoqueBaixoService) {
        this.movimentacaoController = movimentacaoController;
        this.sessaoUsuario = sessaoUsuario;
        this.viewManager = viewManager;
        this.estoqueRepository = estoqueRepository;
        this.alertaVencimentoService = alertaVencimentoService;
        this.alertaEstoqueBaixoService = alertaEstoqueBaixoService;
    }

    @FXML
    private void initialize() {

        if (!sessaoUsuario.estaAutenticado()) {
            return;
        }

        Usuario usuario = sessaoUsuario.getUsuarioAtual();

        usuarioLabel.setText(
                usuario.getCargo().name());

        acessoLabel.setText(
                "Acesso: " + formatarCargo(usuario));

        resumoDispensadorLabel.setText(
                formatarCargo(usuario));

        if (setorComboBox != null) {

            setorComboBox.getItems().clear();

            for (SetorHosp setor : SetorHosp.values()) {
                setorComboBox.getItems().add(
                        formatarSetor(setor));
            }
        }

        carregarComboMedicamentos();

        // US-22: busca em tempo real por princípio ativo
        if (buscaMedicamentoField != null) {
            buscaMedicamentoField.textProperty().addListener(
                    (obs, anterior, atual) -> filtrarMedicamentos(atual));
        }

        // Alertas de vencimento: somente COORDENADOR e FUNCIONARIO_CAF
        if (isCoordenadorOuFarmaceutico(usuario)) {
            carregarAlertas();
        }
    }

    private boolean isCoordenadorOuFarmaceutico(Usuario usuario) {
        return usuario != null && (usuario.getCargo() == CargoProfissional.COORDENADOR
                || usuario.getCargo() == CargoProfissional.FUNCIONARIO_CAF);
    }

    private void carregarAlertas() {
        carregarAlertasVencidos();
        carregarAlertasMes();
        carregarAlertas60Dias();
        carregarAlertasEstoqueBaixo();
    }

    private void carregarAlertasVencidos() {
        List<Estoque> lotesVencidos = alertaVencimentoService.buscarLotesVencidos();
        Usuario usuario = sessaoUsuario.getUsuarioAtual();
        boolean podeDescartar = usuario != null && usuario.getCargo() == CargoProfissional.COORDENADOR;

        AlertaVencimentoCardHelper.atualizarSecaoAlerta(
                alertasVencidosContainer,
                alertasVencidosLista,
                alertasVencidosBadge,
                lotesVencidos,
                estoque -> AlertaVencimentoCardHelper.criarItemAlertaVencido(
                        estoque,
                        podeDescartar ? this::abrirRemocaoParaDescarte : null
                )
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
        Usuario usuario = sessaoUsuario.getUsuarioAtual();
        boolean podeAjustar = usuario != null && usuario.getCargo() == CargoProfissional.COORDENADOR;

        AlertaVencimentoCardHelper.atualizarSecaoAlerta(
                alertasEstoqueBaixoContainer,
                alertasEstoqueBaixoLista,
                alertasEstoqueBaixoBadge,
                itensBaixos,
                alerta -> AlertaVencimentoCardHelper.criarItemAlertaEstoqueBaixo(
                        alerta,
                        podeAjustar ? this::abrirAjusteLimiteAlerta : null
                )
        );
    }

    private void abrirAjusteLimiteAlerta(AlertaEstoqueBaixo alerta) {
        Usuario usuario = sessaoUsuario.getUsuarioAtual();
        if (LimiteEstoqueDialogHelper.abrirDialogoLimiteMedicamento(
                alertaEstoqueBaixoService,
                usuario,
                alerta.medicamento(),
                alerta.quantidadeAtual())) {
            carregarAlertas();
            carregarComboMedicamentos();
        }
    }

    private void abrirRemocaoParaDescarte(Estoque estoque) {
        try {
            Stage stage = obterStage();
            if (stage != null && estoque != null && estoque.getMedicamento() != null) {
                viewManager.mostrarRemoverMedicamento(stage, estoque.getMedicamento());
            }
        } catch (Exception e) {
            e.printStackTrace();
            mostrarErro("Não foi possível abrir a remoção de medicamentos.");
        }
    }

    private void carregarComboMedicamentos() {
        if (medicamentoComboBox == null || estoqueRepository == null) {
            return;
        }

        // US-22: carrega todos os itens ativos e guarda em cache local
        todosItensEstoque = estoqueRepository.findAllAtivos();

        aplicarConverterEstoque();
        filtrarMedicamentos(buscaMedicamentoField != null ? buscaMedicamentoField.getText() : "");
    }

    /**
     * US-22: filtra o ComboBox de medicamentos em tempo real conforme o
     * princípio ativo digitado. A filtragem é feita sobre o cache local
     * para não disparar queries a cada tecla pressionada.
     */
    private void filtrarMedicamentos(String termo) {
        if (medicamentoComboBox == null) {
            return;
        }

        List<Estoque> filtrados;

        if (termo == null || termo.isBlank()) {
            filtrados = todosItensEstoque;
        } else {
            String termoNorm = normalizar(termo);
            filtrados = todosItensEstoque.stream()
                    .filter(e -> {
                        String pa = e.getPrincipioAtivo();
                        return pa != null && normalizar(pa).contains(termoNorm);
                    })
                    .toList();
        }

        medicamentoComboBox.setItems(FXCollections.observableArrayList(filtrados));

        // US-22: exibe aviso quando nenhum resultado é encontrado
        if (semResultadoLabel != null) {
            semResultadoLabel.setVisible(filtrados.isEmpty() && termo != null && !termo.isBlank());
            semResultadoLabel.setManaged(filtrados.isEmpty() && termo != null && !termo.isBlank());
        }

        // abre o popup somente se houver resultados e o campo não estiver vazio
        if (!filtrados.isEmpty() && termo != null && !termo.isBlank()) {
            if (!medicamentoComboBox.isShowing()) {
                medicamentoComboBox.show();
            }
        }
    }

    /** Ignora maiúsculas/minúsculas e acentos para a busca. */
    private String normalizar(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .trim();
    }

    private void aplicarConverterEstoque() {
        StringConverter<Estoque> converter = new StringConverter<>() {
            @Override
            public String toString(Estoque estoque) {
                if (estoque == null) {
                    return "";
                }
                StringBuilder sb = new StringBuilder();
                if (estoque.getPrincipioAtivo() != null) {
                    sb.append(estoque.getPrincipioAtivo());
                } else {
                    sb.append("Item #").append(estoque.getId());
                }

                if (estoque.getDose() != null && !estoque.getDose().isBlank()) {
                    sb.append(" ").append(estoque.getDose());
                }

                if (estoque.getLote() != null && !estoque.getLote().isBlank()) {
                    sb.append(" | Lote: ").append(estoque.getLote());
                }

                if (estoque.getDataValidade() != null) {
                    sb.append(" | Val: ").append(
                            estoque.getDataValidade().format(FORMATO_DATA));
                }

                if (estoque.getQuantidade() != null) {
                    sb.append(" (Saldo: ").append(estoque.getQuantidade()).append(")");
                }

                if (estoque.isVencido()) {
                    sb.append(" [VENCIDO]");
                }

                return sb.toString();
            }

            @Override
            public Estoque fromString(String string) {
                return null;
            }
        };

        medicamentoComboBox.setConverter(converter);
        medicamentoComboBox.setCellFactory(listView -> new ListCell<>() {
            @Override
            protected void updateItem(Estoque item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(converter.toString(item));
                    if (item.isVencido()) {
                        setStyle("-fx-text-fill: #B91C1C; -fx-font-weight: bold;");
                    } else {
                        setStyle("");
                    }
                }
            }
        });
    }

    @FXML
    private void confirmarSaida() {

        Usuario usuario = sessaoUsuario.getUsuarioAtual();

        if (usuario == null) {

            mostrarErro(
                    "Usuário não autenticado.");

            return;
        }

        Integer estoqueId = obterEstoqueId();

        if (medicamentoComboBox != null && medicamentoComboBox.getValue() != null
                && medicamentoComboBox.getValue().isVencido()) {
            mostrarErro(
                    "Não é possível registrar a saída de medicamento VENCIDO. Realize o descarte ou ação corretiva.");
            return;
        }

        Integer quantidade = obterQuantidade();

        SetorHosp setor = obterSetor();

        if (estoqueId == null
                || quantidade == null
                || setor == null) {

            return;
        }

        String motivo = motivoField != null
                ? motivoField.getText()
                : "";

        try {

            Historico historico = movimentacaoController.registrarSaida(
                    estoqueId,
                    quantidade,
                    setor,
                    motivo,
                    usuario);

            atualizarResumo(historico);

            mostrarSucesso(
                    "Saída registrada com sucesso.");

            limparCampos();
            carregarComboMedicamentos();
            if (isCoordenadorOuFarmaceutico(usuario)) {
                carregarAlertas();
            }

        } catch (Exception e) {

            e.printStackTrace();

            mostrarErro(
                    e.getMessage() != null
                            ? e.getMessage()
                            : "Não foi possível registrar a saída.");
        }
    }

    @FXML
    private void confirmarRetorno() {

        Usuario usuario = sessaoUsuario.getUsuarioAtual();

        if (usuario == null) {

            mostrarErro(
                    "Usuário não autenticado.");

            return;
        }

        Integer estoqueId = obterEstoqueId();

        Integer quantidade = obterQuantidade();

        SetorHosp setor = obterSetor();

        if (estoqueId == null
                || quantidade == null
                || setor == null) {

            return;
        }

        String motivo = motivoField != null
                ? motivoField.getText()
                : "";

        try {

            Historico historico = movimentacaoController.registrarRetorno(
                    estoqueId,
                    quantidade,
                    setor,
                    motivo,
                    usuario);

            atualizarResumo(historico);

            mostrarSucesso(
                    "Retorno registrado com sucesso.");

            limparCampos();
            carregarComboMedicamentos();
            if (isCoordenadorOuFarmaceutico(usuario)) {
                carregarAlertas();
            }

        } catch (Exception e) {

            e.printStackTrace();

            mostrarErro(
                    e.getMessage() != null
                            ? e.getMessage()
                            : "Não foi possível registrar o retorno.");
        }
    }

    @FXML
    private void sair() {

        sessaoUsuario.encerrar();

        try {

            Stage stage = (Stage) usuarioLabel
                    .getScene()
                    .getWindow();

            viewManager.mostrarLogin(stage);

        } catch (Exception e) {

            e.printStackTrace();

            mostrarErro(
                    "Não foi possível voltar para o login.");
        }
    }

    @FXML
    private void abrirHistorico() {

        try {

            Stage stage = (Stage) usuarioLabel
                    .getScene()
                    .getWindow();

            viewManager.mostrarHistorico(stage);

        } catch (Exception e) {

            e.printStackTrace();

            mostrarErro(
                    "Não foi possível abrir o histórico.");
        }
    }

    @FXML
    private void abrirEstoque() {

        try {

            Stage stage = (Stage) usuarioLabel
                    .getScene()
                    .getWindow();

            viewManager.mostrarEstoque(stage);

        } catch (Exception e) {

            e.printStackTrace();

            mostrarErro(
                    "Não foi possível abrir o estoque.");
        }
    }

    @FXML
    private void abrirCadastroMedicamento() {

        try {

            Stage stage = (Stage) usuarioLabel
                    .getScene()
                    .getWindow();

            viewManager.mostrarCadastroMedicamento(stage);

        } catch (Exception e) {

            e.printStackTrace();

            mostrarErro(
                    "Não foi possível abrir o cadastro de medicamentos.");
        }
    }

    @FXML
    private void abrirRemoverMedicamento() {

        try {

            Stage stage = (Stage) usuarioLabel
                    .getScene()
                    .getWindow();

            viewManager.mostrarRemoverMedicamento(stage);

        } catch (Exception e) {

            e.printStackTrace();

            mostrarErro(
                    "Não foi possível abrir a remoção de medicamentos.");
        }
    }

    @FXML
    private void voltar() {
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
        if (usuarioLabel != null && usuarioLabel.getScene() != null) {
            return (Stage) usuarioLabel.getScene().getWindow();
        }
        return null;
    }

    private Integer obterEstoqueId() {

        if (medicamentoComboBox != null && medicamentoComboBox.getValue() != null) {
            return medicamentoComboBox.getValue().getId();
        }

        if (medicamentoField != null) {
            String texto = medicamentoField.getText();

            if (texto != null && !texto.isBlank()) {
                try {
                    return Integer.valueOf(texto.trim());
                } catch (NumberFormatException e) {
                    mostrarErro("O ID do medicamento deve ser numérico.");
                    return null;
                }
            }
        }

        mostrarErro("Selecione o medicamento.");
        return null;
    }

    private Integer obterQuantidade() {

        String texto = quantidadeField.getText();

        if (texto == null || texto.isBlank()) {

            mostrarErro(
                    "Informe a quantidade.");

            return null;
        }

        try {

            int quantidade = Integer.parseInt(
                    texto.trim());

            if (quantidade <= 0) {

                mostrarErro(
                        "A quantidade deve ser maior que zero.");

                return null;
            }

            return quantidade;

        } catch (NumberFormatException e) {

            mostrarErro(
                    "A quantidade deve ser um número inteiro.");

            return null;
        }
    }

    private SetorHosp obterSetor() {

        String texto = setorComboBox.getValue();

        if (texto == null || texto.isBlank()) {

            mostrarErro(
                    "Selecione o setor.");

            return null;
        }

        for (SetorHosp setor : SetorHosp.values()) {

            if (formatarSetor(setor).equals(texto)) {
                return setor;
            }
        }

        mostrarErro("Setor inválido.");

        return null;
    }

    private void atualizarResumo(
            Historico historico) {

        if (resumoDataHoraLabel != null) {

            resumoDataHoraLabel.setText(
                    historico.getDataMov().toString());
        }

        if (resumoDestinoLabel != null) {

            resumoDestinoLabel.setText(
                    formatarSetor(
                            historico.getSetorHosp()));
        }

        if (resumoItemLabel != null) {
            Estoque est = historico.getEstoque();
            String nome = "";
            if (est != null) {
                if (est.getPrincipioAtivo() != null) {
                    nome = est.getPrincipioAtivo() + (est.getDose() != null ? " " + est.getDose() : "");
                } else {
                    nome = "Medicamento #" + est.getId();
                }
            }
            resumoItemLabel.setText(
                    nome + " | Qtd: " + historico.getQuantidade());
        }
    }

    private void limparCampos() {

        if (medicamentoComboBox != null) {
            medicamentoComboBox.setValue(null);
            medicamentoComboBox.getSelectionModel().clearSelection();
        }

        // US-22: limpa o campo de busca e reexibe todos os itens
        if (buscaMedicamentoField != null) {
            buscaMedicamentoField.clear();
        }

        if (semResultadoLabel != null) {
            semResultadoLabel.setVisible(false);
            semResultadoLabel.setManaged(false);
        }

        if (medicamentoField != null) {
            medicamentoField.clear();
        }

        if (quantidadeField != null) {
            quantidadeField.clear();
        }

        if (motivoField != null) {
            motivoField.clear();
        }
    }

    private String formatarCargo(
            Usuario usuario) {

        return switch (usuario.getCargo()) {

            case COORDENADOR ->
                "Coordenador";

            case FUNCIONARIO_CAF ->
                "Farmacêutico";

            case FUNCIONARIO_SAT ->
                "Técnico de Enfermagem";
        };
    }

    private String formatarSetor(
            SetorHosp setor) {

        return switch (setor) {

            case SATELITE ->
                "Satélite";

            case EMERGENCIA ->
                "Emergência";

            case CLINICA_MEDICA ->
                "Clínica Médica";

            case PEDIATRIA ->
                "Pediatria";

            case MATERNIDADE ->
                "Maternidade";

            case ESTABILIZACAO ->
                "Estabilização";
        };
    }

    private void mostrarErro(
            String mensagem) {

        Alert alert = new Alert(Alert.AlertType.ERROR);

        alert.setTitle("GEM");
        alert.setHeaderText(null);
        alert.setContentText(mensagem);

        alert.showAndWait();
    }

    private void mostrarSucesso(
            String mensagem) {

        Alert alert = new Alert(Alert.AlertType.INFORMATION);

        alert.setTitle("GEM");
        alert.setHeaderText(null);
        alert.setContentText(mensagem);

        alert.showAndWait();
    }
}