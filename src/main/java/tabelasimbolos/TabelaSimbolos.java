package tabelasimbolos;

import analisadorlexico.Token;
import analisadorlexico.Tokens;

import java.util.*;

/**
 * Tabela de Símbolos unificada do compilador Mini_Pascal.
 * É pré-inicializada com todas as palavras reservadas da linguagem e suporta
 * escopos aninhados, contagem de ocorrências e atributos semânticos.
 */
public class TabelaSimbolos {

    /** Papéis que uma entrada pode assumir durante as fases do compilador. */
    public enum Categoria {
        /** Nome da linguagem reservado e pré-carregado antes da análise do programa. */
        PALAVRA_RESERVADA("Palavra reservada"),
        /** Identificador declarado como programa principal. */
        PROGRAMA("Programa"),
        /** Identificador declarado como variável em um escopo. */
        VARIAVEL("Variável"),
        /** Nome declarado na lista de parâmetros de um procedimento. */
        PARAMETRO("Parâmetro"),
        /** Identificador declarado para nomear um procedimento. */
        PROCEDIMENTO("Procedimento"),
        /** Identificador reconhecido pelo lexer que ainda não foi formalmente declarado. */
        IDENTIFICADOR("Identificador");

        /** Rótulo utilizado pela interface para exibir a categoria. */
        private final String descricao;

        /** Cria uma categoria com o nome amigável apresentado ao usuário. */
        Categoria(String descricao) {
            this.descricao = descricao;
        }

        /**
         * Obtém o rótulo exibido para a categoria na interface.
         *
         * @return rótulo legível desta categoria
         */
        public String getDescricao() {
            return descricao;
        }
    }

    /**
     * Registro de um nome conhecido pelo compilador, reunindo o lexema, sua
     * classificação, tipo de dado, posição da primeira ocorrência e informações
     * específicas de parâmetros/procedimentos.
     */
    public static class EntradaSimbolo {
        /** Grafia preservada da primeira ocorrência do nome. */
        private final String lexema;
        /** Forma em maiúsculas usada nas consultas sem diferenciar caixa. */
        private final String chaveNormalizada;
        /** Token da primeira ocorrência, usado para preservar a localização original. */
        private final Token primeiroToken;
        /** Classificação atual da entrada, refinada ao validar declarações. */
        private Categoria categoria;
        /** Tipo de dado declarado ou hífen quando ainda não aplicável. */
        private String tipoDado;
        /** Indica se o parâmetro precisa receber uma variável por referência. */
        private boolean porReferencia;
        /** Quantidade de ocorrências contabilizadas para o símbolo. */
        private int ocorrencias;
        /** Profundidade do escopo em que a entrada foi declarada. */
        private final int nivelEscopo;
        /** Parâmetros formais, em ordem, quando a entrada representa um procedimento. */
        private final List<EntradaSimbolo> parametros = new ArrayList<>();

        /**
         * Cria uma entrada e inicializa atributos padrão. Palavras reservadas
         * começam com zero ocorrências; os demais símbolos começam com a
         * ocorrência que motivou seu registro.
         *
         * @param lexema grafia do nome na fonte
         * @param primeiroToken token que originou a entrada
         * @param categoria papel inicial do símbolo
         * @param nivelEscopo profundidade do escopo de declaração
         */
        public EntradaSimbolo(String lexema, Token primeiroToken, Categoria categoria, int nivelEscopo) {
            this.lexema = lexema;
            this.chaveNormalizada = lexema.toUpperCase(Locale.ROOT);
            this.primeiroToken = primeiroToken;
            this.categoria = categoria;
            this.tipoDado = "-";
            this.ocorrencias = (categoria == Categoria.PALAVRA_RESERVADA) ? 0 : 1;
            this.nivelEscopo = nivelEscopo;
        }

