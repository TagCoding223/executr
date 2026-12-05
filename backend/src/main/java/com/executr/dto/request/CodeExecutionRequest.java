package com.executr.dto.request;

import java.util.List;

// for Run with visible/custom test cases
public class CodeExecutionRequest {
    private String language;
    private String sourceCode;
    private List<RunTestCaseDto> testCases;

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = language;
    }

    public String getSourceCode() {
        return sourceCode;
    }

    public void setSourceCode(String sourceCode) {
        this.sourceCode = sourceCode;
    }

    public List<RunTestCaseDto> getTestCases() {
        return testCases;
    }

    public void setTestCases(List<RunTestCaseDto> testCases) {
        this.testCases = testCases;
    }

    public static class RunTestCaseDto {
        private String input;
        private String expectedOutput;

        public String getInput() {
            return input;
        }

        public void setInput(String input) {
            this.input = input;
        }

        public String getExpectedOutput() {
            return expectedOutput;
        }

        public void setExpectedOutput(String expectedOutput) {
            this.expectedOutput = expectedOutput;
        }
    }
}