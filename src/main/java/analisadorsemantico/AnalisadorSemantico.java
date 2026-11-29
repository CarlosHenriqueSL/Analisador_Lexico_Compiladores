package analisadorsemantico;

import analisadorlexico.Token;
import analisadorlexico.Tokens;
import analisadorsemantico.ErroSemantico.Tipo;
import tabelasimbolos.TabelaSimbolos;
import tabelasimbolos.TabelaSimbolos.Categoria;
import tabelasimbolos.TabelaSimbolos.EntradaSimbolo;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Percorre os tokens de um programa Mini Pascal e verifica regras que dependem
 * do significado dos identificadores e dos tipos. Durante a passagem, mantém
 * escopos na tabela de símbolos, registra declarações e valida expressões,
 * atribuições, condições e chamadas de procedimentos. Os problemas são
 * acumulados em vez de interromper a análise no primeiro erro.
 */
public class AnalisadorSemantico {

    /** Procedimentos de entrada e saída fornecidos pela linguagem, sem declaração explícita. */
    private static final Set<String> PROCEDIMENTOS_NATIVOS = Set.of("READ", "WRITE", "WRITELN");

    /** Tabela compartilhada que contém símbolos, declarações, tipos e escopos ativos. */
    private final TabelaSimbolos tabela;
    /** Diagnósticos produzidos na análise corrente. */
    private final List<ErroSemantico> erros = new ArrayList<>();
    /** Sequência de tokens do programa em análise. */
    private List<Token> tokens;
    /** Índice do próximo token a ser examinado. */
    private int pos;

    /**
     * Cria o verificador semântico associado à tabela de símbolos do programa.
     *
     * @param tabela tabela já preenchida pelo reconhecimento léxico e usada pelas declarações
     */
    public AnalisadorSemantico(TabelaSimbolos tabela) {
        this.tabela = tabela;
    }

    /**
     * Analisa um programa completo e devolve todos os erros semânticos encontrados.
     * Cada chamada reinicializa a lista de diagnósticos e o cursor, permitindo
     * reutilizar a instância para outra sequência de tokens.
     *
     * @param tokensEntrada tokens válidos produzidos pela análise léxica e sintática
     * @return lista de diagnósticos; vazia quando não há violações detectadas
     */
    public List<ErroSemantico> analisar(List<Token> tokensEntrada) {
        erros.clear();
        this.tokens = tokensEntrada != null ? tokensEntrada : List.of();
        this.pos = 0;

        if (!this.tokens.isEmpty()) {
            analisarPrograma();
        }
        return erros;
    }

    /** @return token sob o cursor, ou {@code null} quando a lista terminou */
    private Token atual() {
        return pos < tokens.size() ? tokens.get(pos) : null;
    }

    /** @return token imediatamente posterior ao atual, se existir */
    private Token proximo() {
        return (pos + 1) < tokens.size() ? tokens.get(pos + 1) : null;
    }

    /**
     * Compara o lexema atual ignorando diferenças entre maiúsculas e minúsculas.
     *
     * @param lexema texto esperado
     * @return {@code true} quando o token atual tem o lexema informado
     */
    private boolean combina(String lexema) {
        Token t = atual();
        return t != null && t.getLexema().equalsIgnoreCase(lexema);
    }

    /**
     * Devolve o token atual e avança o cursor em uma posição.
     *
     * @return token consumido ou {@code null} no fim da sequência
     */
    private Token consumir() {
        return pos < tokens.size() ? tokens.get(pos++) : null;
    }

    /**
     * Reconhece o cabeçalho do programa, declara o nome do programa e encaminha
     * a análise para seu bloco principal. O ponto final, quando presente, é consumido.
     */
    private void analisarPrograma() {
        if (combina("program")) {
            consumir();
            Token nomePrograma = atual();
            if (nomePrograma != null && nomePrograma.getTipo() == Tokens.IDENTIFICADOR) {
                EntradaSimbolo prog = new EntradaSimbolo(
                        nomePrograma.getLexema(), nomePrograma, Categoria.PROGRAMA, tabela.getNivelEscopoAtual());
                prog.setTipoDado("void");
                tabela.declararNoEscopoAtual(prog);
                consumir();
            }
            if (combina(";")) consumir();
        }
        analisarBloco();
        if (combina(".")) consumir();
    }

