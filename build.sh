#!/usr/bin/env bash
# Compila todo o interpretador para a pasta out/
set -euo pipefail
cd "$(dirname "$0")"
rm -rf out
find src -name '*.java' > sources.txt
javac --release 21 -encoding UTF-8 -d out @sources.txt
echo "Compilado em out/"
