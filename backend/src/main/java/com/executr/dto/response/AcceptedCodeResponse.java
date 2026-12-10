package com.executr.dto.response;

import java.time.LocalDateTime;

public record AcceptedCodeResponse(
        boolean solved,
        String language,
        String code,
        LocalDateTime submittedAt
) {
    public static AcceptedCodeResponse notSolved(String language) {
        return new AcceptedCodeResponse(false, language, null, null);
    }
}