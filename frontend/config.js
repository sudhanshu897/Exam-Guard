/**
 * Frontend runtime configuration.
 * Set API_BASE_URL to your Spring Boot backend origin when running the frontend
 * separately (e.g. 'http://localhost:8080').
 * Leave empty ('') when served directly by the Spring Boot backend on the same origin.
 */
window.APP_CONFIG = {
  API_BASE_URL:
    window.location.protocol === 'file:' ||
    (window.location.port && window.location.port !== '8080')
      ? 'http://localhost:8080'
      : ''
};
