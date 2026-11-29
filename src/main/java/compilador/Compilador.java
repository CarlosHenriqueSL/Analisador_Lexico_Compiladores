package compilador;

import analisadorlexico.AnalisadorLexico;
import analisadorlexico.Token;
import analisadorlexico.Tokens;
import analisadorsemantico.AnalisadorSemantico;
import analisadorsemantico.ErroSemantico;
import analisadorsintatico.*;
import gramatica.ConjuntosFirstFollow;
import gramatica.GramaticaMiniPascal;
import tabelasimbolos.TabelaSimbolos;
import tabelasimbolos.TabelaSimbolos.EntradaSimbolo;
import util.GerenciadorArquivos;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Fachada principal do compilador Mini Pascal. Coordena a análise léxica,
 * sintática SLR(1) e semântica, compartilha a tabela de símbolos entre as fases
 * e reúne seus resultados em uma estrutura única para a interface ou o terminal.
 */
public class Compilador {

    /**
     * Resultado agregado de uma execução completa do compilador.
     *
     * @param tokens tokens produzidos pelo lexer para exibição, incluindo lexemas inválidos
     * @param errosSintaticos diagnósticos léxicos e sintáticos reportados pelo parser
     * @param errosSemanticos diagnósticos semânticos, quando a estrutura do programa permite essa fase
     * @param tabelaSimbolos tabela preenchida durante as fases executadas
     * @param diagnosticoFinal texto consolidado ou {@code "OK"} se não houver erros
     */
    public record ResultadoCompilacao(
            List<Token> tokens,
            List<ErroSintatico> errosSintaticos,
            List<ErroSemantico> errosSemanticos,
            TabelaSimbolos tabelaSimbolos,
            String diagnosticoFinal
    ) {}

    /** Gramática imutável que define a sintaxe aceita pelo compilador. */
    private final GramaticaMiniPascal gramatica = new GramaticaMiniPascal();
    /** Autômato e conjuntos reutilizados para parsing e inspeção da gramática. */
    private final AutomatoLR0 automato = new AutomatoLR0(gramatica);
    private final ConjuntosFirstFollow conjuntosFirstFollow = new ConjuntosFirstFollow(gramatica);
    /** Tabela de parsing construída uma vez e reutilizada nas compilações desta instância. */
    private final TabelaSLR tabela = new TabelaSLR(gramatica, automato, conjuntosFirstFollow);

    /** Cria uma fachada com a gramática e as tabelas sintáticas já inicializadas. */
    public Compilador() {
    }

    /**
     * Executa o pipeline de compilação. O parser consome tokens e preenche a
     * tabela de símbolos; os tokens são também coletados para apresentação.
     * A análise semântica só é executada quando não há erros léxicos ou
     * sintáticos, evitando validar uma estrutura incompleta.
     *
     * @param codigoFonte programa-fonte Mini Pascal
     * @return tokens, diagnósticos, tabela de símbolos e texto final desta execução
     */
    public ResultadoCompilacao compilar(String codigoFonte) {
        TabelaSimbolos tabelaSimbolos = new TabelaSimbolos();
        AnalisadorLexico lexico = new AnalisadorLexico(codigoFonte, tabelaSimbolos);
        AnalisadorSintatico sintatico = new AnalisadorSintatico(tabela, lexico);
        List<ErroSintatico> errosSintaticos = sintatico.analisar();

        List<Token> tokensReconhecidos = new AnalisadorLexico(codigoFonte, new TabelaSimbolos()).analisarTudo();
        List<ErroSemantico> errosSemanticos = new ArrayList<>();

        // A semântica depende de uma estrutura sintática íntegra para validar declarações e expressões.
        if (errosSintaticos.isEmpty()) {
            AnalisadorSemantico semantico = new AnalisadorSemantico(tabelaSimbolos);
            errosSemanticos.addAll(semantico.analisar(sintatico.getTokensValidos()));
        }

        String diagnostico = formatarDiagnostico(errosSintaticos, errosSemanticos);
        return new ResultadoCompilacao(tokensReconhecidos, errosSintaticos, errosSemanticos, tabelaSimbolos, diagnostico);
    }

