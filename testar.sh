#!/usr/bin/env sh
# Roda os testes de aceitacao (simulador) e o teste de integracao UDP (Tello falso).
cd "$(dirname "$0")" || exit 1
echo "Compilando..."
javac -encoding UTF-8 -d out -sourcepath "src:test" \
  test/tello/testes/TestesAceitacao.java test/tello/testes/TesteIntegracaoUdp.java || {
  echo "Falha na compilacao. Verifique o JDK com: javac -version"; exit 1; }
java -cp out tello.testes.TestesAceitacao || exit 1
java -cp out tello.testes.TesteIntegracaoUdp
