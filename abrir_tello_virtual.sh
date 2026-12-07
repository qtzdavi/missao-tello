#!/usr/bin/env sh
# Abre o Tello Virtual (drone simulado com janela, escuta UDP em 127.0.0.1:8889).
cd "$(dirname "$0")" || exit 1
echo "Compilando o Tello Virtual..."
javac -encoding UTF-8 -d out -sourcepath simulador simulador/tello/virtual/TelloVirtual.java || {
  echo "Falha na compilacao. Verifique o JDK com: javac -version"; exit 1; }
java -cp out tello.virtual.TelloVirtual "$@"
