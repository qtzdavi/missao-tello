@echo off
rem Compila e executa a missao (Windows). Requer JDK 11 ou mais novo.
cd /d "%~dp0"
echo Compilando...
javac -encoding UTF-8 -d out -sourcepath src src\tello\app\Main.java
if errorlevel 1 goto erro
java -cp out tello.app.Main
pause
exit /b 0
:erro
echo Falha na compilacao. Verifique o JDK com: javac -version
pause
exit /b 1
