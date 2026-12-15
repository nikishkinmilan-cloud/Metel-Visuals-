'use strict';

const { LicenseValidator } = require('./license-validator');

/**
 * Stub for the future online license server. Disabled via config until the
 * backend exists; while disabled it reports 'offline' so the UI stays honest
 * instead of pretending a remote check succeeded.
 */
class RemoteLicenseValidator extends LicenseValidator {
  /** @param {{ remoteValidation: boolean, endpoint: string }} licenseConfig */
  constructor(licenseConfig) {
    super();
    this.config = licenseConfig;
  }

  async validate(_licenseKey) {
    if (!this.config.remoteValidation) {
      return {
        status: 'offline',
        license: null,
        detail: 'Remote license validation is disabled in the launcher config.'
      };
    }
    // TODO: POST the key to this.config.endpoint once the license server ships.
    throw new Error('Remote license validation is not implemented yet');
  }
}

module.exports = { RemoteLicenseValidator };