    /**
     * Processa, na ordem da linguagem, as declarações de variáveis, procedimentos
     * e o bloco de comandos do escopo atual. Procedimentos criam escopos próprios
     * para que parâmetros e variáveis locais não se confundam com os do programa.
     */
    private void analisarBloco() {
        // 1. Declarações de variáveis: { "var" { ident {"," ident}* ":" tipo ";"}+ }*
        while (combina("var")) {
            consumir();
            while (atual() != null && atual().getTipo() == Tokens.IDENTIFICADOR) {
                List<Token> ids = new ArrayList<>();
                ids.add(consumir());
                while (combina(",")) {
                    consumir();
                    if (atual() != null && atual().getTipo() == Tokens.IDENTIFICADOR) {
                        ids.add(consumir());
                    }
                }
                if (combina(":")) consumir();
                String tipoDado = "erro";
                if (atual() != null) {
                    tipoDado = atual().getLexema().toLowerCase(Locale.ROOT);
                    consumir();
                }
                for (Token idTok : ids) {
                    EntradaSimbolo varEntrada = new EntradaSimbolo(
                            idTok.getLexema(), idTok, Categoria.VARIAVEL, tabela.getNivelEscopoAtual());
                    varEntrada.setTipoDado(tipoDado);
                    if (!tabela.declararNoEscopoAtual(varEntrada)) {
                        erros.add(new ErroSemantico(Tipo.DECLARACAO_DUPLICADA,
                                idTok.getLinha(), idTok.getColuna(),
                                "identificador '" + idTok.getLexema() + "' já declarado neste escopo"));
                    }
                }
                if (combina(";")) consumir();
            }
        }

        // 2. Declarações de procedimentos: {"procedure" ident PALIST ";" BLOCO ";"}*
        while (combina("procedure") || combina("proc")) {
            consumir();
            Token procTok = atual();
            EntradaSimbolo procEntrada = null;
            if (procTok != null && procTok.getTipo() == Tokens.IDENTIFICADOR) {
                procEntrada = new EntradaSimbolo(
                        procTok.getLexema(), procTok, Categoria.PROCEDIMENTO, tabela.getNivelEscopoAtual());
                procEntrada.setTipoDado("void");
                boolean declarado = tabela.declararNoEscopoAtual(procEntrada);
                if (declarado) {
                    // declararNoEscopoAtual pode reaproveitar a entrada IDENTIFICADOR criada pelo léxico
                    // (copiando os campos para ela). Os parâmetros são anexados depois, por isso é
                    // preciso trabalhar com a entrada que realmente está na tabela.
                    procEntrada = tabela.buscarEntrada(procTok.getLexema());
                }
                if (!declarado) {
                    erros.add(new ErroSemantico(Tipo.DECLARACAO_DUPLICADA,
                            procTok.getLinha(), procTok.getColuna(),
                            "procedimento '" + procTok.getLexema() + "' já declarado neste escopo"));
                }
                consumir();
            }

            tabela.abrirEscopo();
            analisarParametros(procEntrada);
            if (combina(";")) consumir();
            analisarBloco();
            tabela.fecharEscopo();
            if (combina(";")) consumir();
        }

        // 3. Corpo de comandos: "begin" {COMANDO ";"}+ "end"
        analisarComposto();
    }

