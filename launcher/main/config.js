'use strict';

// Runtime configuration for the launcher.
// Remote validation stays off until the license server exists; the endpoint
// is declared here so enabling it later is a one-line change.
const CONFIG = Object.freeze({
  appName: 'Metel Visuals',
  license: {
    // When remoteValidation is false the launcher never touches the network.
    remoteValidation: false,
    endpoint: 'https://license.example.com/api/v1/validate'
  }
});

module.exports = { CONFIG };