    /**
     * Executa somente a análise léxica e converte o resultado para o contrato
     * utilizado pela interface gráfica.
     *
     * @param codigoFonte programa-fonte Mini Pascal
     * @return tokens válidos, erros léxicos e tabela de símbolos
     */
    public compilador.dto.ResultadoLexico analisarLexico(String codigoFonte) {
        long inicio = System.nanoTime();
        TabelaSimbolos simbolos = new TabelaSimbolos();
        List<Token> tokens = new AnalisadorLexico(codigoFonte, simbolos).analisarTudo();
        return converterResultadoLexico(tokens, simbolos, (System.nanoTime() - inicio) / 1_000_000);
    }

    /**
     * Converte o resultado completo do compilador para os DTOs da interface.
     * A análise semântica permanece complementar e só é executada pelo pipeline
     * completo quando não existem erros léxicos ou sintáticos.
     *
     * @param codigoFonte programa-fonte Mini Pascal
     * @return resultados léxico, sintático oficial e semântico complementar
     */
    public compilador.dto.ResultadoCompilacao compilarParaInterface(String codigoFonte) {
        long inicio = System.nanoTime();
        ResultadoCompilacao resultado = compilar(codigoFonte);
        long tempoExecucaoMs = (System.nanoTime() - inicio) / 1_000_000;

        compilador.dto.ResultadoLexico lexico = converterResultadoLexico(
                resultado.tokens(), resultado.tabelaSimbolos(), tempoExecucaoMs);
        List<compilador.dto.ItemErroDTO> errosSintaticos = resultado.errosSintaticos().stream()
                .map(erro -> converterErroSintatico(erro, resultado.tokens()))
                .toList();
        List<compilador.dto.ItemErroDTO> errosSemanticos = resultado.errosSemanticos().stream()
                .map(erro -> new compilador.dto.ItemErroDTO(
                        erro.linha(),
                        "Erro semântico - " + erro.tipo().getDescricao(),
                        localizarLexema(resultado.tokens(), erro.linha(), erro.coluna()),
                        erro.mensagem()))
                .toList();

        compilador.dto.ResultadoSintatico sintatico = errosSintaticos.isEmpty()
                ? compilador.dto.ResultadoSintatico.sucesso(tempoExecucaoMs)
                : compilador.dto.ResultadoSintatico.falha(errosSintaticos, tempoExecucaoMs);
        return new compilador.dto.ResultadoCompilacao(lexico, sintatico, errosSemanticos);
    }

