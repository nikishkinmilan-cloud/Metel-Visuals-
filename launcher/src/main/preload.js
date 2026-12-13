const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('metelApi', {
  minimize: () => ipcRenderer.send('win-minimize'),
  close: () => ipcRenderer.send('win-close'),
  getAppInfo: () => ipcRenderer.invoke('get-app-info'),
  saveSettings: (patch) => ipcRenderer.invoke('save-settings', patch),
  verifyLicense: (payload) => ipcRenderer.invoke('verify-license', payload),
  logout: () => ipcRenderer.invoke('logout'),
  selectMcDir: () => ipcRenderer.invoke('select-mc-dir'),
  openFolder: (sub) => ipcRenderer.invoke('open-folder', sub),
  checkUpdates: () => ipcRenderer.invoke('check-updates'),
  downloadUpdate: () => ipcRenderer.invoke('download-update'),
  installUpdate: () => ipcRenderer.invoke('install-update'),
  launchClient: (payload) => ipcRenderer.invoke('launch-client', payload),
  searchModrinth: (payload) => ipcRenderer.invoke('search-modrinth', payload),
  installModrinthItem: (payload) => ipcRenderer.invoke('install-modrinth-item', payload),
  removeInstalledItem: (payload) => ipcRenderer.invoke('remove-installed-item', payload),
  onUpdateStatus: (cb) => ipcRenderer.on('update-status', (_e, data) => cb(data))
});
