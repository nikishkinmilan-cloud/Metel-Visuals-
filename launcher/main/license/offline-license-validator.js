'use strict';

const crypto = require('crypto');
const fs = require('fs');
const path = require('path');
const { LicenseValidator } = require('./license-validator');
const { decodeLicenseKey, parseLicensePayload, isExpired, daysRemaining } = require('../../shared/license-payload');

// Default location of the Ed25519 public key baked into the launcher. The
// matching private key never ships and never enters version control.
const DEFAULT_PUBLIC_KEY_PATH = path.join(__dirname, '..', '..', 'keys', 'public_key.pem');

/**
 * Offline validator: verifies a base64url-signed Ed25519 license key against
 * the embedded public key. No network access is involved.
 */
class OfflineLicenseValidator extends LicenseValidator {
  constructor(publicKeyPath = DEFAULT_PUBLIC_KEY_PATH) {
    super();
    this.publicKey = crypto.createPublicKey(fs.readFileSync(publicKeyPath, 'utf8'));
  }

  async validate(licenseKey) {
    const decoded = decodeLicenseKey(licenseKey);
    if (!decoded.ok) {
      return { status: 'invalid', license: null, detail: decoded.reason };
    }

    if (!this.verifySignature(decoded.payloadSegment, decoded.signatureSegment)) {
      return { status: 'invalid', license: null, detail: 'The license signature does not match — the key is forged or corrupted.' };
    }

    const parsed = parseLicensePayload(decoded.payload);
    if (!parsed.ok) {
      return { status: 'invalid', license: null, detail: parsed.reason };
    }

    const { license } = parsed;
    if (isExpired(license.expiresAt)) {
      const expiredOn = license.expiresAt.toISOString().slice(0, 10);
      return { status: 'expired', license: null, detail: `This license expired on ${expiredOn}.` };
    }

    return {
      status: 'valid',
      license: { ...license, daysRemaining: daysRemaining(license.expiresAt) }
    };
  }

  verifySignature(payloadSegment, signatureSegment) {
    return crypto.verify(
      null, // Ed25519 ignores the digest argument.
      Buffer.from(payloadSegment, 'utf8'),
      this.publicKey,
      Buffer.from(signatureSegment, 'base64url')
    );
  }
}

module.exports = { OfflineLicenseValidator, DEFAULT_PUBLIC_KEY_PATH };
