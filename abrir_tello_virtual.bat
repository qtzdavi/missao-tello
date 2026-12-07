@echo off
rem Abre o Tello Virtual (drone simulado com janela, escuta UDP em 127.0.0.1:8889).
cd /d "%~dp0"
echo Compilando o Tello Virtual...
javac -encoding UTF-8 -d out -sourcepath simulador simulador\tello\virtual\TelloVirtual.java
if errorlevel 1 goto erro
java -cp out tello.virtual.TelloVirtual
exit /b 0
:erro
echo Falha na compilacao. Verifique o JDK com: javac -version
pause
exit /b 1
