@echo off
cd /d "%~dp0"
rem Compila todo o interpretador para a pasta out\
if exist out rmdir /s /q out
dir /s /b src\*.java > sources.txt
javac --release 21 -encoding UTF-8 -d out @sources.txt
