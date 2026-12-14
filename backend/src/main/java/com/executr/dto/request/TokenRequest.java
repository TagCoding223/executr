package com.executr.dto.request;

import lombok.Data;

@Data
public class TokenRequest {
    private String token;
    private String deviceId;
}
