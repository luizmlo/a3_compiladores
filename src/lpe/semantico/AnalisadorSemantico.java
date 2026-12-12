package lpe.semantico;

import lpe.erro.ErroLPE;
import lpe.lexico.TipoToken;
import lpe.sintatico.Ast;
import lpe.sintatico.Ast.*;

import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * FASE 3 — ANÁLISE SEMÂNTICA.
 *
 * A gramática não sabe se uma variável existe nem se {@code "a" * 2} faz sentido.
 * Este passo percorre a AST UMA vez, na ordem do texto, e:
 *
 *  1. monta a TABELA DE SÍMBOLOS (escopo único e global — seção 6);
 *  2. calcula o TIPO de cada expressão, de baixo para cima;
 *  3. rejeita uso antes da declaração, declaração duplicada e tipos incompatíveis.
 *
 * Nada é executado aqui: se houver erro semântico, o programa não produz
 * nenhuma saída (D10).
 */
public class AnalisadorSemantico {

    /** Chave = nome em minúsculas (identificadores não diferenciam maiúsculas). */
    private final Map<String, Simbolo> tabela = new LinkedHashMap<>();
    /** Tipo calculado de cada nó de expressão (usado pela opção --ast). */
    private final Map<Expr, Tipo> tipos = new IdentityHashMap<>();

    public Map<String, Simbolo> verificar(Programa programa) {
        for (Cmd c : programa.corpo()) comando(c);
        return tabela;
    }

    public Map<Expr, Tipo> tiposDasExpressoes() { return tipos; }

    private static ErroLPE erro(int linha, int coluna, String msg) {
        return new ErroLPE(ErroLPE.Fase.SEMANTICO, linha, coluna, msg);
    }

    // ------------------------------------------------------------ comandos

    private void comando(Cmd cmd) {
        switch (cmd) {
            case Declaracao d -> {
                String chave = d.nome().toLowerCase();
                Simbolo antigo = tabela.get(chave);
                if (antigo != null) {
                    throw erro(d.linha(), d.coluna(), "a variável “" + d.nome() + "” já foi declarada na linha "
                            + antigo.linha() + ".");
                }
                // a expressão é tipada ANTES de inserir o nome: "VAR x = x + 1" é erro (D12)
                Tipo daExpr = tipo(d.inicial());
                Tipo tipo;
                if (d.tipo() == null) {
                    tipo = daExpr; // inferência (D6)
                } else {
                    tipo = Tipo.porNome(d.tipo());
                    if (!tipo.aceita(daExpr)) {
                        throw erro(d.linha(), d.coluna(), "“" + d.nome() + "” é " + tipo + ", mas a expressão inicial é "
                                + daExpr + ".");
                    }
                }
                tabela.put(chave, new Simbolo(d.nome(), tipo, d.linha(), d.tipo() == null));
            }
            case Atribuicao a -> {
                Simbolo s = tabela.get(a.nome().toLowerCase());
                if (s == null) {
                    throw erro(a.linha(), a.coluna(), "atribuição à variável “" + a.nome() + "”, que não foi declarada.");
                }
                Tipo t = tipo(a.expr());
                if (!s.tipo().aceita(t)) {
                    throw erro(a.linha(), a.coluna(), "não é possível atribuir um valor " + t + " a “" + a.nome()
                            + "” (" + s.tipo() + ").");
                }
            }
            case Escreva e -> tipo(e.expr()); // ESCREVA aceita qualquer tipo
            case Leia l -> {
                if (!tabela.containsKey(l.nome().toLowerCase())) {
                    throw erro(l.linha(), l.coluna(), "LEIA usa a variável “" + l.nome() + "”, que não foi declarada.");
                }
            }
            case Se s -> {
                condicao(s.cond(), "SE", s.linha(), s.coluna());
                s.entao().forEach(this::comando);
                s.senao().forEach(this::comando);
            }
            case Enquanto w -> {
                condicao(w.cond(), "ENQUANTO", w.linha(), w.coluna());
                w.corpo().forEach(this::comando);
            }
        }
    }

    private void condicao(Expr cond, String estrutura, int linha, int coluna) {
        Tipo t = tipo(cond);
        if (t != Tipo.LOGICO) {
            throw erro(linha, coluna, "a condição do " + estrutura + " deve ser lógica, mas é " + t + ".");
        }
    }

    // ------------------------------------------------------------ expressões

    private Tipo tipo(Expr e) {
        Tipo t = calcular(e);
        tipos.put(e, t);
        return t;
    }

    private Tipo calcular(Expr e) {
        return switch (e) {
            case LitInteiro x -> Tipo.INTEIRO;
            case LitReal x -> Tipo.REAL;
            case LitTexto x -> Tipo.TEXTO;
            case LitLogico x -> Tipo.LOGICO;
            case Variavel v -> {
                Simbolo s = tabela.get(v.nome().toLowerCase());
                if (s == null) {
                    throw erro(v.linha(), v.coluna(), "a variável “" + v.nome() + "” é usada antes de ser declarada.");
                }
                yield s.tipo();
            }
            case Unaria u -> {
                Tipo a = tipo(u.operando());
                if (u.op() == TipoToken.MENOS) {
                    if (!a.numerico()) throw erro(u.linha(), u.coluna(), "o menos unário exige um número, mas recebeu " + a + ".");
                    yield a;
                }
                if (a != Tipo.LOGICO) throw erro(u.linha(), u.coluna(), "NAO exige um valor lógico, mas recebeu " + a + ".");
                yield Tipo.LOGICO;
            }
            case Binaria b -> binaria(b, tipo(b.esq()), tipo(b.dir()));
        };
    }

    /** Regras de tipo da seção 7. */
    private Tipo binaria(Binaria b, Tipo a, Tipo c) {
        String op = Ast.simbolo(b.op());
        int l = b.linha(), col = b.coluna();
        return switch (b.op()) {
            case MAIS, MENOS, VEZES -> {
                if (a.numerico() && c.numerico()) yield (a == Tipo.INTEIRO && c == Tipo.INTEIRO) ? Tipo.INTEIRO : Tipo.REAL;
                throw erro(l, col, "operação aritmética “" + op + "” só é permitida entre números, mas recebeu "
                        + a + " e " + c + ".");
            }
            case DIVIDE -> {
                if (a.numerico() && c.numerico()) yield Tipo.REAL; // toda divisão produz real
                throw erro(l, col, "divisão só é permitida entre números, mas recebeu " + a + " e " + c + ".");
            }
            case MENOR, MAIOR, MENOR_IGUAL, MAIOR_IGUAL -> {
                if (a.numerico() && c.numerico()) yield Tipo.LOGICO;
                throw erro(l, col, "o operador “" + op + "” só compara números, mas recebeu " + a + " e " + c + ".");
            }
            case IGUAL_IGUAL, DIFERENTE -> {
                if (a == c || (a.numerico() && c.numerico())) yield Tipo.LOGICO;
                throw erro(l, col, "não é possível comparar " + a + " com " + c + " usando “" + op + "”.");
            }
            case E, OU -> {
                if (a == Tipo.LOGICO && c == Tipo.LOGICO) yield Tipo.LOGICO;
                throw erro(l, col, "o operador " + op + " exige valores lógicos, mas recebeu " + a + " e " + c + ".");
            }
            default -> throw new IllegalStateException("operador binário inesperado: " + b.op());
        };
    }
}
