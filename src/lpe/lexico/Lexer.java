package lpe.lexico;

import lpe.erro.ErroLPE;

import java.util.ArrayList;
import java.util.List;

/**
 * FASE 1 — ANÁLISE LÉXICA.
 *
 * Transforma a sequência de caracteres em uma lista de tokens usando um
 * AUTÔMATO FINITO DETERMINÍSTICO (AFD) escrito de forma explícita:
 *
 *  - {@link Classe}: o alfabeto Σ agrupado em classes de caracteres;
 *  - {@link Estado}: os estados do AFD (os finais sabem que token emitir);
 *  - {@link #delta}: a função de transição δ(estado, classe) → estado.
 *
 * Regra do MAIOR LEXEMA (maximal munch): o AFD continua consumindo enquanto
 * houver transição. Quando não há, se o estado atual é final o token é
 * emitido e o caractere que "travou" é relido a partir de q0; se não é
 * final, é erro léxico.
 *
 * Estados: q0, ID, INT, DOT, REAL, STR, STRF, SL, COM, LT, GT, EQ, BG, OP, OP2, NUML.
 */
public class Lexer {

    /** Classes do alfabeto Σ. As transições são definidas sobre classes, não sobre caracteres. */
    enum Classe {
        LETRA, DIGITO, SUBLINHADO, PONTO, ASPAS, BARRA, MENOR, MAIOR, IGUAL,
        EXCLAMACAO, MENOS, OPERADOR_SIMPLES, ESPACO, QUEBRA_LINHA, FIM_ENTRADA, OUTRO;

        static Classe de(int c) {
            if (c == -1) return FIM_ENTRADA;
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')) return LETRA; // só ASCII (D2)
            if (c >= '0' && c <= '9') return DIGITO;
            return switch (c) {
                case '_' -> SUBLINHADO;
                case '.' -> PONTO;
                case '"' -> ASPAS;
                case '/' -> BARRA;
                case '<' -> MENOR;
                case '>' -> MAIOR;
                case '=' -> IGUAL;
                case '!' -> EXCLAMACAO;
                case '-' -> MENOS;
                case '+', '*', '(', ')' -> OPERADOR_SIMPLES;
                case ' ', '\t', '\r' -> ESPACO;
                case '\n' -> QUEBRA_LINHA;
                default -> OUTRO;
            };
        }
    }

    /** Estados do AFD. {@code fin} = estado de aceitação; {@code descarta} = aceita sem gerar token. */
    enum Estado {
        Q0(false), ID(true), INT(true), DOT(false), REAL(true),
        STR(false), STRF(true), SL(true), COM(true, true),
        LT(true), GT(true), EQ(true), BG(false), OP(true), OP2(true),
        NUML(false); // número colado em letra (ex.: 1abc, 1.5E3): nunca é válido

        final boolean fin;
        final boolean descarta;

        Estado(boolean fin) { this(fin, false); }
        Estado(boolean fin, boolean descarta) { this.fin = fin; this.descarta = descarta; }
    }

    /** Função de transição δ. Retorna null quando não há transição. */
    static Estado delta(Estado s, Classe k) {
        return switch (s) {
            case Q0 -> switch (k) {
                case ESPACO, QUEBRA_LINHA -> Estado.Q0;
                case LETRA -> Estado.ID;
                case DIGITO -> Estado.INT;
                case ASPAS -> Estado.STR;
                case BARRA -> Estado.SL;
                case MENOR -> Estado.LT;
                case MAIOR -> Estado.GT;
                case IGUAL -> Estado.EQ;
                case EXCLAMACAO -> Estado.BG;
                case MENOS, OPERADOR_SIMPLES -> Estado.OP;
                default -> null; // inclui '.', '_' e caracteres fora do alfabeto
            };
            case ID -> (k == Classe.LETRA || k == Classe.DIGITO || k == Classe.SUBLINHADO) ? Estado.ID : null;
            case INT -> switch (k) {
                case DIGITO -> Estado.INT;
                case PONTO -> Estado.DOT;
                case LETRA, SUBLINHADO -> Estado.NUML;
                default -> null;
            };
            case DOT -> k == Classe.DIGITO ? Estado.REAL : null;
            case REAL -> switch (k) {
                case DIGITO -> Estado.REAL;
                case LETRA, SUBLINHADO -> Estado.NUML;
                default -> null;
            };
            case NUML -> (k == Classe.LETRA || k == Classe.DIGITO || k == Classe.SUBLINHADO || k == Classe.PONTO)
                    ? Estado.NUML : null;
            case STR -> switch (k) {
                case FIM_ENTRADA, QUEBRA_LINHA -> null; // texto não atravessa linhas (seção 13)
                case ASPAS -> Estado.STRF;
                default -> Estado.STR;
            };
            case SL -> k == Classe.BARRA ? Estado.COM : null;
            case COM -> (k == Classe.QUEBRA_LINHA || k == Classe.FIM_ENTRADA) ? null : Estado.COM;
            case LT -> (k == Classe.IGUAL || k == Classe.MENOS) ? Estado.OP2 : null; // <=  <-
            case GT, EQ, BG -> k == Classe.IGUAL ? Estado.OP2 : null;               // >=  ==  !=
            default -> null; // STRF, OP, OP2: tokens completos
        };
    }

