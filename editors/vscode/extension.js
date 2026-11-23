'use strict';

const vscode = require('vscode');
const { LanguageClient } = require('vscode-languageclient/node');
const { semanticTokenColorCustomizations } = require('./colors');

let client;

function settings() {
  return vscode.workspace.getConfiguration('goldie');
}

async function start(output) {
  const cfg = settings();
  const jar = cfg.get('server.jar', '').trim();
  if (!jar) {
    vscode.window.showWarningMessage('Goldie: set "goldie.server.jar" to the path of goldie-<version>-lsp.jar.');
    return;
  }
  const colorsFile = cfg.get('colorsFile', '').trim();
  const args = ['-jar', jar, ...(colorsFile ? ['--colors', colorsFile] : []), ...cfg.get('server.args', [])];
  client = new LanguageClient(
    'goldie',
    'Goldie Language Server',
    { command: cfg.get('server.java', 'java'), args },
    {
      documentSelector: [{ language: 'grm' }],
      outputChannel: output,
      // The server also reads the colours file itself, so goldie/highlightColors reports the same colours.
      initializationOptions: colorsFile ? { colorsFile } : {},
    },
  );
  await client.start();
  if (cfg.get('applyColors', true)) {
    await applyColors();
  }
}

/** Asks the server which colours are in effect and writes them to the user's settings for [grm] files. */
async function applyColors() {
  if (!client) {
    return;
  }
  const answer = await client.sendRequest('goldie/highlightColors', {});
  const editor = vscode.workspace.getConfiguration();
  // The last argument writes the value under "[grm]" so other languages keep their colours.
  await editor.update('editor.semanticTokenColorCustomizations', semanticTokenColorCustomizations(answer),
    vscode.ConfigurationTarget.Global, true);
  await editor.update('editor.semanticHighlighting.enabled', true, vscode.ConfigurationTarget.Global, true);
}

async function stop() {
  if (client) {
    const old = client;
    client = undefined;
    await old.stop();
  }
}

async function restart(output) {
  await stop();
  await start(output);
}

async function activate(context) {
  const output = vscode.window.createOutputChannel('Goldie Language Server');
  context.subscriptions.push(
    output,
    vscode.commands.registerCommand('goldie.applyColors', applyColors),
    vscode.commands.registerCommand('goldie.restartServer', () => restart(output)),
    vscode.workspace.onDidChangeConfiguration((e) => {
      if (e.affectsConfiguration('goldie')) {
        restart(output);
      }
    }),
  );
  await start(output);
}

module.exports = { activate, deactivate: stop };
