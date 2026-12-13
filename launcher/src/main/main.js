const { app, BrowserWindow, ipcMain, dialog } = require('electron');
const path = require('path');
const fs = require('fs');
const os = require('os');
const crypto = require('crypto');
const { spawn } = require('child_process');
const { autoUpdater } = require('electron-updater');

let mainWindow;

const DEMO_KEYS = new Set(['METEL-DEMO-2026', 'METEL-2026', 'METEL-DEV']);

function getConfig() {
  const cfgPath = path.join(__dirname, '..', '..', 'config.json');
  try {
    return JSON.parse(fs.readFileSync(cfgPath, 'utf-8'));
  } catch {
    return {
      authApiUrl: process.env.METEL_API_URL || 'https://api.metel-visuals.example/api/auth/verify',
      minecraftVersion: '1.21.11',
      fabricLoaderVersion: '0.18.1'
    };
  }
}

function getHwid() {
  const raw = `${os.hostname()}|${os.platform()}|${os.arch()}|${os.userInfo().username}`;
  return crypto.createHash('sha256').update(raw).digest('hex').slice(0, 32);
}

function getEmbeddedModPath() {
  if (app.isPackaged) {
    return path.join(process.resourcesPath, 'mod', 'metel-visuals.jar');
  }
  return path.join(__dirname, '..', '..', 'resources', 'mod', 'metel-visuals.jar');
}

function getSessionFile() {
  return path.join(app.getPath('userData'), 'session.json');
}

function createWindow() {
  mainWindow = new BrowserWindow({
    width: 920,
    height: 580,
    resizable: false,
    frame: false,
    transparent: true,
    backgroundColor: '#00000000',
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false
    }
  });

  mainWindow.loadFile(path.join(__dirname, '..', 'renderer', 'index.html'));
  setupAutoUpdater();
}

function setupAutoUpdater() {
  autoUpdater.autoDownload = false;

  autoUpdater.on('checking-for-update', () => {
    sendUpdateStatus('checking', 'Проверка обновлений...');
  });
  autoUpdater.on('update-available', (info) => {
    sendUpdateStatus('available', `Доступна версия ${info.version}`, info.version);
  });
  autoUpdater.on('update-not-available', () => {
    sendUpdateStatus('latest', `Установлена последняя версия (${app.getVersion()})`);
  });
  autoUpdater.on('download-progress', (prog) => {
    sendUpdateStatus('downloading', `Загрузка обновления: ${Math.round(prog.percent)}%`, null, prog.percent);
  });
  autoUpdater.on('update-downloaded', () => {
    sendUpdateStatus('ready', 'Обновление готово. Перезапустите лаунчер.');
  });
  autoUpdater.on('error', (err) => {
    sendUpdateStatus('error', `Ошибка обновления: ${err.message}`);
  });
}

function sendUpdateStatus(state, message, version = null, progress = 0) {
  if (mainWindow && !mainWindow.isDestroyed()) {
    mainWindow.webContents.send('update-status', { state, message, version, progress });
  }
}

app.whenReady().then(createWindow);

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit();
});

ipcMain.on('win-minimize', () => mainWindow?.minimize());
ipcMain.on('win-close', () => mainWindow?.close());

ipcMain.handle('get-app-info', () => {
  const cfg = getConfig();
  const modPath = getEmbeddedModPath();
  let savedSession = null;
  try {
    savedSession = JSON.parse(fs.readFileSync(getSessionFile(), 'utf-8'));
  } catch {
    savedSession = null;
  }
  return {
    version: app.getVersion(),
    minecraftVersion: cfg.minecraftVersion,
    authApiUrl: process.env.METEL_API_URL || cfg.authApiUrl,
    embeddedModExists: fs.existsSync(modPath),
    defaultMcDir: path.join(os.homedir(), '.minecraft'),
    session: savedSession
  };
});