        /**
         * Recupera a grafia preservada na fonte.
         *
         * @return grafia original do símbolo
         */
        public String getLexema() { return lexema; }
        /**
         * Recupera a forma usada como chave nos mapas internos.
         *
         * @return chave normalizada para pesquisas que ignoram maiúsculas/minúsculas
         */
        public String getChaveNormalizada() { return chaveNormalizada; }
        /**
         * Recupera o token que originou o primeiro registro deste nome.
         *
         * @return token da primeira ocorrência do símbolo
         */
        public Token getPrimeiroToken() { return primeiroToken; }
        /**
         * Consulta o papel semântico atualmente atribuído à entrada.
         *
         * @return categoria atualmente associada ao símbolo
         */
        public Categoria getCategoria() { return categoria; }
        /**
         * Atualiza o papel semântico, por exemplo, ao confirmar uma variável.
         *
         * @param categoria nova classificação da entrada
         */
        public void setCategoria(Categoria categoria) { this.categoria = categoria; }
        /**
         * Consulta o tipo declarado ou o marcador padrão quando ainda não aplicável.
         *
         * @return tipo de dado da declaração
         */
        public String getTipoDado() { return tipoDado; }
        /**
         * Registra o tipo declarado, como {@code integer}, {@code real} ou {@code char}.
         *
         * @param tipoDado nome do tipo associado ao símbolo
         */
        public void setTipoDado(String tipoDado) { this.tipoDado = tipoDado; }
        /**
         * Verifica se o parâmetro foi declarado com o modificador {@code var}.
         *
         * @return {@code true} quando o parâmetro é passado por referência
         */
        public boolean isPorReferencia() { return porReferencia; }
        /**
         * Define se o argumento correspondente precisa ser uma variável.
         *
         * @param porReferencia {@code true} quando a passagem é por referência
         */
        public void setPorReferencia(boolean porReferencia) { this.porReferencia = porReferencia; }
        /**
         * Consulta quantas vezes o símbolo foi encontrado.
         *
         * @return total de ocorrências acumuladas
         */
        public int getOcorrencias() { return ocorrencias; }
        /**
         * Incrementa o total quando o lexer encontra novamente este lexema.
         */
        public void incrementarOcorrencias() { this.ocorrencias++; }
        /**
         * Consulta o nível do escopo onde a declaração foi registrada.
         *
         * @return profundidade do escopo onde a entrada foi registrada
         */
        public int getNivelEscopo() { return nivelEscopo; }
        /**
         * Consulta a assinatura associada a um procedimento.
         *
         * @return lista ordenada de parâmetros formais do procedimento
         */
        public List<EntradaSimbolo> getParametros() { return parametros; }
    }

    /** Mapa ordenado de símbolos pertencentes a um único nível de escopo. */
    private static final class Escopo extends LinkedHashMap<String, EntradaSimbolo> {
    }

    /** Nomes reservados predefinidos, normalizados para maiúsculas. */
    private static final String[] PALAVRAS_RESERVADAS = {
            "ABSOLUTE", "ARRAY", "BEGIN", "CASE", "CHAR", "CONST", "DIV", "DO",
            "DOWTO", "DOWNTO", "ELSE", "END", "EXTERNAL", "FILE", "FOR", "FORWARD",
            "FUNC", "FUNCTION", "GOTO", "IF", "IMPLEMENTATION", "INTEGER",
            "INTERFACE", "INTERRUPT", "LABEL", "MAIN", "NIL", "NIT", "OF",
            "PACKED", "PROC", "PROCEDURE", "PROGRAM", "REAL", "RECORD", "REPEAT",
            "SET", "SHL", "SHR", "STRING", "THEN", "TO", "TYPE", "UNIT", "UNTIL",
            "USES", "VAR", "WHILE", "WITH", "XOR"
    };

    /** Pilha de escopos; o topo representa o escopo léxico mais interno. */
    private final Deque<Escopo> pilhaEscopos = new ArrayDeque<>();
    /** Registro cumulativo usado para apresentar todas as entradas da tabela. */
    private final List<EntradaSimbolo> registroGeral = new ArrayList<>();

    /** Cria a tabela e a inicializa com as palavras reservadas no escopo global. */
    public TabelaSimbolos() {
        reiniciar();
    }

    /**
     * Reinicia a tabela de símbolos e carrega as palavras reservadas no escopo global.
     */
    public final void reiniciar() {
        pilhaEscopos.clear();
        registroGeral.clear();
        Escopo escopoGlobal = new Escopo();
        pilhaEscopos.push(escopoGlobal);
        for (String palavra : PALAVRAS_RESERVADAS) {
            Token tokenReservado = new Token(palavra, Tokens.PALAVRA_RESERVADA, 0, 0);
            EntradaSimbolo entrada = new EntradaSimbolo(
                    palavra, tokenReservado, Categoria.PALAVRA_RESERVADA, 0);
            escopoGlobal.put(palavra, entrada);
            registroGeral.add(entrada);
        }
    }

    /**
     * Abre um novo nível de escopo (ex.: entrada em procedure).
     */
    public void abrirEscopo() {
        pilhaEscopos.push(new Escopo());
    }

    /**
     * Fecha o escopo local atual, preservando o escopo global.
     */
    public void fecharEscopo() {
        if (pilhaEscopos.size() > 1) {
            pilhaEscopos.pop();
        }
    }

