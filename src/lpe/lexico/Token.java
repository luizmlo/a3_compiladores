package lpe.lexico;

/**
 * Um token: a menor unidade com significado ("palavra") do programa.
 *
 * @param tipo    categoria (palavra reservada, ID, INT, operador...)
 * @param lexema  o trecho exato do código-fonte (para TEXTO, sem as aspas)
 * @param linha   linha onde o token começa
 * @param coluna  coluna onde o token começa
 */
public record Token(TipoToken tipo, String lexema, int linha, int coluna) {

    /** Descrição usada nas mensagens de erro do parser. */
    public String descrever() {
        if (tipo == TipoToken.EOF) return "o fim do arquivo";
        if (tipo.ehReservada()) return "a palavra reservada “" + lexema + "”";
        if (tipo == TipoToken.TEXTO) return "o texto “\"" + lexema + "\"”";
        return "“" + lexema + "”";
    }

    /** Forma curta usada pela opção --tokens. Ex.: ID(nota1), INT(20), operador “<-”. */
    public String rotulo() {
        return switch (tipo) {
            case ID, INT, REAL -> tipo + "(" + lexema + ")";
            case TEXTO -> "TEXTO(\"" + lexema + "\")";
            case EOF -> "EOF";
            default -> tipo.ehReservada() ? tipo.name() : "operador “" + tipo.simbolo + "”";
        };
    }
}
