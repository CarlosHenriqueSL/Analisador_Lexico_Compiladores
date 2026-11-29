package gui;

import compilador.Compilador;

/**
 * Ponto de entrada principal da aplicação.
 * Sem argumentos: abre a interface gráfica JavaFX.
 * Com argumentos: executa a análise em modo terminal/lote.
 */
public class Main {
    /** Construtor padrão do ponto de entrada; a classe não mantém estado de instância. */
    public Main() {
    }

    /**
     * Escolhe o modo de inicialização: com argumentos, encaminha a execução ao
     * compilador de linha de comando; sem argumentos, inicia a interface JavaFX.
     *
     * @param args argumentos da linha de comando, quando houver
     * @throws Exception se a inicialização do modo escolhido falhar
     */
    public static void main(String[] args) throws Exception {
        if (args != null && args.length > 0) {
            Compilador.main(args);
            return;
        }
        AnalisadorLexicoApp.launch(AnalisadorLexicoApp.class, args);
    }
}