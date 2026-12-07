#!/usr/bin/env sh
# Compila e executa a missão (Linux/macOS). Requer JDK 11 ou mais novo.
cd "$(dirname "$0")" || exit 1
echo "Compilando..."
javac -encoding UTF-8 -d out -sourcepath src src/tello/app/Main.java || {
  echo "Falha na compilacao. Verifique o JDK com: javac -version"; exit 1; }
java -cp out tello.app.Main