    /**
     * Prepara produções, conjuntos FIRST/FOLLOW e células ACTION/GOTO
     * para a aba de inspeção da interface.
     *
     * @return estruturas e métricas da gramática SLR(1)
     */
    public compilador.dto.DadosInspecaoSLR getDadosInspecaoSLR() {
        List<compilador.dto.DadosInspecaoSLR.LinhaProducaoDTO> producoes =
                gramatica.getProducoes().stream()
                        .map(producao -> new compilador.dto.DadosInspecaoSLR.LinhaProducaoDTO(
                                producao.numero(),
                                producao.esquerda(),
                                String.join(" ", producao.direita())))
                        .toList();

        List<compilador.dto.DadosInspecaoSLR.LinhaFirstFollowDTO> firstFollow = new ArrayList<>();
        for (String naoTerminal : gramatica.getNaoTerminais()) {
            firstFollow.add(new compilador.dto.DadosInspecaoSLR.LinhaFirstFollowDTO(
                    naoTerminal,
                    formatarConjunto(conjuntosFirstFollow.first(naoTerminal)),
                    formatarConjunto(conjuntosFirstFollow.follow(naoTerminal))));
        }

        List<compilador.dto.DadosInspecaoSLR.LinhaTabelaSLRDTO> linhasTabela = new ArrayList<>();
        for (int estado = 0; estado < tabela.numEstados(); estado++) {
            for (String terminal : tabela.terminaisEsperados(estado)) {
                Acao acao = tabela.acao(estado, terminal);
                linhasTabela.add(new compilador.dto.DadosInspecaoSLR.LinhaTabelaSLRDTO(
                        estado, terminal, "ACTION", acao.toString()));
            }
            for (Map.Entry<String, Integer> transicao : automato.transicoes(estado).entrySet()) {
                if (gramatica.ehNaoTerminal(transicao.getKey())) {
                    linhasTabela.add(new compilador.dto.DadosInspecaoSLR.LinhaTabelaSLRDTO(
                            estado, transicao.getKey(), "GOTO", transicao.getValue().toString()));
                }
            }
        }

        Map<String, String> metricas = new LinkedHashMap<>();
        metricas.put("Total de Produções", Integer.toString(gramatica.getProducoes().size()));
        metricas.put("Não-Terminais", Integer.toString(gramatica.getNaoTerminais().size()));
        metricas.put("Estados LR(0)/SLR(1)", Integer.toString(tabela.numEstados()));
        return new compilador.dto.DadosInspecaoSLR(producoes, firstFollow, linhasTabela, metricas);
    }

    private compilador.dto.ResultadoLexico converterResultadoLexico(
            List<Token> tokens, TabelaSimbolos simbolos, long tempoExecucaoMs) {
        List<compilador.dto.ItemTokenDTO> tokensValidos = new ArrayList<>();
        List<compilador.dto.ItemErroDTO> errosLexicos = new ArrayList<>();
        for (Token token : tokens) {
            if (token.getTipo() == Tokens.DESCONHECIDO) {
                errosLexicos.add(new compilador.dto.ItemErroDTO(
                        token.getLinha(), "Erro léxico", token.getLexema(),
                        "Símbolo ou lexema desconhecido: '" + token.getLexema() + "'."));
            } else if (token.getTipo() != Tokens.EOF) {
                tokensValidos.add(new compilador.dto.ItemTokenDTO(
                        token.getLinha(), token.getLexema(), token.getTipo().getDescricao()));
            }
        }

        List<compilador.dto.ItemSimboloDTO> itensSimbolos = new ArrayList<>();
        int indice = 1;
        for (EntradaSimbolo simbolo : simbolos.listar()) {
            Token primeiroToken = simbolo.getPrimeiroToken();
            itensSimbolos.add(new compilador.dto.ItemSimboloDTO(
                    indice++,
                    simbolo.getLexema(),
                    simbolo.getCategoria().getDescricao(),
                    primeiroToken.getTipo().getDescricao(),
                    primeiroToken.getLinha()));
        }

        return new compilador.dto.ResultadoLexico(
                tokensValidos, errosLexicos, itensSimbolos, tempoExecucaoMs);
    }

    private compilador.dto.ItemErroDTO converterErroSintatico(ErroSintatico erro, List<Token> tokens) {
        return new compilador.dto.ItemErroDTO(
                erro.linha(),
                erro.tipo().getDescricao(),
                localizarLexema(tokens, erro.linha(), erro.coluna()),
                erro.mensagem());
    }

    private String localizarLexema(List<Token> tokens, int linha, int coluna) {
        return tokens.stream()
                .filter(token -> token.getLinha() == linha && token.getColuna() == coluna)
                .map(Token::getLexema)
                .findFirst()
                .orElse("");
    }

    private String formatarConjunto(Set<String> simbolos) {
        return "{ " + String.join(", ", simbolos) + " }";
    }

