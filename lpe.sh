#!/usr/bin/env bash
# Executa um programa LPE: ./lpe.sh exemplos/01_ola_mundo.lpe
DIR="$(cd "$(dirname "$0")" && pwd)"
exec java -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -cp "$DIR/out" lpe.Main "$@"
