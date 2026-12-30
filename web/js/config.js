// Where the backend API lives.
// - Static dev server (e.g. port 5500) or file://: call the local backend on :8080.
// - localhost via Docker nginx (port 80/3000): nginx proxies /api, so use same origin.
// - Any other host (deployed site): the public HTTPS production backend.
(function () {
  var PRODUCTION_API = 'https://yojana-sathi-production.up.railway.app';
  var host = window.location.hostname;
  var isLocal = host === 'localhost' || host === '127.0.0.1' || window.location.protocol === 'file:';
  var devStaticPorts = ['5500', '5501', '8081'];
  var apiBase;
  if (isLocal) {
    apiBase = devStaticPorts.indexOf(window.location.port) >= 0 || window.location.protocol === 'file:'
      ? 'http://localhost:8080'
      : '';
  } else {
    apiBase = PRODUCTION_API;
  }
  window.YS_CONFIG = { apiBase: apiBase };
})();
