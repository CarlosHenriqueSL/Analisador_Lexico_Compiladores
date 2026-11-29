package gramatica;

import java.util.*;

/**
 * Calcula os conjuntos anuláveis, FIRST e FOLLOW de uma gramática.
 * Os conjuntos são obtidos por iterações de ponto fixo: as regras são
 * reaplicadas até que nenhuma delas acrescente novos símbolos. O resultado
 * fornece os lookaheads necessários para gerar as reduções da tabela SLR(1).
 */
public class ConjuntosFirstFollow {
    /** Gramática cujas produções são percorridas nos cálculos. */
    private final GramaticaMiniPascal g;
    /** Não-terminais que podem derivar a cadeia vazia. */
    private final Set<String> anulaveis = new HashSet<>();
    /** Terminais que podem iniciar cadeias derivadas de cada não-terminal. */
    private final Map<String, Set<String>> first = new HashMap<>();
    /** Terminais que podem aparecer imediatamente após cada não-terminal. */
    private final Map<String, Set<String>> follow = new HashMap<>();

    /**
     * Inicializa os conjuntos para cada não-terminal e calcula anuláveis,
     * FIRST e FOLLOW, nessa ordem, pois cada etapa depende dos resultados anteriores.
     *
     * @param g gramática a ser analisada
     */
    public ConjuntosFirstFollow(GramaticaMiniPascal g) {
        this.g = g;
        for (String nt : g.getNaoTerminais()) {
            first.put(nt, new LinkedHashSet<>());
            follow.put(nt, new LinkedHashSet<>());
        }
        calcularAnulaveis();
        calcularFirst();
        calcularFollow();
    }

    /**
     * Determina quais não-terminais podem derivar a cadeia vazia, repetindo
     * a análise das produções até que nenhum novo não-terminal seja encontrado.
     */
    private void calcularAnulaveis() {
        boolean mudou = true;
        while (mudou) {
            mudou = false;
            for (Producao p : g.getProducoes()) {
                if (!anulaveis.contains(p.esquerda()) && todosAnulaveis(p.direita(), 0)) {
                    anulaveis.add(p.esquerda());
                    mudou = true;
                }
            }
        }
    }

    /**
     * Verifica se todos os símbolos de uma subsequência são anuláveis.
     * Uma sequência sem símbolos também satisfaz a condição.
     *
     * @param seq sequência de símbolos da produção
     * @param indiceInicio primeiro índice a verificar
     * @return {@code true} se todos os símbolos restantes forem anuláveis
     */
    private boolean todosAnulaveis(List<String> seq, int indiceInicio) {
        for (int i = indiceInicio; i < seq.size(); i++) {
            if (!anulaveis.contains(seq.get(i))) {
                return false;
            }
        }
        return true;
    }

    /**
     * Calcula FIRST para cada não-terminal por propagação repetida das
     * primeiras derivações possíveis de suas produções.
     */
    private void calcularFirst() {
        boolean mudou = true;
        while (mudou) {
            mudou = false;
            for (Producao p : g.getProducoes()) {
                mudou = mudou | first.get(p.esquerda()).addAll(firstDaSequencia(p.direita(), 0));
            }
        }
    }

    /**
     * Calcula FOLLOW de cada não-terminal. Para cada ocorrência em uma produção,
     * adiciona FIRST do sufixo à direita; quando esse sufixo pode desaparecer,
     * também propaga FOLLOW do lado esquerdo. O fim da entrada inicia FOLLOW de S'.
     */
    private void calcularFollow() {
        follow.get("S'").add(GramaticaMiniPascal.FIM);
        boolean mudou = true;
        while (mudou) {
            mudou = false;
            for (Producao p : g.getProducoes()) {
                List<String> d = p.direita();
                for (int i = 0; i < d.size(); i++) {
                    if (!g.ehNaoTerminal(d.get(i))) continue;
                    mudou = mudou | follow.get(d.get(i)).addAll(firstDaSequencia(d, i + 1));
                    if (todosAnulaveis(d, i + 1)) {
                        mudou = mudou | follow.get(d.get(i)).addAll(follow.get(p.esquerda()));
                    }
                }
            }
        }
    }

    /**
     * Calcula os terminais que podem iniciar uma sequência a partir de um índice.
     * Percorre não-terminais anuláveis até encontrar um símbolo não anulável ou
     * um terminal, acumulando os FIRST encontrados.
     *
     * @param seq sequência de símbolos a examinar
     * @param indiceInicio posição inicial do sufixo
     * @return terminais que podem iniciar o sufixo
     */
    public Set<String> firstDaSequencia(List<String> seq, int indiceInicio) {
        Set<String> r = new LinkedHashSet<>();
        for (int i = indiceInicio; i < seq.size(); i++) {
            String s = seq.get(i);
            if (!g.ehNaoTerminal(s)) {
                r.add(s);
                return r;
            }
            r.addAll(first.get(s));
            if (!anulaveis.contains(s)) return r;
        }
        return r;
    }

    /**
     * Consulta o conjunto FIRST calculado.
     *
     * @param naoTerminal não-terminal a consultar
     * @return conjunto de terminais iniciais
     */
    public Set<String> first(String naoTerminal) { return first.get(naoTerminal); }

    /**
     * Consulta o conjunto FOLLOW calculado.
     *
     * @param naoTerminal não-terminal a consultar
     * @return conjunto de terminais que podem sucedê-lo
     */
    public Set<String> follow(String naoTerminal) { return follow.get(naoTerminal); }
}