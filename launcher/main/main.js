'use strict';

const path = require('path');
const { app, BrowserWindow, ipcMain } = require('electron');
const { CONFIG } = require('./config');
const { OfflineLicenseValidator } = require('./license/offline-license-validator');
const { RemoteLicenseValidator } = require('./license/remote-license-validator');

// Single active validator; swap to RemoteLicenseValidator once the license
// server is live and config.license.remoteValidation is true.
const validator = CONFIG.license.remoteValidation
  ? new RemoteLicenseValidator(CONFIG.license)
  : new OfflineLicenseValidator();

function createWindow() {
  const win = new BrowserWindow({
    width: 960,
    height: 640,
    minWidth: 720,
    minHeight: 520,
    backgroundColor: '#0b1220',
    title: CONFIG.appName,
    icon: path.join(__dirname, '..', 'assets', 'icon.png'),
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true
    }
  });
  win.setMenuBarVisibility(false);
  win.loadFile(path.join(__dirname, '..', 'renderer', 'index.html'));
}

ipcMain.handle('license:validate', async (_event, licenseKey) => {
  try {
    return await validator.validate(licenseKey);
  } catch (error) {
    // Surface failures to the renderer instead of swallowing them.
    return { status: 'invalid', license: null, detail: `Validation failed: ${error.message}` };
  }
});

ipcMain.handle('app:launchGame', async () => {
  // Placeholder by design: game launch is wired in a later milestone.
  return {
    launched: false,
    message: 'Game launch is not connected yet — it will be wired up in the next step.'
  };
});

app.whenReady().then(() => {
  createWindow();
  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow();
  });
});

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit();
});
