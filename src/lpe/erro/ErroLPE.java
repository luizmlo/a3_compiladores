package lpe.erro;

/**
 * Único tipo de erro do interpretador.
 *
 * Toda fase (léxica, sintática, semântica, execução) sinaliza problemas
 * lançando um ErroLPE. Como a especificação exige parar no PRIMEIRO erro,
 * uma exceção é o mecanismo natural: ela interrompe a fase atual e sobe
 * direto até o Main, que imprime a mensagem e encerra.
 */
public class ErroLPE extends RuntimeException {

    /** As quatro categorias exigidas pela seção 14 da especificação. */
    public enum Fase {
        LEXICO("Erro léxico", 2),
        SINTATICO("Erro sintático", 3),
        SEMANTICO("Erro semântico", 4),
        EXECUCAO("Erro de execução", 5);

        public final String rotulo;
        /** Código de saída do processo: permite que os testes automáticos saibam QUAL fase falhou. */
        public final int codigoSaida;

        Fase(String rotulo, int codigoSaida) {
            this.rotulo = rotulo;
            this.codigoSaida = codigoSaida;
        }
    }

    public final Fase fase;
    /** Linha do código-fonte LPE onde o erro foi detectado (1 = primeira linha; 0 = desconhecida). */
    public final int linha;
    /** Coluna (1 = primeira; 0 = desconhecida). Usada só para desenhar o "^" sob o erro. */
    public final int coluna;

    public ErroLPE(Fase fase, int linha, int coluna, String mensagem) {
        super(mensagem);
        this.fase = fase;
        this.linha = linha;
        this.coluna = coluna;
    }

    /** Ex.: "Erro sintático na linha 7: esperado FIMSE, mas foi encontrado ..." */
    public String formatar() {
        String onde = linha > 0 ? " na linha " + linha : "";
        return fase.rotulo + onde + ": " + getMessage();
    }

    /**
     * Mensagem + trecho do código com a linha do erro e um "^" na coluna.
     *
     *   Erro sintático na linha 5: depois do tipo “real” era esperado ...
     *       5 |   VAR real = 0
     *         |            ^
     */
    public String formatarComTrecho(String fonte) {
        StringBuilder sb = new StringBuilder(formatar());
        String[] linhas = fonte.split("\n", -1);
        if (linha >= 1 && linha <= linhas.length) {
            String texto = linhas[linha - 1].replace("\r", "").replace('\t', ' ');
            String num = String.valueOf(linha);
            sb.append('\n').append(String.format("%5s | %s", num, texto));
            if (coluna >= 1) {
                sb.append('\n').append(String.format("%5s | %s^", "", " ".repeat(coluna - 1)));
            }
        }
        return sb.toString();
    }
}
