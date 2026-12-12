package lpe.lexico;

import java.util.HashMap;
import java.util.Map;

/**
 * Todas as categorias de token da LPE.
 *
 * Palavras reservadas (seção 5) têm o próprio tipo; nomes de tipo
 * (inteiro, real, texto, logico) NÃO são reservados e saem como ID (decisão D1).
 */
public enum TipoToken {
    // ---- palavras reservadas (seção 5) ----
    INICIO, FIM, VAR, ESCREVA, LEIA, SE, ENTAO, SENAO, FIMSE,
    ENQUANTO, FACA, FIMENQUANTO, VERDADEIRO, FALSO, E, OU, NAO,

    // ---- lexemas com valor ----
    ID, INT, REAL, TEXTO,

    // ---- operadores e pontuação ----
    MAIS("+"), MENOS("-"), VEZES("*"), DIVIDE("/"),
    ABRE_PAR("("), FECHA_PAR(")"),
    IGUAL("="), ATRIBUI("<-"),
    IGUAL_IGUAL("=="), DIFERENTE("!="),
    MENOR("<"), MAIOR(">"), MENOR_IGUAL("<="), MAIOR_IGUAL(">="),

    /** Marca o fim da entrada; facilita o parser (sempre há um "próximo token"). */
    EOF;

    /** Como o token aparece no código (para operadores); null para os demais. */
    public final String simbolo;

    TipoToken() { this.simbolo = null; }
    TipoToken(String simbolo) { this.simbolo = simbolo; }

    public boolean ehReservada() { return ordinal() <= NAO.ordinal(); }

    private static final Map<String, TipoToken> RESERVADAS = new HashMap<>();
    private static final Map<String, TipoToken> OPERADORES = new HashMap<>();
    static {
        for (TipoToken t : values()) {
            if (t.ehReservada()) RESERVADAS.put(t.name(), t);
            if (t.simbolo != null) OPERADORES.put(t.simbolo, t);
        }
    }

    /** Palavra reservada correspondente (sem diferenciar maiúsculas), ou null se for um identificador. */
    public static TipoToken reservada(String lexema) {
        return RESERVADAS.get(lexema.toUpperCase());
    }

    public static TipoToken operador(String lexema) {
        return OPERADORES.get(lexema);
    }
}
