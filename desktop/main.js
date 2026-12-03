// pizza_katze for Linux: the same page as the Android app (../app/src/main/assets/www),
// in its own window. This file only adds the beats folder (save / list / delete .json files).
const { app, BrowserWindow, ipcMain, dialog, Menu, shell } = require('electron');
const path = require('path');
const fs = require('fs');

const MAX_FILE = 1024 * 1024;
let win = null;

// ---- settings: just the beats folder, kept in the app's own config dir
const cfgFile = () => path.join(app.getPath('userData'), 'config.json');
function readCfg() {
  try { return JSON.parse(fs.readFileSync(cfgFile(), 'utf8')); } catch (e) { return {}; }
}
function writeCfg(c) {
  fs.mkdirSync(path.dirname(cfgFile()), { recursive: true });
  fs.writeFileSync(cfgFile(), JSON.stringify(c, null, 2));
}
function folder() {
  const f = readCfg().folder;
  try { if (f && fs.statSync(f).isDirectory()) return f; } catch (e) { /* folder gone */ }
  return null;
}
// only plain file names ending in .json, directly inside the beats folder
const okName = n => typeof n === 'string' && /\.json$/i.test(n) && path.basename(n) === n && !n.startsWith('.');

function createWindow() {
  Menu.setApplicationMenu(null);
  win = new BrowserWindow({
    width: 1000,
    height: 560,
    minWidth: 480,
    minHeight: 280,
    backgroundColor: '#17100a',
    title: 'pizza_katze',
    icon: path.join(__dirname, 'build', 'icon.png'),
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
      backgroundThrottling: false, // keep playing when the window is in the background
    },
  });
  win.loadFile(path.join(__dirname, 'www', 'index.html'));

  // the page never navigates away; outside links open in the normal browser
  win.webContents.on('will-navigate', e => e.preventDefault());
  win.webContents.setWindowOpenHandler(({ url }) => {
    if (url.startsWith('https://')) shell.openExternal(url);
    return { action: 'deny' };
  });
  // F11 = fullscreen
  win.webContents.on('before-input-event', (e, input) => {
    if (input.type === 'keyDown' && input.key === 'F11') {
      win.setFullScreen(!win.isFullScreen());
      e.preventDefault();
    }
  });
}

// ---- bridge for the page (see preload.js)
ipcMain.handle('pickFolder', async () => {
  const r = await dialog.showOpenDialog(win, {
    title: 'Folder for your beats',
    properties: ['openDirectory', 'createDirectory'],
  });
  if (r.canceled || !r.filePaths[0]) return false;
  const c = readCfg();
  c.folder = r.filePaths[0];
  writeCfg(c);
  return true;
});

ipcMain.on('folderName', e => {
  const f = folder();
  e.returnValue = f ? path.basename(f) : '';
});

// "null" when no folder is picked, otherwise [{uri, file, text}] (uri = file name here)
ipcMain.on('listBeats', e => {
  const f = folder();
  if (!f) { e.returnValue = 'null'; return; }
  try {
    const list = fs.readdirSync(f, { withFileTypes: true })
      .filter(d => d.isFile() && okName(d.name))
      .map(d => {
        const p = path.join(f, d.name);
        let text = '';
        try { if (fs.statSync(p).size <= MAX_FILE) text = fs.readFileSync(p, 'utf8'); } catch (x) { /* unreadable */ }
        return { uri: d.name, file: d.name, text };
      });
    e.returnValue = JSON.stringify(list);
  } catch (x) {
    e.returnValue = '[]';
  }
});

// "ok", "nofolder" or "error"; overwrites a file with the same name (any upper/lower case)
ipcMain.on('writeBeat', (e, name, data) => {
  const f = folder();
  if (!f) { e.returnValue = 'nofolder'; return; }
  if (!okName(name) || typeof data !== 'string') { e.returnValue = 'error'; return; }
  try {
    const existing = fs.readdirSync(f).find(n => n.toLowerCase() === name.toLowerCase());
    fs.writeFileSync(path.join(f, existing || name), data, 'utf8');
    e.returnValue = 'ok';
  } catch (x) {
    e.returnValue = 'error';
  }
});

// deleting moves the file to the trash, so it can be restored
ipcMain.handle('deleteBeat', async (e, name) => {
  const f = folder();
  if (!f || !okName(name)) return 'error';
  try {
    await shell.trashItem(path.join(f, name));
    return 'ok';
  } catch (x) {
    return 'error';
  }
});

app.whenReady().then(createWindow);
app.on('window-all-closed', () => app.quit());
