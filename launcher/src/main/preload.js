const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('metelApi', {
  minimize: () => ipcRenderer.send('win-minimize'),
  close: () => ipcRenderer.send('win-close'),
  getAppInfo: () => ipcRenderer.invoke('get-app-info'),
  verifyLicense: (payload) => ipcRenderer.invoke('verify-license', payload),
  logout: () => ipcRenderer.invoke('logout'),
  selectMcDir: () => ipcRenderer.invoke('select-mc-dir'),
  checkUpdates: () => ipcRenderer.invoke('check-updates'),
  downloadUpdate: () => ipcRenderer.invoke('download-update'),
  installUpdate: () => ipcRenderer.invoke('install-update'),
  launchClient: (payload) => ipcRenderer.invoke('launch-client', payload),
  onUpdateStatus: (cb) => ipcRenderer.on('update-status', (_e, data) => cb(data))
});
