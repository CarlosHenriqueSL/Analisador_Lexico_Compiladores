package analisadorlexico;

/**
 * Categorias atribuídas aos lexemas reconhecidos pelo analisador léxico.
 * A categoria informa às fases sintática e semântica a natureza do token,
 * enquanto a descrição associada é usada em saídas legíveis, como a interface.
 */
public enum Tokens {
    /** Palavra definida pela linguagem, como {@code begin}, {@code if} ou {@code integer}. */
    PALAVRA_RESERVADA("Palavra reservada"),
    /** Nome de variável, parâmetro, programa ou procedimento ainda classificado como identificador. */
    IDENTIFICADOR("Identificador"),
    /** Sequência de algarismos sem parte fracionária ou expoente. */
    NUMERO_INTEIRO("Número inteiro"),
    /** Número com parte fracionária e/ou notação de expoente. */
    NUMERO_REAL("Número real"),
    /** Operadores como {@code +}, {@code -}, {@code *}, {@code /}, {@code div} e {@code mod}. */
    OPERADOR_ARITMETICO("Operador aritmético"),
    /** Operadores de comparação, como {@code =}, {@code <} e {@code >=}. */
    OPERADOR_RELACIONAL("Operador relacional"),
    /** Operadores lógicos {@code and}, {@code or} e {@code not}. */
    OPERADOR_LOGICO("Operador lógico"),
    /** Delimitadores e separadores individuais da linguagem. */
    SIMBOLO_ESPECIAL("Símbolo especial"),
    /** Operador composto de atribuição {@code :=}. */
    ATRIBUICAO("Atribuição"),
    /** Símbolo de ponto final que encerra o programa no fluxo léxico. */
    FIM("Fim"),
    /** Literal delimitado por aspas duplas. */
    CONSTANTE_STRING("Constante string"),
    /** Literal válido de um caractere delimitado por aspas simples. */
    CONSTANTE_CHAR("Constante char"),
    /** Marcador artificial de fim de entrada usado por consumidores do lexer. */
    EOF("Fim de arquivo"),
    /** Lexema malformado ou símbolo que não pertence às categorias reconhecidas. */
    DESCONHECIDO("Desconhecido");

    /** Rótulo curto desta categoria apresentado em relatórios e na interface. */
    private final String descricao;

    /**
     * Cria uma categoria de token com sua descrição pública.
     *
     * @param descricao texto usado na exibição dos resultados
     */
    Tokens(String descricao) {
        this.descricao = descricao;
    }

    /**
     * Retorna a descrição textual da categoria do token.
     *
     * @return descrição legível do tipo léxico
     */
    public String getDescricao() {
        return descricao;
    }
}