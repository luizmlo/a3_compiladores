package lpe.sintatico;

import lpe.semantico.Tipo;
import lpe.sintatico.Ast.*;

import java.util.List;
import java.util.Map;

/**
 * Desenha a AST como árvore de texto (opção --ast), com o tipo calculado
 * pela análise semântica ao lado de cada expressão:
 *
 * <pre>
 * Programa
 * ├── Declaração resultado1 : inteiro   (linha 2)
 * │   └── Op + : inteiro
 * │       ├── Inteiro 2 : inteiro
 * │       └── Op * : inteiro
 * </pre>
 */
public class ImpressoraAst {

    private final Map<Expr, Tipo> tipos;
    private final StringBuilder sb = new StringBuilder();

    public ImpressoraAst(Map<Expr, Tipo> tipos) {
        this.tipos = tipos;
    }

    public String imprimir(Programa p) {
        sb.append("Programa\n");
        comandos(p.corpo(), "");
        return sb.toString();
    }

    private void comandos(List<Cmd> lista, String prefixo) {
        for (int i = 0; i < lista.size(); i++) comando(lista.get(i), prefixo, i == lista.size() - 1);
    }

    private void linha(String prefixo, boolean ultimo, String texto) {
        sb.append(prefixo).append(ultimo ? "└── " : "├── ").append(texto).append('\n');
    }

    private static String filho(String prefixo, boolean ultimo) {
        return prefixo + (ultimo ? "    " : "│   ");
    }

    private void comando(Cmd c, String p, boolean ultimo) {
        String onde = "   (linha " + c.linha() + ")";
        String q = filho(p, ultimo);
        switch (c) {
            case Declaracao d -> {
                linha(p, ultimo, "Declaração " + d.nome() + (d.tipo() != null ? " : " + d.tipo() : " (tipo inferido)") + onde);
                expr(d.inicial(), q, true);
            }
            case Atribuicao a -> { linha(p, ultimo, "Atribuição " + a.nome() + " <-" + onde); expr(a.expr(), q, true); }
            case Escreva e -> { linha(p, ultimo, "ESCREVA" + onde); expr(e.expr(), q, true); }
            case Leia l -> linha(p, ultimo, "LEIA " + l.nome() + onde);
            case Se s -> {
                linha(p, ultimo, "SE" + onde);
                sb.append(q).append("├── condição\n");
                expr(s.cond(), q + "│   ", true);
                sb.append(q).append("├── ENTAO\n");
                comandos(s.entao(), q + "│   ");
                sb.append(q).append("└── SENAO\n");
                comandos(s.senao(), q + "    ");
            }
            case Enquanto w -> {
                linha(p, ultimo, "ENQUANTO" + onde);
                sb.append(q).append("├── condição\n");
                expr(w.cond(), q + "│   ", true);
                sb.append(q).append("└── FACA\n");
                comandos(w.corpo(), q + "    ");
            }
        }
    }

    private void expr(Expr e, String p, boolean ultimo) {
        Tipo t = tipos.get(e);
        String tipo = t != null ? " : " + t : "";
        String q = filho(p, ultimo);
        switch (e) {
            case LitInteiro x -> linha(p, ultimo, "Inteiro " + x.valor() + tipo);
            case LitReal x -> linha(p, ultimo, "Real " + x.lexema() + tipo);
            case LitTexto x -> linha(p, ultimo, "Texto \"" + x.valor() + "\"" + tipo);
            case LitLogico x -> linha(p, ultimo, "Lógico " + (x.valor() ? "VERDADEIRO" : "FALSO") + tipo);
            case Variavel v -> linha(p, ultimo, "Variável " + v.nome() + tipo);
            case Unaria u -> {
                linha(p, ultimo, "Op unário " + Ast.simbolo(u.op()) + tipo);
                expr(u.operando(), q, true);
            }
            case Binaria b -> {
                linha(p, ultimo, "Op " + Ast.simbolo(b.op()) + tipo);
                expr(b.esq(), q, false);
                expr(b.dir(), q, true);
            }
        }
    }
}
