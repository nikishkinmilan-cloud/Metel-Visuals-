const { app, BrowserWindow, ipcMain, dialog, shell } = require('electron');
const path = require('path');
const fs = require('fs');
const os = require('os');
const crypto = require('crypto');
const { autoUpdater } = require('electron-updater');
const { launchMinecraft, findJava21 } = require('./mcRunner');

let mainWindow;
let gameRunning = false;

const DEMO_KEYS = new Set(['METEL-DEMO-2026', 'METEL-2026', 'METEL-DEV']);

function getConfigPath() {
  return path.join(app.getPath('userData'), 'launcher-settings.json');
}

function getDefaultSettings() {
  const bundledCfgPath = path.join(__dirname, '..', '..', 'config.json');
  let bundled = {};
  try {
    bundled = JSON.parse(fs.readFileSync(bundledCfgPath, 'utf-8'));
  } catch {
    bundled = {};
  }
  return {
    authApiUrl: process.env.METEL_API_URL || bundled.authApiUrl || 'https://api.metel-visuals.example/api/auth/verify',
    minecraftVersion: bundled.minecraftVersion || '1.21.11',
    fabricLoaderVersion: bundled.fabricLoaderVersion || '0.19.2',
    mcDir: path.join(os.homedir(), '.minecraft'),
    ramMb: 4096,
    jvmArgs: '-XX:+UseG1GC -XX:+UnlockExperimentalVMOptions',
    nickname: 'MetelPlayer',
    javaPath: ''
  };
}

function loadSettings() {
  const defaults = getDefaultSettings();
  try {
    const saved = JSON.parse(fs.readFileSync(getConfigPath(), 'utf-8'));
    const merged = { ...defaults, ...saved };
    if (merged.fabricLoaderVersion === '0.18.1') {
      merged.fabricLoaderVersion = defaults.fabricLoaderVersion;
    }
    return merged;
  } catch {
    return defaults;
  }
}

