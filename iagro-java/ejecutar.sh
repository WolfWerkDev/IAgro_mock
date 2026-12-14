#!/bin/sh
# Uso: ./ejecutar.sh [pruebas|demo|consola]
[ -d out ] || ./compilar.sh
exec java -Dstdout.encoding=UTF-8 -Dfile.encoding=UTF-8 -cp out co.iagro.app.Main "$@"
