const loginView = document.getElementById('loginView');
const dashboardView = document.getElementById('dashboardView');
const licenseKeyInput = document.getElementById('licenseKeyInput');
const apiUrlInput = document.getElementById('apiUrlInput');
const loginError = document.getElementById('loginError');
const loginBtn = document.getElementById('loginBtn');
const demoLoginBtn = document.getElementById('demoLoginBtn');
const logoutBtn = document.getElementById('logoutBtn');
const userName = document.getElementById('userName');
const userLicense = document.getElementById('userLicense');
const mcDirLabel = document.getElementById('mcDirLabel');
const modStatusLabel = document.getElementById('modStatusLabel');
const updateStatusLabel = document.getElementById('updateStatusLabel');
const browseDirBtn = document.getElementById('browseDirBtn');
const checkUpdateBtn = document.getElementById('checkUpdateBtn');
const launchBtn = document.getElementById('launchBtn');
const launchStatus = document.getElementById('launchStatus');

let currentMcDir = '';

document.getElementById('minBtn').addEventListener('click', () => window.metelApi.minimize());
document.getElementById('closeBtn').addEventListener('click', () => window.metelApi.close());

async function init() {
  const info = await window.metelApi.getAppInfo();
  document.getElementById('mcVersionBadge').textContent = info.minecraftVersion;
  apiUrlInput.value = info.authApiUrl || '';
  currentMcDir = localStorage.getItem('metel_mc_dir') || info.defaultMcDir;
  mcDirLabel.textContent = currentMcDir;
  modStatusLabel.textContent = info.embeddedModExists
    ? 'Встроен в лаунчер (готов)'
    : 'Не найден (требуется сборка)';
  updateStatusLabel.textContent = `Версия ${info.version}`;

  if (info.session) {
    showDashboard(info.session);
  }
}

function showDashboard(session) {
  userName.textContent = session.user || 'Metel User';
  userLicense.textContent = `Подписка: ${session.expiresAt || 'Active'}`;
  loginView.classList.remove('active');
  dashboardView.classList.add('active');
}

function showLogin() {
  dashboardView.classList.remove('active');
  loginView.classList.add('active');
}

loginBtn.addEventListener('click', async () => {
  loginError.classList.add('hidden');
  loginBtn.disabled = true;
  loginBtn.textContent = 'Проверка ключа...';

  const res = await window.metelApi.verifyLicense({
    key: licenseKeyInput.value,
    apiUrl: apiUrlInput.value,
    demoMode: false
  });

  loginBtn.disabled = false;
  loginBtn.textContent = 'Активировать и войти';

  if (!res.ok) {
    loginError.textContent = res.error;
    loginError.classList.remove('hidden');
    return;
  }
  showDashboard(res.session);
});

demoLoginBtn.addEventListener('click', async () => {
  loginError.classList.add('hidden');
  const res = await window.metelApi.verifyLicense({
    key: licenseKeyInput.value || 'METEL-DEMO-2026',
    apiUrl: apiUrlInput.value,
    demoMode: true
  });
  if (res.ok) {
    showDashboard(res.session);
  }
});

logoutBtn.addEventListener('click', async () => {
  await window.metelApi.logout();
  showLogin();
});

browseDirBtn.addEventListener('click', async () => {
  const chosen = await window.metelApi.selectMcDir();
  if (chosen) {
    currentMcDir = chosen;
    localStorage.setItem('metel_mc_dir', chosen);
    mcDirLabel.textContent = chosen;
  }
});

checkUpdateBtn.addEventListener('click', async () => {
  updateStatusLabel.textContent = 'Проверка обновлений...';
  await window.metelApi.checkUpdates();
});

window.metelApi.onUpdateStatus((data) => {
  updateStatusLabel.textContent = data.message;
  if (data.state === 'available') {
    window.metelApi.downloadUpdate();
  } else if (data.state === 'ready') {
    checkUpdateBtn.textContent = 'Установить';
    checkUpdateBtn.onclick = () => window.metelApi.installUpdate();
  }
});

launchBtn.addEventListener('click', async () => {
  launchStatus.classList.remove('hidden', 'error');
  launchStatus.textContent = 'Подготовка встроенного клиента...';
  const res = await window.metelApi.launchClient({ mcDir: currentMcDir });
  if (!res.ok) {
    launchStatus.classList.add('error');
    launchStatus.textContent = res.error;
    return;
  }
  launchStatus.textContent = res.message;
});

// Snowfall animation
const canvas = document.getElementById('snowCanvas');
const ctx = canvas.getContext('2d');
let flakes = [];

function resizeCanvas() {
  canvas.width = window.innerWidth;
  canvas.height = window.innerHeight;
}
window.addEventListener('resize', resizeCanvas);
resizeCanvas();

for (let i = 0; i < 60; i++) {
  flakes.push({
    x: Math.random() * canvas.width,
    y: Math.random() * canvas.height,
    r: 1 + Math.random() * 2.2,
    vy: 0.4 + Math.random() * 1.0,
    vx: (Math.random() - 0.5) * 0.4
  });
}

function drawSnow() {
  ctx.clearRect(0, 0, canvas.width, canvas.height);
  ctx.fillStyle = 'rgba(224, 242, 254, 0.55)';
  for (const f of flakes) {
    f.y += f.vy;
    f.x += f.vx;
    if (f.y > canvas.height + 4) {
      f.y = -4;
      f.x = Math.random() * canvas.width;
    }
    if (f.x < 0) f.x = canvas.width;
    if (f.x > canvas.width) f.x = 0;
    ctx.beginPath();
    ctx.arc(f.x, f.y, f.r, 0, Math.PI * 2);
    ctx.fill();
  }
  requestAnimationFrame(drawSnow);
}

drawSnow();
init();