    /**
     * Lê os grupos de parâmetros de um procedimento, registra cada parâmetro no
     * escopo aberto para o corpo e guarda sua assinatura na entrada do procedimento.
     * O modificador {@code var} marca parâmetros passados por referência.
     *
     * @param procEntrada entrada do procedimento que receberá a lista de parâmetros;
     *                    pode ser {@code null} se a declaração do procedimento for inválida
     */
    private void analisarParametros(EntradaSimbolo procEntrada) {
        if (!combina("(")) return;
        consumir();

        while (atual() != null && !combina(")")) {
            boolean porReferencia = false;
            if (combina("var")) {
                porReferencia = true;
                consumir();
            }
            List<Token> params = new ArrayList<>();
            if (atual() != null && atual().getTipo() == Tokens.IDENTIFICADOR) {
                params.add(consumir());
                while (combina(",")) {
                    consumir();
                    if (atual() != null && atual().getTipo() == Tokens.IDENTIFICADOR) {
                        params.add(consumir());
                    }
                }
            }
            if (combina(":")) consumir();
            String tipoParam = "erro";
            if (atual() != null) {
                tipoParam = atual().getLexema().toLowerCase(Locale.ROOT);
                consumir();
            }

            for (Token pTok : params) {
                EntradaSimbolo paramEntrada = new EntradaSimbolo(
                        pTok.getLexema(), pTok, Categoria.PARAMETRO, tabela.getNivelEscopoAtual());
                paramEntrada.setTipoDado(tipoParam);
                paramEntrada.setPorReferencia(porReferencia);
                if (!tabela.declararNoEscopoAtual(paramEntrada)) {
                    erros.add(new ErroSemantico(Tipo.DECLARACAO_DUPLICADA,
                            pTok.getLinha(), pTok.getColuna(),
                            "parâmetro '" + pTok.getLexema() + "' duplicado"));
                }
                if (procEntrada != null) {
                    procEntrada.getParametros().add(paramEntrada);
                }
            }

            if (combina(";")) {
                consumir();
            } else {
                break;
            }
        }

        if (combina(")")) consumir();
    }

    /**
     * Consome um comando composto delimitado por {@code begin} e {@code end}.
     * Cada comando interno é analisado individualmente, e os separadores
     * ponto e vírgula são consumidos quando encontrados.
     */
    private void analisarComposto() {
        if (!combina("begin")) return;
        consumir();
        while (atual() != null && !combina("end")) {
            analisarComando();
            if (combina(";")) consumir();
        }
        if (combina("end")) consumir();
    }

    /**
     * Analisa o comando iniciado pelo token atual: bloco, condicional, repetição,
     * atribuição ou chamada. Também verifica tipos de condição e compatibilidade
     * entre o valor atribuído e o tipo declarado do destino.
     */
    private void analisarComando() {
        Token t = atual();
        if (t == null) return;

        if (combina("begin")) {
            analisarComposto();
        } else if (combina("if")) {
            Token ifTok = consumir();
            String tipoCond = analisarExpressao();
            if (!"boolean".equals(tipoCond) && !"erro".equals(tipoCond)) {
                erros.add(new ErroSemantico(Tipo.CONDICAO_NAO_RELACIONAL,
                        ifTok.getLinha(), ifTok.getColuna(),
                        "condição do 'if' deve ser uma expressão relacional (encontrado: " + tipoCond + ")"));
            }
            if (combina("then")) consumir();
            analisarComando();
            if (combina("else")) {
                consumir();
                analisarComando();
            }
        } else if (combina("while")) {
            Token whileTok = consumir();
            String tipoCond = analisarExpressao();
            if (!"boolean".equals(tipoCond) && !"erro".equals(tipoCond)) {
                erros.add(new ErroSemantico(Tipo.CONDICAO_NAO_RELACIONAL,
                        whileTok.getLinha(), whileTok.getColuna(),
                        "condição do 'while' deve ser uma expressão relacional (encontrado: " + tipoCond + ")"));
            }
            if (combina("do")) consumir();
            analisarComando();
        } else if (t.getTipo() == Tokens.IDENTIFICADOR) {
            Token idTok = consumir();
            EntradaSimbolo simbolo = tabela.buscarEntrada(idTok.getLexema());

            if (combina(":=")) {
                consumir();
                String tipoExpr = analisarExpressao();
                if (simbolo == null || simbolo.getCategoria() == Categoria.IDENTIFICADOR) {
                    erros.add(new ErroSemantico(Tipo.IDENTIFICADOR_NAO_DECLARADO,
                            idTok.getLinha(), idTok.getColuna(),
                            "variável '" + idTok.getLexema() + "' não declarada"));
                } else if (simbolo.getCategoria() == Categoria.PROCEDIMENTO || simbolo.getCategoria() == Categoria.PROGRAMA) {
                    erros.add(new ErroSemantico(Tipo.ATRIBUICAO_INVALIDA,
                            idTok.getLinha(), idTok.getColuna(),
                            "não é permitido atribuir valor ao procedimento/programa '" + idTok.getLexema() + "'"));
                } else if (!compativelAtribuicao(simbolo.getTipoDado(), tipoExpr)) {
                    erros.add(new ErroSemantico(Tipo.INCOMPATIBILIDADE_TIPOS,
                            idTok.getLinha(), idTok.getColuna(),
                            "incompatibilidade de tipos na atribuição a '" + idTok.getLexema()
                                    + "': esperado '" + simbolo.getTipoDado() + "', encontrado '" + tipoExpr + "'"));
                }
            } else {
                analisarChamadaProcedimento(idTok, simbolo);
            }
        }
    }

