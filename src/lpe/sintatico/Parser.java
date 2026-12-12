package lpe.sintatico;

import lpe.erro.ErroLPE;
import lpe.lexico.TipoToken;
import lpe.lexico.Token;
import lpe.sintatico.Ast.*;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static lpe.lexico.TipoToken.*;

/**
 * FASE 2 — ANÁLISE SINTÁTICA (descida recursiva).
 *
 * Cada regra da gramática abaixo vira um método. A pilha de chamadas do Java
 * faz o papel da pilha do autômato de pilha; o próximo token (lookahead)
 * decide qual regra seguir.
 *
 * <pre>
 * programa    → INICIO bloco FIM
 * bloco       → { comando }
 * comando     → declaracao | atribuicao | escreva | leia | se | enquanto
 * declaracao  → VAR [ tipo ] ID "=" expr
 * atribuicao  → ID "<-" expr
 * escreva     → ESCREVA expr
 * leia        → LEIA ID
 * se          → SE expr ENTAO bloco SENAO bloco FIMSE
 * enquanto    → ENQUANTO expr FACA bloco FIMENQUANTO
 * expr        → ou
 * ou          → e { OU e }
 * e           → nao { E nao }
 * nao         → NAO nao | rel
 * rel         → adit [ ("=="|"!="|"<"|">"|"<="|">=") adit ]      (não associativo, D9)
 * adit        → mult { ("+"|"-") mult }
 * mult        → unario { ("*"|"/") unario }
 * unario      → "-" unario | primario
 * primario    → INT | REAL | TEXTO | VERDADEIRO | FALSO | ID | "(" expr ")"
 * </pre>
 *
 * Quanto mais "funda" a regra, maior a precedência do operador.
 */
public class Parser {

    private static final Set<String> TIPOS = Set.of("inteiro", "real", "texto", "logico");
    /** Tokens que encerram um bloco. */
    private static final Set<TipoToken> FIM_DE_BLOCO = EnumSet.of(FIM, SENAO, FIMSE, FIMENQUANTO, EOF);
    private static final Set<TipoToken> RELACIONAIS =
            EnumSet.of(IGUAL_IGUAL, DIFERENTE, MENOR, MAIOR, MENOR_IGUAL, MAIOR_IGUAL);

    private final List<Token> tokens;
    private int i = 0;

    public Parser(List<Token> tokens) {
        this.tokens = tokens;
    }

    // ------------------------------------------------------------ utilitários

    private Token peek() { return peek(0); }

    private Token peek(int k) { return tokens.get(Math.min(i + k, tokens.size() - 1)); }

    private boolean ve(TipoToken t) { return peek().tipo() == t; }

    private Token avancar() { return tokens.get(i++); }

    private Token esperar(TipoToken t, String oQue) {
        if (ve(t)) return avancar();
        throw erro("esperado " + oQue + ", mas foi encontrado " + peek().descrever() + ".", peek());
    }

    private static ErroLPE erro(String msg, Token onde) {
        return new ErroLPE(ErroLPE.Fase.SINTATICO, onde.linha(), onde.coluna(), msg);
    }

    // ------------------------------------------------------------ estrutura

    public Programa analisarPrograma() {
        if (!ve(INICIO)) {
            throw erro("todo programa LPE deve começar com INICIO, mas começa com " + peek().descrever() + ".", peek());
        }
        avancar();
        List<Cmd> corpo = bloco();
        if (!ve(FIM)) {
            if (ve(EOF)) throw erro("o arquivo terminou sem FIM. Todo programa deve terminar com FIM.", peek());
            throw erro("esperado FIM, mas foi encontrado " + peek().descrever() + " (encerramento fora de lugar).", peek());
        }
        avancar();
        if (!ve(EOF)) { // D11
            throw erro("há conteúdo depois de FIM (" + peek().descrever()
                    + "). O programa deve ter um único bloco principal.", peek());
        }
        return new Programa(corpo);
    }

    private List<Cmd> bloco() {
        List<Cmd> lista = new ArrayList<>();
        while (!FIM_DE_BLOCO.contains(peek().tipo())) lista.add(comando());
        return lista;
    }

    private Cmd comando() {
        Token t = peek();
        return switch (t.tipo()) {
            case VAR -> declaracao();
            case ID -> {
                if (peek(1).tipo() != ATRIBUI) {
                    throw erro("depois do identificador “" + t.lexema() + "” era esperado “<-” (atribuição), mas foi encontrado "
                            + peek(1).descrever() + ".", peek(1));
                }
                yield atribuicao();
            }
            case ESCREVA -> escreva();
            case LEIA -> leia();
            case SE -> se();
            case ENQUANTO -> enquanto();
            default -> throw erro(t.descrever() + " não inicia nenhum comando válido.", t);
        };
    }

    /** VAR [tipo] ID = expr. Usa lookahead de 2 tokens para saber se há tipo (D6). */
    private Cmd declaracao() {
        Token kw = avancar(); // VAR
        String tipo = null;
        Token a = peek(), b = peek(1);
        if (a.tipo() == ID && b.tipo() == ID) {
            if (!TIPOS.contains(a.lexema().toLowerCase())) {
                throw erro("tipo desconhecido “" + a.lexema() + "”. Tipos válidos: inteiro, real, texto, logico.", a);
            }
            avancar();
            tipo = a.lexema().toLowerCase();
        } else if (a.tipo() == ID && TIPOS.contains(a.lexema().toLowerCase()) && b.tipo() == IGUAL) {
            throw erro("depois do tipo “" + a.lexema() + "” era esperado o nome da variável, mas foi encontrado “=”.", b);
        }
        Token nome = tipo != null ? peek() : a;
        if (nome.tipo().ehReservada()) {
            throw erro("“" + nome.lexema() + "” é uma palavra reservada e não pode ser usada como nome de variável.", nome);
        }
        if (tipo == null && a.tipo() == ID && b.tipo().ehReservada() && TIPOS.contains(a.lexema().toLowerCase())) {
            throw erro("“" + b.lexema() + "” é uma palavra reservada e não pode ser usada como nome de variável.", b);
        }
        Token id = esperar(ID, "um identificador");
        esperar(IGUAL, "“=”");
        Expr inicial = expr();
        return new Declaracao(tipo, id.lexema(), inicial, kw.linha(), kw.coluna());
    }

