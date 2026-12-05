@echo off
setlocal
rem Expands every sample template for one grammar into the folder "out".
rem Run from the project root:  lang\samples\templates\generate.bat [grammar.grm or grammar.cgt]
if "%GOLDIE%"=="" set GOLDIE=java -jar target\goldie-1.0.jar
set GRAMMAR=%~1
if "%GRAMMAR%"=="" set GRAMMAR=lang\calc.grm
set HERE=lang\samples\templates
set OUT=%HERE%\out
if not exist "%OUT%" mkdir "%OUT%"

rem Templates for plain text: the output name does not matter.
for %%n in (01-header 02-parameters 05-identifier-settings 06-rules-and-symbols 07-char-sets 08-lexer-and-parser-tables 09-text-and-escapes) do (
    %GOLDIE% skeleton "%HERE%\%%n.pgt" "%GRAMMAR%" -o "%OUT%\%%n.txt" || exit /b 1
)

rem Templates for Java: the file name is the class name (%%OutputFileBase%%).
%GOLDIE% skeleton "%HERE%\03-constants-java.pgt" "%GRAMMAR%" -o "%OUT%\Constants.java" || exit /b 1
%GOLDIE% skeleton "%HERE%\04-enum-delimiter.pgt" "%GRAMMAR%" -o "%OUT%\SymbolKind.java" || exit /b 1
endlocal
