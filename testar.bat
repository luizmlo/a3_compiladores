@echo off
rem Compila e roda todos os testes automaticos (exemplos\ e testes\)
cd /d "%~dp0"
call build.bat
java -Dstdout.encoding=UTF-8 -cp out lpe.Testes exemplos testes
