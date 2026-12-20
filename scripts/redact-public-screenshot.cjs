const path = require('path');
let sharp;
try { sharp = require('sharp'); }
catch { sharp = require('../.tools/image-convert/node_modules/sharp'); }
const root = path.join(__dirname, '..');
const input = path.join(root, 'screenshots', 'stage8', 'evidence-drawer.png');
const output = path.join(root, 'docs', 'screenshots', 'evidence-drawer.png');
// Redact the machine-specific path in the public copy, leaving the original intact.
const overlay = Buffer.from('<svg width="375" height="45"><rect width="375" height="45" fill="#FBF8F2"/><text x="5" y="20" font-family="monospace" font-size="12" fill="#6B6272">[Local path hidden for publication]</text></svg>');
sharp(input).composite([{ input: overlay, left: 870, top: 350 }]).png().toFile(output)
  .then(() => console.log('Saved redacted public screenshot:', output))
  .catch(error => { console.error(error); process.exitCode = 1; });
