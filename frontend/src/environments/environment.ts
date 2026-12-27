export const environment = {
  production: false,
  mockMode: false,
  apiUrl: 'http://localhost:8081/api',
  keycloak: {
    issuer: 'http://localhost:8180/realms/neuroforge',
    clientId: 'neuroforge-app',
    scope: 'openid profile email roles'
  }
};
