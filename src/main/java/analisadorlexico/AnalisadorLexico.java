package analisadorlexico;

import tabelasimbolos.TabelaSimbolos;
import tabelasimbolos.TabelaSimbolos.EntradaSimbolo;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Analisa o fluxo de caracteres de um programa Mini Pascal e o divide em tokens.
 * O reconhecimento é realizado por um Autômato Finito Determinístico (AFD)
 * explícito: cada estado representa uma parte possível de um lexema, como o
 * início de um identificador, a fração de um número real ou o conteúdo de uma
 * string. A posição de leitura é mantida para que cada token informe sua origem.
 */
public class AnalisadorLexico {

    /**
     * Maior quantidade de caracteres aceita em um identificador. Um lexema
     * alfabético que ultrapasse este limite é devolvido como {@link Tokens#DESCONHECIDO}.
     */
    public static final int LIMITE_IDENTIFICADOR = 32;

    /** Palavras que representam operadores lógicos e não nomes de identificadores. */
    private static final Set<String> OPERADORES_LOGICOS = Set.of("AND", "OR", "NOT");

    /**
     * Estados formais do Autômato Finito Determinístico (AFD) léxico.
     */
    public enum EstadoAFD {
        /** Estado neutro que decide qual tipo de lexema começa no caractere atual. */
        Q0_INICIAL,
        /** Consome letras, algarismos e sublinhados de um identificador. */
        Q1_IDENT,
        /** Consome os algarismos iniciais de um número inteiro. */
        Q2_INTEIRO,
        /** Reconheceu o ponto decimal e aguarda ao menos um algarismo fracionário. */
        Q3_PONTO_REAL,
        /** Consome os algarismos da parte fracionária de um real. */
        Q4_FRACAO_REAL,
        /** Reconheceu o início do expoente e aguarda sinal opcional ou algarismo. */
        Q5_EXP_INICIO,
        /** Consumiu o sinal do expoente e aguarda seus algarismos. */
        Q6_EXP_SINAL,
        /** Consome os algarismos que compõem o expoente de um número real. */
        Q7_EXP_DIGITOS,
        /** Reconheceu dois-pontos e verifica se o próximo caractere forma {@code :=}. */
        Q8_DOIS_PONTOS,
        /** Reconheceu menor que e verifica {@code <=} ou {@code <>}. */
        Q9_MENOR,
        /** Reconheceu maior que e verifica se o próximo caractere forma {@code >=}. */
        Q10_MAIOR,
        /** Reconheceu barra e verifica se inicia comentário de bloco ou divisão. */
        Q11_BARRA,
        /** Percorre o conteúdo de um comentário de bloco até encontrar asterisco. */
        Q12_COMENTARIO,
        /** Após asterisco em comentário, verifica fechamento ou asteriscos consecutivos. */
        Q13_COMENTARIO_ASTERISCO,
        /** Consumiu a aspa simples inicial e aguarda o conteúdo de um literal char. */
        Q14_CHAR_INICIO,
        /** Verifica o fechamento do literal char e rejeita conteúdos com vários caracteres. */
        Q15_CHAR_CONTEUDO,
        /** Consome o conteúdo de uma string até a aspa dupla de fechamento. */
        Q16_STRING
    }

    /** Fonte completa que será percorrida pelo autômato. */
    private final String codigoFonte;
    /** Índice do próximo caractere a ser lido em {@link #codigoFonte}. */
    private int posicao;
    /** Linha atual da leitura, numerada a partir de 1. */
    private int linha;
    /** Coluna atual da leitura, numerada a partir de 1. */
    private int coluna;
    /** Tabela compartilhada usada para registrar identificadores e ocorrências. */
    private final TabelaSimbolos tabela;

    /**
     * Prepara uma nova leitura a partir do início do código-fonte.
     *
     * @param codigoFonte texto do programa; se for {@code null}, será tratado como vazio
     * @param tabelaSimbolos tabela usada para consultar palavras reservadas e registrar identificadores
     */
    public AnalisadorLexico(String codigoFonte, TabelaSimbolos tabelaSimbolos) {
        this.codigoFonte = codigoFonte != null ? codigoFonte : "";
        this.tabela = tabelaSimbolos;
        this.posicao = 0;
        this.linha = 1;
        this.coluna = 1;
    }

    /**
     * Consome e devolve o próximo caractere, atualizando linha e coluna.
     * Uma quebra de linha incrementa a linha e reinicia a coluna; os demais
     * caracteres apenas avançam a coluna. O caractere nulo sinaliza fim da fonte.
     *
     * @return próximo caractere ou {@code '\0'} quando não houver mais entrada
     */
    private char lerCaractere() {
        if (posicao >= codigoFonte.length()) return '\0';
        char c = codigoFonte.charAt(posicao++);
        if (c == '\n') {
            linha++;
            coluna = 1;
        } else {
            coluna++;
        }
        return c;
    }

