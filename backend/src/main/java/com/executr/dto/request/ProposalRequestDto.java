package com.executr.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.executr.entity.Problem.Difficulty;
import lombok.Data;
import java.util.List;

@Data
public class ProposalRequestDto {
    private String title;
    private Difficulty difficulty;
    private String descriptionMarkdown;

    private String constraints;
    private String solutionLanguage;
    private String solutionCode;

    private String javaTemplate;
    private String pythonTemplate;
    private String cppTemplate;
    private String javascriptTemplate;

    private List<TestCaseDto> testCases;

    @Data
    public static class TestCaseDto {
        private String inputData;
        private String expectedOutput;

        @JsonProperty("isSample")
        private boolean isSample;
    }
}