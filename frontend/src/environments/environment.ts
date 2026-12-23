export const environment = {
  production: false,
  mockMode: true,
  apiUrl: 'http://localhost:8080/api',
  keycloak: {
    issuer: 'http://localhost:8180/realms/neuroforge',
    clientId: 'neuroforge-app',
    scope: 'openid profile email roles'
  }
};
