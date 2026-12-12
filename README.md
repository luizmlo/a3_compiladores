# Interpretador LPE — A3 Teoria da Computação e Compiladores

Interpretador, escrito em **Java**, para a **LPE (Linguagem de Programação Educacional)**,
conforme a *Especificação da Linguagem — Versão 1.0* (enunciado da Avaliação A3).

O interpretador lê um programa `.lpe`, faz as análises **léxica**, **sintática** e **semântica**
e, se tudo estiver correto, **executa** o programa. No primeiro erro, ele para e informa
a categoria do erro, a linha e o trecho do código.

```
$ ./lpe.sh exemplos/03_enunciado_original.lpe
Erro sintático na linha 7: depois do tipo “real” era esperado o nome da variável, mas foi encontrado “=”.
    7 |   VAR real = 0
      |            ^
```

---

## 1. Requisitos

- **JDK 21** ou mais recente (`javac` e `java` no PATH). O código usa *records*,
  *sealed interfaces* e *pattern matching* no `switch`.
- Nenhuma biblioteca externa. Nenhuma ferramenta de build além do `javac`.

Verifique com:

```
java -version
javac -version
```

## 2. Como compilar

| Linux / macOS | Windows |
|---|---|
| `./build.sh` | `build.bat` |

Os `.class` são gerados em `out/`.

## 3. Como executar

| Linux / macOS | Windows |
|---|---|
| `./lpe.sh exemplos/02_media_aluno.lpe` | `lpe.bat exemplos\02_media_aluno.lpe` |

Ou diretamente: `java -cp out lpe.Main exemplos/02_media_aluno.lpe`

O comando `LEIA` lê do teclado, uma linha por valor. Para usar um arquivo de entrada:

```
./lpe.sh --eco exemplos/02_media_aluno.lpe < exemplos/02_media_aluno.entrada
```

### Opções

| Opção | O que faz |
|---|---|
| *(nenhuma)* | executa o programa |
| `--tokens` | roda só a análise léxica e lista os tokens (`linha:coluna tipo`) |
| `--ast` | roda léxica + sintática + semântica e desenha a árvore sintática com o tipo de cada expressão, mais a tabela de símbolos |
| `--eco` | repete na saída cada valor lido pelo `LEIA` (deixa a transcrição legível quando a entrada vem de arquivo) |

### Códigos de saída

| Código | Significado |
|---|---|
| 0 | programa executado sem erros |
| 1 | erro de uso (argumentos) ou arquivo não encontrado |
| 2 | **erro léxico** |
| 3 | **erro sintático** |
| 4 | **erro semântico** |
| 5 | **erro de execução** |

## 4. Testes automáticos e demonstração

```
./testar.sh        # Windows: testar.bat
```

Roda **65 programas** (`exemplos/` + `testes/`). Para cada `x.lpe`, usa `x.entrada` como
entrada (se existir) e compara a saída e o código de erro com `x.esperado`.

```
./demo.sh          # mostra cada exemplo: código, entrada e resultado (Enter avança)
./demo.sh 02 e10   # só os exemplos cujo nome contém "02" ou "e10"
```

## 5. Programas de exemplo

### Programas válidos — `exemplos/`

| Arquivo | Demonstra |
|---|---|
| `01_ola_mundo.lpe` | estrutura mínima `INICIO … FIM` |
| `02_media_aluno.lpe` | **exemplo da seção 15** (corrigido): leitura, cálculo, `SE/SENAO` |
| `03_enunciado_original.lpe` | o exemplo da seção 15 **sem correção** → erro sintático (ver D7) |
| `04_temperatura.lpe` | leitura → cálculo → resultado (Celsius → Fahrenheit) |
| `05_imc.lpe` | `SE` aninhados, divisão real |
| `06_soma_1_ate_n.lpe` | `ENQUANTO` com `SE` dentro |
| `07_fatorial.lpe` | `VAR` sem tipo (inferido), maiúsculas/minúsculas, laço |
| `08_precedencia.lpe` | precedência, `NAO`, menos unário, `//` dentro de texto |
| `09_maior_de_tres.lpe` | operador lógico `E`, `SE` aninhado |

### Um erro de cada tipo — `exemplos/erros/`

| Arquivo | Categoria |
|---|---|
| `e01_lexico_real_malformado.lpe` (`5.`) | léxico |
| `e02_lexico_texto_sem_fechamento.lpe` | léxico |
| `e03_lexico_caractere_invalido.lpe` (`%`) | léxico |
| `e04_sintatico_se_sem_senao.lpe` | sintático |
| `e05_sintatico_falta_fimenquanto.lpe` | sintático |
| `e06_sintatico_falta_fim.lpe` | sintático |
| `e07_semantico_tipos_incompativeis.lpe` (`texto * 2`) | semântico |
| `e08_semantico_uso_antes_declaracao.lpe` | semântico |
| `e09_semantico_declaracao_duplicada.lpe` | semântico |
| `e10_execucao_divisao_por_zero.lpe` | execução |
| `e11_execucao_entrada_incompativel.lpe` (`"vinte"` em inteiro) | execução |
| `e12_execucao_variavel_sem_valor.lpe` | execução |

