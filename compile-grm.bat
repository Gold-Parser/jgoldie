@echo off
setlocal

REM Convertir archivos mp3, opus y webm a opus usando ffpb
for %%f in (lang\*.grm) do (
    echo "%%f"
    ::call GOLDbuild -export %%f %%~nf.cgt %%~nf.log
    java -jar target\goldie-1.0.jar grmc %%f -o lang\%%~nf.cgt --gold
    echo "========================================"
)

echo Conversion complete!
endlocal

