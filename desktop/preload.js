// What the page may ask the desktop app for: window.pkHost (same methods as the Android bridge).
const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('pkHost', {
  // kind: 'beats' or 'songs' (each has its own folder)
  pickFolder: kind => ipcRenderer.invoke('pickFolder', String(kind)),                          // Promise<boolean>
  folderName: kind => ipcRenderer.sendSync('folderName', String(kind)),
  listBeats: kind => ipcRenderer.sendSync('listBeats', String(kind)),
  writeBeat: (file, data, kind) => ipcRenderer.sendSync('writeBeat', String(file), String(data), String(kind)),
  deleteBeat: (file, kind) => ipcRenderer.invoke('deleteBeat', String(file), String(kind)),    // Promise<"ok"|"error">
  setPlaying: () => {},                                               // nothing needed on desktop
});
