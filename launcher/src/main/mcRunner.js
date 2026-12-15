const fs = require('fs');
const path = require('path');
const http = require('http');
const crypto = require('crypto');
const { spawn, execFile } = require('child_process');
const AdmZip = require('adm-zip');

const K_PARTS = [
  0x4d ^ 0x19, 0x33 ^ 0x19, 0x74 ^ 0x19, 0x33 ^ 0x19, 0x6c ^ 0x19,
  0x5f ^ 0x19, 0x56 ^ 0x19, 0x31 ^ 0x19, 0x73 ^ 0x19, 0x75 ^ 0x19,
  0x61 ^ 0x19, 0x6c ^ 0x19, 0x73 ^ 0x19, 0x2d ^ 0x19, 0x32 ^ 0x19,
  0x30 ^ 0x19, 0x32 ^ 0x19, 0x36 ^ 0x19, 0x21 ^ 0x19, 0x4b ^ 0x19,
  0x78 ^ 0x19, 0x39 ^ 0x19, 0x51 ^ 0x19, 0x70 ^ 0x19
];

function deriveKey() {
  return Buffer.from(K_PARTS.map((b) => b ^ 0x19));
}

function hmacSha256(keyBuf, text) {
  return crypto.createHmac('sha256', keyBuf).update(text, 'utf8').digest('hex');
}

function startHandshakeServer(hwid) {
  return new Promise((resolve, reject) => {
    const keyBuf = deriveKey();
    const token = crypto.randomBytes(16).toString('hex');
    const sig = hmacSha256(keyBuf, `${token}|${hwid}`);

    const server = http.createServer((req, res) => {
      try {
        const reqUrl = new URL(req.url, 'http://127.0.0.1');
        if (reqUrl.pathname !== '/handshake') {
          res.writeHead(404);
          res.end();
          return;
        }
        const qToken = reqUrl.searchParams.get('token') || '';
        const qNonce = reqUrl.searchParams.get('nonce') || '';
        const qHwid = reqUrl.searchParams.get('hwid') || '';

        if (qToken !== token || qHwid !== hwid || !qNonce) {
          res.writeHead(403);
          res.end('denied');
          return;
        }
        const reply = hmacSha256(keyBuf, `${token}:${qNonce}:${hwid}`);
        res.writeHead(200, { 'Content-Type': 'text/plain' });
        res.end(reply);
      } catch {
        res.writeHead(500);
        res.end();
      }
    });

    server.on('error', reject);
    server.listen(0, '127.0.0.1', () => {
      const addr = server.address();
      resolve({
        port: addr.port,
        token,
        sig,
        hwid,
        close: () => {
          try {
            server.close();
          } catch {
            // ignore
          }
        }
      });
    });
  });
}

function resolveExecutable(binPath) {
  return new Promise((resolve) => {
    if (!binPath) return resolve(null);
    if (path.isAbsolute(binPath)) {
      try {
        const real = fs.realpathSync(binPath);
        if (fs.statSync(real).isFile()) return resolve(real);
      } catch {
        return resolve(null);
      }
      return resolve(null);
    }
    execFile('which', [binPath], (err, stdout) => {
      if (err || !stdout) return resolve(null);
      const found = stdout.trim().split('\n')[0];
      try {
        const real = fs.realpathSync(found);
        if (fs.statSync(real).isFile()) return resolve(real);
      } catch {
        return resolve(null);
      }
      resolve(null);
    });
  });
}

