@echo off
setlocal

for %%f in (templates\*.pgt) do (
    echo "%%f"
    ::call GOLDbuild -export %%f %%~nf.cgt %%~nf.log
    java -jar target\jgoldie-1.0.jar pgt2pebble %%f
)

echo Conversion complete!
endlocal

