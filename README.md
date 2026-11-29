# Compilador Mini Pascal — Analisadores Léxico, Sintático e Semântico

Aplicação desktop desenvolvida em Java para analisar códigos-fonte escritos em uma linguagem baseada em Mini Pascal. O fluxo principal implementa a análise léxica e a análise sintática SLR(1); uma verificação semântica complementar é executada quando a estrutura do programa é válida.

O sistema identifica lexemas, classifica tokens, registra a posição de cada token no código-fonte e permite exportar resultados. O analisador sintático SLR(1) verifica a gramática Mini_Pascal; separadamente, o analisador semântico sinaliza inconsistências em declarações, tipos, atribuições, condições e chamadas.

## Funcionalidades

- Edição de código-fonte diretamente na aplicação.
- Abertura de arquivos com as extensões `.txt`, `.pas` e `.p`.
- Reconhecimento de palavras reservadas, identificadores, números, operadores e símbolos.
- Identificação da linha e da coluna inicial de cada token.
- Exibição dos tokens reconhecidos em uma tabela.
- Detecção de símbolos e lexemas desconhecidos.
- Exportação da listagem de tokens para arquivos `.txt`.
- Exemplo de código Mini Pascal carregado automaticamente ao iniciar a aplicação.
- Análise sintática SLR(1), com relato de vários erros em uma única execução.
- Análise semântica complementar, executada somente após uma análise léxica e sintática válida.
- Interface JavaFX escura, com painéis redimensionáveis e disposição vertical em janelas estreitas.

## Tecnologias utilizadas

- Java 17
- JavaFX 21.0.8
- Maven
- CSS para estilização da interface

## Requisitos

Antes de executar o projeto, certifique-se de que os seguintes programas estão instalados:

- JDK 17 ou superior;
- Maven 3.8 ou superior.

As dependências do JavaFX são baixadas automaticamente pelo Maven a partir das configurações presentes no arquivo `pom.xml`.

## Como executar

### Pela linha de comando com Maven

Na raiz do projeto, execute:

```bash
mvn javafx:run
```

A aplicação será iniciada com um exemplo integrado de código Mini Pascal. Esse comando requer o JDK 17 ou superior e o Maven.

Também é possível executar a classe principal diretamente pela IDE:

```text
gui.CompiladorApp
```

### Gerar e executar o JAR

Para compilar o projeto e gerar um JAR executável com as dependências, execute na raiz:

```bash
mvn package
```

O arquivo será criado em `executavel/CompiladorMiniPascal.jar`. Para abrir a interface gráfica:

```bash
java -jar executavel/CompiladorMiniPascal.jar
```

O JAR também aceita argumentos para analisar um arquivo no terminal. A análise completa é o modo padrão; `--lexico` executa somente a análise léxica. O segundo caminho, quando informado, recebe a saída:

```bash
java -jar executavel/CompiladorMiniPascal.jar caminho/entrada.pas [caminho/saida.txt]
java -jar executavel/CompiladorMiniPascal.jar --lexico caminho/entrada.pas [caminho/saida.txt]
```

Para executar o JAR, é necessário ter Java 17 ou superior instalado. O pacote é montado com as dependências JavaFX; para distribuição em outro sistema operacional, gere e valide o JAR nesse sistema, pois o JavaFX pode incluir componentes nativos específicos da plataforma.

## Como utilizar

1. Digite ou edite um código Mini Pascal no painel **Fonte**.
2. Opcionalmente, clique em **Abrir arquivo** para carregar um arquivo `.txt`, `.pas` ou `.p`.
3. Use **Análise Léxica** para inspecionar tokens ou **Compilar (Sintático SLR)** para executar o pipeline completo.
4. Consulte a saída oficial SLR(1), os tokens, a tabela de símbolos e os diagnósticos semânticos nas abas correspondentes.
5. A análise semântica é complementar: seus diagnósticos ficam separados e não alteram a saída sintática oficial (`OK` ou erros gramaticais).
6. Use as opções de exportação para salvar as saídas em arquivos `.txt`.

A tabela de resultados apresenta:

- Linha inicial do token;
- Coluna inicial do token;
- Lexema reconhecido;
- Tipo do token.

## Casos de teste

Os arquivos de exemplo e suas saídas esperadas ficam em `testes/`:

- `testes/entradas/` e `testes/saidas/`: casos de análise léxica;
- `testes/sintatico/entradas/` e `testes/sintatico/saidas/`: casos de análise sintática e semântica complementar.

Esses arquivos são referências para validação manual; o projeto não possui testes automatizados configurados no Maven. Para executar um caso pelo JAR, por exemplo:

```bash
java -jar executavel/CompiladorMiniPascal.jar --lexico testes/entradas/teste_00_exemplo_enunciado.txt
java -jar executavel/CompiladorMiniPascal.jar testes/sintatico/entradas/valido_01_minimo.txt
```

