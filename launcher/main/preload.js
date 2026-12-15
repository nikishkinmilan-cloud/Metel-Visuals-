'use strict';

const { contextBridge, ipcRenderer } = require('electron');

// The only surface the renderer can reach. Context isolation keeps the UI
// sandboxed from Node APIs.
contextBridge.exposeInMainWorld('metel', {
  validateLicense: (licenseKey) => ipcRenderer.invoke('license:validate', licenseKey),
  launchGame: () => ipcRenderer.invoke('app:launchGame')
});
