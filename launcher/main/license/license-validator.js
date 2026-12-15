'use strict';

/**
 * Contract for every license validator. Implementations must resolve to the
 * same ValidationOutcome shape so the rest of the app never branches on which
 * validator is active.
 */
class LicenseValidator {
  /**
   * @param {string} _licenseKey - key as entered by the user
   * @returns {Promise<ValidationOutcome>}
   */
  // eslint-disable-next-line no-unused-vars
  async validate(_licenseKey) {
    throw new Error('Not implemented: LicenseValidator.validate');
  }
}

/**
 * @typedef {Object} LicenseInfo
 * @property {string} plan - plan name, e.g. "Pro"
 * @property {string} owner - customer or key holder name (may be empty)
 * @property {Date|null} issuedAt
 * @property {Date} expiresAt
 */

/**
 * @typedef {Object} ValidationOutcome
 * @property {'valid'|'invalid'|'expired'|'offline'} status
 * @property {LicenseInfo|null} license - populated only when status is 'valid'
 * @property {string} [detail] - human-readable explanation for the renderer
 */

module.exports = { LicenseValidator };
