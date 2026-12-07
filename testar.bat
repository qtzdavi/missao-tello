@echo off
rem Roda os testes de aceitacao (simulador) e o teste de integracao UDP (Tello falso).
cd /d "%~dp0"
echo Compilando...
javac -encoding UTF-8 -d out -sourcepath "src;test" test\tello\testes\TestesAceitacao.java test\tello\testes\TesteIntegracaoUdp.java
if errorlevel 1 goto erro
java -cp out tello.testes.TestesAceitacao
if errorlevel 1 goto fim
java -cp out tello.testes.TesteIntegracaoUdp
:fim
pause
exit /b 0
:erro
echo Falha na compilacao. Verifique o JDK com: javac -version
pause
exit /b 1
