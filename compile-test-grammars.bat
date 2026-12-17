@echo off
setlocal

for %%f in (test-grammars\*.grm) do (
    echo "%%f"
    ::call GOLDbuild -export %%f %%~nf.cgt %%~nf.log
    java -jar target\jgoldie-1.0.jar grmc %%f -o test-grammars\%%~nf.cgt --gold
    echo "========================================"
)

echo Conversion complete!
endlocal

