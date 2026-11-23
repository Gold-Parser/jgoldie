'use strict';

/**
 * Turns the answer of the server's `goldie/highlightColors` request into the value of the VS Code setting
 * `editor.semanticTokenColorCustomizations`: one rule per token type (and modifier) with the colour and styles of
 * its category. Same rules as `goldie lsp --print-theme vscode`.
 */
function semanticTokenColorCustomizations(answer) {
  const rules = {};
  for (const category of Object.values((answer && answer.categories) || {})) {
    const selector = category.tokenType + (category.tokenModifiers && category.tokenModifiers.length
      ? ':' + category.tokenModifiers.join(':') : '');
    const rule = { foreground: category.color };
    for (const style of category.style || []) {
      rule[style] = true;
    }
    rules[selector] = rule;
  }
  return { enabled: true, rules };
}

module.exports = { semanticTokenColorCustomizations };