    // ------------------------------------------------------------------

    private final String fonte;
    private int pos = 0, linha = 1, coluna = 1;

    public Lexer(String fonte) {
        this.fonte = fonte;
    }

    private int atual() {
        return pos < fonte.length() ? fonte.charAt(pos) : -1;
    }

    private void consumir(int c) {
        pos++;
        if (c == '\n') { linha++; coluna = 1; } else coluna++;
    }

    public List<Token> tokenizar() {
        List<Token> tokens = new ArrayList<>();
        Estado estado = Estado.Q0;
        StringBuilder lexema = new StringBuilder();
        int iniLinha = 1, iniColuna = 1;

        while (true) {
            int c = atual();
            Classe k = Classe.de(c);

            if (estado == Estado.Q0) {
                if (k == Classe.FIM_ENTRADA) {
                    tokens.add(new Token(TipoToken.EOF, "", linha, coluna));
                    return tokens;
                }
                Estado prox = delta(Estado.Q0, k);
                if (prox == null) {
                    throw erro(linha, coluna, "caractere inválido “" + (char) c
                            + "” — não pertence ao alfabeto da LPE fora de textos e comentários.");
                }
                if (prox == Estado.Q0) { consumir(c); continue; } // espaço/quebra: só separa
                // começa um novo lexema
                iniLinha = linha; iniColuna = coluna;
                lexema.setLength(0);
                lexema.append((char) c);
                consumir(c);
                estado = prox;
                continue;
            }

            Estado prox = delta(estado, k);
            if (prox != null) {
                lexema.append((char) c);
                consumir(c);
                estado = prox;
                continue;
            }

            // Sem transição: aceita (estado final) ou erro. O caractere atual NÃO é consumido.
            if (estado.fin) {
                if (!estado.descarta) tokens.add(criarToken(estado, lexema.toString(), iniLinha, iniColuna));
                estado = Estado.Q0;
                continue;
            }

            String lx = lexema.toString();
            String msg = switch (estado) {
                case DOT -> "número real malformado «" + lx + "» — é preciso haver dígitos depois do ponto (ex.: 5.0).";
                case STR -> "texto sem aspas de fechamento: «" + lx + "» (textos não podem atravessar linhas).";
                case NUML -> lx.matches("[0-9]+(\\.[0-9]+)?[eE][0-9]*")
                        ? "notação científica não é permitida: «" + lx + "» (seção 4). Escreva o número por extenso."
                        : "número colado em letra: «" + lx + "» — identificadores devem começar com letra.";
                case BG -> "“!” isolado não é válido — o operador é “!=”.";
                default -> "sequência inválida «" + lx + "».";
            };
            throw erro(iniLinha, iniColuna, msg);
        }
    }

    private Token criarToken(Estado estado, String lexema, int lin, int col) {
        return switch (estado) {
            case ID -> {
                TipoToken r = TipoToken.reservada(lexema);
                yield r != null ? new Token(r, lexema.toUpperCase(), lin, col)
                                : new Token(TipoToken.ID, lexema, lin, col);
            }
            case INT -> {
                try {
                    Long.parseLong(lexema); // inteiros são de 64 bits (D5)
                } catch (NumberFormatException e) {
                    throw erro(lin, col, "número inteiro grande demais: «" + lexema + "» (máximo 9223372036854775807).");
                }
                yield new Token(TipoToken.INT, lexema, lin, col);
            }
            case REAL -> new Token(TipoToken.REAL, lexema, lin, col);
            case STRF -> new Token(TipoToken.TEXTO, lexema.substring(1, lexema.length() - 1), lin, col);
            default -> new Token(TipoToken.operador(lexema), lexema, lin, col);
        };
    }

    private static ErroLPE erro(int linha, int coluna, String msg) {
        return new ErroLPE(ErroLPE.Fase.LEXICO, linha, coluna, msg);
    }
}
