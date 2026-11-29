package analisadorsintatico;

import gramatica.GramaticaMiniPascal;
import gramatica.Producao;

import java.util.*;

/**
 * Constrói o autômato de estados LR(0) usado pela tabela SLR(1). Cada estado
 * representa um conjunto de itens de produção, e cada transição corresponde à
 * leitura de um terminal ou não-terminal da gramática.
 */
public class AutomatoLR0 {

    /**
     * Item LR(0), isto é, uma produção com a posição atual de reconhecimento.
     * O ponto começa antes do primeiro símbolo e avança à medida que a entrada
     * é reconhecida.
     *
     * @param producao produção representada pelo item
     * @param ponto índice do símbolo diante do qual o ponto está posicionado
     */
    public record Item(Producao producao, int ponto) {
        /**
         * Verifica se o ponto já ultrapassou todos os símbolos da produção.
         *
         * @return {@code true} quando todos os símbolos do lado direito foram reconhecidos
         */
        public boolean completo() { return ponto >= producao.direita().size(); }

        /**
         * Consulta o próximo símbolo esperado pela produção.
         *
         * @return símbolo após o ponto ou {@code null} se o item estiver completo
         */
        public String simboloAposPonto() { return completo() ? null : producao.direita().get(ponto); }

        /**
         * Cria o próximo item da mesma produção, movendo o ponto uma posição.
         *
         * @return novo item com o ponto avançado em um símbolo
         */
        public Item avancar() { return new Item(producao, ponto + 1); }

        /**
         * Exibe a produção com o ponto inserido na posição atual.
         *
         * @return representação textual adequada para inspeção do estado
         */
        @Override
        public String toString() {
            List<String> d = new ArrayList<>(producao.direita());
            d.add(ponto, "•");
            return producao.esquerda() + " -> " + String.join(" ", d);
        }
    }

    /** Gramática cujas produções definem os estados e as transições. */
    private final GramaticaMiniPascal g;
    /** Conjuntos de itens que formam os estados, na ordem em que foram descobertos. */
    private final List<Set<Item>> estados = new ArrayList<>();
    /** Para cada estado, mapeia cada símbolo lido ao índice do estado de destino. */
    private final List<Map<String, Integer>> transicoes = new ArrayList<>();

    /**
     * Constrói imediatamente o autômato completo a partir da gramática fornecida.
     *
     * @param g gramática aumentada que contém a produção inicial
     */
    public AutomatoLR0(GramaticaMiniPascal g) {
        this.g = g;
        construir();
    }

    /**
     * Calcula o fecho LR(0) de um conjunto de itens. Sempre que o ponto precede
     * um não-terminal, acrescenta os itens de todas as produções desse
     * não-terminal, repetindo o processo até não haver novos itens.
     *
     * @param itens conjunto inicial (núcleo) de itens
     * @return conjunto fechado de itens alcançáveis por expansões de não-terminais
     */
    private Set<Item> fecho(Set<Item> itens) {
        Set<Item> resultado = new LinkedHashSet<>(itens);
        Deque<Item> fila = new ArrayDeque<>(itens);
        while (!fila.isEmpty()) {
            String s = fila.poll().simboloAposPonto();
            if (s != null && g.ehNaoTerminal(s)) {
                for (Producao p : g.producoesDe(s)) {
                    Item novo = new Item(p, 0);
                    if (resultado.add(novo)) fila.add(novo);
                }
            }
        }
        return resultado;
    }

    /**
     * Calcula a operação LR(0) {@code GOTO}: avança o ponto nos itens que
     * esperam o símbolo informado e fecha o núcleo resultante.
     *
     * @param itens estado de origem
     * @param x símbolo da transição
     * @return conjunto de itens do estado de destino
     */
    private Set<Item> irPara(Set<Item> itens, String x) {
        Set<Item> nucleo = new LinkedHashSet<>();
        for (Item it : itens) if (x.equals(it.simboloAposPonto())) nucleo.add(it.avancar());
        return fecho(nucleo);
    }

    /**
     * Enumera todos os estados alcançáveis. O primeiro estado é o fecho da
     * produção inicial aumentada; novos estados são adicionados enquanto as
     * transições de estados já descobertos são exploradas.
     */
    private void construir() {
        Map<Set<Item>, Integer> indice = new HashMap<>();
        Set<Item> inicial = fecho(Set.of(new Item(g.getProducoes().get(0), 0)));
        estados.add(inicial);
        indice.put(inicial, 0);
        transicoes.add(new LinkedHashMap<>());

        for (int i = 0; i < estados.size(); i++) {          // a lista cresce durante o laço
            Set<String> simbolos = new LinkedHashSet<>();
            for (Item it : estados.get(i)) if (!it.completo()) simbolos.add(it.simboloAposPonto());
            for (String x : simbolos) {
                Set<Item> destino = irPara(estados.get(i), x);
                Integer j = indice.get(destino);
                if (j == null) {
                    j = estados.size();
                    estados.add(destino);
                    indice.put(destino, j);
                    transicoes.add(new LinkedHashMap<>());
                }
                transicoes.get(i).put(x, j);
            }
        }
    }

    /**
     * Informa quantos estados o autômato alcançou durante sua construção.
     *
     * @return quantidade de estados construídos
     */
    public int numEstados() { return estados.size(); }

    /**
     * Consulta os itens que compõem um estado.
     *
     * @param estado índice do estado
     * @return conjunto de itens daquele estado
     */
    public Set<Item> itens(int estado) { return estados.get(estado); }

    /**
     * Consulta as transições originadas em um estado.
     *
     * @param estado índice do estado de origem
     * @return mapa de símbolo para índice do estado de destino
     */
    public Map<String, Integer> transicoes(int estado) { return transicoes.get(estado); }
}