    private Cmd atribuicao() {
        Token id = avancar();
        avancar(); // <-
        return new Atribuicao(id.lexema(), expr(), id.linha(), id.coluna());
    }

    private Cmd escreva() {
        Token kw = avancar();
        return new Escreva(expr(), kw.linha(), kw.coluna());
    }

    private Cmd leia() {
        Token kw = avancar();
        Token id = esperar(ID, "um identificador");
        return new Leia(id.lexema(), kw.linha(), kw.coluna());
    }

    private Cmd se() {
        Token kw = avancar();
        Expr cond = expr();
        esperar(ENTAO, "ENTAO");
        List<Cmd> entao = bloco();
        if (!ve(SENAO)) {
            if (ve(FIMSE)) {
                throw erro("o SE da linha " + kw.linha() + " não tem SENAO. Na LPE o bloco SENAO é obrigatório.", peek());
            }
            throw erro("esperado SENAO para o SE da linha " + kw.linha() + ", mas foi encontrado " + peek().descrever() + ".", peek());
        }
        avancar();
        List<Cmd> senao = bloco();
        if (!ve(FIMSE)) {
            throw erro("esperado FIMSE para fechar o SE da linha " + kw.linha() + ", mas foi encontrado "
                    + peek().descrever() + ".", peek());
        }
        avancar();
        return new Se(cond, entao, senao, kw.linha(), kw.coluna());
    }

    private Cmd enquanto() {
        Token kw = avancar();
        Expr cond = expr();
        esperar(FACA, "FACA");
        List<Cmd> corpo = bloco();
        if (!ve(FIMENQUANTO)) {
            throw erro("esperado FIMENQUANTO para fechar o ENQUANTO da linha " + kw.linha() + ", mas foi encontrado "
                    + peek().descrever() + ".", peek());
        }
        avancar();
        return new Enquanto(cond, corpo, kw.linha(), kw.coluna());
    }

    // ------------------------------------------------------------ expressões

    private Expr expr() { return ou(); }

    private Expr ou() {
        Expr esq = e();
        while (ve(OU)) {
            Token op = avancar();
            esq = new Binaria(OU, esq, e(), op.linha(), op.coluna());
        }
        return esq;
    }

    private Expr e() {
        Expr esq = nao();
        while (ve(E)) {
            Token op = avancar();
            esq = new Binaria(E, esq, nao(), op.linha(), op.coluna());
        }
        return esq;
    }

    private Expr nao() {
        if (ve(NAO)) {
            Token op = avancar();
            return new Unaria(NAO, nao(), op.linha(), op.coluna());
        }
        return rel();
    }

    /** No máximo UM operador relacional: "a < b < c" para no segundo "<" (D9). */
    private Expr rel() {
        Expr esq = adit();
        if (RELACIONAIS.contains(peek().tipo())) {
            Token op = avancar();
            esq = new Binaria(op.tipo(), esq, adit(), op.linha(), op.coluna());
            if (RELACIONAIS.contains(peek().tipo())) {
                throw erro("operadores relacionais não podem ser encadeados (como em a < b < c); use E: a < b E b < c.", peek());
            }
        }
        return esq;
    }

    private Expr adit() {
        Expr esq = mult();
        while (ve(MAIS) || ve(MENOS)) {
            Token op = avancar();
            esq = new Binaria(op.tipo(), esq, mult(), op.linha(), op.coluna());
        }
        return esq;
    }

    private Expr mult() {
        Expr esq = unario();
        while (ve(VEZES) || ve(DIVIDE)) {
            Token op = avancar();
            esq = new Binaria(op.tipo(), esq, unario(), op.linha(), op.coluna());
        }
        return esq;
    }

    private Expr unario() {
        if (ve(MENOS)) {
            Token op = avancar();
            return new Unaria(MENOS, unario(), op.linha(), op.coluna());
        }
        return primario();
    }

    private Expr primario() {
        Token t = peek();
        switch (t.tipo()) {
            case INT -> { avancar(); return new LitInteiro(Long.parseLong(t.lexema()), t.linha(), t.coluna()); }
            case REAL -> { avancar(); return new LitReal(Double.parseDouble(t.lexema()), t.lexema(), t.linha(), t.coluna()); }
            case TEXTO -> { avancar(); return new LitTexto(t.lexema(), t.linha(), t.coluna()); }
            case VERDADEIRO, FALSO -> { avancar(); return new LitLogico(t.tipo() == VERDADEIRO, t.linha(), t.coluna()); }
            case ID -> { avancar(); return new Variavel(t.lexema(), t.linha(), t.coluna()); }
            case ABRE_PAR -> {
                avancar();
                Expr dentro = expr();
                if (!ve(FECHA_PAR)) {
                    throw erro("esperado “)” para fechar o parêntese, mas foi encontrado " + peek().descrever() + ".", peek());
                }
                avancar();
                return dentro;
            }
            default -> throw erro("esperava-se uma expressão (número, texto, variável ou “(”), mas foi encontrado "
                    + t.descrever() + ".", t);
        }
    }
}
