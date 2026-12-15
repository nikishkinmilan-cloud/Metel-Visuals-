'use strict';

// Screens
const keyScreen = document.getElementById('screen-key');
const loadingScreen = document.getElementById('screen-loading');
const mainScreen = document.getElementById('screen-main');
const errorScreen = document.getElementById('screen-error');

// Key entry elements
const licenseInput = document.getElementById('license-input');
const keyError = document.getElementById('key-error');
const validateBtn = document.getElementById('validate-btn');

// Main screen elements
const planEl = document.getElementById('license-plan');
const ownerEl = document.getElementById('license-owner');
const expiresEl = document.getElementById('license-expires');
const daysEl = document.getElementById('license-days');
const launchBtn = document.getElementById('launch-btn');
const launchMessage = document.getElementById('launch-message');
const resetBtn = document.getElementById('reset-btn');

// Error screen elements
const errorTitle = document.getElementById('error-title');
const errorDetail = document.getElementById('error-detail');
const retryBtn = document.getElementById('retry-btn');
const errorResetBtn = document.getElementById('error-reset-btn');

const ERROR_TITLES = {
  invalid: 'Invalid license key',
  expired: 'License expired',
  offline: 'No connection'
};

function show(screen) {
  for (const s of [keyScreen, loadingScreen, mainScreen, errorScreen]) s.hidden = s !== screen;
}

function showKeyError(message) {
  keyError.textContent = message;
  keyError.hidden = false;
}

function clearKeyError() {
  keyError.hidden = true;
  keyError.textContent = '';
}

function fillMainScreen(license) {
  planEl.textContent = license.plan;
  ownerEl.textContent = license.owner || '—';
  expiresEl.textContent = license.expiresAt.toLocaleDateString('en-GB', { year: 'numeric', month: 'long', day: 'numeric' });
  daysEl.textContent = String(license.daysRemaining);
}

async function validate() {
  const key = licenseInput.value.trim();
  clearKeyError();
  if (!key) {
    showKeyError('Enter a license key first.');
    return;
  }
  show(loadingScreen);
  const outcome = await window.metel.validateLicense(key);
  if (outcome.status === 'valid') {
    fillMainScreen(outcome.license);
    show(mainScreen);
  } else {
    errorTitle.textContent = ERROR_TITLES[outcome.status] ?? 'Something went wrong';
    errorDetail.textContent = outcome.detail ?? '';
    retryBtn.hidden = outcome.status === 'expired'; // no point retrying expiry
    show(errorScreen);
  }
}

validateBtn.addEventListener('click', validate);
licenseInput.addEventListener('keydown', (e) => {
  if (e.key === 'Enter' && !e.shiftKey) {
    e.preventDefault();
    validate();
  }
});

function backToKeyEntry() {
  licenseInput.value = '';
  clearKeyError();
  launchMessage.textContent = '';
  show(keyScreen);
  licenseInput.focus();
}

resetBtn.addEventListener('click', backToKeyEntry);
errorResetBtn.addEventListener('click', backToKeyEntry);
retryBtn.addEventListener('click', validate);

launchBtn.addEventListener('click', async () => {
  launchBtn.disabled = true;
  try {
    const result = await window.metel.launchGame();
    launchMessage.textContent = result.message;
  } finally {
    launchBtn.disabled = false;
  }
});

// Gentle falling snow, in the style of the in-game ClickGUI backdrop.
(() => {
  const canvas = document.getElementById('snow-canvas');
  const ctx = canvas.getContext('2d');
  let flakes = [];

  function resize() {
    canvas.width = window.innerWidth;
    canvas.height = window.innerHeight;
    flakes = Array.from({ length: Math.floor(canvas.width / 12) }, () => newFlake(true));
  }

  function newFlake(anywhere) {
    return {
      x: Math.random() * canvas.width,
      y: anywhere ? Math.random() * canvas.height : -8,
      r: 1 + Math.random() * 2.5,
      speed: 0.4 + Math.random() * 1.2,
      drift: Math.random() * 0.8 - 0.4
    };
  }

  function frame() {
    ctx.clearRect(0, 0, canvas.width, canvas.height);
    ctx.fillStyle = 'rgba(226, 242, 255, 0.85)';
    for (const f of flakes) {
      ctx.beginPath();
      ctx.arc(f.x, f.y, f.r, 0, Math.PI * 2);
      ctx.fill();
      f.y += f.speed;
      f.x += f.drift;
      if (f.y > canvas.height + 8) Object.assign(f, newFlake(false));
    }
    requestAnimationFrame(frame);
  }

  window.addEventListener('resize', resize);
  resize();
  frame();
})();
