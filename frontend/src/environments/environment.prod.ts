export const environment = {
  production: true,
  apiUrl: '/api',
  keycloak: {
    issuer: 'http://localhost:8180/realms/neuroforge',
    clientId: 'neuroforge-app',
    scope: 'openid profile email roles'
  }
};