    /**
     * Atalho para obter somente o diagnóstico agregado da compilação completa.
     *
     * @param codigoFonte programa-fonte a analisar
     * @return {@code "OK"} se não houver erros, ou as mensagens encontradas
     */
    public String analisar(String codigoFonte) {
        return compilar(codigoFonte).diagnosticoFinal();
    }

    /**
     * Executa apenas a fase léxica e formata os tokens válidos em linhas.
     * Tokens desconhecidos são separados em uma seção de erros com sua posição.
     *
     * @param codigoFonte código a ser tokenizado
     * @return listagem textual de tokens e possíveis erros léxicos
     */
    public String analisarLexicoTexto(String codigoFonte) {
        TabelaSimbolos ts = new TabelaSimbolos();
        List<Token> tokens = new AnalisadorLexico(codigoFonte, ts).analisarTudo();
        StringBuilder sb = new StringBuilder();
        List<Token> erros = new ArrayList<>();
        for (Token t : tokens) {
            if (t.getTipo() == Tokens.DESCONHECIDO) {
                erros.add(t);
            } else {
                sb.append(t).append(System.lineSeparator());
            }
        }
        if (!erros.isEmpty()) {
            sb.append(System.lineSeparator()).append("--- ERROS LÉXICOS ---").append(System.lineSeparator());
            for (Token e : erros) {
                sb.append(String.format("Linha %d, coluna %d: símbolo/token inválido '%s'%n",
                        e.getLinha(), e.getColuna(), e.getLexema()));
            }
        }
        return sb.toString();
    }

    /**
     * Expõe conflitos encontrados durante a construção da tabela SLR(1).
     *
     * @return lista de conflitos e das ações escolhidas para resolvê-los
     */
    public List<String> conflitosDaTabela() {
        return tabela.conflitos();
    }

    /**
     * Consolida os erros sintáticos e semânticos em uma saída textual.
     *
     * @param sintaticos diagnósticos léxicos/sintáticos do parser
     * @param semanticos diagnósticos da verificação semântica
     * @return {@code "OK"} quando ambas as listas estão vazias, ou erros separados por linha
     */
    private String formatarDiagnostico(List<ErroSintatico> sintaticos, List<ErroSemantico> semanticos) {
        if (sintaticos.isEmpty() && semanticos.isEmpty()) {
            return "OK";
        }
        List<String> linhas = new ArrayList<>();
        for (ErroSintatico e : sintaticos) {
            linhas.add(e.toString());
        }
        for (ErroSemantico e : semanticos) {
            linhas.add(e.toString());
        }
        return String.join(System.lineSeparator(), linhas);
    }

    /**
     * Executa a aplicação em linha de comando. O modo padrão faz a compilação
     * completa; a opção {@code --lexico} limita a saída à análise léxica. Um
     * caminho de saída opcional permite gravar o diagnóstico em arquivo.
     *
     * @param args argumentos no formato {@code [--lexico] <entrada.txt> [saida.txt]}
     * @throws IOException se ocorrer falha ao ler ou salvar arquivos
     */
    public static void main(String[] args) throws IOException {
        if (args.length < 1) {
            System.err.println("Uso: Compilador [--lexico] <entrada.txt> [saida.txt]");
            return;
        }
        Compilador compilador = new Compilador();
        if ("--lexico".equalsIgnoreCase(args[0]) && args.length >= 2) {
            String conteudo = GerenciadorArquivos.lerArquivo(args[1]);
            String resultado = compilador.analisarLexicoTexto(conteudo);
            new PrintStream(System.out, true, StandardCharsets.UTF_8).print(resultado);
            if (args.length >= 3) {
                GerenciadorArquivos.salvarArquivo(args[2], resultado);
            }
            return;
        }

        String resultado = compilador.analisar(GerenciadorArquivos.lerArquivo(args[0]));
        new PrintStream(System.out, true, StandardCharsets.UTF_8).println(resultado);
        if (args.length > 1) {
            GerenciadorArquivos.salvarArquivo(args[1], resultado + System.lineSeparator());
        }
    }
}