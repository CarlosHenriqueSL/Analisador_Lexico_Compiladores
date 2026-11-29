package gui;

import analisadorlexico.Token;
import analisadorlexico.Tokens;
import compilador.Compilador;
import compilador.Compilador.ResultadoCompilacao;
import javafx.application.Application;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import tabelasimbolos.TabelaSimbolos.EntradaSimbolo;
import util.GerenciadorArquivos;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

/**
 * Janela principal do compilador Mini Pascal. Permite editar ou abrir código,
 * executar as fases léxica, sintática e semântica, consultar tokens e símbolos
 * e exportar os resultados para arquivos de texto.
 */
public class AnalisadorLexicoApp extends Application {
	/** Fachada que executa as fases do compilador para o código exibido. */
	private final Compilador compilador = new Compilador();
	/** Editor da fonte Mini Pascal. */
	private final TextArea editor = new TextArea();
	/** Área de saída para os diagnósticos sintáticos e semânticos. */
	private final TextArea diagnosticoArea = new TextArea();
	/** Tabela visual dos tokens léxicos gerados na última análise. */
	private final TableView<Token> tabelaTokens = new TableView<>();
	/** Tabela visual dos símbolos e atributos semânticos encontrados. */
	private final TableView<EntradaSimbolo> tabelaSimbolosView = new TableView<>();
	/** Dados observáveis ligados às linhas da tabela de tokens. */
	private final ObservableList<Token> tokens = FXCollections.observableArrayList();
	/** Dados observáveis ligados às linhas da tabela de símbolos. */
	private final ObservableList<EntradaSimbolo> simbolos = FXCollections.observableArrayList();
	/** Nome do arquivo carregado ou identificação do conteúdo atual. */
	private final Label arquivoLabel = new Label("Nenhum arquivo aberto");
	/** Resumo textual da situação da análise. */
	private final Label statusLabel = new Label("Pronto para analisar");
	/** Contagem resumida dos resultados apresentados. */
	private final Label resumoLabel = new Label("0 tokens");

	/** Cria a aplicação JavaFX com os componentes da interface inicializados. */
	public AnalisadorLexicoApp() {
	}

	/**
	 * Monta a janela, conecta seus painéis e ações e apresenta um código de
	 * exemplo inicial. A folha de estilos é aplicada somente se estiver disponível.
	 *
	 * @param stage janela principal fornecida pelo JavaFX
	 */
	@Override
	public void start(Stage stage) {
		BorderPane root = new BorderPane();
		root.getStyleClass().add("app-root");

		root.setTop(criarCabecalho(stage));
		root.setCenter(criarAreaPrincipal());
		root.setBottom(criarRodape());

		carregarExemplo();

		Scene scene = new Scene(root, 1220, 780);
		if (getClass().getResource("/app.css") != null) {
			scene.getStylesheets().add(getClass().getResource("/app.css").toExternalForm());
		}
		stage.setTitle("Mini Pascal | Analisador Léxico, Sintático SLR(1) e Semântico");
		stage.setMinWidth(840);
		stage.setMinHeight(580);
		stage.setScene(scene);
		stage.show();
	}

	/**
	 * Cria a faixa superior com a identificação do aplicativo, o arquivo atual
	 * e os botões para abrir, analisar e exportar resultados.
	 *
	 * @param stage janela proprietária dos diálogos de arquivo
	 * @return painel vertical que forma o cabeçalho
	 */
	private VBox criarCabecalho(Stage stage) {
		Label titulo = new Label("Compilador Mini_Pascal");
		titulo.getStyleClass().add("app-title");
		Label subtitulo = new Label("Análise Léxica (AFD)  •  Sintática SLR(1)  •  Semântica");
		subtitulo.getStyleClass().add("app-subtitle");

		Button abrir = criarBotao("Abrir arquivo", "button-secondary");
		abrir.setOnAction(event -> abrirArquivo(stage));
		Button analisar = criarBotao("Analisar código", "button-primary");
		analisar.setOnAction(event -> analisarCodigo());
		Button exportarTokens = criarBotao("Exportar tokens", "button-secondary");
		exportarTokens.setOnAction(event -> exportarTokens(stage));
		Button exportarDiagnostico = criarBotao("Exportar saída", "button-secondary");
		exportarDiagnostico.setOnAction(event -> exportarDiagnostico(stage));

		HBox identidade = new HBox(12, criarMarca(), new VBox(2, titulo, subtitulo));
		identidade.setAlignment(Pos.CENTER_LEFT);
		HBox acoes = new HBox(10, abrir, analisar, exportarTokens, exportarDiagnostico);
		acoes.setAlignment(Pos.CENTER_RIGHT);
		HBox barra = new HBox(20, identidade, acoes);
		barra.setAlignment(Pos.CENTER_LEFT);
		HBox.setHgrow(identidade, Priority.ALWAYS);
		barra.getStyleClass().add("header-bar");

		arquivoLabel.getStyleClass().add("file-label");
		VBox cabecalho = new VBox(14, barra, arquivoLabel);
		cabecalho.getStyleClass().add("header");
		return cabecalho;
	}

