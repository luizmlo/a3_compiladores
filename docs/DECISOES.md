# Decisões de interpretação da especificação LPE 1.0

A especificação deixa alguns pontos em aberto ou contraditórios. Cada um está
listado abaixo com a decisão tomada e o motivo. Toda decisão é **testável**: há
um programa em `testes/` que a demonstra.

---

## Léxico

**D1. Nomes de tipo não são palavras reservadas.**
A seção 5 lista as palavras reservadas, e `inteiro`, `real`, `texto` e `logico` não estão nela.
O lexer as entrega como `ID` comum. Só o parser as reconhece como tipo, e apenas na posição
logo após `VAR` (são *palavras-chave contextuais*). O nome do tipo lógico é `logico`, sem acento.
Se aparecer `VAR algo x = ...` com `algo` fora da lista de tipos, é erro sintático
("tipo desconhecido").

**D2. Letras são apenas ASCII (`a-z`, `A-Z`).**
`média` gera erro léxico no `é`. Dentro de textos entre aspas qualquer caractere é aceito.

**D3. Maximal munch (o lexer sempre forma o token mais longo possível).**
Consequência: `x<-1` vira sempre `x`, `<-`, `1`. Portanto `SE x<-1 ENTAO` é erro sintático.
Para comparar com um negativo, escreva `x < -1`. Isso é deliberado, e o mesmo acontece em C
com `x---y`.

**D4. Número colado em letra é erro léxico.**
Em `1abc` ou `1.5E3`, o autômato passa de `INT`/`REAL` para o estado `NUML` ao ver uma letra
ou `_`. `NUML` não é final, então a sequência inteira é rejeitada como erro léxico, apontando
para o próprio número. Para `1.5E3` a mensagem diz que notação científica não é permitida
(seção 4). Sem esse estado, o lexer emitiria `REAL(1.5)` e `ID(E3)`, e o erro só apareceria
depois, no parser e na linha errada. `5.` também é erro léxico: o estado `DOT` (número seguido
de ponto, esperando um dígito) não é final. E `.5` também é erro léxico, porque `.` não tem
transição a partir do estado inicial.

**D5. Inteiros são de 64 bits (`long`).**
Um literal grande demais gera erro léxico. Estouro em uma operação gera erro de execução
(nunca dá a volta silenciosamente).

## Sintaxe

**D6. O tipo na declaração é opcional: `VAR [tipo] id = expr`.**
Os exemplos das seções 6, 10 e 12 usam `VAR idade = 20` sem tipo. Sem tipo, a variável
assume o tipo estático da expressão inicial (`20` → inteiro, `0` → inteiro, `""` → texto).
Para decidir se há tipo, o parser olha **dois** tokens à frente (lookahead 2):
- `ID ID`: o primeiro é o tipo e o segundo é o nome (`VAR real x = ...`).
- `ID "="` em que o `ID` é um nome de tipo: erro sintático. Exemplo: `VAR real = 0` dá
  "depois do tipo 'real' era esperado o nome da variável".
- `ID "="` em que o `ID` não é nome de tipo: declaração sem tipo (`VAR x = 0`).

**D7. Bug no exemplo da seção 15.**
A linha `VAR real = 0` está sem o nome `media`. Pela regra D6, ela gera **erro sintático na
própria linha 5**. Escolhemos isso em vez de aceitar uma variável chamada `real` e só falhar
mais adiante, com "`media` não declarada", porque a mensagem aponta a linha do engano de
verdade. `exemplos/` traz as duas versões: a original, que dá erro, e a corrigida.

**D8. Quebras de linha não têm significado sintático.**
A seção 3 diz que elas apenas separam elementos. A gramática não precisa de terminador de
comando, porque nenhum comando começa com um token que poderia continuar uma expressão.

**D9. Precedência completa (da maior para a menor):**

| Nível | Operadores | Associatividade |
|---|---|---|
| 1 | `( )` | — |
| 2 | `-` unário | prefixo |
| 3 | `*` `/` | esquerda |
| 4 | `+` `-` | esquerda |
| 5 | `<` `>` `<=` `>=` `==` `!=` | **não associativa** |
| 6 | `NAO` | prefixo |
| 7 | `E` | esquerda |
| 8 | `OU` | esquerda |

A especificação não define a posição do `-` unário nem do `NAO`. Colocamos o `NAO` abaixo
dos relacionais, como em Python, para que `NAO x > 5` signifique `NAO (x > 5)`.
Relacionais encadeados (`a < b < c`) geram erro sintático, porque o resultado lógico de
`a < b` nunca poderia ser comparado por ordem mesmo.

**D10. Ordem dos erros = ordem das fases.**
O programa inteiro passa pelo lexer, depois pelo parser, depois pela semântica, e só então é
executado. Um erro léxico na linha 20 é relatado antes de um erro sintático na linha 3.
Erros semânticos aparecem **antes** de qualquer saída do programa.

**D11. Nada pode vir depois de `FIM`**, exceto espaços e comentários. Se vier, é erro sintático.

## Semântica

**D12. "Declarada antes do uso" significa antes no texto.**
A verificação é estática e segue a ordem do texto, mesmo que a declaração esteja num bloco
que nunca executa (seção 6). `VAR inteiro x = x + 1` é erro: `x` ainda não foi declarado
dentro da própria inicialização.

**D13. Compatibilidade de atribuição.**
`inteiro → real` é permitido (o inteiro é promovido). `real → inteiro` é erro semântico.
Qualquer outra mistura é erro semântico. Vale igual para `VAR` e para `<-`.

**D14. Não há concatenação de texto.**
`"a" + "b"` é erro semântico (seção 7: aritmética só entre numéricos).

**D15. `VAR` dentro de `ENQUANTO`.**
Estaticamente existe uma única declaração. Cada vez que o laço passa por ela, ela age como
uma atribuição.

## Execução

**D16. `/` sempre produz real.** `4 / 2` resulta em `2.0`. Divisão por `0` ou `0.0` gera
erro de execução.

**D17. Formato de saída.** Inteiros são impressos sem casa decimal (`14`). Reais sempre têm
pelo menos uma casa decimal (`7.5`, `2.0`), para que o tipo fique visível, e **nunca** usam
notação científica. Isso significa *não* usar `Double.toString` puro, que imprime `1.0E7`.
Lógicos são impressos como `VERDADEIRO` e `FALSO`.

**D21. `E` e `OU` avaliam os dois lados (sem curto-circuito).**
A especificação não menciona curto-circuito. A diferença aparece em casos como
`FALSO E (1/0 > 0)`: sem curto-circuito, isso gera erro de divisão por zero.

**D18. `LEIA`.** A entrada é lida linha a linha, sem espaços nas pontas.
- `inteiro`: aceita apenas inteiros, opcionalmente com sinal (`-5`). `7.5` gera erro de execução.
- `real`: aceita inteiros ou reais com sinal, no formato da seção 4.
- `texto`: aceita a linha inteira, como está (inclusive os espaços nas pontas).
- `logico`: aceita `verdadeiro` ou `falso`, sem diferenciar maiúsculas e minúsculas.
- Fim da entrada (EOF) gera erro de execução.

**D19. Variável declarada mas sem valor.** Se for usada antes de o `VAR` ser executado
(ex.: declarada num `SENAO` que não rodou), gera erro de execução (seção 6). `LEIA` e `<-`
nessa variável são permitidos, porque dão valor a ela.

**D20. Códigos de saída do processo.** `0` = ok, `1` = erro de uso/arquivo,
`2` = léxico, `3` = sintático, `4` = semântico, `5` = execução. Os testes automáticos usam
esses códigos.
