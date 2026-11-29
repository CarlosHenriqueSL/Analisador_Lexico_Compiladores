package analisadorsintatico;

import analisadorlexico.AnalisadorLexico;
import analisadorlexico.Token;
import analisadorlexico.Tokens;
import analisadorsintatico.ErroSintatico.Tipo;
import gramatica.GramaticaMiniPascal;
import gramatica.Producao;

import java.util.*;

import static gramatica.GramaticaMiniPascal.ERRO;
import static gramatica.GramaticaMiniPascal.FIM;

/**
 * Analisa a estrutura de um programa Mini Pascal pelo método SLR(1), uma
 * técnica ascendente que combina ações de shift, reduce e accept. O parser
 * consulta uma tabela ACTION/GOTO, mantém pilhas de estados e símbolos e
 * solicita tokens ao analisador léxico conforme necessário. Quando encontra
 * erros, tenta reparos locais e sincronização para produzir mais de um diagnóstico.
 *
 * Funcionamento: uma pilha de estados (e outra, paralela, de símbolos). A cada passo olha-se
 * o estado do topo e o token atual na tabela ACTION:
 *   shift   -> empilha o estado e consome o token
 *   reduce  -> desempilha |lado direito| símbolos, consulta GOTO e empilha o não-terminal
 *   accept  -> programa correto
 *   (vazio) -> erro sintático
 *
 * O analisador léxico é chamado sob demanda (um token por vez), até devolver o token EOF.
 *
 * Recuperação de erros (para achar vários erros numa única passada):
 *  1) Reparo do ';': se inserir um ';' imaginário antes do token atual deixa a análise seguir
 *     (testado numa cópia da pilha), o erro é "falta ;" e a análise continua sem descartar nada.
 *  2) Modo pânico: desempilha até um estado que aceite o símbolo "error" (regras de erro da gramática),
 *     empilha "error" e descarta tokens até achar um que a tabela aceite. Sincronizadores: ";" e "end".
 *  3) Se o erro se repete na mesma posição (sem progresso), o token é descartado: a análise sempre termina.
 */
public class AnalisadorSintatico {
    /** Tabelas ACTION/GOTO geradas a partir da gramática Mini Pascal. */
    private final TabelaSLR tabela;
    /** Fonte incremental dos tokens que serão analisados. */
    private final AnalisadorLexico lexico;

    /** Pilha de estados LR; o elemento no topo determina as ações disponíveis. */
    private final Deque<Integer> estados = new ArrayDeque<>();
    /** Símbolos gramaticais empilhados em paralelo aos estados. */
    private final Deque<String> simbolos = new ArrayDeque<>();
    /** Diagnósticos léxicos e sintáticos acumulados durante a análise. */
    private final List<ErroSintatico> erros = new ArrayList<>();
    /** Tokens válidos consumidos, usados posteriormente pela verificação semântica. */
    private final List<Token> tokensValidos = new ArrayList<>();
    /** Token corrente que serve como lookahead para ACTION. */
    private Token atual;
    /** Token consumido antes do atual, usado para posicionar reparos de separador. */
    private Token anterior;
    /** Terminal sintético temporário usado quando a análise insere um {@code ;}. */
    private String virtual;
    /** Ordem do token atual; permite detectar repetição de erro sem progresso. */
    private int pos = -1;
    /** Posição na qual o diagnóstico anterior ocorreu. */
    private int posUltimoErro = -2;
    /** Indica que um token léxico inválido foi pulado antes do token corrente. */
    private boolean aposErroLexico;

    /**
     * Inicializa o parser com as tabelas da gramática e o lexer que fornece a entrada.
     *
     * @param tabela tabela de ações e transições SLR(1)
     * @param lexico analisador léxico configurado com o código-fonte
     */
    public AnalisadorSintatico(TabelaSLR tabela, AnalisadorLexico lexico) {
        this.tabela = tabela;
        this.lexico = lexico;
    }