Compare a saída apresentada no terminal com o arquivo correspondente em `testes/saidas/` ou `testes/sintatico/saidas/`.

## Estrutura do projeto

```text
.
├── .gitignore
├── pom.xml
├── README.md
├── executavel
│   └── CompiladorMiniPascal.jar  # gerado por mvn package
├── src
│   ├── main
│   │   ├── java
│   │   │   ├── analisadorlexico
│   │   │   │   ├── AnalisadorLexico.java
│   │   │   │   ├── Token.java
│   │   │   │   └── Tokens.java
│   │   │   ├── analisadorsintatico
│   │   │   │   ├── Acao.java
│   │   │   │   ├── AnalisadorSintatico.java
│   │   │   │   ├── AutomatoLR0.java
│   │   │   │   ├── ErroSintatico.java
│   │   │   │   └── TabelaSLR.java
│   │   │   ├── compilador
│   │   │   │   ├── dto
│   │   │   │   │   ├── DadosInspecaoSLR.java
│   │   │   │   │   ├── ItemErroDTO.java
│   │   │   │   │   ├── ItemSimboloDTO.java
│   │   │   │   │   ├── ItemTokenDTO.java
│   │   │   │   │   ├── ResultadoCompilacao.java
│   │   │   │   │   ├── ResultadoLexico.java
│   │   │   │   │   └── ResultadoSintatico.java
│   │   │   │   └── Compilador.java
│   │   │   ├── gramatica
│   │   │   │   ├── ConjuntosFirstFollow.java
│   │   │   │   ├── GramaticaMiniPascal.java
│   │   │   │   └── Producao.java
│   │   │   ├── gui
│   │   │   │   ├── componentes
│   │   │   │   ├── CompiladorApp.java
│   │   │   │   ├── CompiladorController.java
│   │   │   │   └── Main.java
│   │   │   ├── tabelasimbolos
│   │   │   │   └── TabelaSimbolos.java
│   │   │   └── util
│   │   │       └── GerenciadorArquivos.java
│   │   └── resources
│   │       ├── app.css
│   │       └── fxml
│   │           ├── code_editor.fxml
│   │           └── compiler_view.fxml
└── testes
    ├── entradas
    ├── saidas
    └── sintatico
```

## Tipos de tokens reconhecidos

O analisador léxico reconhece os seguintes tipos:

- **Palavra reservada**
- **Identificador**
- **Número inteiro**
- **Número real**
- **Operador aritmético**
- **Operador relacional**
- **Operador lógico**
- **Símbolo especial**
- **Atribuição**
- **Fim**
- **Constante string**
- **Constante char**
- **Desconhecido**

### Palavras reservadas

A tabela de símbolos é inicializada com palavras reservadas da linguagem, incluindo:

```text
ABSOLUTE, ARRAY, BEGIN, CASE, CHAR, CONST, DIV, DO, DOWNTO,
ELSE, END, EXTERNAL, FILE, FOR, FORWARD, FUNC, FUNCTION, GOTO,
IF, IMPLEMENTATION, INTEGER, INTERFACE, INTERRUPT, LABEL, MAIN,
NIL, NIT, OF, PACKED, PROC, PROGRAM, REAL, RECORD, REPEAT, SET,
SHL, SHR, STRING, THEN, TO, TYPE, UNIT, UNTIL, USES, VAR, WHILE,
WITH, XOR
```

A comparação das palavras reservadas não diferencia letras maiúsculas de minúsculas. O lexema original, entretanto, é preservado na saída.

Os operadores lógicos `AND`, `OR` e `NOT` são reconhecidos como operadores lógicos, enquanto `MOD` é reconhecido como operador aritmético.

Os identificadores podem conter letras, dígitos e `_`, desde que comecem com uma letra.

## Regras de análise

- Espaços, tabulações e quebras de linha são ignorados.
- Comentários de bloco no formato `/* ... */` são ignorados.
- Comentários não finalizados são classificados como desconhecidos.
- Strings devem ser delimitadas por aspas duplas (`"`).
- Caracteres devem ser delimitados por aspas simples (`'`) e conter exatamente um caractere.
- Números reais podem utilizar casas decimais e expoente, como:
  - `3.14`
  - `24.40e-04`
  - `1.5E+2`
- A atribuição é representada pelo operador `:=`.
- O ponto (`.`) é reconhecido como marcador de fim.
- Cada token armazena sua linha e sua coluna inicial.
- Símbolos ou lexemas malformados são classificados como `Desconhecido`, permitindo que a análise continue.

## Recuperação de erros

O analisador utiliza uma estratégia de recuperação de erros conhecida como **Panic Mode**.

Quando encontra um símbolo desconhecido ou um lexema malformado, o analisador:

