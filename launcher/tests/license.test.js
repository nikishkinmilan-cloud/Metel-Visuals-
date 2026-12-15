'use strict';

const test = require('node:test');
const assert = require('node:assert');
const crypto = require('crypto');
const fs = require('fs');
const os = require('os');
const path = require('path');

const { decodeLicenseKey, parseLicensePayload, isExpired, daysRemaining } = require('../shared/license-payload');
const { OfflineLicenseValidator } = require('../main/license/offline-license-validator');

// Each test run generates its own throwaway keypair, so the suite never
// depends on the committed launcher key material.
function createValidator() {
  const { publicKey, privateKey } = crypto.generateKeyPairSync('ed25519');
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'metel-test-'));
  const pubPath = path.join(dir, 'public_key.pem');
  fs.writeFileSync(pubPath, publicKey.export({ type: 'spki', format: 'pem' }));
  return { validator: new OfflineLicenseValidator(pubPath), privateKey };
}

function signKey(privateKey, payload) {
  const payloadSegment = Buffer.from(JSON.stringify(payload)).toString('base64url');
  const signatureSegment = crypto.sign(null, Buffer.from(payloadSegment), privateKey).toString('base64url');
  return `${payloadSegment}.${signatureSegment}`;
}

test('decodeLicenseKey rejects malformed input', () => {
  assert.equal(decodeLicenseKey('no-dot-here').ok, false);
  assert.equal(decodeLicenseKey('a.b.c').ok, false);
  assert.equal(decodeLicenseKey('').ok, false);
  assert.equal(decodeLicenseKey('!!!.???').ok, false);
});

test('decodeLicenseKey accepts a well-formed key', () => {
  const payloadSegment = Buffer.from('{"plan":"Pro"}').toString('base64url');
  const result = decodeLicenseKey(`${payloadSegment}.c2ln`);
  assert.equal(result.ok, true);
  assert.deepEqual(result.payload, { plan: 'Pro' });
});

test('parseLicensePayload validates required fields', () => {
  const good = parseLicensePayload({ plan: 'Pro', expiresAt: '2030-01-01T00:00:00Z' });
  assert.equal(good.ok, true);
  assert.equal(good.license.plan, 'Pro');

  assert.equal(parseLicensePayload({ expiresAt: '2030-01-01' }).ok, false);
  assert.equal(parseLicensePayload({ plan: 'Pro' }).ok, false);
  assert.equal(parseLicensePayload({ plan: 'Pro', expiresAt: 'not-a-date' }).ok, false);
});

test('expiry helpers', () => {
  const now = new Date('2030-06-15T00:00:00Z');
  assert.equal(isExpired(new Date('2030-06-15T00:00:00Z'), now), true);
  assert.equal(isExpired(new Date('2030-06-16T00:00:00Z'), now), false);
  assert.equal(daysRemaining(new Date('2030-06-18T00:00:00Z'), now), 3);
});

test('offline validator accepts a correctly signed key', async () => {
  const { validator, privateKey } = createValidator();
  const key = signKey(privateKey, { plan: 'Pro', owner: 'Milan', issuedAt: '2026-01-01', expiresAt: '2030-01-01T00:00:00Z' });
  const outcome = await validator.validate(key);
  assert.equal(outcome.status, 'valid');
  assert.equal(outcome.license.plan, 'Pro');
  assert.equal(outcome.license.owner, 'Milan');
  assert.ok(outcome.license.daysRemaining > 0);
});

test('offline validator rejects a forged signature', async () => {
  const { validator } = createValidator();
  const payloadSegment = Buffer.from(JSON.stringify({ plan: 'Pro', expiresAt: '2030-01-01T00:00:00Z' })).toString('base64url');
  const outcome = await validator.validate(`${payloadSegment}.Zm9yZ2Vk`);
  assert.equal(outcome.status, 'invalid');
});

test('offline validator reports expired licenses distinctly', async () => {
  const { validator, privateKey } = createValidator();
  const key = signKey(privateKey, { plan: 'Lite', expiresAt: '2020-01-01T00:00:00Z' });
  const outcome = await validator.validate(key);
  assert.equal(outcome.status, 'expired');
  assert.match(outcome.detail, /expired on 2020-01-01/);
});

test('offline validator rejects structurally broken keys', async () => {
  const { validator } = createValidator();
  assert.equal((await validator.validate('garbage')).status, 'invalid');
});
