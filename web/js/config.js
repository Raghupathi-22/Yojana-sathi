// Where the backend API lives.
// - Opened from a static dev server (e.g. port 5500): call the backend directly on :8080.
// - Served by the Docker nginx container (port 80/3000): nginx proxies /api to the backend, so use same origin.
window.YS_CONFIG = {
  apiBase: ['5500', '5501', '8081'].includes(window.location.port) || window.location.protocol === 'file:'
    ? 'http://localhost:8080'
    : ''
};
