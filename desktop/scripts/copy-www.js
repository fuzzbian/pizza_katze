// Copies the app page (shared with Android) into desktop/www before running or building.
const fs = require('fs');
const path = require('path');

const src = path.join(__dirname, '..', '..', 'app', 'src', 'main', 'assets', 'www');
const dst = path.join(__dirname, '..', 'www');

fs.rmSync(dst, { recursive: true, force: true });
fs.cpSync(src, dst, { recursive: true });
console.log('copied page into', dst);
