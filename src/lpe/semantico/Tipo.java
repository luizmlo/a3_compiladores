package lpe.semantico;

/** Os quatro tipos de dados da LPE (seção 4). */
public enum Tipo {
    INTEIRO("inteiro"), REAL("real"), TEXTO("texto"), LOGICO("logico");

    public final String nome;

    Tipo(String nome) { this.nome = nome; }

    public boolean numerico() { return this == INTEIRO || this == REAL; }

    /** Pode-se guardar um valor do tipo {@code origem} numa variável deste tipo? (D13) */
    public boolean aceita(Tipo origem) {
        return this == origem || (this == REAL && origem == INTEIRO);
    }

    public static Tipo porNome(String nome) {
        for (Tipo t : values()) if (t.nome.equals(nome)) return t;
        throw new IllegalArgumentException(nome);
    }

    @Override public String toString() { return nome; }
}