	/**
	 * Cria o elemento visual da marca do compilador.
	 *
	 * @return rótulo estilizado com as iniciais do projeto
	 */
	private Label criarMarca() {
		Label marca = new Label("MP");
		marca.getStyleClass().add("brand-mark");
		return marca;
	}

	/**
	 * Organiza o editor da fonte ao lado das abas de resultados, configurando
	 * tabelas, diagnóstico e comportamento de expansão dos painéis.
	 *
	 * @return painel horizontal central da janela
	 */
	private HBox criarAreaPrincipal() {
		VBox fonteBox = new VBox(10, criarTituloPainel("Fonte", "Código Mini_Pascal"), editor);
		fonteBox.getStyleClass().add("panel");
		VBox.setVgrow(editor, Priority.ALWAYS);

		configurarTabelaTokens();
		configurarTabelaSimbolos();
		diagnosticoArea.setEditable(false);
		diagnosticoArea.setWrapText(true);
		diagnosticoArea.setPromptText("Execute uma análise para visualizar o diagnóstico sintático e semântico.");

		Tab tabTokens = new Tab("Tokens Léxicos", tabelaTokens);
		tabTokens.setClosable(false);
		Tab tabSintaticoSemantico = new Tab("Sintático & Semântico", diagnosticoArea);
		tabSintaticoSemantico.setClosable(false);
		Tab tabSimbolos = new Tab("Tabela de Símbolos", tabelaSimbolosView);
		tabSimbolos.setClosable(false);

		TabPane abasResultado = new TabPane(tabTokens, tabSintaticoSemantico, tabSimbolos);
		VBox resultadoBox = new VBox(10, criarTituloPainel("Resultado", "Tokens, Diagnóstico e Tabela de Símbolos"), abasResultado);
		resultadoBox.getStyleClass().add("panel");
		VBox.setVgrow(abasResultado, Priority.ALWAYS);

		HBox area = new HBox(14, fonteBox, resultadoBox);
		area.getStyleClass().add("content-area");
		HBox.setHgrow(fonteBox, Priority.ALWAYS);
		HBox.setHgrow(resultadoBox, Priority.ALWAYS);
		fonteBox.setPrefWidth(520);
		resultadoBox.setPrefWidth(660);
		return area;
	}

	/**
	 * Cria um cabeçalho reutilizável para identificar um painel e sua finalidade.
	 *
	 * @param titulo nome curto do painel
	 * @param descricao explicação complementar exibida ao lado do título
	 * @return cabeçalho horizontal estilizado
	 */
	private HBox criarTituloPainel(String titulo, String descricao) {
		Label nome = new Label(titulo);
		nome.getStyleClass().add("panel-title");
		Label detalhe = new Label(descricao);
		detalhe.getStyleClass().add("panel-detail");
		HBox tituloBox = new HBox(9, nome, detalhe);
		tituloBox.setAlignment(Pos.BASELINE_LEFT);
		return tituloBox;
	}