    /**
     * Executa o algoritmo SLR(1) até aceitar a entrada ou concluir que não é
     * possível continuar. A cada passo consulta ACTION; shift consome entrada,
     * reduce aplica uma produção, e uma célula vazia inicia a recuperação de
     * erro. Os diagnósticos são ordenados pela posição no código antes de retornar.
     *
     * @return erros léxicos e sintáticos encontrados; lista vazia se a estrutura for válida
     */
    public List<ErroSintatico> analisar() {
        estados.push(0);
        avancar();
        while (true) {
            String a = virtual != null ? virtual : terminalAtual();
            Acao acao = tabela.acao(estados.peek(), a);
            if (acao == null) {
                if (!tratarErro()) break;
            } else if (acao.tipo() == 'S') {
                estados.push(acao.valor());
                simbolos.push(a);
                if (virtual != null) virtual = null;
                else avancar();
            } else if (acao.tipo() == 'R') {
                reduzir(tabela.regra(acao.valor()));
            } else {
                break;   // accept
            }
        }
        erros.sort(Comparator.comparingInt(ErroSintatico::linha).thenComparingInt(ErroSintatico::coluna));
        return erros;
    }

    /**
     * Converte a categoria e o lexema do token para a representação terminal
     * utilizada nas produções da gramática. Identificadores, números e tipos
     * são agrupados sob nomes genéricos; operadores e palavras de controle
     * mantêm sua representação textual.
     *
     * @return terminal da gramática correspondente ao token atual
     */
    private String terminalAtual() {
        String lex = atual.getLexema().toLowerCase();
        switch (atual.getTipo()) {
            case IDENTIFICADOR: return "ident";
            case NUMERO_INTEIRO:
            case NUMERO_REAL:     return "num";
            case CONSTANTE_CHAR:   return "const_char";
            case CONSTANTE_STRING: return "const_string";
            case EOF:           return FIM;
            case PALAVRA_RESERVADA:
                return (lex.equals("integer") || lex.equals("real") || lex.equals("char") || lex.equals("string"))
                        ? "tipo" : lex;
            default:            return lex;   // operadores/símbolos; o que não existe na gramática vira erro na tabela
        }
    }

    /**
     * Solicita tokens ao lexer até encontrar um token válido. Tokens
     * {@code DESCONHECIDO} geram diagnósticos léxicos e são ignorados para que
     * a análise possa prosseguir; tokens não-EOF também são guardados para a
     * análise semântica.
     */
    private void avancar() {
        anterior = atual;
        aposErroLexico = false;
        while (true) {
            Token t = lexico.proximo();
            if (t.getTipo() == Tokens.DESCONHECIDO) {
                erros.add(new ErroSintatico(Tipo.ERRO_LEXICO, t.getLinha(), t.getColuna(), mensagemLexica(t)));
                aposErroLexico = true;
                continue;
            }
            if (t.getTipo() != Tokens.EOF) {
                tokensValidos.add(t);
            }
            atual = t;
            pos++;
            return;
        }
    }

    /**
     * Escolhe uma explicação mais específica para um lexema léxico inválido,
     * usando sua forma e o limite de identificador definido pelo lexer.
     *
     * @param t token classificado como desconhecido
     * @return mensagem que descreve a provável causa do erro
     */
    private String mensagemLexica(Token t) {
        String lex = t.getLexema();
        if (!lex.isEmpty() && (Character.isLetter(lex.charAt(0)) || lex.charAt(0) == '_')
                && lex.length() > AnalisadorLexico.LIMITE_IDENTIFICADOR) {
            return "identificador excede o limite de " + AnalisadorLexico.LIMITE_IDENTIFICADOR + " caracteres: '" + lex + "'";
        }
        if (lex.startsWith("\"")) return "constante string não fechada: " + lex.stripTrailing();
        if (lex.startsWith("'")) return "constante char inválida (deve ter exatamente 1 caractere): " + lex.stripTrailing();
        if (lex.startsWith("/*")) return "comentário de bloco não fechado";
        if (!lex.isEmpty() && Character.isDigit(lex.charAt(0))) return "número malformado: '" + lex + "'";
        return "símbolo desconhecido: '" + lex + "'";
    }

    /**
     * Aplica uma redução LR: remove da pilha um estado e um símbolo por item
     * do lado direito, consulta GOTO usando o estado que ficou no topo e
     * empilha o novo estado junto ao não-terminal produzido.
     *
     * @param p produção que será reduzida
     */
    private void reduzir(Producao p) {
        for (int i = 0; i < p.direita().size(); i++) {
            estados.pop();
            simbolos.pop();
        }
        estados.push(tabela.irPara(estados.peek(), p.esquerda()));
        simbolos.push(p.esquerda());
    }