function saveSettings(patch) {
  const current = loadSettings();
  const next = { ...current, ...patch };
  fs.mkdirSync(path.dirname(getConfigPath()), { recursive: true });
  fs.writeFileSync(getConfigPath(), JSON.stringify(next, null, 2), 'utf-8');
  return next;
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
    width: 1020,
    height: 640,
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
    sendUpdateStatus('latest', `v${app.getVersion()}`);
  });
  autoUpdater.on('download-progress', (prog) => {
    sendUpdateStatus('downloading', `Загрузка: ${Math.round(prog.percent)}%`, null, prog.percent);
  });
  autoUpdater.on('update-downloaded', () => {
    sendUpdateStatus('ready', 'Обновление готово');
  });
  autoUpdater.on('error', (err) => {
    const msg = String(err?.message || '');
    if (msg.includes('No published versions') || msg.includes('404')) {
      sendUpdateStatus('latest', `v${app.getVersion()}`);
    } else {
      sendUpdateStatus('error', `Ошибка: ${msg}`);
    }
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

ipcMain.handle('get-app-info', async () => {
  const settings = loadSettings();
  const modPath = getEmbeddedModPath();
  let savedSession = null;
  try {
    savedSession = JSON.parse(fs.readFileSync(getSessionFile(), 'utf-8'));
  } catch {
    savedSession = null;
  }

  let modsCount = 0;
  let packsCount = 0;
  try {
    modsCount = fs.readdirSync(path.join(settings.mcDir, 'mods')).filter((f) => f.endsWith('.jar')).length;
  } catch { modsCount = 0; }
  try {
    packsCount = fs.readdirSync(path.join(settings.mcDir, 'resourcepacks')).filter((f) => !f.startsWith('.')).length;
  } catch { packsCount = 0; }

  const javaInfo = await findJava21(settings.javaPath);

  return {
    version: app.getVersion(),
    settings,
    embeddedModExists: fs.existsSync(modPath),
    session: savedSession,
    javaDetected: javaInfo ? `Java ${javaInfo.major}` : null,
    modsCount,
    packsCount
  };
});

ipcMain.handle('save-settings', (_event, patch) => {
  return saveSettings(patch);
});

ipcMain.handle('verify-license', async (_event, { key, apiUrl, demoMode }) => {
  const settings = loadSettings();
  const endpoint = (apiUrl || settings.authApiUrl || '').trim();
  const normalizedKey = (key || '').trim();
  const isPlaceholderApi = !endpoint || endpoint.includes('metel-visuals.example');

  if (demoMode || (isPlaceholderApi && DEMO_KEYS.has(normalizedKey.toUpperCase()))) {
    const session = {
      key: normalizedKey || 'METEL-DEMO-2026',
      user: settings.nickname || 'MetelPlayer',
      expiresAt: 'Demo',
      verifiedAt: new Date().toISOString()
    };
    fs.writeFileSync(getSessionFile(), JSON.stringify(session, null, 2), 'utf-8');
    return { ok: true, session };
  }

  if (!normalizedKey) {
    return { ok: false, error: 'Введите ключ доступа.' };
  }
  if (isPlaceholderApi) {
    return {
      ok: false,
      error: 'Укажите URL сервера авторизации или используйте демо-доступ.'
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
      user: data.user || settings.nickname || 'MetelPlayer',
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
  const chosen = res.filePaths[0];
  saveSettings({ mcDir: chosen });
  return chosen;
});

ipcMain.handle('select-java-bin', async () => {
  const res = await dialog.showOpenDialog(mainWindow, {
    properties: ['openFile'],
    title: 'Выберите исполняемый файл java (Java 21+)'
  });
  if (res.canceled || res.filePaths.length === 0) return null;
  const chosen = res.filePaths[0];
  saveSettings({ javaPath: chosen });
  return chosen;
});

ipcMain.handle('open-folder', async (_event, subfolder) => {
  const settings = loadSettings();
  const target = subfolder ? path.join(settings.mcDir, subfolder) : settings.mcDir;
  fs.mkdirSync(target, { recursive: true });
  await shell.openPath(target);
  return { ok: true };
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
  if (gameRunning) {
    return { ok: false, error: 'Клиент уже запущен.' };
  }

  const settings = loadSettings();
  if (mcDir) settings.mcDir = mcDir;

  const embeddedMod = getEmbeddedModPath();
  if (!fs.existsSync(embeddedMod)) {
    return { ok: false, error: 'Встроенный модуль не найден в ресурсах лаунчера.' };
  }

  gameRunning = true;
  try {
    const result = await launchMinecraft({
      settings,
      embeddedModPath: embeddedMod,
      onProgress: (prog) => {
        if (mainWindow && !mainWindow.isDestroyed()) {
          mainWindow.webContents.send('launch-progress', prog);
        }
      },
      onExit: (code, errMsg) => {
        gameRunning = false;
        if (mainWindow && !mainWindow.isDestroyed()) {
          mainWindow.webContents.send('game-exit', { code, error: errMsg });
        }
      }
    });
    return { ok: true, pid: result.pid };
  } catch (err) {
    gameRunning = false;
    return { ok: false, error: err.message };
  }
});

// Modrinth Catalog: Mods & Resource Packs for 1.21.11
ipcMain.handle('search-modrinth', async (_event, { query, projectType }) => {
  const settings = loadSettings();
  const mcVer = settings.minecraftVersion || '1.21.11';
  const facets = projectType === 'resourcepack'
    ? `[["versions:${mcVer}"],["project_type:resourcepack"]]`
    : `[["versions:${mcVer}"],["categories:fabric"],["project_type:mod"]]`;

  const url = `https://api.modrinth.com/v2/search?query=${encodeURIComponent(query || '')}&facets=${encodeURIComponent(facets)}&limit=18&index=downloads`;
  try {
    const res = await fetch(url, {
      headers: { 'User-Agent': 'MetelVisualsLauncher/1.0.0 (github.com/nikishkinmilan-cloud/Metel-Visuals-)' }
    });
    if (!res.ok) {
      return { ok: false, error: `Modrinth API HTTP ${res.status}`, hits: [] };
    }
    const data = await res.json();
    const targetFolder = projectType === 'resourcepack'
      ? path.join(settings.mcDir, 'resourcepacks')
      : path.join(settings.mcDir, 'mods');

    let existingFiles = [];
    try {
      existingFiles = fs.readdirSync(targetFolder);
    } catch {
      existingFiles = [];
    }

    const hits = (data.hits || []).map((item) => {
      const slugLower = (item.slug || '').toLowerCase();
      const installedFile = existingFiles.find((f) => f.toLowerCase().includes(slugLower));
      return {
        id: item.project_id,
        slug: item.slug,
        title: item.title,
        description: item.description,
        iconUrl: item.icon_url,
        downloads: item.downloads,
        author: item.author,
        installedFile: installedFile || null
      };
    });
    return { ok: true, hits };
  } catch (err) {
    return { ok: false, error: err.message, hits: [] };
  }
});

ipcMain.handle('install-modrinth-item', async (_event, { projectId, projectType, slug }) => {
  const settings = loadSettings();
  const mcVer = settings.minecraftVersion || '1.21.11';
  const loadersParam = projectType === 'resourcepack' ? '' : `&loaders=${encodeURIComponent('["fabric"]')}`;
  const url = `https://api.modrinth.com/v2/project/${projectId}/version?game_versions=${encodeURIComponent(`["${mcVer}"]`)}${loadersParam}`;

  try {
    const res = await fetch(url, {
      headers: { 'User-Agent': 'MetelVisualsLauncher/1.0.0' }
    });
    if (!res.ok) {
      return { ok: false, error: `Не удалось получить файлы версии (HTTP ${res.status})` };
    }
    const versions = await res.json();
    if (!Array.isArray(versions) || versions.length === 0) {
      return { ok: false, error: `Нет совместимой версии для ${mcVer}` };
    }

    const primaryFile = versions[0].files?.find((f) => f.primary) || versions[0].files?.[0];
    if (!primaryFile || !primaryFile.url) {
      return { ok: false, error: 'Файл для скачивания не найден' };
    }

    const folder = projectType === 'resourcepack'
      ? path.join(settings.mcDir, 'resourcepacks')
      : path.join(settings.mcDir, 'mods');
    fs.mkdirSync(folder, { recursive: true });

    const fileRes = await fetch(primaryFile.url, {
      headers: { 'User-Agent': 'MetelVisualsLauncher/1.0.0' }
    });
    if (!fileRes.ok) {
      return { ok: false, error: `Ошибка скачивания файла (HTTP ${fileRes.status})` };
    }
    const buf = Buffer.from(await fileRes.arrayBuffer());
    const destName = primaryFile.filename || `${slug}-${mcVer}.${projectType === 'resourcepack' ? 'zip' : 'jar'}`;
    fs.writeFileSync(path.join(folder, destName), buf);
    return { ok: true, filename: destName };
  } catch (err) {
    return { ok: false, error: err.message };
  }
});

ipcMain.handle('remove-installed-item', async (_event, { projectType, filename }) => {
  const settings = loadSettings();
  const folder = projectType === 'resourcepack'
    ? path.join(settings.mcDir, 'resourcepacks')
    : path.join(settings.mcDir, 'mods');
  try {
    const target = path.join(folder, filename);
    if (fs.existsSync(target)) {
      fs.unlinkSync(target);
    }
    return { ok: true };
  } catch (err) {
    return { ok: false, error: err.message };
  }
});
