const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('metelApi', {
  minimize: () => ipcRenderer.send('win-minimize'),
  close: () => ipcRenderer.send('win-close'),
  getAppInfo: () => ipcRenderer.invoke('get-app-info'),
  saveSettings: (patch) => ipcRenderer.invoke('save-settings', patch),
  verifyLicense: (payload) => ipcRenderer.invoke('verify-license', payload),
  logout: () => ipcRenderer.invoke('logout'),
  selectMcDir: () => ipcRenderer.invoke('select-mc-dir'),
  selectJavaBin: () => ipcRenderer.invoke('select-java-bin'),
  openFolder: (subfolder) => ipcRenderer.invoke('open-folder', subfolder),
  launchClient: (payload) => ipcRenderer.invoke('launch-client', payload),
  checkUpdates: () => ipcRenderer.invoke('check-updates'),
  downloadUpdate: () => ipcRenderer.invoke('download-update'),
  installUpdate: () => ipcRenderer.invoke('install-update'),
  searchModrinth: (payload) => ipcRenderer.invoke('search-modrinth', payload),
  installModrinthItem: (payload) => ipcRenderer.invoke('install-modrinth-item', payload),
  removeInstalledItem: (payload) => ipcRenderer.invoke('remove-installed-item', payload),
  onUpdateStatus: (cb) => ipcRenderer.on('update-status', (_e, data) => cb(data)),
  onLaunchProgress: (cb) => ipcRenderer.on('launch-progress', (_e, data) => cb(data)),
  onGameExit: (cb) => ipcRenderer.on('game-exit', (_e, data) => cb(data))
});