1. Classifica o trecho como `Desconhecido`;
2. Retorna o token encontrado;
3. Continua a leitura do código-fonte a partir da próxima posição possível.

Dessa forma, vários problemas léxicos podem ser identificados em uma única execução.

## Análise sintática

O pacote `analisadorsintatico` implementa um analisador sintático ascendente (shift-reduce) baseado em uma tabela **SLR(1)**. Ele consome os tokens do analisador léxico, um por vez, e devolve uma lista de erros. Uma lista vazia indica que o programa está sintaticamente correto.

### Etapas do processamento

1. A gramática (`GramaticaMiniPascal`) define as produções. A produção de número 0 é a produção aumentada `S' -> PROG`.
2. O autômato LR(0) (`AutomatoLR0`) é construído a partir da gramática. Cada estado é um conjunto de itens, isto é, regras com um ponto (`•`) que marca até onde o lado direito já foi lido.
3. Os conjuntos FIRST e FOLLOW são calculados (`ConjuntosFirstFollow`).
4. A tabela SLR(1) (`TabelaSLR`) combina o autômato e o FOLLOW nas tabelas ACTION e GOTO.
5. O analisador (`AnalisadorSintatico`) executa o algoritmo shift-reduce com uma pilha de estados e uma pilha paralela de símbolos.

### Classes

- `Acao`: célula da tabela ACTION, escrita como `s5` (shift para o estado 5), `r12` (reduzir pela regra 12) ou `acc` (aceitar).
- `AutomatoLR0`: constrói os estados e as transições usando fecho e `irPara`.
- `TabelaSLR`: monta ACTION e GOTO e registra os conflitos resolvidos.
- `AnalisadorSintatico`: executa o shift-reduce, converte tokens em terminais e trata os erros.
- `ErroSintatico`: registro imutável de um erro, com tipo, linha, coluna e mensagem.

### Construção da tabela

Para cada estado `i` do autômato:

- Item `A -> α • a β` e transição `i --a--> j` (a é terminal): `ACTION[i][a] = shift j`.
- Item completo `A -> α •` (A diferente de `S'`): `ACTION[i][a] = reduce A -> α`, para todo `a` em FOLLOW(A).
- Item `S' -> PROG •`: `ACTION[i][$] = accept`.
- Transição `i --B--> j` com B não-terminal: `GOTO[i][B] = j`.

Os conflitos são resolvidos da seguinte forma e ficam registrados em `TabelaSLR.conflitos()`:

- **shift/reduce:** vence o shift, o que liga o `else` ao `if` mais próximo;
- **reduce/reduce:** vence a regra de menor número.

### Conversão de tokens em terminais

- Identificadores viram `ident`.
- Números inteiros e reais viram `num`.
- As palavras `integer`, `real`, `char` e `string` viram `tipo`.
- As demais palavras reservadas, operadores e símbolos viram o próprio lexema, em minúsculas.
- O fim do arquivo (EOF) vira o terminal de fim de entrada `$`.

O ponto final (`.`) é um terminal da gramática que encerra o programa. Lexemas sem terminal correspondente na gramática resultam em erro sintático.

### Recuperação de erros sintáticos

Para encontrar vários erros em uma única execução, o analisador usa três mecanismos:

1. **Reparo do `;`:** se inserir um `;` imaginário antes do token atual permite que a análise prossiga (testado em uma cópia da pilha), o erro é reportado como falta de `;` e nenhum token é descartado.
2. **Modo pânico:** desempilha até um estado que aceite o símbolo `error` (regras de erro da gramática), empilha `error` e descarta tokens até encontrar um que a tabela aceite. Os sincronizadores são `;` e `end`, e blocos `begin..end` aninhados no trecho descartado são ignorados por inteiro.
3. **Garantia de término:** se o erro se repete na mesma posição, sem progresso, o token é descartado. A análise sempre termina.

Para evitar erros em cascata, não é registrado erro sintático logo depois de um erro léxico, e qualquer código após o `.` final gera um único erro e encerra a análise. Os tokens `Desconhecido` do analisador léxico são convertidos em erros léxicos e descartados.

### Tipos de erro

- `ERRO_LEXICO`: símbolo desconhecido, string ou comentário não fechado, char inválido ou número malformado.
- `TOKEN_INESPERADO`: token que o estado atual não sabe tratar.
- `FALTA_PONTO_VIRGULA`: ponto e vírgula ausente, com a posição logo após o token anterior.
- `FALTA_PONTO_FINAL`: programa terminou sem o `.` final.
- `BEGIN_END_DESBALANCEADO`: `begin` sem `end` correspondente, ou bloco vazio.
- `EXPRESSAO_MALFORMADA`: esperava-se o início de uma expressão.
- `FIM_DE_ARQUIVO_INESPERADO`: fim do arquivo antes da hora.
- `CODIGO_APOS_FIM_DO_PROGRAMA`: código depois do `.` que encerra o programa.

