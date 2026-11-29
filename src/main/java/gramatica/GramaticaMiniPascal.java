package gramatica;

import java.util.*;

/**
 * Define a Gramática Livre de Contexto (GLC) usada para reconhecer programas
 * Mini Pascal. As produções são numeradas na ordem em que são adicionadas,
 * incluindo a produção aumentada inicial e regras especiais {@code error}
 * utilizadas pelo parser para recuperação sintática.
 */
public class GramaticaMiniPascal {
    /** Terminal que representa o fim da entrada para o parser. */
    public static final String FIM = "$";
    /** Símbolo especial usado nas produções de recuperação de erro. */
    public static final String ERRO = "error";

    /** Produções completas, em ordem de numeração. */
    private final List<Producao> producoes = new ArrayList<>();
    /** Símbolos que aparecem no lado esquerdo de ao menos uma produção. */
    private final Set<String> naoTerminais = new LinkedHashSet<>();

    /**
     * Monta a gramática e deriva o conjunto de não-terminais a partir dos lados
     * esquerdos de todas as produções.
     */
    public GramaticaMiniPascal() {
        montarRegras();
        for (Producao p : producoes) {
            naoTerminais.add(p.esquerda());
        }
    }

    /**
     * Converte o lado direito textual em uma lista de símbolos e registra a
     * produção com o próximo número disponível. Uma cadeia vazia representa
     * uma produção anulável.
     *
     * @param esquerda não-terminal definido pela regra
     * @param direita sequência separada por espaços, ou vazia para ε
     */
    private void novaRegra(String esquerda, String direita) {
        List<String> simbolos = direita.isBlank() ? List.of() : Arrays.asList(direita.trim().split("\\s+"));
        producoes.add(new Producao(producoes.size(), esquerda, simbolos));
    }

    /**
     * Declara todas as regras da linguagem. A ordem importa: os números
     * atribuídos às produções são usados nas ações reduce da tabela SLR.
     * As últimas regras permitem ao parser sincronizar após erros em cabeçalho,
     * declarações, procedimentos ou comandos.
     */
    private void montarRegras() {
        novaRegra("S'", "PROG");
        novaRegra("PROG", "program ident ; BLOCO .");
        novaRegra("BLOCO", "DECLVARS DECLPROCS begin LISTACMD end");
        novaRegra("DECLVARS", "DECLVARS SECVAR");
        novaRegra("DECLVARS", "");
        novaRegra("SECVAR", "var DECLS");
        novaRegra("DECLS", "DECLS DECL");
        novaRegra("DECLS", "DECL");
        novaRegra("DECL", "LISTAID : tipo ;");
        novaRegra("LISTAID", "LISTAID , ident");
        novaRegra("LISTAID", "ident");
        novaRegra("DECLPROCS", "DECLPROCS DECLPROC");
        novaRegra("DECLPROCS", "");
        novaRegra("DECLPROC", "procedure ident PALIST ; BLOCO ;");
        novaRegra("PALIST", "( PARAMS )");
        novaRegra("PALIST", "");
        novaRegra("PARAMS", "PARAMS ; PARAM");
        novaRegra("PARAMS", "PARAM");
        novaRegra("PARAM", "var LISTAID : tipo");
        novaRegra("PARAM", "LISTAID : tipo");
        novaRegra("LISTACMD", "LISTACMD COMANDO ;");
        novaRegra("LISTACMD", "COMANDO ;");
        novaRegra("COMANDO", "ident := EXPR");
        novaRegra("COMANDO", "ident ( LISTAEXPR )");
        novaRegra("COMANDO", "ident");
        novaRegra("COMANDO", "if EXPR then COMANDO");
        novaRegra("COMANDO", "if EXPR then COMANDO else COMANDO");
        novaRegra("COMANDO", "while EXPR do COMANDO");
        novaRegra("COMANDO", "begin LISTACMD end");
        novaRegra("LISTAEXPR", "LISTAEXPR , EXPR");
        novaRegra("LISTAEXPR", "EXPR");
        novaRegra("EXPR", "SIEXPR");
        novaRegra("EXPR", "SIEXPR OPREL SIEXPR");
        novaRegra("OPREL", "=");
        novaRegra("OPREL", "<");
        novaRegra("OPREL", ">");
        novaRegra("OPREL", "<>");
        novaRegra("OPREL", "<=");
        novaRegra("OPREL", ">=");
        novaRegra("SIEXPR", "+ SOMA");
        novaRegra("SIEXPR", "- SOMA");
        novaRegra("SIEXPR", "SOMA");
        novaRegra("SOMA", "SOMA + TERMO");
        novaRegra("SOMA", "SOMA - TERMO");
        novaRegra("SOMA", "TERMO");
        novaRegra("TERMO", "TERMO * FATOR");
        novaRegra("TERMO", "TERMO / FATOR");
        novaRegra("TERMO", "TERMO div FATOR");
        novaRegra("TERMO", "TERMO mod FATOR");
        novaRegra("TERMO", "FATOR");
        novaRegra("FATOR", "num");
        novaRegra("FATOR", "const_char");
        novaRegra("FATOR", "const_string");
        novaRegra("FATOR", "ident");
        novaRegra("FATOR", "( EXPR )");

        // Produções de recuperação de erro sintático
        novaRegra("PROG", "program error ; BLOCO .");
        novaRegra("DECL", "error ;");
        novaRegra("DECLPROC", "procedure error ; BLOCO ;");
        novaRegra("COMANDO", "error");
    }

    /**
     * Expõe as regras completas usadas na análise sintática e na geração das tabelas.
     *
     * @return lista ordenada de produções da gramática
     */
    public List<Producao> getProducoes() {
        return producoes;
    }

    /**
     * Expõe os símbolos que podem aparecer no lado esquerdo das produções.
     *
     * @return conjunto de não-terminais definidos na gramática
     */
    public Set<String> getNaoTerminais() {
        return naoTerminais;
    }

    /**
     * Verifica se o símbolo pertence ao conjunto de não-terminais.
     *
     * @param simbolo símbolo gramatical a classificar
     * @return {@code true} quando há uma produção cujo lado esquerdo é o símbolo
     */
    public boolean ehNaoTerminal(String simbolo) {
        return naoTerminais.contains(simbolo);
    }

    /**
     * Seleciona as produções cujo lado esquerdo corresponde ao não-terminal informado.
     *
     * @param naoTerminal não-terminal cujas regras serão consultadas
     * @return produções aplicáveis, mantendo sua ordem original
     */
    public List<Producao> producoesDe(String naoTerminal) {
        List<Producao> r = new ArrayList<>();
        for (Producao p : producoes) {
            if (p.esquerda().equals(naoTerminal)) {
                r.add(p);
            }
        }
        return r;
    }

    /**
     * Traduz um terminal interno para um rótulo mais claro nas mensagens
     * de erro do parser.
     *
     * @param terminal identificador de terminal usado pela gramática
     * @return descrição legível do terminal
     */
    public static String nomeAmigavel(String terminal) {
        return switch (terminal) {
            case "ident" -> "identificador";
            case "num" -> "número";
            case "const_char" -> "constante char";
            case "const_string" -> "constante string";
            case "tipo" -> "tipo (integer, real, char ou string)";
            case FIM -> "fim do arquivo";
            default -> "'" + terminal + "'";
        };
    }
}