`testes/` tem mais 44 casos-limite, um ou mais por decisão de `docs/DECISOES.md`
(nome do arquivo começa com o número da decisão: `d03_…`, `d17_…`).

## 6. Arquitetura

O interpretador é um **pipeline** de quatro fases. Cada fase processa o programa
**inteiro** antes da próxima começar, e qualquer erro interrompe tudo
(um `ErroLPE` é lançado e capturado no `Main`).

```
 texto ──▶ [ Lexer ] ──tokens──▶ [ Parser ] ──AST──▶ [ Semântico ] ──AST + tabela──▶ [ Interpretador ] ──▶ saída
            AFD                  descida             tabela de                       percorre a
                                 recursiva           símbolos + tipos                árvore
```

```
src/lpe/
├── Main.java                       linha de comando e o pipeline (método rodar)
├── Testes.java                     executor dos testes automáticos
├── erro/ErroLPE.java               erro único: fase + linha + coluna + mensagem
├── lexico/
│   ├── TipoToken.java              palavras reservadas, operadores, ID, INT, REAL, TEXTO, EOF
│   ├── Token.java                  (tipo, lexema, linha, coluna)
│   └── Lexer.java                  AFD explícito: classes de Σ, estados, função δ
├── sintatico/
│   ├── Ast.java                    nós da árvore (records)
│   ├── Parser.java                 descida recursiva; a gramática está no comentário do topo
│   └── ImpressoraAst.java          desenho da árvore (opção --ast)
├── semantico/
│   ├── Tipo.java                   inteiro, real, texto, logico + regra de atribuição
│   ├── Simbolo.java                entrada da tabela de símbolos
│   └── AnalisadorSemantico.java    declarações, uso antes da declaração, tipos
└── execucao/
    ├── Valor.java                  valor em tempo de execução + formatação
    └── Interpretador.java          execução dos comandos e avaliação das expressões
```

### Fase 1 — Léxica (`Lexer`)
Autômato finito determinístico com 16 estados (`Q0, ID, INT, DOT, REAL, STR, STRF, SL, COM,
LT, GT, EQ, BG, OP, OP2, NUML`). O alfabeto é agrupado em classes (letra, dígito, aspas, `<`…) e
a transição é a função `delta(estado, classe)`. Vale a regra do **maior lexema**: quando não
há transição, um estado final emite o token; um estado não final é erro léxico
(ex.: `DOT` em `5.`, `NUML` em `1.5E3`, `STR` em texto sem fechamento). Comentários `//` são consumidos e descartados.

### Fase 2 — Sintática (`Parser`)
Uma função por regra da gramática. A precedência sai da própria gramática:
quanto mais fundo na cadeia `ou → e → nao → rel → adit → mult → unario → primario`,
mais forte o operador.

```
programa    → INICIO bloco FIM
bloco       → { comando }
comando     → declaracao | atribuicao | escreva | leia | se | enquanto
declaracao  → VAR [ tipo ] ID "=" expr
atribuicao  → ID "<-" expr
escreva     → ESCREVA expr
leia        → LEIA ID
se          → SE expr ENTAO bloco SENAO bloco FIMSE
enquanto    → ENQUANTO expr FACA bloco FIMENQUANTO
expr        → ou
ou          → e { OU e }
e           → nao { E nao }
nao         → NAO nao | rel
rel         → adit [ ("=="|"!="|"<"|">"|"<="|">=") adit ]
adit        → mult { ("+"|"-") mult }
mult        → unario { ("*"|"/") unario }
unario      → "-" unario | primario
primario    → INT | REAL | TEXTO | VERDADEIRO | FALSO | ID | "(" expr ")"
```

### Fase 3 — Semântica (`AnalisadorSemantico`)
Percorre a árvore na ordem do texto, montando a **tabela de símbolos** (escopo global único)
e calculando o tipo de cada expressão. Detecta uso antes da declaração, declaração duplicada,
operações entre tipos incompatíveis, condição não lógica e atribuição incompatível.

### Fase 4 — Execução (`Interpretador`)
Interpretador de árvore (*tree-walking*). A memória começa com todas as variáveis
declaradas, mas **sem valor**. Detecta divisão por zero, entrada incompatível no `LEIA`,
fim da entrada, uso de variável que ainda não recebeu valor e estouro de inteiro.

## 7. Decisões de interpretação

A especificação deixa pontos em aberto (ex.: `VAR idade = 20` sem tipo, posição de `NAO`
na precedência, o `VAR real = 0` do exemplo da seção 15). Todas as decisões, com o motivo
de cada uma, estão em **[`docs/DECISOES.md`](docs/DECISOES.md)** (D1–D21), e cada uma tem
pelo menos um teste em `testes/`. Resumo das principais:

- tipo na declaração é **opcional** (`VAR x = 0` infere `inteiro`);
- `inteiro`, `real`, `texto`, `logico` não são reservadas; são reconhecidas após `VAR`;
- `NAO` fica abaixo dos relacionais: `NAO x > 5` = `NAO (x > 5)`;
- `real ← inteiro` é permitido; `inteiro ← real` é erro semântico;
- toda divisão é real e reais sempre aparecem com casa decimal (`4 / 2` → `2.0`);
- `E`/`OU` avaliam os dois lados (sem curto-circuito).