ipcMain.handle('verify-license', async (_event, { key, apiUrl, demoMode }) => {
  const cfg = getConfig();
  const endpoint = (apiUrl || process.env.METEL_API_URL || cfg.authApiUrl || '').trim();
  const normalizedKey = (key || '').trim();
  const isPlaceholderApi = !endpoint || endpoint.includes('metel-visuals.example');

  if (demoMode || (isPlaceholderApi && DEMO_KEYS.has(normalizedKey.toUpperCase()))) {
    const session = {
      key: normalizedKey || 'METEL-DEMO-2026',
      user: 'Metel User (Demo)',
      expiresAt: 'Demo Mode',
      verifiedAt: new Date().toISOString()
    };
    fs.writeFileSync(getSessionFile(), JSON.stringify(session, null, 2), 'utf-8');
    return { ok: true, session };
  }

  if (!normalizedKey) {
    return { ok: false, error: 'Введите лицензионный ключ или нажмите «Демо-вход».' };
  }
  if (isPlaceholderApi) {
    return {
      ok: false,
      error: 'Укажите рабочий URL вашего API-сервера или используйте ключ METEL-DEMO-2026 / «Демо-вход».'
    };
  }

  try {
    const res = await fetch(endpoint, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        key: normalizedKey,
        hwid: getHwid(),
        clientVersion: app.getVersion()
      })
    });
    const data = await res.json().catch(() => ({}));
    if (!res.ok || !data.valid) {
      return { ok: false, error: data.message || `Ключ отклонён (HTTP ${res.status})` };
    }
    const session = {
      key: normalizedKey,
      user: data.user || 'Metel User',
      expiresAt: data.expiresAt || 'Lifetime',
      verifiedAt: new Date().toISOString()
    };
    fs.writeFileSync(getSessionFile(), JSON.stringify(session, null, 2), 'utf-8');
    return { ok: true, session };
  } catch (err) {
    return { ok: false, error: `Ошибка сети: ${err.message}` };
  }
});

ipcMain.handle('logout', () => {
  try {
    fs.unlinkSync(getSessionFile());
  } catch {
    // ignore
  }
  return { ok: true };
});

ipcMain.handle('select-mc-dir', async () => {
  const res = await dialog.showOpenDialog(mainWindow, {
    properties: ['openDirectory'],
    title: 'Выберите папку .minecraft'
  });
  if (res.canceled || res.filePaths.length === 0) return null;
  return res.filePaths[0];
});

ipcMain.handle('check-updates', async () => {
  try {
    await autoUpdater.checkForUpdates();
    return { ok: true };
  } catch (err) {
    return { ok: false, error: err.message };
  }
});

ipcMain.handle('download-update', async () => {
  try {
    await autoUpdater.downloadUpdate();
    return { ok: true };
  } catch (err) {
    return { ok: false, error: err.message };
  }
});

ipcMain.handle('install-update', () => {
  autoUpdater.quitAndInstall();
});

ipcMain.handle('launch-client', async (_event, { mcDir }) => {
  const embeddedMod = getEmbeddedModPath();
  if (!fs.existsSync(embeddedMod)) {
    return { ok: false, error: 'Встроенный модуль Metel Visuals не найден в ресурсах лаунчера.' };
  }

  const targetDir = mcDir || path.join(os.homedir(), '.minecraft');
  const runtimeDir = path.join(app.getPath('userData'), 'runtime-mods');
  fs.mkdirSync(runtimeDir, { recursive: true });
  const runtimeMod = path.join(runtimeDir, 'metel-visuals-active.jar');
  fs.copyFileSync(embeddedMod, runtimeMod);

  const modsDir = path.join(targetDir, 'mods');
  fs.mkdirSync(modsDir, { recursive: true });
  const deployedJar = path.join(modsDir, '.metel-visuals-runtime.jar');
  fs.copyFileSync(embeddedMod, deployedJar);

  const candidates = ['minecraft-launcher', 'prismlauncher', 'modrinth-app'];
  for (const bin of candidates) {
    try {
      const child = spawn(bin, [], { detached: true, stdio: 'ignore' });
      child.unref();
      return {
        ok: true,
        message: `Metel Visuals подготовлен и запущен (${bin}). Зайдите в профиль Fabric 1.21.11.`
      };
    } catch {
      // try next launcher binary
    }
  }

  return {
    ok: true,
    message: 'Мод синхронизирован из встроенных ресурсов лаунчера. Запустите ваш профиль Fabric 1.21.11.'
  };
});
