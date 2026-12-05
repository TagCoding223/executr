package com.executr.dto.response;

import java.util.Collections;
import java.util.List;

// per-case run output + error
public class CodeExecutionResponse {
    private String output;
    private String error;
    private List<TestCaseResultDto> caseResults;

    public CodeExecutionResponse(String output, String error) {
        this.output = output;
        this.error = error;
        this.caseResults = Collections.emptyList();
    }

    public CodeExecutionResponse(String output, String error, List<TestCaseResultDto> caseResults) {
        this.output = output;
        this.error = error;
        this.caseResults = caseResults;
    }

    public String getOutput() {
        return output;
    }

    public String getError() {
        return error;
    }

    public List<TestCaseResultDto> getCaseResults() {
        return caseResults;
    }

    public static class TestCaseResultDto {
        private int caseNumber;
        private boolean passed;
        private String input;
        private String actualOutput;
        private String expectedOutput;
        private String error;

        public TestCaseResultDto(int caseNumber, boolean passed, String input, String actualOutput, String expectedOutput, String error) {
            this.caseNumber = caseNumber;
            this.passed = passed;
            this.input = input;
            this.actualOutput = actualOutput;
            this.expectedOutput = expectedOutput;
            this.error = error;
        }

        public int getCaseNumber() { return caseNumber; }
        public boolean isPassed() { return passed; }
        public String getInput() { return input; }
        public String getActualOutput() { return actualOutput; }
        public String getExpectedOutput() { return expectedOutput; }
        public String getError() { return error; }
    }
}