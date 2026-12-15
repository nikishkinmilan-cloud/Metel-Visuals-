# Metel Visuals

Premium winter-themed Minecraft visual client.
Minecraft 1.21.11 | Fabric | Java 21

---

## Launcher (Electron)

A desktop launcher lives in [`launcher/`](launcher/). It validates Ed25519-signed
license keys offline (the signing public key is baked into the launcher) and
shows the plan and expiry from the key payload. Game launching is a placeholder
for now and will be wired up in the next step.

### Development

Requires Node.js 20+.

```bash
cd launcher
npm install
npm start          # run the launcher in dev mode
npm test           # unit tests for the license logic
```

### Generating license keys

The signing private key is expected at `launcher/keys/private_key.pem`
(never commit it — `launcher/.gitignore` excludes it; see
`keys/private_key.pem.example`):

```bash
cd launcher
node tools/generate_license_key.js --owner "Milan" --plan Pro --days 365
```

The tool prints the ready-to-paste license key.

### Packaging (.deb)

```bash
cd launcher
npx electron-builder --linux deb --publish never
# output: launcher/dist/metel-visuals-<version>-amd64.deb
```

The deb uses the package name `metel-visuals`, category `Game`, and the
snowflake icon from `launcher/assets/`.

### CI

[`.github/workflows/launcher-build.yml`](.github/workflows/launcher-build.yml)
runs on every push to `main` that touches the launcher: it installs deps, runs
the unit tests, builds the `.deb`, and uploads it as a workflow artifact. On
version tags (`v*`) the `.deb` is additionally attached to a GitHub Release.
