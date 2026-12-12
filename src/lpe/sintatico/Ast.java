package lpe.sintatico;

import lpe.lexico.TipoToken;

import java.util.List;

/**
 * ÁRVORE SINTÁTICA ABSTRATA (AST) — a saída do parser.
 *
 * Cada construção da linguagem vira um record imutável. Comandos ({@link Cmd})
 * e expressões ({@link Expr}) são interfaces "sealed": o compilador Java sabe
 * todas as variantes, então um switch sobre elas é verificado como completo.
 *
 * Todo nó guarda linha/coluna do token que o originou, para as mensagens de erro
 * das fases seguintes (semântica e execução).
 */
public final class Ast {
    private Ast() {}

    public record Programa(List<Cmd> corpo) {}

    // ---------------- comandos ----------------

    public sealed interface Cmd permits Declaracao, Atribuicao, Escreva, Leia, Se, Enquanto {
        int linha();
        int coluna();
    }

    /** VAR [tipo] nome = inicial — {@code tipo} é null quando omitido (D6). */
    public record Declaracao(String tipo, String nome, Expr inicial, int linha, int coluna) implements Cmd {}

    /** nome <- expr */
    public record Atribuicao(String nome, Expr expr, int linha, int coluna) implements Cmd {}

    public record Escreva(Expr expr, int linha, int coluna) implements Cmd {}

    public record Leia(String nome, int linha, int coluna) implements Cmd {}

    /** SE cond ENTAO entao SENAO senao FIMSE (SENAO obrigatório). */
    public record Se(Expr cond, List<Cmd> entao, List<Cmd> senao, int linha, int coluna) implements Cmd {}

    public record Enquanto(Expr cond, List<Cmd> corpo, int linha, int coluna) implements Cmd {}

    // ---------------- expressões ----------------

    public sealed interface Expr permits LitInteiro, LitReal, LitTexto, LitLogico, Variavel, Unaria, Binaria {
        int linha();
        int coluna();
    }

    public record LitInteiro(long valor, int linha, int coluna) implements Expr {}

    public record LitReal(double valor, String lexema, int linha, int coluna) implements Expr {}

    public record LitTexto(String valor, int linha, int coluna) implements Expr {}

    public record LitLogico(boolean valor, int linha, int coluna) implements Expr {}

    public record Variavel(String nome, int linha, int coluna) implements Expr {}

    /** op ∈ { MENOS, NAO } */
    public record Unaria(TipoToken op, Expr operando, int linha, int coluna) implements Expr {}

    /** linha/coluna = posição do OPERADOR (é ali que um erro de tipo é apontado). */
    public record Binaria(TipoToken op, Expr esq, Expr dir, int linha, int coluna) implements Expr {}

    /** Texto do operador para mensagens: "+", "<=", "E", "OU"... */
    public static String simbolo(TipoToken op) {
        return op.simbolo != null ? op.simbolo : op.name();
    }
}
