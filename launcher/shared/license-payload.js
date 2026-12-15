'use strict';

// Pure helpers for decoding and inspecting license keys.
//
// License key format (URL-safe and paste friendly):
//   <base64url(payload JSON)>.<base64url(Ed25519 signature over the payload
//   segment)>.
//
// The signature covers the exact base64url payload segment, so a key can be
// verified without decoding it first and encoding cannot be faked.

const DAY_MS = 24 * 60 * 60 * 1000;

function toBase64Url(buffer) {
  return Buffer.from(buffer).toString('base64url');
}

function fromBase64Url(value) {
  try {
    const json = Buffer.from(value, 'base64url').toString('utf8');
    return JSON.parse(json);
  } catch {
    return null;
  }
}

/**
 * Split a raw license key into its payload and signature segments.
 * @param {string} input - key as entered by the user
 * @returns {{ ok: true, payloadSegment: string, signatureSegment: string, payload: object }
 *          | { ok: false, reason: string }}
 */
function decodeLicenseKey(input) {
  const segments = String(input ?? '').trim().split('.');
  if (segments.length !== 2 || !segments[0] || !segments[1]) {
    return { ok: false, reason: 'A license key must have two parts separated by a dot.' };
  }
  const [payloadSegment, signatureSegment] = segments;
  const payload = fromBase64Url(payloadSegment);
  if (payload === null || typeof payload !== 'object') {
    return { ok: false, reason: 'The payload part of the key is not valid base64-encoded JSON.' };
  }
  return { ok: true, payloadSegment, signatureSegment, payload };
}

/**
 * Normalize and validate the decoded payload.
 * @param {object} payload - decoded JSON object from the key
 * @returns {{ ok: true, license: LicenseInfo } | { ok: false, reason: string }}
 */
function parseLicensePayload(payload) {
  const plan = typeof payload.plan === 'string' && payload.plan.trim() !== '' ? payload.plan.trim() : null;
  const owner = typeof payload.owner === 'string' ? payload.owner.trim() : '';
  const issuedAt = toDate(payload.issuedAt);
  const expiresAt = toDate(payload.expiresAt);

  if (!plan) return { ok: false, reason: 'The license payload has no plan name.' };
  if (!expiresAt) return { ok: false, reason: 'The license payload has no valid expiry date.' };

  return { ok: true, license: { plan, owner, issuedAt, expiresAt } };
}

/**
 * @param {Date} expiresAt
 * @param {Date} [now]
 * @returns {boolean} true when the license expiry is at or before `now`
 */
function isExpired(expiresAt, now = new Date()) {
  return expiresAt.getTime() <= now.getTime();
}

/**
 * Whole days left until expiry, floored at zero.
 * @param {Date} expiresAt
 * @param {Date} [now]
 */
function daysRemaining(expiresAt, now = new Date()) {
  return Math.max(0, Math.ceil((expiresAt.getTime() - now.getTime()) / DAY_MS));
}

function toDate(value) {
  if (typeof value !== 'string') return null;
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? null : date;
}

module.exports = { toBase64Url, fromBase64Url, decodeLicenseKey, parseLicensePayload, isExpired, daysRemaining };
