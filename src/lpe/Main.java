package lpe;

import lpe.erro.ErroLPE;
import lpe.execucao.Interpretador;
import lpe.lexico.Lexer;
import lpe.lexico.Token;
import lpe.semantico.AnalisadorSemantico;
import lpe.semantico.Simbolo;
import lpe.sintatico.Ast.Programa;
import lpe.sintatico.ImpressoraAst;
import lpe.sintatico.Parser;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * Ponto de entrada do interpretador LPE.
 *
 * <pre>
 *   lpe programa.lpe            executa o programa
 *   lpe --tokens programa.lpe   só a análise léxica: lista os tokens
 *   lpe --ast programa.lpe      léxica + sintática + semântica: desenha a árvore com tipos
 *   lpe --eco programa.lpe      executa e repete na saída cada valor lido pelo LEIA
 * </pre>
 *
 * O interpretador é um PIPELINE. Cada fase consome a saída da anterior:
 *
 *   texto ──Lexer──▶ tokens ──Parser──▶ AST ──Semântica──▶ AST verificada ──Interpretador──▶ efeitos
 *
 * Cada fase roda sobre o programa INTEIRO antes da próxima começar.
 * Por isso a ordem de prioridade dos erros é por fase (ver docs/DECISOES.md, D10).
 */
public class Main {

    public enum Modo { EXECUTAR, TOKENS, AST }

    public static void main(String[] args) {
        Modo modo = Modo.EXECUTAR;
        boolean eco = false;
        String arquivo = null;
        for (String a : args) {
            switch (a) {
                case "--tokens" -> modo = Modo.TOKENS;
                case "--ast" -> modo = Modo.AST;
                case "--eco" -> eco = true;
                case "-h", "--help", "--ajuda" -> { uso(); System.exit(0); }
                default -> {
                    if (a.startsWith("-") || arquivo != null) { uso(); System.exit(1); }
                    arquivo = a;
                }
            }
        }
        if (arquivo == null) { uso(); System.exit(1); }

        String fonte;
        try {
            fonte = Files.readString(Path.of(arquivo), StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.err.println("Não foi possível ler o arquivo: " + arquivo);
            System.exit(1);
            return;
        }

        BufferedReader entrada = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        try {
            rodar(fonte, modo, entrada, System.out, eco);
        } catch (ErroLPE erro) {
            System.out.flush(); // a saída já produzida aparece antes da mensagem de erro
            System.err.println(erro.formatarComTrecho(fonte));
            System.exit(erro.fase.codigoSaida);
        }
    }

    /**
     * O pipeline completo. Lança {@link ErroLPE} no primeiro erro de qualquer fase.
     * Separado do main para que os testes automáticos o chamem diretamente.
     */
    public static void rodar(String fonte, Modo modo, BufferedReader entrada, PrintStream saida, boolean eco) {
        // Fase 1 — léxica
        List<Token> tokens = new Lexer(fonte).tokenizar();
        if (modo == Modo.TOKENS) {
            for (Token t : tokens) {
                saida.printf("%4d:%-3d %s%n", t.linha(), t.coluna(), t.rotulo());
            }
            return;
        }

        // Fase 2 — sintática
        Programa ast = new Parser(tokens).analisarPrograma();

        // Fase 3 — semântica
        AnalisadorSemantico semantica = new AnalisadorSemantico();
        Map<String, Simbolo> simbolos = semantica.verificar(ast);
        if (modo == Modo.AST) {
            saida.print(new ImpressoraAst(semantica.tiposDasExpressoes()).imprimir(ast));
            saida.println();
            saida.println("Tabela de símbolos:");
            for (Simbolo s : simbolos.values()) {
                saida.printf("  %-12s %-8s linha %d%s%n", s.nome(), s.tipo(), s.linha(), s.inferido() ? "  (tipo inferido)" : "");
            }
            return;
        }

        // Fase 4 — execução
        new Interpretador(simbolos, entrada, saida, eco).executar(ast);
    }

    private static void uso() {
        System.err.println("""
                Uso: lpe [opções] <arquivo.lpe>

                Opções:
                  --tokens   mostra os tokens produzidos pela análise léxica e para
                  --ast      mostra a árvore sintática (com tipos) e a tabela de símbolos e para
                  --eco      repete na saída cada valor lido por LEIA (útil com entrada redirecionada)

                Códigos de saída: 0 ok · 1 uso/arquivo · 2 léxico · 3 sintático · 4 semântico · 5 execução""");
    }
}
