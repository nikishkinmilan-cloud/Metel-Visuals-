#!/usr/bin/env node
'use strict';

// Signs a license payload with the launcher's Ed25519 private key and prints
// the ready-to-paste license key:
//   node tools/generate_license_key.js --owner "Milan" --plan Pro --days 365
//
// The private key is expected at keys/private_key.pem and is never committed.

const crypto = require('crypto');
const fs = require('fs');
const path = require('path');
const { toBase64Url } = require('../shared/license-payload');

function parseArgs(argv) {
  const args = { plan: 'Pro', days: 365, owner: '' };
  for (let i = 0; i < argv.length; i++) {
    const key = argv[i].replace(/^--/, '');
    if (key in args) args[key] = argv[i + 1];
  }
  return args;
}

function main() {
  const args = parseArgs(process.argv.slice(2));
  const keyPath = path.join(__dirname, '..', 'keys', 'private_key.pem');
  if (!fs.existsSync(keyPath)) {
    console.error(`Private key not found at ${keyPath}.`);
    console.error('Place the signing key there (it must stay out of version control).');
    process.exit(1);
  }

  const privateKey = crypto.createPrivateKey(fs.readFileSync(keyPath, 'utf8'));
  const expiresAt = new Date(Date.now() + Number(args.days) * 24 * 60 * 60 * 1000);
  const payload = {
    plan: args.plan,
    owner: args.owner,
    issuedAt: new Date().toISOString(),
    expiresAt: expiresAt.toISOString()
  };

  const payloadSegment = toBase64Url(JSON.stringify(payload));
  const signatureSegment = toBase64Url(
    crypto.sign(null, Buffer.from(payloadSegment, 'utf8'), privateKey)
  );

  console.log(`${payloadSegment}.${signatureSegment}`);
}

main();