    /**
     * Valida uma chamada, incluindo os argumentos, a existência e a categoria do
     * procedimento, o número e os tipos dos argumentos e o uso de variáveis nos
     * parâmetros passados por referência. {@code read}, {@code write} e
     * {@code writeln} são tratados como rotinas nativas.
     *
     * @param idTok token que identifica a rotina chamada
     * @param simbolo entrada encontrada para o nome, ou {@code null} se não existir
     */
    private void analisarChamadaProcedimento(Token idTok, EntradaSimbolo simbolo) {
        String upper = idTok.getLexema().toUpperCase(Locale.ROOT);
        boolean nativoIO = PROCEDIMENTOS_NATIVOS.contains(upper);

        List<String> tiposArgs = new ArrayList<>();
        List<Boolean> argsVariaveis = new ArrayList<>();

        if (combina("(")) {
            consumir();
            while (atual() != null && !combina(")")) {
                // 1. Verifica se o argumento é um identificador isolado (sem operadores ao lado)
                boolean isIdentificadorIsolado = atual() != null
                        && atual().getTipo() == Tokens.IDENTIFICADOR
                        && (proximo() == null || ",".equals(proximo().getLexema()) || ")".equals(proximo().getLexema()));

                // 2. Consulta a tabela de símbolos para confirmar que é de fato variável ou parâmetro
                boolean ehVariavelValida = false;
                if (isIdentificadorIsolado) {
                    EntradaSimbolo argSim = tabela.buscarEntrada(atual().getLexema());
                    ehVariavelValida = argSim != null
                            && (argSim.getCategoria() == Categoria.VARIAVEL
                            || argSim.getCategoria() == Categoria.PARAMETRO);
                }

                tiposArgs.add(analisarExpressao());
                argsVariaveis.add(ehVariavelValida);

                if (combina(",")) {
                    consumir();
                } else {
                    break;
                }
            }
            if (combina(")")) consumir();
        }

        if (nativoIO) {
            if ("READ".equals(upper)) {
                for (int i = 0; i < argsVariaveis.size(); i++) {
                    if (!argsVariaveis.get(i)) {
                        erros.add(new ErroSemantico(Tipo.CHAMADA_PROCEDIMENTO_INVALIDA,
                                idTok.getLinha(), idTok.getColuna(),
                                "argumento " + (i + 1) + " de 'read' deve ser uma variável"));
                    }
                }
            }
            return;
        }

        if (simbolo == null || simbolo.getCategoria() == Categoria.IDENTIFICADOR) {
            erros.add(new ErroSemantico(Tipo.IDENTIFICADOR_NAO_DECLARADO,
                    idTok.getLinha(), idTok.getColuna(),
                    "procedimento '" + idTok.getLexema() + "' não declarado"));
            return;
        }

        if (simbolo.getCategoria() != Categoria.PROCEDIMENTO) {
            erros.add(new ErroSemantico(Tipo.CHAMADA_PROCEDIMENTO_INVALIDA,
                    idTok.getLinha(), idTok.getColuna(),
                    "'" + idTok.getLexema() + "' não é um procedimento"));
            return;
        }

        List<EntradaSimbolo> formais = simbolo.getParametros();
        if (formais.size() != tiposArgs.size()) {
            erros.add(new ErroSemantico(Tipo.CHAMADA_PROCEDIMENTO_INVALIDA,
                    idTok.getLinha(), idTok.getColuna(),
                    "número incorreto de argumentos para '" + idTok.getLexema()
                            + "': esperado " + formais.size() + ", fornecido " + tiposArgs.size()));
            return;
        }

        for (int i = 0; i < formais.size(); i++) {
            EntradaSimbolo formal = formais.get(i);
            String tipoFornecido = tiposArgs.get(i);
            if (formal.isPorReferencia() && !argsVariaveis.get(i)) {
                erros.add(new ErroSemantico(Tipo.CHAMADA_PROCEDIMENTO_INVALIDA,
                        idTok.getLinha(), idTok.getColuna(),
                        "argumento " + (i + 1) + " de '" + idTok.getLexema()
                                + "' é passado por referência ('var') e exige uma variável"));
            }
            if (!compativelAtribuicao(formal.getTipoDado(), tipoFornecido)) {
                erros.add(new ErroSemantico(Tipo.INCOMPATIBILIDADE_TIPOS,
                        idTok.getLinha(), idTok.getColuna(),
                        "tipo incompatível no argumento " + (i + 1) + " de '" + idTok.getLexema()
                                + "': esperado '" + formal.getTipoDado() + "', fornecido '" + tipoFornecido + "'"));
            }
        }
    }

