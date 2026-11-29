package analisadorsintatico;

/**
 * Ação armazenada em uma célula da tabela ACTION do parser SLR(1).
 *
 * @param tipo código da operação: {@code 'S'} (shift), {@code 'R'} (reduce)
 *             ou {@code 'A'} (accept)
 * @param valor estado de destino para shift, número da produção para reduce
 *              ou valor ignorado para accept
 */
public record Acao(char tipo, int valor) {
    /**
     * Gera a notação compacta tradicional de uma ação SLR para depuração.
     *
     * @return {@code acc}, {@code sN} ou {@code rN}, conforme o tipo e o valor
     */
    @Override
    public String toString() { return tipo == 'A' ? "acc" : (tipo == 'S' ? "s" : "r") + valor; }
}