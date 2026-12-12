package lpe;

import lpe.erro.ErroLPE;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Executor de testes automáticos (testes "golden file").
 *
 * Para cada {@code nome.lpe} nas pastas indicadas:
 *   - usa {@code nome.entrada} (se existir) como entrada do LEIA;
 *   - executa o pipeline completo, capturando a saída;
 *   - se houver erro, acrescenta a mensagem de erro;
 *   - acrescenta a linha {@code [codigo N]} (0 ok, 2 léxico, 3 sintático, 4 semântico, 5 execução);
 *   - compara o resultado com {@code nome.esperado}.
 *
 * Uso: java -cp out lpe.Testes [--gerar] pasta1 pasta2 ...
 *   --gerar  (re)escreve os .esperado com a saída atual (revise o diff antes de confiar!)
 */
public class Testes {

    public static void main(String[] args) throws IOException {
        boolean gerar = false;
        List<Path> pastas = new ArrayList<>();
        for (String a : args) {
            if (a.equals("--gerar")) gerar = true;
            else pastas.add(Path.of(a));
        }
        if (pastas.isEmpty()) pastas = List.of(Path.of("exemplos"), Path.of("testes"));

        List<Path> programas = new ArrayList<>();
        for (Path p : pastas) {
            try (Stream<Path> s = Files.walk(p)) {
                s.filter(f -> f.toString().endsWith(".lpe")).sorted().forEach(programas::add);
            }
        }

        int ok = 0, falhas = 0, gerados = 0;
        for (Path prog : programas) {
            String base = prog.toString().substring(0, prog.toString().length() - 4);
            Path entradaArq = Path.of(base + ".entrada");
            Path esperadoArq = Path.of(base + ".esperado");
            String obtido = executar(Files.readString(prog, StandardCharsets.UTF_8),
                    Files.exists(entradaArq) ? Files.readString(entradaArq, StandardCharsets.UTF_8) : "");

            if (gerar) {
                Files.writeString(esperadoArq, obtido, StandardCharsets.UTF_8);
                gerados++;
                continue;
            }
            if (!Files.exists(esperadoArq)) {
                System.out.println("  ?   " + prog + "  (sem .esperado)");
                falhas++;
                continue;
            }
            String esperado = Files.readString(esperadoArq, StandardCharsets.UTF_8).replace("\r\n", "\n");
            if (esperado.equals(obtido)) {
                ok++;
                System.out.println("  ok  " + prog + "  " + ultimaLinha(obtido));
            } else {
                falhas++;
                System.out.println("FALHA " + prog);
                System.out.println("  --- esperado ---\n" + indentar(esperado) + "  --- obtido ---\n" + indentar(obtido));
            }
        }

        if (gerar) {
            System.out.println(gerados + " arquivos .esperado gerados.");
            return;
        }
        System.out.printf("%n%d testes: %d ok, %d falha(s)%n", ok + falhas, ok, falhas);
        System.exit(falhas == 0 ? 0 : 1);
    }

    static String executar(String fonte, String entrada) {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        PrintStream saida = new PrintStream(buf, true, StandardCharsets.UTF_8);
        int codigo = 0;
        try {
            Main.rodar(fonte, Main.Modo.EXECUTAR, new BufferedReader(new StringReader(entrada)), saida, false);
        } catch (ErroLPE e) {
            saida.println(e.formatar());
            codigo = e.fase.codigoSaida;
        }
        saida.println("[codigo " + codigo + "]");
        return buf.toString(StandardCharsets.UTF_8).replace("\r\n", "\n");
    }

    private static String ultimaLinha(String s) {
        String[] l = s.strip().split("\n");
        return l[l.length - 1];
    }

    private static String indentar(String s) {
        StringBuilder sb = new StringBuilder();
        for (String l : s.split("\n")) sb.append("    ").append(l).append('\n');
        return sb.toString();
    }
}