    /**
     * Analisa uma expressão que pode conter, no máximo, uma comparação entre
     * duas expressões simples. Uma comparação válida resulta no tipo {@code boolean};
     * sem operador relacional, o tipo é o da expressão simples.
     *
     * @return tipo inferido ou {@code "erro"} quando já existe um problema na expressão
     */
    private String analisarExpressao() {
        String esq = analisarExpressaoSimples();
        Token t = atual();
        if (t != null && t.getTipo() == Tokens.OPERADOR_RELACIONAL) {
            Token op = consumir();
            String dir = analisarExpressaoSimples();
            if (!compativelRelacional(esq, dir)) {
                erros.add(new ErroSemantico(Tipo.INCOMPATIBILIDADE_TIPOS,
                        op.getLinha(), op.getColuna(),
                        "tipos incompatíveis para operador relacional '" + op.getLexema()
                                + "': '" + esq + "' e '" + dir + "'"));
                return "erro";
            }
            return "boolean";
        }
        return esq;
    }

    /**
     * Analisa operadores aditivos e o sinal unário opcional, respeitando a
     * precedência: primeiro um termo, depois as operações {@code +} e {@code -}.
     *
     * @return tipo resultante da expressão simples
     */
    private String analisarExpressaoSimples() {
        String acumulado;
        if (combina("+") || combina("-")) {
            Token sinal = consumir();
            String tipoTermo = analisarTermo();
            if (!isNumerico(tipoTermo) && !"erro".equals(tipoTermo)) {
                erros.add(new ErroSemantico(Tipo.OPERADOR_INVALIDO,
                        sinal.getLinha(), sinal.getColuna(),
                        "operador unário '" + sinal.getLexema() + "' exige operando numérico"));
                acumulado = "erro";
            } else {
                acumulado = tipoTermo;
            }
        } else {
            acumulado = analisarTermo();
        }

        while (combina("+") || combina("-")) {
            Token op = consumir();
            String dir = analisarTermo();
            acumulado = resolverTipoAritmetico(op, acumulado, dir);
        }
        return acumulado;
    }

    /**
     * Analisa um termo, que combina fatores por multiplicação, divisão,
     * divisão inteira ou resto. Essa camada tem precedência sobre soma e subtração.
     *
     * @return tipo resultante do termo
     */
    private String analisarTermo() {
        String acumulado = analisarFator();
        while (combina("*") || combina("/") || combina("div") || combina("mod")) {
            Token op = consumir();
            String dir = analisarFator();
            acumulado = resolverTipoAritmetico(op, acumulado, dir);
        }
        return acumulado;
    }

