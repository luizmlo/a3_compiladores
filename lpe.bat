@echo off
rem Executa um programa LPE: lpe.bat exemplos\01_ola_mundo.lpe
java -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -cp "%~dp0out" lpe.Main %*
