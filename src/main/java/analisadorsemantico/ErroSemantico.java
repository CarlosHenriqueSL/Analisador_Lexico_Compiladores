package analisadorsemantico;

/**
 * Diagnóstico produzido quando uma construção é sintaticamente reconhecível,
 * mas viola uma regra semântica da linguagem Mini Pascal.
 *
 * @param tipo classificação do problema encontrado
 * @param linha linha do código-fonte associada ao diagnóstico
 * @param coluna coluna do código-fonte associada ao diagnóstico
 * @param mensagem explicação específica do problema
 */
public record ErroSemantico(Tipo tipo, int linha, int coluna, String mensagem) {

    /** Classes de inconsistências verificadas durante a análise semântica. */
    public enum Tipo {
        /** Uso de nome que não corresponde a variável, parâmetro ou outro símbolo declarado. */
        IDENTIFICADOR_NAO_DECLARADO("Identificador não declarado"),
        /** Nova declaração com nome já declarado formalmente no mesmo escopo. */
        DECLARACAO_DUPLICADA("Declaração duplicada"),
        /** Tentativa de atribuir valor a uma entidade que não pode receber atribuição. */
        ATRIBUICAO_INVALIDA("Atribuição inválida"),
        /** Chamada incompatível com a natureza do símbolo ou sua assinatura. */
        CHAMADA_PROCEDIMENTO_INVALIDA("Chamada de procedimento inválida"),
        /** Tipos incompatíveis em atribuições, argumentos ou comparações. */
        INCOMPATIBILIDADE_TIPOS("Incompatibilidade de tipos"),
        /** Operador aplicado a operandos cujo tipo não é permitido. */
        OPERADOR_INVALIDO("Operador inválido para o tipo"),
        /** Expressão usada como condição não produz um resultado booleano. */
        CONDICAO_NAO_RELACIONAL("Condição não relacional");

        /** Texto legível usado na apresentação do erro. */
        private final String descricao;

        /** Associa uma descrição exibível a esta categoria de erro. */
        Tipo(String descricao) {
            this.descricao = descricao;
        }

        /**
         * Obtém o nome legível da categoria.
         *
         * @return descrição curta do tipo de erro
         */
        public String getDescricao() {
            return descricao;
        }
    }

    /**
     * Formata o erro com sua posição, categoria e mensagem detalhada.
     *
     * @return diagnóstico pronto para exibição ao usuário
     */
    @Override
    public String toString() {
        return "Linha " + linha + ", coluna " + coluna + ": [Erro semântico - " + tipo.getDescricao() + "] " + mensagem;
    }
}