function checkJavaBinary(binPath) {
  return new Promise((resolve) => {
    if (!binPath) return resolve(null);
    execFile(binPath, ['-version'], (err, stdout, stderr) => {
      if (err) return resolve(null);
      const out = `${stderr || ''}\n${stdout || ''}`;
      const match = out.match(/version\s+"(\d+)(?:\.(\d+))?/);
      if (!match) return resolve(null);
      const major = parseInt(match[1], 10);
      if (major >= 21) {
        resolve({ path: binPath, major });
      } else {
        resolve(null);
      }
    });
  });
}

async function findJava21(customPath) {
  const candidates = [];
  if (customPath && customPath.trim()) {
    const trimmed = customPath.trim();
    try {
      if (fs.existsSync(trimmed) && fs.statSync(trimmed).isDirectory()) {
        candidates.push(path.join(trimmed, 'bin', 'java'));
      } else {
        candidates.push(trimmed);
      }
    } catch {
      candidates.push(trimmed);
    }
  }
  if (process.env.JAVA_HOME) {
    candidates.push(path.join(process.env.JAVA_HOME, 'bin', 'java'));
  }

  try {
    const jvmDir = '/usr/lib/jvm';
    if (fs.existsSync(jvmDir)) {
      for (const entry of fs.readdirSync(jvmDir)) {
        candidates.push(path.join(jvmDir, entry, 'bin', 'java'));
      }
    }
  } catch {
    // ignore
  }

  candidates.push('/usr/bin/java', 'java');

  const seen = new Set();
  for (const cand of candidates) {
    if (!cand) continue;
    const resolved = await resolveExecutable(cand);
    if (!resolved || seen.has(resolved)) continue;
    seen.add(resolved);
    const info = await checkJavaBinary(resolved);
    if (info) return info;
  }
  return null;
}

function mavenToPath(coord) {
  const [group, artifact, version, classifier] = coord.split(':');
  const groupPath = group.replace(/\./g, '/');
  const suffix = classifier ? `-${classifier}` : '';
  return `${groupPath}/${artifact}/${version}/${artifact}-${version}${suffix}.jar`;
}

function rulesAllowLinux(rules) {
  if (!Array.isArray(rules) || rules.length === 0) return true;
  let allowed = false;
  for (const rule of rules) {
    const osMatch = !rule.os || rule.os.name === 'linux';
    if (osMatch) {
      allowed = rule.action === 'allow';
    }
  }
  return allowed;
}

function fileSha1(filePath) {
  return new Promise((resolve) => {
    try {
      const hash = crypto.createHash('sha1');
      const stream = fs.createReadStream(filePath);
      stream.on('data', (chunk) => hash.update(chunk));
      stream.on('end', () => resolve(hash.digest('hex')));
      stream.on('error', () => resolve(null));
    } catch {
      resolve(null);
    }
  });
}

async function downloadFile(url, destPath, expectedSha1 = null) {
  if (fs.existsSync(destPath)) {
    if (!expectedSha1) return;
    const actual = await fileSha1(destPath);
    if (actual === expectedSha1) return;
  }
  fs.mkdirSync(path.dirname(destPath), { recursive: true });
  let lastErr;
  for (let attempt = 0; attempt < 2; attempt++) {
    try {
      const res = await fetch(url, {
        headers: { 'User-Agent': 'MetelLauncher/1.0.0' }
      });
      if (!res.ok) throw new Error(`HTTP ${res.status} for ${url}`);
      const buf = Buffer.from(await res.arrayBuffer());
      fs.writeFileSync(destPath, buf);
      return;
    } catch (err) {
      lastErr = err;
    }
  }
  throw lastErr;
}

async function runPool(items, concurrency, worker) {
  let idx = 0;
  async function next() {
    while (idx < items.length) {
      const current = items[idx++];
      await worker(current);
    }
  }
  const workers = Array.from({ length: Math.min(concurrency, items.length) }, next);
  await Promise.all(workers);
}

function offlineUuid(username) {
  const md5 = crypto.createHash('md5').update(`OfflinePlayer:${username}`, 'utf8').digest();
  md5[6] = (md5[6] & 0x0f) | 0x30;
  md5[8] = (md5[8] & 0x3f) | 0x80;
  const hex = md5.toString('hex');
  return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20, 32)}`;
}

async function ensureFabricApi(mcDir, mcVer, embeddedModPath, emit) {
  const modsDir = path.join(mcDir, 'mods');
  fs.mkdirSync(modsDir, { recursive: true });

  const oldRuntime = path.join(modsDir, '.metel-visuals-runtime.jar');
  if (fs.existsSync(oldRuntime)) {
    try { fs.unlinkSync(oldRuntime); } catch { /* ignore */ }
  }

  const existing = fs.readdirSync(modsDir);
  if (existing.some((f) => f.toLowerCase().includes('fabric-api') && f.endsWith('.jar'))) {
    return;
  }

  if (embeddedModPath) {
    const modDir = path.dirname(embeddedModPath);
    if (fs.existsSync(modDir)) {
      const bundledApi = fs.readdirSync(modDir).find((f) => f.toLowerCase().includes('fabric-api') && f.endsWith('.jar'));
      if (bundledApi) {
        emit('Проверка Fabric API', 18, `Установка встроенного ${bundledApi}...`);
        fs.copyFileSync(path.join(modDir, bundledApi), path.join(modsDir, bundledApi));
        return;
      }
    }
  }

  emit('Проверка Fabric API', 18, 'Скачивание Fabric API для 1.21.11...');
  const url = `https://api.modrinth.com/v2/project/P7dR8mSH/version?game_versions=${encodeURIComponent(`["${mcVer}"]`)}&loaders=${encodeURIComponent('["fabric"]')}`;
  const res = await fetch(url, { headers: { 'User-Agent': 'MetelLauncher/1.0.0' } });
  if (!res.ok) return;
  const versions = await res.json();
  const primary = versions?.[0]?.files?.find((f) => f.primary) || versions?.[0]?.files?.[0];
  if (primary?.url) {
    await downloadFile(primary.url, path.join(modsDir, primary.filename), primary.hashes?.sha1 || null);
  }
}