    /**
     * Classifica um erro da tabela, tenta detectar a falta de ponto e vírgula e,
     * quando necessário, inicia a recuperação em modo pânico.
     *
     * @return {@code true} se a análise pode continuar; {@code false} se deve parar
     */
    private boolean tratarErro() {
        virtual = null;
        boolean eof = atual.getTipo() == Tokens.EOF;

        if (pos == posUltimoErro) {          // mesmo ponto do erro anterior, sem progresso: descarta o token
            if (eof) return false;
            avancar();
            return recuperarEmModoPanico();
        }
        posUltimoErro = pos;

        boolean faltaPontoVirgula = !eof && simularInsercaoDePontoVirgula();
        if (!aposErroLexico) erros.add(descreverErro(eof, faltaPontoVirgula));   // evita erro em cascata de erro léxico
        if (!simbolos.isEmpty() && simbolos.peek().equals(".")) return false;    // lixo depois do '.' final
        if (faltaPontoVirgula) {
            virtual = ";";
            return true;
        }
        return recuperarEmModoPanico();
    }

    /**
     * Recupera a análise usando as produções especiais {@code error} da gramática.
     * Primeiro remove estados até encontrar um que aceite o símbolo de erro;
     * depois descarta tokens até uma posição sincronizadora válida, respeitando
     * blocos {@code begin/end} aninhados.
     *
     * @return {@code true} se foi encontrado um ponto a partir do qual continuar
     */
    private boolean recuperarEmModoPanico() {
        if (atual.getTipo() == Tokens.EOF) return false;
        // 1) desempilha até um estado que saiba empilhar "error"
        while (tabela.acao(estados.peek(), ERRO) == null || tabela.acao(estados.peek(), ERRO).tipo() != 'S') {
            if (estados.size() == 1) return false;
            estados.pop();
            simbolos.pop();
        }
        estados.push(tabela.acao(estados.peek(), ERRO).valor());
        simbolos.push(ERRO);
        // 2) descarta tokens até um que a tabela aceite (ou 'end', que ganha um ';' imaginário)
        int profundidade = 0;            // begin..end aninhados dentro do trecho descartado
        while (true) {
            String a = terminalAtual();
            if (a.equals(FIM)) return false;
            if (a.equals("begin")) profundidade++;
            else if (a.equals("end") && profundidade > 0) profundidade--;
            else if (profundidade == 0) {
                if (tabela.acao(estados.peek(), a) != null) return true;
                if (a.equals("end") && simularInsercaoDePontoVirgula()) {
                    virtual = ";";
                    return true;
                }
            }
            avancar();
        }
    }

    /**
     * Testa sem modificar o estado real do parser se a inserção de um ponto e
     * vírgula antes do token atual permitiria avançar na tabela.
     *
     * @return {@code true} quando ambos os terminais podem ser lidos na pilha simulada
     */
    private boolean simularInsercaoDePontoVirgula() {
        Deque<Integer> copia = new ArrayDeque<>(estados);
        return simularLeitura(copia, ";") && simularLeitura(copia, terminalAtual());
    }

    /**
     * Simula a leitura de um terminal em uma pilha de estados independente.
     * Executa as reduções necessárias até ocorrer um shift ou uma situação
     * inválida; o limite de passos evita simulações sem término.
     *
     * @param pilha pilha temporária, que pode ser alterada pela simulação
     * @param t terminal que se deseja testar
     * @return {@code true} se o terminal foi aceito por um shift
     */
    private boolean simularLeitura(Deque<Integer> pilha, String t) {
        for (int passo = 0; passo < 10_000; passo++) {
            Acao a = tabela.acao(pilha.peek(), t);
            if (a == null) return false;
            if (a.tipo() == 'S') {
                pilha.push(a.valor());
                return true;
            }
            if (a.tipo() != 'R') return false;
            Producao p = tabela.regra(a.valor());
            if (pilha.size() <= p.direita().size()) return false;
            for (int i = 0; i < p.direita().size(); i++) pilha.pop();
            Integer destino = tabela.irPara(pilha.peek(), p.esquerda());
            if (destino == null) return false;
            pilha.push(destino);
        }
        return false;
    }