Cada erro é impresso no formato `Linha L, coluna C: [Descrição] mensagem`, e a lista final é ordenada por linha e coluna. As mensagens de "esperado ..." listam no máximo 8 terminais, seguidos de "ou outros".

### Limitações conhecidas

- **Detecção tardia típica do SLR:** reduções feitas por FOLLOW podem ocorrer antes de o erro ser percebido, então a lista de terminais esperados pode estar à frente do ponto real do erro.
- **Heurística do `;`:** em `x := a b;`, o diagnóstico pode ser falta de `;` em vez de operador ausente.
- **Uso único:** cada instância de `AnalisadorSintatico` analisa uma única entrada.

## Integração das etapas

O pacote `compilador` reúne as etapas em um único fluxo, usado pela interface gráfica. A classe `Compilador` é uma *facade*: recebe o código-fonte, executa a análise léxica e a sintática SLR(1) e devolve um `ResultadoCompilacao`. O pacote `gui` consome esse resultado: `CompiladorApp` inicia a aplicação JavaFX, `CompiladorController` conecta a interface ao `Compilador` e os componentes visuais ficam em `gui.componentes`.

### Pacote compilador.dto

Todos os DTOs são `record` imutáveis: as listas e mapas recebidos são copiados no construtor.

- `ResultadoCompilacao`: agrega `resultadoLexico` e `resultadoSintatico` de uma execução.
- `ResultadoLexico`: saída da análise léxica, com `tokens`, `errosLexicos`, `tabelaSimbolos` e `tempoExecucaoMs`.
  - `gerarTextoExportacao()`: texto para exportação em `.txt`, com um par `<lexema, token>` por linha, seguido da seção `--- ERROS LÉXICOS DETECTADOS ---` quando houver erros.
  - `listarParesPuros()`: somente os pares `<lexema, token>`, um por linha.
  - `isSucesso()`: `true` quando não há erros léxicos.
- `ResultadoSintatico`: saída da análise sintática, com `valido`, `saidaOficial`, `erros` (léxicos e sintáticos) e `tempoExecucaoMs`.
  - `sucesso(tempo)`: cria o resultado válido, cuja `saidaOficial` é exatamente `OK`.
  - `falha(erros, tempo)`: cria o resultado inválido, cuja `saidaOficial` é a listagem das mensagens de erro, uma por linha.
- `ItemTokenDTO`: linha de um token (`linha`, `lexema`, `token`). `formatarPar()` devolve `<lexema, token>`.
- `ItemErroDTO`: linha de um erro (`linha`, `tipoErro`, `tokenEncontrado`, `descricao`). `formatarMensagem()` devolve `[Linha N] Tipo: descrição`.
- `ItemSimboloDTO`: entrada da tabela de símbolos (`indice`, `lexema`, `categoria`, `token`, `linhaDeclaracao`). Palavras reservadas pré-carregadas têm `linhaDeclaracao` igual a 0.
- `DadosInspecaoSLR`: dados para a aba de inspeção do analisador SLR(1), com `producoes`, `conjuntosFirstFollow`, `linhasTabelaSLR` e `resumoMetricas`. Seus records internos são:
  - `LinhaProducaoDTO(id, ladoEsquerdo, ladoDireito)`: uma produção da gramática;
  - `LinhaFirstFollowDTO(naoTerminal, first, follow)`: os conjuntos FIRST e FOLLOW de um não-terminal;
  - `LinhaTabelaSLRDTO(estado, simbolo, tipoTabela, acao)`: uma célula da tabela ACTION ou GOTO.

### Fluxo dos dados

```text
código-fonte ──► Compilador ──► ResultadoCompilacao ──► CompiladorController ──► interface
                    │                 ├── ResultadoLexico   (tokens, erros léxicos, tabela de símbolos)
                    │                 └── ResultadoSintatico ("OK" ou lista de erros)
                    └──► DadosInspecaoSLR (aba de inspeção da tabela SLR(1))
```

## Outros detalhes

Este projeto implementa a análise léxica e a análise sintática SLR(1) previstas para o fluxo principal do compilador. Também preserva uma análise semântica complementar; ela não muda o contrato de saída da etapa sintática, que continua informando `OK` para um programa sintaticamente válido.

Geração de código não faz parte deste projeto. As regras semânticas implementadas e as limitações da linguagem devem ser consideradas ao interpretar os diagnósticos complementares.

Além disso, os comentários são aceitos somente no formato de bloco `/* ... */`.

## Informações acadêmicas

Projeto desenvolvido em Java para a disciplina de **Compiladores** do curso de **Ciência da Computação**.
