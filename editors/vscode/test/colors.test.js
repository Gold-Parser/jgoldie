'use strict';

const test = require('node:test');
const assert = require('node:assert');
const { semanticTokenColorCustomizations } = require('../colors');

const answer = {
  categories: {
    nonterminal: { color: '#1565C0', style: [], tokenType: 'type', tokenModifiers: [] },
    builtinSet: { color: '#00897B', style: [], tokenType: 'enum', tokenModifiers: ['defaultLibrary'] },
    comment: { color: '#78909C', style: ['italic'], tokenType: 'comment', tokenModifiers: [] },
  },
};

test('a category becomes a rule keyed by its token type', () => {
  assert.deepStrictEqual(semanticTokenColorCustomizations(answer).rules.type, { foreground: '#1565C0' });
});

test('a modifier is appended to the selector', () => {
  assert.deepStrictEqual(semanticTokenColorCustomizations(answer).rules['enum:defaultLibrary'], { foreground: '#00897B' });
});

test('styles become boolean flags', () => {
  assert.deepStrictEqual(semanticTokenColorCustomizations(answer).rules.comment, { foreground: '#78909C', italic: true });
});

test('semantic colouring is switched on', () => {
  assert.strictEqual(semanticTokenColorCustomizations(answer).enabled, true);
});

test('an empty or missing answer gives no rules', () => {
  assert.deepStrictEqual(semanticTokenColorCustomizations(undefined).rules, {});
});
