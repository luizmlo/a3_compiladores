package lpe.semantico;

/**
 * Entrada da tabela de símbolos.
 *
 * @param nome     como foi escrito na declaração
 * @param tipo     tipo declarado ou inferido
 * @param linha    linha da declaração (para "já foi declarada na linha N")
 * @param inferido true quando o VAR não informou o tipo (D6)
 */
public record Simbolo(String nome, Tipo tipo, int linha, boolean inferido) {}