async function launchMinecraft({ settings, embeddedModPath, onProgress, onExit }) {
  const emit = (stage, percent, detail) => {
    if (onProgress) onProgress({ stage, percent, detail });
  };

  const mcVer = settings.minecraftVersion || '1.21.11';
  let loaderVer = settings.fabricLoaderVersion || '0.19.2';
  try {
    const lRes = await fetch(`https://meta.fabricmc.net/v2/versions/loader/${mcVer}`);
    if (lRes.ok) {
      const loaders = await lRes.json();
      const best = loaders.find((x) => x.loader && x.loader.stable) || loaders[0];
      if (best?.loader?.version) {
        loaderVer = best.loader.version;
      }
    }
  } catch {
    if (loaderVer === '0.18.1') loaderVer = '0.19.2';
  }
  const rawMcDir = settings.mcDir || path.join(require('os').homedir(), '.minecraft');
  fs.mkdirSync(rawMcDir, { recursive: true });
  const mcDir = fs.realpathSync(rawMcDir);
  if (!fs.statSync(mcDir).isDirectory()) {
    throw new Error(`Путь игры не является папкой: ${mcDir}`);
  }

  const ramMb = Number(settings.ramMb) || 4096;
  const nickname = (settings.nickname || 'MetelPlayer').trim() || 'MetelPlayer';

  emit('Поиск Java 21', 4, 'Проверка установленной Java 21+...');
  const javaInfo = await findJava21(settings.javaPath);
  if (!javaInfo) {
    throw new Error('Java 21 не найдена. Установите OpenJDK 21 (sudo apt install openjdk-21-jre) или укажите путь к java в Настройках.');
  }

  // 1. Version metadata
  emit('Загрузка метаданных', 10, `Получение профиля Minecraft ${mcVer} и Fabric ${loaderVer}...`);
  const verJsonPath = path.join(mcDir, 'versions', mcVer, `${mcVer}.json`);
  let vanillaMeta;
  if (fs.existsSync(verJsonPath)) {
    vanillaMeta = JSON.parse(fs.readFileSync(verJsonPath, 'utf-8'));
  } else {
    const manifestRes = await fetch('https://piston-meta.mojang.com/mc/game/version_manifest_v2.json');
    if (!manifestRes.ok) throw new Error('Не удалось загрузить манифест версий Mojang');
    const manifest = await manifestRes.json();
    const verEntry = manifest.versions.find((v) => v.id === mcVer);
    if (!verEntry) throw new Error(`Версия ${mcVer} не найдена в манифесте Mojang`);
    const metaRes = await fetch(verEntry.url);
    vanillaMeta = await metaRes.json();
    fs.mkdirSync(path.dirname(verJsonPath), { recursive: true });
    fs.writeFileSync(verJsonPath, JSON.stringify(vanillaMeta, null, 2));
  }

  const fabricId = `fabric-loader-${loaderVer}-${mcVer}`;
  const fabricJsonPath = path.join(mcDir, 'versions', fabricId, `${fabricId}.json`);
  let fabricMeta;
  if (fs.existsSync(fabricJsonPath)) {
    fabricMeta = JSON.parse(fs.readFileSync(fabricJsonPath, 'utf-8'));
  } else {
    const fRes = await fetch(`https://meta.fabricmc.net/v2/versions/loader/${mcVer}/${loaderVer}/profile/json`);
    if (!fRes.ok) throw new Error(`Не удалось получить профиль Fabric ${loaderVer} для ${mcVer}`);
    fabricMeta = await fRes.json();
    fs.mkdirSync(path.dirname(fabricJsonPath), { recursive: true });
    fs.writeFileSync(fabricJsonPath, JSON.stringify(fabricMeta, null, 2));
  }

  // 2. Fabric API
  await ensureFabricApi(mcDir, mcVer, embeddedModPath, emit);

  // 3. Client JAR
  const clientJarPath = path.join(mcDir, 'versions', mcVer, `${mcVer}.jar`);
  emit('Клиент игры', 22, `Проверка ${mcVer}.jar...`);
  await downloadFile(vanillaMeta.downloads.client.url, clientJarPath, vanillaMeta.downloads.client.sha1);

  // 4. Libraries
  const libTasks = [];
  const cpEntries = [];
  const seenCoords = new Set();
  const nativesDir = path.join(mcDir, 'versions', mcVer, 'natives');
  fs.mkdirSync(nativesDir, { recursive: true });
  const nativeJarsToExtract = [];

  for (const lib of vanillaMeta.libraries || []) {
    if (!rulesAllowLinux(lib.rules)) continue;
    const artifact = lib.downloads?.artifact;
    if (artifact?.url && artifact?.path) {
      const dest = path.join(mcDir, 'libraries', artifact.path);
      cpEntries.push(dest);
      seenCoords.add(lib.name);
      libTasks.push({ url: artifact.url, dest, sha1: artifact.sha1 });
    }
    const nativeKey = lib.natives?.linux;
    if (nativeKey && lib.downloads?.classifiers?.[nativeKey]) {
      const nat = lib.downloads.classifiers[nativeKey];
      const dest = path.join(mcDir, 'libraries', nat.path);
      libTasks.push({ url: nat.url, dest, sha1: nat.sha1 });
      nativeJarsToExtract.push(dest);
    }
  }

  for (const flib of fabricMeta.libraries || []) {
    const relPath = mavenToPath(flib.name);
    const dest = path.join(mcDir, 'libraries', relPath);
    if (!seenCoords.has(flib.name)) {
      cpEntries.push(dest);
      seenCoords.add(flib.name);
    }
    const baseUrl = (flib.url || 'https://maven.fabricmc.net/').replace(/\/?$/, '/');
    libTasks.push({ url: `${baseUrl}${relPath}`, dest, sha1: null });
  }

  let libsDone = 0;
  emit('Библиотеки', 28, `Проверка библиотек (0/${libTasks.length})...`);
  await runPool(libTasks, 8, async (task) => {
    await downloadFile(task.url, task.dest, task.sha1);
    libsDone++;
    if (libsDone % 10 === 0 || libsDone === libTasks.length) {
      const pct = 28 + Math.round((libsDone / libTasks.length) * 24);
      emit('Библиотеки', pct, `Библиотеки: ${libsDone}/${libTasks.length}`);
    }
  });

  for (const nJar of nativeJarsToExtract) {
    try {
      const zip = new AdmZip(nJar);
      zip.extractAllTo(nativesDir, true);
    } catch {
      // ignore non-critical native extraction
    }
  }

  cpEntries.push(clientJarPath);

  // 5. Assets
  const assetIndex = vanillaMeta.assetIndex;
  const assetsDir = path.join(mcDir, 'assets');
  const indexPath = path.join(assetsDir, 'indexes', `${assetIndex.id}.json`);
  emit('Ресурсы игры', 55, 'Загрузка индекса ассетов...');
  await downloadFile(assetIndex.url, indexPath, assetIndex.sha1);
  const indexData = JSON.parse(fs.readFileSync(indexPath, 'utf-8'));
  const objects = Object.values(indexData.objects || {});
  const missingAssets = [];
  for (const obj of objects) {
    const prefix = obj.hash.slice(0, 2);
    const dest = path.join(assetsDir, 'objects', prefix, obj.hash);
    if (!fs.existsSync(dest)) {
      missingAssets.push({
        url: `https://resources.download.minecraft.net/${prefix}/${obj.hash}`,
        dest,
        sha1: obj.hash
      });
    }
  }

  if (missingAssets.length > 0) {
    let assetsDone = 0;
    emit('Ресурсы игры', 58, `Скачивание ассетов: 0/${missingAssets.length}`);
    await runPool(missingAssets, 16, async (task) => {
      await downloadFile(task.url, task.dest, task.sha1);
      assetsDone++;
      if (assetsDone % 40 === 0 || assetsDone === missingAssets.length) {
        const pct = 58 + Math.round((assetsDone / missingAssets.length) * 34);
        emit('Ресурсы игры', pct, `Скачивание ассетов: ${assetsDone}/${missingAssets.length}`);
      }
    });
  }

  // 6. Start protected handshake server
  emit('Защита и запуск', 95, 'Инициализация защищённой сессии...');
  const hwid = crypto.createHash('sha256')
    .update(`${require('os').hostname()}|${process.platform}|${process.arch}|${require('os').userInfo().username}`)
    .digest('hex')
    .slice(0, 32);
  const handshake = await startHandshakeServer(hwid);

  const extraJvm = (settings.jvmArgs || '')
    .split(/\s+/)
    .map((s) => s.trim())
    .filter(Boolean);

  const jvmArgs = [
    `-Xmx${ramMb}M`,
    '-Xms512M',
    ...extraJvm,
    `-Djava.library.path=${nativesDir}`,
    `-Dfabric.addMods=${embeddedModPath}`,
    `-Dmetel.port=${handshake.port}`,
    `-Dmetel.token=${handshake.token}`,
    `-Dmetel.sig=${handshake.sig}`,
    `-Dmetel.hwid=${handshake.hwid}`,
    '-cp',
    cpEntries.join(path.delimiter),
    fabricMeta.mainClass || 'net.fabricmc.loader.impl.launch.knot.KnotClient',
    '--username', nickname,
    '--version', mcVer,
    '--gameDir', mcDir,
    '--assetsDir', assetsDir,
    '--assetIndex', assetIndex.id,
    '--uuid', offlineUuid(nickname),
    '--accessToken', '0',
    '--userType', 'legacy',
    '--versionType', 'Metel'
  ];

  emit('Запуск', 100, 'Minecraft 1.21.11 запущен');

  const child = spawn(javaInfo.path, jvmArgs, {
    cwd: mcDir,
    detached: false,
    stdio: ['ignore', 'pipe', 'pipe']
  });

  let stderrTail = '';
  child.stderr.on('data', (chunk) => {
    stderrTail = (stderrTail + chunk.toString()).slice(-800);
  });

  child.on('error', (err) => {
    handshake.close();
    if (onExit) onExit(-1, `${err.message} (${javaInfo.path} @ ${mcDir})`);
  });

  child.on('exit', (code) => {
    handshake.close();
    if (onExit) onExit(code ?? 0, code && code !== 0 ? stderrTail.trim() : null);
  });

  return { pid: child.pid };
}

module.exports = {
  launchMinecraft,
  findJava21
};
