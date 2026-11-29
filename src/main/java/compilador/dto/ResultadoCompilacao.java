package compilador.dto;

/**
 * Objeto agregador retornado pela Facade {@code Compilador} contendo os resultados
 * consolidados das etapas léxica e sintática SLR(1), além da análise semântica
 * complementar, para uma execução.
 *
 * @param resultadoLexico    Saída completa da análise léxica e tabela de símbolos.
 * @param resultadoSintatico Saída oficial da análise sintática SLR(1) ({@code "OK"} ou erros).
 * @param errosSemanticos    Diagnósticos semânticos, separados da saída sintática oficial.
 */
public record ResultadoCompilacao(
        ResultadoLexico resultadoLexico,
        ResultadoSintatico resultadoSintatico,
        java.util.List<ItemErroDTO> errosSemanticos
) {
    public ResultadoCompilacao {
        errosSemanticos = java.util.List.copyOf(errosSemanticos);
    }

    public ResultadoCompilacao(ResultadoLexico resultadoLexico, ResultadoSintatico resultadoSintatico) {
        this(resultadoLexico, resultadoSintatico, java.util.List.of());
    }
}