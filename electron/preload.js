const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('electronAPI', {
  getApiBase: () => ipcRenderer.invoke('get-api-base'),
  selectDirectory: () => ipcRenderer.invoke('select-directory'),
  saveBinaryFile: (defaultName, base64Data) =>
    ipcRenderer.invoke('save-binary-file', { defaultName, base64Data })
});
