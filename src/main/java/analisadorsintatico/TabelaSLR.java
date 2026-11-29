package analisadorsintatico;

import gramatica.ConjuntosFirstFollow;
import gramatica.GramaticaMiniPascal;
import gramatica.Producao;

import java.util.*;

/**
 * Constrói e disponibiliza as tabelas ACTION e GOTO que orientam o parser SLR(1).
 *
 * Regras de construção, para cada estado i do autômato LR(0):
 *  - item A -> α • a β  e transição i --a--> j      => ACTION[i][a] = shift j
 *  - item A -> α •  (A diferente de S')              => ACTION[i][a] = reduce A->α, para todo a em FOLLOW(A)
 *  - item S' -> PROG •                               => ACTION[i][$] = accept
 *  - transição i --B--> j com B não-terminal         => GOTO[i][B] = j
 *
 * Conflitos: shift/reduce -> fica o SHIFT (liga o else ao if mais próximo);
 *            reduce/reduce -> fica a regra de menor número. Todos são guardados em conflitos().
 */
public class TabelaSLR {
    /** Ações de shift, reduce ou accept, indexadas por estado e terminal. */
    private final List<Map<String, Acao>> action = new ArrayList<>();
    /** Estados de destino de transições por não-terminal. */
    private final List<Map<String, Integer>> goTo = new ArrayList<>();
    /** Conflitos detectados durante a construção e a decisão aplicada em cada caso. */
    private final List<String> conflitos = new ArrayList<>();
    /** Gramática que fornece as produções usadas nas reduções. */
    private final GramaticaMiniPascal gramatica;

    /**
     * Monta uma linha de ACTION e GOTO por estado do autômato. Itens completos
     * geram reduções nos terminais de FOLLOW; itens incompletos geram shift para
     * transições por terminais; transições por não-terminais preenchem GOTO.
     *
     * @param g gramática utilizada para classificar símbolos e acessar produções
     * @param automato estados e transições LR(0) já construídos
     * @param ff conjuntos FIRST/FOLLOW calculados para a gramática
     */
    public TabelaSLR(GramaticaMiniPascal g, AutomatoLR0 automato, ConjuntosFirstFollow ff) {
        this.gramatica = g;
        for (int i = 0; i < automato.numEstados(); i++) {
            action.add(new LinkedHashMap<>());
            goTo.add(new LinkedHashMap<>());
        }
        for (int i = 0; i < automato.numEstados(); i++) {
            for (AutomatoLR0.Item item : automato.itens(i)) {
                if (!item.completo()) continue;
                Producao p = item.producao();
                if (p.numero() == 0) {
                    inserir(i, GramaticaMiniPascal.FIM, new Acao('A', 0));
                } else {
                    for (String a : ff.follow(p.esquerda())) inserir(i, a, new Acao('R', p.numero()));
                }
            }
            for (Map.Entry<String, Integer> t : automato.transicoes(i).entrySet()) {
                if (g.ehNaoTerminal(t.getKey())) goTo.get(i).put(t.getKey(), t.getValue());
                else inserir(i, t.getKey(), new Acao('S', t.getValue()));
            }
        }
    }

    /**
     * Insere uma ação para um par estado/terminal. Se já existir uma ação
     * diferente, aplica a política determinística da implementação: prefere
     * shift em conflito shift/reduce e a produção de menor número em reduce/reduce.
     * A decisão tomada também é registrada em {@link #conflitos()}.
     *
     * @param estado estado da tabela ACTION
     * @param terminal lookahead que seleciona a ação
     * @param nova ação candidata a ser armazenada
     */
    private void inserir(int estado, String terminal, Acao nova) {
        Acao atual = action.get(estado).get(terminal);
        if (atual == null || atual.equals(nova)) {
            action.get(estado).put(terminal, nova);
            return;
        }
        Acao escolhida;
        if (atual.tipo() == 'S') escolhida = atual;
        else if (nova.tipo() == 'S') escolhida = nova;
        else escolhida = atual.valor() <= nova.valor() ? atual : nova;
        action.get(estado).put(terminal, escolhida);
        conflitos.add("estado " + estado + ", terminal '" + terminal + "': " + atual + " x " + nova + " -> mantido " + escolhida);
    }

    /**
     * Recupera uma produção pelo número atribuído na gramática.
     *
     * @param numero índice/número da produção
     * @return produção correspondente
     */
    public Producao regra(int numero) { return gramatica.getProducoes().get(numero); }

    /**
     * Obtém a ação determinada pelo estado atual e pelo terminal de entrada.
     *
     * @param estado estado atual do parser
     * @param terminal símbolo de entrada/antevisão
     * @return ação correspondente ou {@code null} quando a combinação representa erro
     */
    public Acao acao(int estado, String terminal) { return action.get(estado).get(terminal); }

    /**
     * Consulta o estado de destino após uma redução a um não-terminal.
     *
     * @param estado estado que ficou no topo da pilha após a redução
     * @param naoTerminal lado esquerdo da produção reduzida
     * @return estado de destino ou {@code null} se não houver transição
     */
    public Integer irPara(int estado, String naoTerminal) { return goTo.get(estado).get(naoTerminal); }

    /**
     * Lista os terminais com ação definida no estado, utilizada para explicar
     * quais símbolos seriam válidos após um erro.
     *
     * @param estado estado a consultar
     * @return conjunto de terminais esperados
     */
    public Set<String> terminaisEsperados(int estado) { return action.get(estado).keySet(); }

    /**
     * Informa o número de estados incluídos nas tabelas de parsing.
     *
     * @return quantidade de estados representados nas tabelas
     */
    public int numEstados() { return action.size(); }

    /**
     * Devolve os conflitos encontrados ao montar ACTION e a ação escolhida.
     *
     * @return registros de conflito na ordem em que foram detectados
     */
    public List<String> conflitos() { return conflitos; }
}