#!/bin/sh
# Compila todo el proyecto a la carpeta out/
set -e
rm -rf out && mkdir out
javac -encoding UTF-8 -d out $(find src -name "*.java")
echo "Compilado en out/"
