#!/usr/bin/env bash
# Roteiro de demonstração: roda cada exemplo com sua entrada (.entrada) e mostra o resultado.
# Uso: ./demo.sh            (todos)      ./demo.sh 02 e10    (só os que casam com o filtro)
cd "$(dirname "$0")"
[ -d out ] || ./build.sh
B=$'\e[1m'; D=$'\e[2m'; R=$'\e[0m'
for f in exemplos/*.lpe exemplos/erros/*.lpe; do
  if [ $# -gt 0 ]; then m=0; for p in "$@"; do [[ "$f" == *"$p"* ]] && m=1; done; [ $m = 1 ] || continue; fi
  ent="${f%.lpe}.entrada"
  echo "${B}━━━ $f ━━━${R}"
  echo "${D}$(cat -n "$f")${R}"
  [ -f "$ent" ] && echo "${D}entrada: $(tr '\n' ' ' < "$ent")${R}"
  echo "${B}▶ saída:${R}"
  if [ -f "$ent" ]; then ./lpe.sh --eco "$f" < "$ent"; else ./lpe.sh "$f" < /dev/null; fi
  echo "${D}[código de saída $?]${R}"
  echo
  [ -t 0 ] && read -r -p "${D}(Enter para o próximo)${R}" _
done
