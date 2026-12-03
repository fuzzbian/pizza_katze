// What the page may ask the desktop app for: window.pkHost (same methods as the Android bridge).
const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('pkHost', {
  pickFolder: () => ipcRenderer.invoke('pickFolder'),                 // Promise<boolean>
  folderName: () => ipcRenderer.sendSync('folderName'),
  listBeats: () => ipcRenderer.sendSync('listBeats'),
  writeBeat: (file, data) => ipcRenderer.sendSync('writeBeat', String(file), String(data)),
  deleteBeat: file => ipcRenderer.invoke('deleteBeat', String(file)), // Promise<"ok"|"error">
  setPlaying: () => {},                                               // nothing needed on desktop
});
