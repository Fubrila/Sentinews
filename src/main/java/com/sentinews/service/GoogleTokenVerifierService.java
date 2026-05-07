package com.sentinews.service;

import lombok.Builder;
import lombok.Data;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Service
public class GoogleTokenVerifierService {

    @Value("${app.google.client-id:}")
    private String googleClientId;

    private final RestTemplate restTemplate = new RestTemplate();

    public GoogleUser verify(String idToken) {
        String url = "https://oauth2.googleapis.com/tokeninfo?id_token=" + idToken;
        ResponseEntity<Map> response = restTemplate.getForEntity(url, Map.class);
        if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
            throw new RuntimeException("Invalid Google token");
        }

        Map<?, ?> body = response.getBody();
        String aud = asString(body.get("aud"));
        String email = asString(body.get("email"));
        String firstName = asString(body.get("given_name"));
        String lastName = asString(body.get("family_name"));

        if (StringUtils.hasText(googleClientId) && !googleClientId.equals(aud)) {
            throw new RuntimeException("Google token audience mismatch");
        }
        if (!StringUtils.hasText(email)) {
            throw new RuntimeException("Google token does not include email");
        }

        return GoogleUser.builder()
                .email(email)
                .firstName(StringUtils.hasText(firstName) ? firstName : "Google")
                .lastName(StringUtils.hasText(lastName) ? lastName : "User")
                .build();
    }

    private String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    @Data
    @Builder
    public static class GoogleUser {
        private String email;
        private String firstName;
        private String lastName;
    }
}