    /**
     * Constrói a mensagem de erro mais informativa possível a partir do token
     * atual, dos símbolos esperados pela tabela e do contexto das pilhas.
     * Distingue, entre outros casos, ponto final ausente, separador ausente,
     * bloco desbalanceado e expressão malformada.
     *
     * @param eof indica se o token atual é o fim da entrada
     * @param faltaPontoVirgula indica se a simulação confirmou um {@code ;} ausente
     * @return diagnóstico localizado e classificado
     */
    private ErroSintatico descreverErro(boolean eof, boolean faltaPontoVirgula) {
        List<String> esperados = new ArrayList<>(tabela.terminaisEsperados(estados.peek()));
        esperados.remove(ERRO);
        String encontrado = eof ? "fim do arquivo" : "'" + atual.getLexema() + "'";
        int linha = atual.getLinha(), coluna = atual.getColuna();
        String a = terminalAtual();

        if (!simbolos.isEmpty() && simbolos.peek().equals(".")) {
            return new ErroSintatico(Tipo.CODIGO_APOS_FIM_DO_PROGRAMA, linha, coluna,
                    "código inesperado (" + encontrado + ") depois do '.' que encerra o programa");
        }
        if (contar("begin") > contar("end") && (eof || a.equals("."))) {   // blocos já reduzidos saem da pilha
            return new ErroSintatico(Tipo.BEGIN_END_DESBALANCEADO, linha, coluna,
                    encontrado + " alcançado com 'begin' sem o 'end' correspondente");
        }
        if (eof) {
            if (esperados.contains(".")) {
                return new ErroSintatico(Tipo.FALTA_PONTO_FINAL, linha, coluna, "esperado '.' ao final do programa");
            }
            return new ErroSintatico(Tipo.FIM_DE_ARQUIVO_INESPERADO, linha, coluna,
                    "fim do arquivo inesperado; esperado " + listar(esperados));
        }
        if (faltaPontoVirgula) {
            if (anterior != null) {      // o ';' faltou logo depois do token anterior
                linha = anterior.getLinha();
                coluna = anterior.getColuna() + anterior.getLexema().length();
            }
            return new ErroSintatico(Tipo.FALTA_PONTO_VIRGULA, linha, coluna, "esperado ';' antes de " + encontrado);
        }
        if (a.equals("end") || a.equals("begin")) {
            return new ErroSintatico(Tipo.BEGIN_END_DESBALANCEADO, linha, coluna,
                    encontrado + " inesperado (bloco vazio ou begin/end desbalanceado); esperado " + listar(esperados));
        }
        boolean inicioDeExpressao = esperados.contains("num") && esperados.contains("(");
        if (inicioDeExpressao && esperados.stream().allMatch(
                t -> t.equals("ident") || t.equals("num") || t.equals("const_char") || t.equals("const_string")
                        || t.equals("(") || t.equals("+") || t.equals("-"))) {
            return new ErroSintatico(Tipo.EXPRESSAO_MALFORMADA, linha, coluna,
                    "operando esperado (identificador, número ou '(') mas encontrado " + encontrado);
        }
        return new ErroSintatico(Tipo.TOKEN_INESPERADO, linha, coluna,
                "token " + encontrado + " inesperado; esperado " + listar(esperados));
    }

    /**
     * Conta quantas vezes um símbolo aparece na pilha de símbolos reconhecidos.
     *
     * @param simbolo símbolo gramatical a contar
     * @return quantidade de ocorrências na pilha atual
     */
    private int contar(String simbolo) {
        int n = 0;
        for (String s : simbolos) if (s.equals(simbolo)) n++;
        return n;
    }

    /**
     * Converte terminais esperados em nomes amigáveis e limita o tamanho da
     * mensagem para evitar diagnósticos excessivamente longos.
     *
     * @param terminais terminais aceitos pelo estado atual
     * @return lista formatada com até oito alternativas
     */
    private String listar(List<String> terminais) {
        if (terminais.isEmpty()) return "(nada)";
        List<String> nomes = new ArrayList<>();
        for (int i = 0; i < Math.min(8, terminais.size()); i++) nomes.add(GramaticaMiniPascal.nomeAmigavel(terminais.get(i)));
        return String.join(", ", nomes) + (terminais.size() > 8 ? " ou outros" : "");
    }

    /**
     * Expõe uma visão somente de leitura dos tokens consumidos sem erro léxico.
     *
     * @return tokens reconhecidos e disponíveis para a fase semântica
     */
    public List<Token> getTokensValidos() {
        return Collections.unmodifiableList(tokensValidos);
    }
}