    /**
     * Analisa a unidade básica de uma expressão: literal, identificador ou
     * expressão entre parênteses. Para identificadores, consulta a tabela para
     * obter o tipo declarado e rejeita nomes inexistentes ou não utilizáveis como valor.
     *
     * @return tipo do fator ou {@code "erro"} se o fator não for válido
     */
    private String analisarFator() {
        Token t = atual();
        if (t == null) return "erro";

        if (t.getTipo() == Tokens.NUMERO_INTEIRO) {
            consumir();
            return "integer";
        }
        if (t.getTipo() == Tokens.NUMERO_REAL) {
            consumir();
            return "real";
        }
        if (t.getTipo() == Tokens.CONSTANTE_CHAR) {
            consumir();
            return "char";
        }
        if (t.getTipo() == Tokens.CONSTANTE_STRING) {
            consumir();
            return "string";
        }
        if (combina("(")) {
            consumir();
            String interno = analisarExpressao();
            if (combina(")")) consumir();
            return interno;
        }
        if (t.getTipo() == Tokens.IDENTIFICADOR) {
            Token idTok = consumir();
            EntradaSimbolo sim = tabela.buscarEntrada(idTok.getLexema());
            if (sim == null || sim.getCategoria() == Categoria.IDENTIFICADOR) {
                erros.add(new ErroSemantico(Tipo.IDENTIFICADOR_NAO_DECLARADO,
                        idTok.getLinha(), idTok.getColuna(),
                        "identificador '" + idTok.getLexema() + "' não declarado"));
                return "erro";
            }
            if (sim.getCategoria() == Categoria.PROCEDIMENTO || sim.getCategoria() == Categoria.PROGRAMA) {
                erros.add(new ErroSemantico(Tipo.OPERADOR_INVALIDO,
                        idTok.getLinha(), idTok.getColuna(),
                        "procedimento/programa '" + idTok.getLexema() + "' não pode ser usado em expressão"));
                return "erro";
            }
            return sim.getTipoDado();
        }

        consumir();
        return "erro";
    }

    /**
     * Determina o tipo produzido por um operador aritmético e registra operandos
     * incompatíveis. {@code div} e {@code mod} exigem inteiros; {@code /} produz
     * real, assim como uma operação comum que envolva ao menos um operando real.
     *
     * @param op token do operador, usado também para localizar o diagnóstico
     * @param esq tipo do operando esquerdo
     * @param dir tipo do operando direito
     * @return tipo do resultado ou {@code "erro"} quando há incompatibilidade
     */
    private String resolverTipoAritmetico(Token op, String esq, String dir) {
        if ("erro".equals(esq) || "erro".equals(dir)) return "erro";
        String lex = op.getLexema().toLowerCase(Locale.ROOT);

        if ("div".equals(lex) || "mod".equals(lex)) {
            if (!"integer".equals(esq) || !"integer".equals(dir)) {
                erros.add(new ErroSemantico(Tipo.OPERADOR_INVALIDO,
                        op.getLinha(), op.getColuna(),
                        "operador '" + lex + "' exige operandos inteiros (encontrado: '" + esq + "' e '" + dir + "')"));
                return "erro";
            }
            return "integer";
        }

        if (!isNumerico(esq) || !isNumerico(dir)) {
            erros.add(new ErroSemantico(Tipo.OPERADOR_INVALIDO,
                    op.getLinha(), op.getColuna(),
                    "operador '" + lex + "' exige operandos numéricos (encontrado: '" + esq + "' e '" + dir + "')"));
            return "erro";
        }

        if ("/".equals(lex) || "real".equals(esq) || "real".equals(dir)) {
            return "real";
        }
        return "integer";
    }

    /**
     * Verifica se o nome de tipo corresponde a um dos tipos numéricos suportados.
     *
     * @param tipo nome do tipo a examinar
     * @return {@code true} para {@code integer} ou {@code real}
     */
    private boolean isNumerico(String tipo) {
        return "integer".equals(tipo) || "real".equals(tipo);
    }

    /**
     * Aplica a regra de atribuição: tipos iguais são aceitos e um inteiro pode
     * ser promovido para real. O tipo {@code erro} não gera diagnóstico em cascata.
     *
     * @param destino tipo declarado da variável que recebe o valor
     * @param origem tipo inferido para o valor atribuído
     * @return {@code true} quando a atribuição é permitida
     */
    private boolean compativelAtribuicao(String destino, String origem) {
        if ("erro".equals(destino) || "erro".equals(origem)) return true;
        if (destino.equals(origem)) return true;
        return "real".equals(destino) && "integer".equals(origem);
    }

    /**
     * Verifica se dois tipos podem ser comparados: números entre si são
     * compatíveis, assim como valores do mesmo tipo. Tipos já marcados como
     * erro são considerados compatíveis apenas para evitar erros derivados.
     *
     * @param esq tipo do operando esquerdo
     * @param dir tipo do operando direito
     * @return {@code true} quando a comparação pode ser realizada
     */
    private boolean compativelRelacional(String esq, String dir) {
        if ("erro".equals(esq) || "erro".equals(dir)) return true;
        if (isNumerico(esq) && isNumerico(dir)) return true;
        return esq.equals(dir);
    }
}