package com.executr.dto.request;

import com.executr.entity.Problem.Difficulty;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Data;
import java.util.List;

@Data
public class ProposalRequestDto {
    private String title;
    private Difficulty difficulty;
    private String descriptionMarkdown;
    
    // Added Fields
    private String constraints;
    private String solutionLanguage;
    private String solutionCode;
    
    private List<TestCaseDto> testCases;

    @Data
    public static class TestCaseDto {
        private String inputData;
        private String expectedOutput;
        @JsonProperty("isSample")
        private boolean isSample;
    }
}