    /**
     * Consulta o caractere na posição atual sem avançar a leitura.
     *
     * @return caractere seguinte ou {@code '\0'} no fim da fonte
     */
    private char olharCaractere() {
        if (posicao >= codigoFonte.length()) return '\0';
        return codigoFonte.charAt(posicao);
    }

    /**
     * Executa o AFD desde o estado inicial até reconhecer um token completo.
     * Espaços em branco e comentários de bloco são consumidos sem produzir
     * tokens; lexemas inválidos são devolvidos com a categoria {@code DESCONHECIDO}
     * para que as fases seguintes possam emitir um diagnóstico localizado.
     *
     * @return próximo token reconhecido ou {@code null} quando a fonte terminar
     */
    public Token proximoToken() {
        EstadoAFD estado = EstadoAFD.Q0_INICIAL;
        StringBuilder lexema = new StringBuilder();
        int linhaInicial = linha;
        int colunaInicial = coluna;

        while (true) {
            char prox = olharCaractere();

            switch (estado) {
                case Q0_INICIAL:
                    if (prox == '\0') {
                        return null;
                    }
                    if (Character.isWhitespace(prox)) {
                        lerCaractere();
                        break;
                    }
                    linhaInicial = linha;
                    colunaInicial = coluna;
                    lexema.setLength(0);
                    char c = lerCaractere();

                    if (Character.isLetter(c) || c == '_') {
                        lexema.append(c);
                        estado = EstadoAFD.Q1_IDENT;
                    } else if (Character.isDigit(c)) {
                        lexema.append(c);
                        estado = EstadoAFD.Q2_INTEIRO;
                    } else if (c == ':') {
                        lexema.append(c);
                        estado = EstadoAFD.Q8_DOIS_PONTOS;
                    } else if (c == '<') {
                        lexema.append(c);
                        estado = EstadoAFD.Q9_MENOR;
                    } else if (c == '>') {
                        lexema.append(c);
                        estado = EstadoAFD.Q10_MAIOR;
                    } else if (c == '/') {
                        lexema.append(c);
                        estado = EstadoAFD.Q11_BARRA;
                    } else if (c == '\'') {
                        lexema.append(c);
                        estado = EstadoAFD.Q14_CHAR_INICIO;
                    } else if (c == '"') {
                        lexema.append(c);
                        estado = EstadoAFD.Q16_STRING;
                    } else if (c == '=') {
                        return new Token("=", Tokens.OPERADOR_RELACIONAL, linhaInicial, colunaInicial);
                    } else if (c == '+' || c == '-' || c == '*') {
                        return new Token(String.valueOf(c), Tokens.OPERADOR_ARITMETICO, linhaInicial, colunaInicial);
                    } else if (c == '(' || c == ')' || c == ',' || c == ';') {
                        return new Token(String.valueOf(c), Tokens.SIMBOLO_ESPECIAL, linhaInicial, colunaInicial);
                    } else if (c == '.') {
                        return new Token(".", Tokens.FIM, linhaInicial, colunaInicial);
                    } else {
                        return new Token(String.valueOf(c), Tokens.DESCONHECIDO, linhaInicial, colunaInicial);
                    }
                    break;

                case Q1_IDENT:
                    if (Character.isLetterOrDigit(prox) || prox == '_') {
                        lexema.append(lerCaractere());
                    } else {
                        String texto = lexema.toString();
                        if (texto.length() > LIMITE_IDENTIFICADOR) {
                            return new Token(texto, Tokens.DESCONHECIDO, linhaInicial, colunaInicial);
                        }
                        String upper = texto.toUpperCase(Locale.ROOT);
                        if (OPERADORES_LOGICOS.contains(upper)) {
                            return new Token(texto, Tokens.OPERADOR_LOGICO, linhaInicial, colunaInicial);
                        }
                        if ("MOD".equals(upper)) {
                            return new Token(texto, Tokens.OPERADOR_ARITMETICO, linhaInicial, colunaInicial);
                        }
                        EntradaSimbolo entrada = tabela.buscarEntrada(upper);
                        if (entrada != null && entrada.getCategoria() == TabelaSimbolos.Categoria.PALAVRA_RESERVADA) {
                            entrada.incrementarOcorrencias();
                            return new Token(texto, Tokens.PALAVRA_RESERVADA, linhaInicial, colunaInicial);
                        }
                        Token novoToken = new Token(texto, Tokens.IDENTIFICADOR, linhaInicial, colunaInicial);
                        tabela.inserir(upper, novoToken);
                        return novoToken;
                    }
                    break;

                case Q2_INTEIRO:
                    if (Character.isDigit(prox)) {
                        lexema.append(lerCaractere());
                    } else if (prox == '.') {
                        lexema.append(lerCaractere());
                        estado = EstadoAFD.Q3_PONTO_REAL;
                    } else if (prox == 'e' || prox == 'E') {
                        lexema.append(lerCaractere());
                        estado = EstadoAFD.Q5_EXP_INICIO;
                    } else if (Character.isLetter(prox) || prox == '_') {
                        while (Character.isLetterOrDigit(olharCaractere()) || olharCaractere() == '_') {
                            lexema.append(lerCaractere());
                        }
                        return new Token(lexema.toString(), Tokens.DESCONHECIDO, linhaInicial, colunaInicial);
                    } else {
                        return new Token(lexema.toString(), Tokens.NUMERO_INTEIRO, linhaInicial, colunaInicial);
                    }
                    break;

                case Q3_PONTO_REAL:
                    if (Character.isDigit(prox)) {
                        lexema.append(lerCaractere());
                        estado = EstadoAFD.Q4_FRACAO_REAL;
                    } else {
                        return new Token(lexema.toString(), Tokens.DESCONHECIDO, linhaInicial, colunaInicial);
                    }
                    break;

                case Q4_FRACAO_REAL:
                    if (Character.isDigit(prox)) {
                        lexema.append(lerCaractere());
                    } else if (prox == 'e' || prox == 'E') {
                        lexema.append(lerCaractere());
                        estado = EstadoAFD.Q5_EXP_INICIO;
                    } else if (prox == '.' || Character.isLetter(prox) || prox == '_') {
                        while (Character.isLetterOrDigit(olharCaractere()) || olharCaractere() == '.' || olharCaractere() == '_') {
                            lexema.append(lerCaractere());
                        }
                        return new Token(lexema.toString(), Tokens.DESCONHECIDO, linhaInicial, colunaInicial);
                    } else {
                        return new Token(lexema.toString(), Tokens.NUMERO_REAL, linhaInicial, colunaInicial);
                    }
                    break;

                case Q5_EXP_INICIO:
                    if (prox == '+' || prox == '-') {
                        lexema.append(lerCaractere());
                        estado = EstadoAFD.Q6_EXP_SINAL;
                    } else if (Character.isDigit(prox)) {
                        lexema.append(lerCaractere());
                        estado = EstadoAFD.Q7_EXP_DIGITOS;
                    } else {
                        while (Character.isLetterOrDigit(olharCaractere())) {
                            lexema.append(lerCaractere());
                        }
                        return new Token(lexema.toString(), Tokens.DESCONHECIDO, linhaInicial, colunaInicial);
                    }
                    break;

                case Q6_EXP_SINAL:
                    if (Character.isDigit(prox)) {
                        lexema.append(lerCaractere());
                        estado = EstadoAFD.Q7_EXP_DIGITOS;
                    } else {
                        while (Character.isLetterOrDigit(olharCaractere()) || olharCaractere() == '+' || olharCaractere() == '-') {
                            lexema.append(lerCaractere());
                        }
                        return new Token(lexema.toString(), Tokens.DESCONHECIDO, linhaInicial, colunaInicial);
                    }
                    break;

                case Q7_EXP_DIGITOS:
                    if (Character.isDigit(prox)) {
                        lexema.append(lerCaractere());
                    } else if (Character.isLetter(prox) || prox == '.' || prox == '_') {
                        while (Character.isLetterOrDigit(olharCaractere()) || olharCaractere() == '.' || olharCaractere() == '_') {
                            lexema.append(lerCaractere());
                        }
                        return new Token(lexema.toString(), Tokens.DESCONHECIDO, linhaInicial, colunaInicial);
                    } else {
                        return new Token(lexema.toString(), Tokens.NUMERO_REAL, linhaInicial, colunaInicial);
                    }
                    break;

                case Q8_DOIS_PONTOS:
                    if (prox == '=') {
                        lerCaractere();
                        return new Token(":=", Tokens.ATRIBUICAO, linhaInicial, colunaInicial);
                    }
                    return new Token(":", Tokens.SIMBOLO_ESPECIAL, linhaInicial, colunaInicial);

                case Q9_MENOR:
                    if (prox == '=') {
                        lerCaractere();
                        return new Token("<=", Tokens.OPERADOR_RELACIONAL, linhaInicial, colunaInicial);
                    }
                    if (prox == '>') {
                        lerCaractere();
                        return new Token("<>", Tokens.OPERADOR_RELACIONAL, linhaInicial, colunaInicial);
                    }
                    return new Token("<", Tokens.OPERADOR_RELACIONAL, linhaInicial, colunaInicial);

                case Q10_MAIOR:
                    if (prox == '=') {
                        lerCaractere();
                        return new Token(">=", Tokens.OPERADOR_RELACIONAL, linhaInicial, colunaInicial);
                    }
                    return new Token(">", Tokens.OPERADOR_RELACIONAL, linhaInicial, colunaInicial);

                case Q11_BARRA:
                    if (prox == '*') {
                        lerCaractere();
                        estado = EstadoAFD.Q12_COMENTARIO;
                    } else {
                        return new Token("/", Tokens.OPERADOR_ARITMETICO, linhaInicial, colunaInicial);
                    }
                    break;

                case Q12_COMENTARIO:
                    if (prox == '\0') {
                        return new Token("/*", Tokens.DESCONHECIDO, linhaInicial, colunaInicial);
                    }
                    if (lerCaractere() == '*') {
                        estado = EstadoAFD.Q13_COMENTARIO_ASTERISCO;
                    }
                    break;

                case Q13_COMENTARIO_ASTERISCO:
                    if (prox == '\0') {
                        return new Token("/*", Tokens.DESCONHECIDO, linhaInicial, colunaInicial);
                    }
                    char chCom = lerCaractere();
                    if (chCom == '/') {
                        // Comentários não fazem parte do fluxo de tokens; após fechar, a busca recomeça.
                        estado = EstadoAFD.Q0_INICIAL;
                    } else if (chCom != '*') {
                        estado = EstadoAFD.Q12_COMENTARIO;
                    }
                    break;

                case Q14_CHAR_INICIO:
                    if (prox == '\0' || prox == '\n' || prox == '\r') {
                        return new Token(lexema.toString(), Tokens.DESCONHECIDO, linhaInicial, colunaInicial);
                    }
                    char chChar = lerCaractere();
                    lexema.append(chChar);
                    if (chChar == '\'') {
                        // Um literal char precisa conter exatamente um caractere.
                        return new Token(lexema.toString(), Tokens.DESCONHECIDO, linhaInicial, colunaInicial);
                    }
                    estado = EstadoAFD.Q15_CHAR_CONTEUDO;
                    break;

                case Q15_CHAR_CONTEUDO:
                    if (prox == '\'') {
                        lexema.append(lerCaractere());
                        return new Token(lexema.toString(), Tokens.CONSTANTE_CHAR, linhaInicial, colunaInicial);
                    }
                    if (prox == '\0' || prox == '\n' || prox == '\r') {
                        return new Token(lexema.toString(), Tokens.DESCONHECIDO, linhaInicial, colunaInicial);
                    }
                    // Consome o literal inválido inteiro para evitar erros adicionais sobre seus caracteres internos.
                    while (olharCaractere() != '\0' && olharCaractere() != '\n' && olharCaractere() != '\r') {
                        char extra = lerCaractere();
                        lexema.append(extra);
                        if (extra == '\'') break;
                    }
                    return new Token(lexema.toString(), Tokens.DESCONHECIDO, linhaInicial, colunaInicial);

                case Q16_STRING:
                    if (prox == '\0' || prox == '\n' || prox == '\r') {
                        return new Token(lexema.toString(), Tokens.DESCONHECIDO, linhaInicial, colunaInicial);
                    }
                    char chStr = lerCaractere();
                    lexema.append(chStr);
                    if (chStr == '"') {
                        return new Token(lexema.toString(), Tokens.CONSTANTE_STRING, linhaInicial, colunaInicial);
                    }
                    break;
            }
        }
    }

    /**
     * Devolve o próximo elemento do fluxo sintático, representando o fim da
     * entrada por um token explícito. É útil para parsers que precisam de um
     * marcador de término em vez de tratar {@code null}.
     *
     * @return próximo token ou token {@code EOF} com lexema {@code "$"}
     */
    public Token proximo() {
        Token t = proximoToken();
        return t != null ? t : new Token("$", Tokens.EOF, linha, coluna);
    }

    /**
     * Percorre o restante da fonte até o fim e acumula os tokens reconhecidos.
     * O marcador de fim não é incluído; lexemas desconhecidos permanecem na
     * lista para que o chamador possa exibi-los ou classificá-los como erros.
     *
     * @return tokens encontrados na ordem em que aparecem no código
     */
    public List<Token> analisarTudo() {
        List<Token> tokens = new ArrayList<>();
        Token t;
        while ((t = proximoToken()) != null) {
            tokens.add(t);
        }
        return tokens;
    }
}