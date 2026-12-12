package lpe.execucao;

import lpe.semantico.Tipo;

import java.math.BigDecimal;

/**
 * Um valor em tempo de execução: o tipo + o dado Java correspondente.
 *
 *   inteiro → Long   real → Double   texto → String   logico → Boolean
 */
public record Valor(Tipo tipo, Object dado) {

    public static Valor inteiro(long v) { return new Valor(Tipo.INTEIRO, v); }
    public static Valor real(double v) { return new Valor(Tipo.REAL, v); }
    public static Valor texto(String v) { return new Valor(Tipo.TEXTO, v); }
    public static Valor logico(boolean v) { return new Valor(Tipo.LOGICO, v); }

    public long comoLong() { return (Long) dado; }

    /** Inteiros são promovidos a real quando necessário. */
    public double comoDouble() {
        return dado instanceof Long l ? l.doubleValue() : (Double) dado;
    }

    public boolean comoLogico() { return (Boolean) dado; }

    /** Converte para o tipo da variável que vai recebê-lo (só existe a promoção inteiro → real, D13). */
    public Valor convertidoPara(Tipo destino) {
        if (destino == Tipo.REAL && tipo == Tipo.INTEIRO) return real(comoDouble());
        return this;
    }

    /** Como o ESCREVA imprime o valor (D17). */
    public String formatar() {
        return switch (tipo) {
            case INTEIRO -> Long.toString(comoLong());
            case REAL -> formatarReal(comoDouble());
            case TEXTO -> (String) dado;
            case LOGICO -> comoLogico() ? "VERDADEIRO" : "FALSO";
        };
    }

    /** Como o valor aparece dentro de uma mensagem de erro (texto entre aspas). */
    public String literal() {
        return tipo == Tipo.TEXTO ? "\"" + dado + "\"" : formatar();
    }

    /**
     * Real sempre com pelo menos uma casa decimal e nunca em notação científica:
     * 2.0, 7.25, 10000000.0, 0.00001 (Double.toString daria 1.0E7 e 1.0E-5).
     */
    static String formatarReal(double d) {
        String s = new BigDecimal(Double.toString(d)).stripTrailingZeros().toPlainString();
        return s.contains(".") ? s : s + ".0";
    }
}
