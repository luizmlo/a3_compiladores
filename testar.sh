#!/usr/bin/env bash
# Compila e roda todos os testes automáticos (exemplos/ e testes/)
set -euo pipefail
cd "$(dirname "$0")"
./build.sh
java -Dstdout.encoding=UTF-8 -cp out lpe.Testes exemplos testes
