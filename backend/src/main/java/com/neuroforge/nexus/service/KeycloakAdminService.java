package com.neuroforge.nexus.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@Service
public class KeycloakAdminService {

    private final RestClient rest = RestClient.create();

    @Value("${keycloak.server-url:http://localhost:8180}")
    private String serverUrl;

    @Value("${keycloak.realm:neuroforge}")
    private String realm;

    @Value("${keycloak.admin.username:admin}")
    private String adminUsername;

    @Value("${keycloak.admin.password:admin123}")
    private String adminPassword;

    private String getAdminToken() {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "password");
        form.add("client_id", "admin-cli");
        form.add("username", adminUsername);
        form.add("password", adminPassword);

        Map<?, ?> response = rest.post()
                .uri(serverUrl + "/realms/master/protocol/openid-connect/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(Map.class);
        return (String) response.get("access_token");
    }

    /** Creates user in Keycloak and returns the new user's Keycloak ID (sub). */
    public String createUser(String email, String fullName, String password, String role) {
        String token = getAdminToken();

        String[] nameParts = fullName.trim().split(" ", 2);
        String firstName = nameParts[0];
        String lastName = nameParts.length > 1 ? nameParts[1] : "";

        // All roles now exist in Keycloak realm
        String keycloakRole = role;

        Map<String, Object> userRep = Map.of(
                "username", email,
                "email", email,
                "firstName", firstName,
                "lastName", lastName,
                "enabled", true,
                "emailVerified", true,
                "credentials", List.of(Map.of("type", "password", "value", password, "temporary", false))
        );

        var response = rest.post()
                .uri(serverUrl + "/admin/realms/" + realm + "/users")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .body(userRep)
                .retrieve()
                .toBodilessEntity();

        String location = response.getHeaders().getFirst("Location");
        if (location == null) throw new RuntimeException("Keycloak did not return a Location header");
        String keycloakId = location.substring(location.lastIndexOf('/') + 1);

        assignRole(token, keycloakId, keycloakRole);

        return keycloakId;
    }

    private void assignRole(String token, String userId, String roleName) {
        Map<?, ?> roleRep = rest.get()
                .uri(serverUrl + "/admin/realms/" + realm + "/roles/" + roleName)
                .header("Authorization", "Bearer " + token)
                .retrieve()
                .body(Map.class);

        rest.post()
                .uri(serverUrl + "/admin/realms/" + realm + "/users/" + userId + "/role-mappings/realm")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .body(List.of(roleRep))
                .retrieve()
                .toBodilessEntity();
    }

    public void replaceApplicationRole(String userId, String roleName) {
        String token = getAdminToken();
        String endpoint = serverUrl + "/admin/realms/" + realm + "/users/" + userId + "/role-mappings/realm";
        List<?> mapped = rest.get().uri(endpoint).header("Authorization", "Bearer " + token).retrieve().body(List.class);
        var names = java.util.Arrays.stream(com.neuroforge.nexus.entity.Role.values()).map(Enum::name).toList();
        List<?> existing = mapped == null ? List.of() : mapped.stream()
            .filter(x -> x instanceof Map && names.contains(((Map<?, ?>) x).get("name"))).toList();
        if (!existing.isEmpty()) {
            rest.method(org.springframework.http.HttpMethod.DELETE).uri(endpoint)
                .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                .body(existing).retrieve().toBodilessEntity();
        }
        assignRole(token, userId, roleName);
    }

    public void deleteUser(String keycloakUserId) {
        String token = getAdminToken();
        rest.delete()
                .uri(serverUrl + "/admin/realms/" + realm + "/users/" + keycloakUserId)
                .header("Authorization", "Bearer " + token)
                .retrieve()
                .toBodilessEntity();
    }

    public String getUserIdByEmail(String email) {
        String token = getAdminToken();
        List<?> users = rest.get()
                .uri(serverUrl + "/admin/realms/" + realm + "/users?email=" + email + "&exact=true")
                .header("Authorization", "Bearer " + token)
                .retrieve()
                .body(List.class);
        if (users == null || users.isEmpty()) return null;
        return (String) ((Map<?, ?>) users.get(0)).get("id");
    }
}