    /**
     * Informa a profundidade atual, considerando o escopo global como nível zero.
     *
     * @return nível do escopo no topo da pilha
     */
    public int getNivelEscopoAtual() {
        return pilhaEscopos.size() - 1;
    }

    /**
     * Registra uma ocorrência léxica no escopo global. Se o nome já existir,
     * incrementa seu contador sem substituir o token da primeira ocorrência;
     * declarações formais serão associadas posteriormente pela fase semântica.
     *
     * @param lexema nome reconhecido
     * @param token token correspondente à ocorrência corrente
     */
    public void inserir(String lexema, Token token) {
        String chave = lexema.toUpperCase(Locale.ROOT);
        EntradaSimbolo existente = buscarEntrada(chave);
        if (existente != null) {
            existente.incrementarOcorrencias();
            return;
        }
        EntradaSimbolo nova = new EntradaSimbolo(
                token.getLexema(), token, Categoria.IDENTIFICADOR, 0);
        pilhaEscopos.peekLast().put(chave, nova);
        registroGeral.add(nova);
    }

    /**
     * Declara um símbolo no escopo do topo. Uma entrada léxica preliminar com
     * categoria {@code IDENTIFICADOR} pode ser promovida para a categoria e os
     * atributos semânticos da declaração. Já uma declaração formal duplicada
     * no mesmo escopo é rejeitada.
     *
     * @param simbolo dados da declaração a registrar
     * @return {@code true} se inserida ou associada à entrada léxica existente;
     *         {@code false} se já houver declaração formal com o mesmo nome
     */
    public boolean declararNoEscopoAtual(EntradaSimbolo simbolo) {
        Escopo escopoAtual = pilhaEscopos.peek();
        if (escopoAtual == null) {
            return false;
        }
        String chave = simbolo.getChaveNormalizada();
        if (escopoAtual.containsKey(chave)) {
            EntradaSimbolo existente = escopoAtual.get(chave);
            if (existente.getCategoria() != Categoria.IDENTIFICADOR) {
                return false;
            }
            existente.setCategoria(simbolo.getCategoria());
            existente.setTipoDado(simbolo.getTipoDado());
            existente.setPorReferencia(simbolo.isPorReferencia());
            existente.getParametros().clear();
            existente.getParametros().addAll(simbolo.getParametros());
            return true;
        }
        escopoAtual.put(chave, simbolo);
        registroGeral.add(simbolo);
        return true;
    }

    /**
     * Procura um símbolo do escopo mais interno ao global e devolve o token de
     * sua primeira ocorrência.
     *
     * @param lexema nome pesquisado
     * @return token inicial do símbolo ou {@code null} quando não estiver declarado
     */
    public Token buscar(String lexema) {
        EntradaSimbolo entrada = buscarEntrada(lexema);
        return entrada != null ? entrada.getPrimeiroToken() : null;
    }

    /**
     * Busca a entrada completa na hierarquia de escopos, permitindo que uma
     * declaração local esconda uma declaração de mesmo nome em escopo externo.
     *
     * @param lexema nome pesquisado, independentemente da caixa
     * @return entrada mais próxima na pilha ou {@code null} se não for encontrada
     */
    public EntradaSimbolo buscarEntrada(String lexema) {
        String chave = lexema.toUpperCase(Locale.ROOT);
        for (Escopo escopo : pilhaEscopos) {
            EntradaSimbolo encontrada = escopo.get(chave);
            if (encontrada != null) {
                return encontrada;
            }
        }
        return null;
    }

    /**
     * Verifica se o nome pode ser encontrado em algum escopo ativo.
     *
     * @param lexema nome a consultar
     * @return {@code true} se houver uma entrada visível
     */
    public boolean contem(String lexema) {
        return buscarEntrada(lexema) != null;
    }

    /**
     * Consulta a quantidade de ocorrências de um símbolo visível.
     *
     * @param lexema nome a consultar
     * @return número de ocorrências ou zero quando não houver entrada
     */
    public int contagemOcorrencias(String lexema) {
        EntradaSimbolo entrada = buscarEntrada(lexema);
        return entrada != null ? entrada.getOcorrencias() : 0;
    }

    /**
     * Retorna a listagem cumulativa da tabela, incluindo símbolos de escopos já
     * fechados, para fins de relatório. A lista não pode ser modificada pelo chamador.
     *
     * @return visão imutável das entradas na ordem em que foram registradas
     */
    public List<EntradaSimbolo> listar() {
        return Collections.unmodifiableList(registroGeral);
    }
}