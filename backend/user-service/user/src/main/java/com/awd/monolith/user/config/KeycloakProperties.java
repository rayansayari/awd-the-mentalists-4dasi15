package com.awd.monolith.user.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "keycloak")
public class KeycloakProperties {

    private String baseUrl = "http://localhost:8080";
    private String realm = "servicehub";
    private String clientId = "servicehub-backend";
    private String clientSecret = "servicehub-backend-dev-secret";

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getRealm() {
        return realm;
    }

    public void setRealm(String realm) {
        this.realm = realm;
    }

    public String getClientId() {
        return clientId;
    }

    public void setClientId(String clientId) {
        this.clientId = clientId;
    }

    public String getClientSecret() {
        return clientSecret;
    }

    public void setClientSecret(String clientSecret) {
        this.clientSecret = clientSecret;
    }

    public String tokenUri() {
        return normalizedBaseUrl() + "/realms/" + realm + "/protocol/openid-connect/token";
    }

    public String logoutUri() {
        return normalizedBaseUrl() + "/realms/" + realm + "/protocol/openid-connect/logout";
    }

    public String introspectionUri() {
        return normalizedBaseUrl() + "/realms/" + realm + "/protocol/openid-connect/token/introspect";
    }

    public String adminUsersUri() {
        return normalizedBaseUrl() + "/admin/realms/" + realm + "/users";
    }

    public String adminRolesUri() {
        return normalizedBaseUrl() + "/admin/realms/" + realm + "/roles";
    }

    private String normalizedBaseUrl() {
        return baseUrl != null && baseUrl.endsWith("/")
                ? baseUrl.substring(0, baseUrl.length() - 1)
                : baseUrl;
    }
}