	/**
	 * Configura a tabela léxica e associa cada coluna à posição, ao lexema e à
	 * descrição do tipo de cada token.
	 */
	private void configurarTabelaTokens() {
		tabelaTokens.setItems(tokens);
		tabelaTokens.setPlaceholder(new Label("Execute uma análise para visualizar os tokens"));
		tabelaTokens.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

		TableColumn<Token, Number> linha = new TableColumn<>("Linha");
		linha.setCellValueFactory(data -> new SimpleIntegerProperty(data.getValue().getLinha()));
		linha.setMaxWidth(70);
		TableColumn<Token, Number> coluna = new TableColumn<>("Col.");
		coluna.setCellValueFactory(data -> new SimpleIntegerProperty(data.getValue().getColuna()));
		coluna.setMaxWidth(60);
		TableColumn<Token, String> lexema = new TableColumn<>("Lexema");
		lexema.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getLexema()));
		TableColumn<Token, String> tipo = new TableColumn<>("Token");
		tipo.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getTipo().getDescricao()));
		tabelaTokens.getColumns().setAll(linha, coluna, lexema, tipo);
	}

	/**
	 * Configura a tabela de símbolos para apresentar nome, categoria, tipo,
	 * escopo e número de ocorrências.
	 */
	private void configurarTabelaSimbolos() {
		tabelaSimbolosView.setItems(simbolos);
		tabelaSimbolosView.setPlaceholder(new Label("Execute uma análise para inspecionar a tabela de símbolos"));
		tabelaSimbolosView.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

		TableColumn<EntradaSimbolo, String> colLexema = new TableColumn<>("Símbolo");
		colLexema.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getLexema()));
		TableColumn<EntradaSimbolo, String> colCat = new TableColumn<>("Categoria");
		colCat.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getCategoria().getDescricao()));
		TableColumn<EntradaSimbolo, String> colTipo = new TableColumn<>("Tipo");
		colTipo.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getTipoDado()));
		TableColumn<EntradaSimbolo, Number> colEscopo = new TableColumn<>("Escopo");
		colEscopo.setCellValueFactory(d -> new SimpleIntegerProperty(d.getValue().getNivelEscopo()));
		colEscopo.setMaxWidth(75);
		TableColumn<EntradaSimbolo, Number> colOcorr = new TableColumn<>("Ocorr.");
		colOcorr.setCellValueFactory(d -> new SimpleIntegerProperty(d.getValue().getOcorrencias()));
		colOcorr.setMaxWidth(75);
		tabelaSimbolosView.getColumns().setAll(colLexema, colCat, colTipo, colEscopo, colOcorr);
	}

	/**
	 * Monta a barra inferior com o status corrente e o resumo numérico.
	 *
	 * @return painel horizontal usado como rodapé
	 */
	private HBox criarRodape() {
		resumoLabel.getStyleClass().add("summary-label");
		statusLabel.getStyleClass().add("status-label");
		HBox rodape = new HBox(14, statusLabel, resumoLabel);
		rodape.setAlignment(Pos.CENTER_LEFT);
		rodape.getStyleClass().add("footer");
		return rodape;
	}

	/**
	 * Cria um botão com estilo CSS e dica de ferramenta correspondente ao texto.
	 *
	 * @param texto rótulo visível e conteúdo da dica
	 * @param estilo classe CSS que define sua aparência
	 * @return botão configurado, ainda sem ação associada
	 */
	private Button criarBotao(String texto, String estilo) {
		Button botao = new Button(texto);
		botao.getStyleClass().add(estilo);
		botao.setTooltip(new Tooltip(texto));
		return botao;
	}

	/**
	 * Abre um seletor de arquivos, carrega o conteúdo escolhido no editor e limpa
	 * os resultados anteriores para evitar exibir dados referentes a outra fonte.
	 * Cancelar o diálogo não altera a janela.
	 *
	 * @param stage janela proprietária do seletor
	 */
	private void abrirArquivo(Stage stage) {
		FileChooser chooser = new FileChooser();
		chooser.setTitle("Abrir código Mini_Pascal");
		chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Arquivos de texto", "*.txt", "*.pas", "*.p"));
		File arquivo = chooser.showOpenDialog(stage);
		if (arquivo == null) return;

		try {
			editor.setText(Files.readString(arquivo.toPath()));
			arquivoLabel.setText(arquivo.getName());
			tokens.clear();
			simbolos.clear();
			diagnosticoArea.clear();
			resumoLabel.setText("0 tokens");
			statusLabel.setText("Arquivo carregado. Pronto para analisar");
		} catch (IOException exception) {
			mostrarErro("Não foi possível abrir o arquivo", exception.getMessage());
		}
	}

	/**
	 * Valida que o editor contém código, executa o compilador e atualiza as
	 * tabelas, diagnósticos, contagens e indicação visual de sucesso ou falha.
	 */
	private void analisarCodigo() {
		if (editor.getText().isBlank()) {
			mostrarErro("Código vazio", "Digite ou abra um código-fonte antes de analisar.");
			return;
		}

		try {
			ResultadoCompilacao res = compilador.compilar(editor.getText());
			tokens.setAll(res.tokens());
			simbolos.setAll(res.tabelaSimbolos().listar());
			diagnosticoArea.setText(res.diagnosticoFinal());

			long errosLexicos = res.tokens().stream().filter(t -> t.getTipo() == Tokens.DESCONHECIDO).count();
			int totalErros = res.errosSintaticos().size() + res.errosSemanticos().size();
			resumoLabel.setText(res.tokens().size() + " tokens  •  " + res.tabelaSimbolos().listar().size() + " símbolos");

			statusLabel.getStyleClass().removeAll("status-success", "status-warning");
			if (errosLexicos == 0 && totalErros == 0) {
				statusLabel.setText("OK — Análise léxica, sintática e semântica concluída sem erros");
				statusLabel.getStyleClass().add("status-success");
			} else {
				statusLabel.setText("Falha na compilação (" + totalErros + " erro(s) encontrado(s))");
				statusLabel.getStyleClass().add("status-warning");
			}
		} catch (RuntimeException exception) {
			mostrarErro("Falha na análise", exception.getMessage());
		}
	}

	/**
	 * Solicita um caminho de saída e exporta a listagem de tokens da última
	 * análise. A operação é recusada se ainda não houver tokens disponíveis.
	 *
	 * @param stage janela proprietária do seletor de destino
	 */
	private void exportarTokens(Stage stage) {
		if (tokens.isEmpty()) {
			mostrarErro("Nada para exportar", "Execute uma análise antes de exportar os tokens.");
			return;
		}
		FileChooser chooser = new FileChooser();
		chooser.setTitle("Salvar listagem de tokens");
		chooser.setInitialFileName("tokens.txt");
		chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Arquivo de texto", "*.txt"));
		File arquivo = chooser.showSaveDialog(stage);
		if (arquivo == null) return;
		try {
			GerenciadorArquivos.escreverArquivo(arquivo.getAbsolutePath(), tokens);
			statusLabel.setText("Listagem de tokens exportada para " + arquivo.getName());
		} catch (IOException exception) {
			mostrarErro("Não foi possível exportar", exception.getMessage());
		}
	}

	/**
	 * Solicita um caminho de saída e grava o diagnóstico sintático/semântico
	 * atualmente exibido. A operação é recusada quando não há resultado.
	 *
	 * @param stage janela proprietária do seletor de destino
	 */
	private void exportarDiagnostico(Stage stage) {
		if (diagnosticoArea.getText().isBlank()) {
			mostrarErro("Nada para exportar", "Execute uma análise antes de exportar a saída.");
			return;
		}
		FileChooser chooser = new FileChooser();
		chooser.setTitle("Salvar diagnóstico sintático e semântico");
		chooser.setInitialFileName("saida_compilador.txt");
		chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Arquivo de texto", "*.txt"));
		File arquivo = chooser.showSaveDialog(stage);
		if (arquivo == null) return;
		try {
			GerenciadorArquivos.salvarArquivo(arquivo, diagnosticoArea.getText() + System.lineSeparator());
			statusLabel.setText("Diagnóstico exportado para " + arquivo.getName());
		} catch (IOException exception) {
			mostrarErro("Não foi possível exportar", exception.getMessage());
		}
	}

	/**
	 * Preenche o editor com um exemplo que exercita declarações, procedimento,
	 * leitura, comparação, seleção e escrita, identificando sua origem na janela.
	 */
	private void carregarExemplo() {
		editor.setText("program exemplo;\nvar x, y: integer;\nprocedure limpa;\nbegin\n  x := 0;\nend;\nbegin\n  limpa;\n  read(x);\n  if (x > y) then\n    y := x\n  else\n    y := -x;\n  writeln(y);\nend.");
		arquivoLabel.setText("Exemplo integrado");
	}

	/**
	 * Apresenta um diálogo de erro padronizado para operações da interface.
	 *
	 * @param titulo resumo do problema
	 * @param mensagem detalhes adicionais; se for {@code null}, usa uma mensagem genérica
	 */
	private void mostrarErro(String titulo, String mensagem) {
		Alert alerta = new Alert(Alert.AlertType.ERROR);
		alerta.setTitle("Compilador Mini_Pascal");
		alerta.setHeaderText(titulo);
		alerta.setContentText(mensagem == null ? "Ocorreu um erro inesperado." : mensagem);
		alerta.showAndWait();
	}

	/**
	 * Ponto de entrada JavaFX para inicialização direta desta classe.
	 *
	 * @param args argumentos de inicialização fornecidos à aplicação
	 */
	public static void main(String[] args) {
		launch(args);
	}
}