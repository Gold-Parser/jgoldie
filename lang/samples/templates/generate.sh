#!/bin/sh
# Expands every sample template for one grammar into the folder "out".
# Run from the project root:  sh lang/samples/templates/generate.sh [grammar.grm|grammar.cgt]
GOLDIE="${GOLDIE:-java -jar target/goldie-1.0.jar}"
GRAMMAR="${1:-lang/calc.grm}"
HERE="lang/samples/templates"
OUT="$HERE/out"
mkdir -p "$OUT"

# Templates for plain text: the output name does not matter.
for n in 01-header 02-parameters 05-identifier-settings 06-rules-and-symbols \
         07-char-sets 08-lexer-and-parser-tables 09-text-and-escapes; do
    $GOLDIE skeleton "$HERE/$n.pgt" "$GRAMMAR" -o "$OUT/$n.txt" || exit 1
done

# Templates for Java: the file name is the class name (%OutputFileBase%).
$GOLDIE skeleton "$HERE/03-constants-java.pgt" "$GRAMMAR" -o "$OUT/Constants.java" || exit 1
$GOLDIE skeleton "$HERE/04-enum-delimiter.pgt" "$GRAMMAR" -o "$OUT/SymbolKind.java" || exit 1
