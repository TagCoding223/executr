package com.executr.dto.request;

import lombok.Data;

@Data
public class CodeSubmitRequest {
    private Long problemId;
    private String language;
    private String code;
}