package com.executr.dto.response;

import com.executr.entity.Problem;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

// safe workspace payload with only sample test cases
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProblemWorkspaceResponse { 
    private Long id;
    private String title;
    private String slug;
    private Problem.Difficulty difficulty;
    private String description;
    private String constraints;
    private String solutionLanguage;
    private List<SampleTestCaseDto> sampleTestCases;
    
    private String javaTemplate;
    private String pythonTemplate;
    private String cppTemplate;
    private String javascriptTemplate;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SampleTestCaseDto {
        private Long id;
        private String inputData;
        private String expectedOutput;
    }
}