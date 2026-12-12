package lpe.execucao;

import lpe.erro.ErroLPE;
import lpe.semantico.Simbolo;
import lpe.semantico.Tipo;
import lpe.sintatico.Ast.*;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * FASE 4 — EXECUÇÃO (interpretador de árvore / tree-walking).
 *
 * Percorre a AST já validada:
 *  - comandos ({@link #executar(Cmd)}) alteram a memória ou fazem E/S;
 *  - expressões ({@link #avaliar(Expr)}) são avaliadas de baixo para cima
 *    (primeiro os filhos, depois o operador).
 *
 * A memória começa com TODAS as variáveis conhecidas pela semântica, mas sem
 * valor (⊥ = null). O valor só aparece quando o VAR/LEIA/&lt;- é executado (seção 6, D19).
 */
public class Interpretador {

    private static final Pattern INTEIRO = Pattern.compile("-?\\d+");
    private static final Pattern REAL = Pattern.compile("-?\\d+(\\.\\d+)?");
    private static final Pattern LOGICO = Pattern.compile("(?i)verdadeiro|falso");

    private final Map<String, Simbolo> simbolos;
    /** Memória: nome (minúsculo) → valor. null = declarada, ainda sem valor (⊥). */
    private final Map<String, Valor> memoria = new HashMap<>();
    private final BufferedReader entrada;
    private final PrintStream saida;
    /** Se true, repete na saída cada valor lido (útil quando a entrada vem de um arquivo). */
    private final boolean eco;

    public Interpretador(Map<String, Simbolo> simbolos, BufferedReader entrada, PrintStream saida, boolean eco) {
        this.simbolos = simbolos;
        this.entrada = entrada;
        this.saida = saida;
        this.eco = eco;
        for (String nome : simbolos.keySet()) memoria.put(nome, null);
    }

    public void executar(Programa programa) {
        executarBloco(programa.corpo());
        saida.flush();
    }

    private void executarBloco(List<Cmd> bloco) {
        for (Cmd c : bloco) executar(c);
    }

    private static ErroLPE erro(int linha, int coluna, String msg) {
        return new ErroLPE(ErroLPE.Fase.EXECUCAO, linha, coluna, msg);
    }

    // ------------------------------------------------------------ comandos

    private void executar(Cmd cmd) {
        switch (cmd) {
            case Declaracao d -> guardar(d.nome(), avaliar(d.inicial())); // dentro de laço age como atribuição (D15)
            case Atribuicao a -> guardar(a.nome(), avaliar(a.expr()));
            case Escreva e -> saida.println(avaliar(e.expr()).formatar());
            case Leia l -> guardar(l.nome(), ler(l));
            case Se s -> executarBloco(condicao(s.cond()) ? s.entao() : s.senao());
            case Enquanto w -> {
                while (condicao(w.cond())) executarBloco(w.corpo()); // condição testada antes de cada volta
            }
        }
    }

    private boolean condicao(Expr cond) {
        return avaliar(cond).comoLogico();
    }

    private void guardar(String nome, Valor v) {
        String chave = nome.toLowerCase();
        memoria.put(chave, v.convertidoPara(simbolos.get(chave).tipo()));
    }

    /** LEIA: lê uma linha e valida contra o tipo da variável (seção 8, D18). */
    private Valor ler(Leia l) {
        Simbolo s = simbolos.get(l.nome().toLowerCase());
        saida.flush(); // o prompt do ESCREVA anterior precisa aparecer antes de esperar o usuário
        String bruto;
        try {
            bruto = entrada.readLine();
        } catch (IOException e) {
            bruto = null;
        }
        if (bruto == null) {
            throw erro(l.linha(), l.coluna(), "LEIA " + s.nome() + ": não há mais valores na entrada (fim da entrada).");
        }
        if (bruto.endsWith("\r")) bruto = bruto.substring(0, bruto.length() - 1);
        if (eco) saida.println(bruto);

        String v = bruto.strip();
        Valor lido = switch (s.tipo()) {
            case INTEIRO -> {
                if (!INTEIRO.matcher(v).matches()) yield null;
                try { yield Valor.inteiro(Long.parseLong(v)); } catch (NumberFormatException e) { yield null; }
            }
            case REAL -> REAL.matcher(v).matches() ? Valor.real(Double.parseDouble(v)) : null;
            case LOGICO -> LOGICO.matcher(v).matches() ? Valor.logico(v.equalsIgnoreCase("verdadeiro")) : null;
            case TEXTO -> Valor.texto(bruto);
        };
        if (lido == null) {
            throw erro(l.linha(), l.coluna(), "entrada incompatível: “" + bruto + "” não é um valor " + s.tipo()
                    + " válido para " + s.nome() + ".");
        }
        return lido;
    }

    // ------------------------------------------------------------ expressões

    private Valor avaliar(Expr e) {
        return switch (e) {
            case LitInteiro x -> Valor.inteiro(x.valor());
            case LitReal x -> Valor.real(x.valor());
            case LitTexto x -> Valor.texto(x.valor());
            case LitLogico x -> Valor.logico(x.valor());
            case Variavel v -> {
                Valor val = memoria.get(v.nome().toLowerCase());
                if (val == null) {
                    throw erro(v.linha(), v.coluna(), "a variável “" + v.nome()
                            + "” ainda não recebeu valor (a declaração dela não foi executada).");
                }
                yield val;
            }
            case Unaria u -> {
                Valor a = avaliar(u.operando());
                if (u.op() == lpe.lexico.TipoToken.NAO) yield Valor.logico(!a.comoLogico());
                if (a.tipo() == Tipo.INTEIRO) {
                    try { yield Valor.inteiro(Math.negateExact(a.comoLong())); }
                    catch (ArithmeticException ex) { throw estouro(u.linha(), u.coluna()); }
                }
                yield Valor.real(-a.comoDouble());
            }
            case Binaria b -> binaria(b, avaliar(b.esq()), avaliar(b.dir())); // os dois lados, sem curto-circuito (D21)
        };
    }

    private Valor binaria(Binaria b, Valor a, Valor c) {
        boolean ambosInteiros = a.tipo() == Tipo.INTEIRO && c.tipo() == Tipo.INTEIRO;
        try {
            return switch (b.op()) {
                case MAIS -> ambosInteiros ? Valor.inteiro(Math.addExact(a.comoLong(), c.comoLong()))
                                           : real(a.comoDouble() + c.comoDouble(), b);
                case MENOS -> ambosInteiros ? Valor.inteiro(Math.subtractExact(a.comoLong(), c.comoLong()))
                                            : real(a.comoDouble() - c.comoDouble(), b);
                case VEZES -> ambosInteiros ? Valor.inteiro(Math.multiplyExact(a.comoLong(), c.comoLong()))
                                            : real(a.comoDouble() * c.comoDouble(), b);
                case DIVIDE -> {
                    if (c.comoDouble() == 0.0) {
                        throw erro(b.linha(), b.coluna(), "divisão por zero em " + a.literal() + " / " + c.literal() + ".");
                    }
                    yield real(a.comoDouble() / c.comoDouble(), b); // toda divisão produz real (D16)
                }
                case MENOR -> Valor.logico(comparar(a, c) < 0);
                case MAIOR -> Valor.logico(comparar(a, c) > 0);
                case MENOR_IGUAL -> Valor.logico(comparar(a, c) <= 0);
                case MAIOR_IGUAL -> Valor.logico(comparar(a, c) >= 0);
                case IGUAL_IGUAL -> Valor.logico(iguais(a, c));
                case DIFERENTE -> Valor.logico(!iguais(a, c));
                case E -> Valor.logico(a.comoLogico() & c.comoLogico());
                case OU -> Valor.logico(a.comoLogico() | c.comoLogico());
                default -> throw new IllegalStateException("operador inesperado: " + b.op());
            };
        } catch (ArithmeticException ex) {
            throw estouro(b.linha(), b.coluna());
        }
    }

    private static int comparar(Valor a, Valor c) {
        if (a.tipo() == Tipo.INTEIRO && c.tipo() == Tipo.INTEIRO) return Long.compare(a.comoLong(), c.comoLong());
        return Double.compare(a.comoDouble(), c.comoDouble());
    }

    private static boolean iguais(Valor a, Valor c) {
        if (a.tipo().numerico() && c.tipo().numerico()) return comparar(a, c) == 0; // 2 == 2.0 é VERDADEIRO
        return a.dado().equals(c.dado());
    }

    private static Valor real(double r, Binaria b) {
        if (Double.isInfinite(r) || Double.isNaN(r)) {
            throw erro(b.linha(), b.coluna(), "resultado real fora do intervalo representável.");
        }
        return Valor.real(r);
    }

    private static ErroLPE estouro(int linha, int coluna) {
        return erro(linha, coluna, "estouro de inteiro: o resultado não cabe em 64 bits.");
    }
}
