package com.sentinews.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.sentinews.dto.CaptchaConfigResponse;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;

@Service
@Slf4j
@RequiredArgsConstructor
public class CaptchaVerificationService {

    private static final String RECAPTCHA_VERIFY_URL = "https://www.google.com/recaptcha/api/siteverify";
    private static final String TURNSTILE_VERIFY_URL = "https://challenges.cloudflare.com/turnstile/v0/siteverify";
    private static final String HCAPTCHA_VERIFY_URL = "https://api.hcaptcha.com/siteverify";

    private final RestTemplate restTemplate;

    @Value("${app.captcha.enabled:false}")
    private boolean enabled;

    @Value("${app.captcha.site-key:}")
    private String siteKey;

    @Value("${app.captcha.secret-key:}")
    private String secretKey;

    @Value("${app.captcha.provider:recaptcha}")
    private String provider;

    public CaptchaConfigResponse getPublicConfig() {
        return new CaptchaConfigResponse(enabled, siteKey, provider);
    }

    public void verifyToken(String token, String remoteIp) {
        if (!enabled) {
            return;
        }

        if (!StringUtils.hasText(token)) {
            throw new RuntimeException("Please complete the CAPTCHA.");
        }

        if (!StringUtils.hasText(secretKey)) {
            throw new RuntimeException("CAPTCHA is not configured.");
        }

        if (!"recaptcha".equalsIgnoreCase(provider)
                && !"turnstile".equalsIgnoreCase(provider)
                && !"hcaptcha".equalsIgnoreCase(provider)) {
            throw new RuntimeException("Unsupported CAPTCHA provider: " + provider);
        }

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("secret", secretKey);
        form.add("response", token);
        if (StringUtils.hasText(remoteIp)) {
            form.add("remoteip", remoteIp);
        }

        if ("turnstile".equalsIgnoreCase(provider)) {
            TurnstileVerifyResponse response = restTemplate.postForObject(
                    TURNSTILE_VERIFY_URL,
                    form,
                    TurnstileVerifyResponse.class
            );

            if (response == null || !Boolean.TRUE.equals(response.getSuccess())) {
                log.warn("Turnstile verification failed: {}", response != null ? response.getErrorCodes() : "empty response");
                throw new RuntimeException("CAPTCHA verification failed. Please try again.");
            }
            return;
        }

        if ("hcaptcha".equalsIgnoreCase(provider)) {
            HcaptchaVerifyResponse response = restTemplate.postForObject(
                    HCAPTCHA_VERIFY_URL,
                    form,
                    HcaptchaVerifyResponse.class
            );

            if (response == null || !Boolean.TRUE.equals(response.getSuccess())) {
                log.warn("hCaptcha verification failed: {}", response != null ? response.getErrorCodes() : "empty response");
                throw new RuntimeException("CAPTCHA verification failed. Please try again.");
            }
            return;
        }

        CaptchaVerifyResponse response = restTemplate.postForObject(
                RECAPTCHA_VERIFY_URL,
                form,
                CaptchaVerifyResponse.class
        );

        if (response == null || !Boolean.TRUE.equals(response.getSuccess())) {
            log.warn("Captcha verification failed: {}", response != null ? response.getErrorCodes() : "empty response");
            throw new RuntimeException("CAPTCHA verification failed. Please try again.");
        }
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    private static class CaptchaVerifyResponse {
        private Boolean success;

        @JsonProperty("error-codes")
        private String[] errorCodes;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    private static class TurnstileVerifyResponse {
        private Boolean success;

        @JsonProperty("error-codes")
        private String[] errorCodes;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    private static class HcaptchaVerifyResponse {
        private Boolean success;

        @JsonProperty("error-codes")
        private String[] errorCodes;
    }
}
