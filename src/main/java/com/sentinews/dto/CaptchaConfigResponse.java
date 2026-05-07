package com.sentinews.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class CaptchaConfigResponse {
    private boolean enabled;
    private String siteKey;
    private String provider;
}
