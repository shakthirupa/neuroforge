export const environment = {
  production: true,
  mockMode: false,
  apiUrl: '/api',
  keycloak: {
    issuer: 'http://localhost:8180/realms/neuroforge',
    clientId: 'neuroforge-app',
    scope: 'openid profile email roles'
  }
};
