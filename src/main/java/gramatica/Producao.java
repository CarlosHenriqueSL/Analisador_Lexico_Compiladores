package gramatica;

import java.util.List;

/**
 * Produção de uma gramática livre de contexto, representada por seu número,
 * não-terminal do lado esquerdo e sequência de símbolos do lado direito.
 *
 * @param numero identificador usado pelo parser para referenciar a regra
 * @param esquerda não-terminal que a produção define
 * @param direita símbolos que substituem o não-terminal; lista vazia representa ε
 */
public record Producao(int numero, String esquerda, List<String> direita) {

    /**
     * Exibe a produção em notação gramatical, mostrando explicitamente
     * {@code ε} quando o lado direito é vazio.
     *
     * @return representação textual numerada da produção
     */
    @Override
    public String toString() {
        return "(" + numero + ")" + esquerda + " ->" + (direita.isEmpty() ? "ε" : String.join(" ", direita));
    }
}
