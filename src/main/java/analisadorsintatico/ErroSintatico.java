package analisadorsintatico;

/**
 * Diagnóstico de um problema encontrado ao reconhecer a estrutura gramatical
 * do programa ou ao consumir um token inválido.
 *
 * @param tipo classificação do erro sintático ou léxico reportado pelo parser
 * @param linha linha do token ou posição em que a construção era esperada
 * @param coluna coluna associada ao diagnóstico
 * @param mensagem explicação detalhada do erro
 */
public record ErroSintatico(Tipo tipo, int linha, int coluna, String mensagem) {
    /** Categorias de erros que o parser consegue distinguir para a interface. */
    public enum Tipo {
        /** Lexema não reconhecido pelo analisador léxico. */
        ERRO_LEXICO("Erro léxico"),
        /** Token incompatível com as alternativas da gramática naquele ponto. */
        TOKEN_INESPERADO("Token inesperado"),
        /** Separador obrigatório entre comandos ou declarações não foi encontrado. */
        FALTA_PONTO_VIRGULA("Ponto e vírgula ausente"),
        /** Terminador {@code .} do programa não foi encontrado. */
        FALTA_PONTO_FINAL("Ponto final ausente"),
        /** Estrutura de blocos não possui pares correspondentes de {@code begin/end}. */
        BEGIN_END_DESBALANCEADO("begin/end desbalanceado"),
        /** Parser esperava um fator válido, mas encontrou outro token. */
        EXPRESSAO_MALFORMADA("Expressão malformada"),
        /** Entrada terminou antes de a gramática permitir a aceitação. */
        FIM_DE_ARQUIVO_INESPERADO("Fim de arquivo inesperado"),
        /** Há conteúdo depois do ponto que encerra o programa. */
        CODIGO_APOS_FIM_DO_PROGRAMA("Código após o fim do programa");

        /** Rótulo legível da categoria para relatórios. */
        private final String descricao;

        /** Cria uma categoria com o texto usado em mensagens. */
        Tipo(String descricao) { this.descricao = descricao; }

        /**
         * Obtém o texto associado à categoria para formatar um diagnóstico.
         *
         * @return descrição legível desta categoria de erro
         */
        public String getDescricao() { return descricao; }
    }

    /**
     * Formata o diagnóstico incluindo sua localização e categoria.
     *
     * @return mensagem pronta para exibição
     */
    @Override
    public String toString() {
        return "Linha " + linha + ", coluna " + coluna + ": [" + tipo.getDescricao() + "] " + mensagem;
    }
}
