package com.executr.service;

import com.executr.dto.request.CodeExecutionRequest;
import com.executr.dto.response.CodeExecutionResponse;
import com.executr.dto.response.SolutionValidationResponse;
import com.executr.entity.TestCase;
import org.springframework.stereotype.Service;

import java.io.BufferedWriter;
import java.io.File;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Service
public class DockerExecutionService {

    private static final int TIMEOUT_SECONDS = 5;

    public record CaseInput(String input, String expectedOutput) {}

    public CodeExecutionResponse runCode(String language, String sourceCode, List<CodeExecutionRequest.RunTestCaseDto> testCases) {
        List<CaseInput> cases = new ArrayList<>();
        if (testCases != null && !testCases.isEmpty()) {
            for (CodeExecutionRequest.RunTestCaseDto tc : testCases) {
                cases.add(new CaseInput(tc.getInput(), tc.getExpectedOutput()));
            }
        } else {
            cases.add(new CaseInput("", null));
        }

        String lang = language != null ? language.toLowerCase() : "";
        Path tempDir = null;

        try {
            tempDir = Files.createTempDirectory("executr_run_");
            String hostPath = tempDir.toAbsolutePath().toString();

            if ("java".equals(lang)) {
                Files.writeString(tempDir.resolve("Solution.java"), sourceCode != null ? sourceCode : "", StandardCharsets.UTF_8);
                String compileError = compileJava(hostPath);
                if (compileError != null) {
                    return new CodeExecutionResponse(null, compileError, List.of());
                }

                List<CodeExecutionResponse.TestCaseResultDto> results = new ArrayList<>();
                StringBuilder combinedOutput = new StringBuilder();

                for (int i = 0; i < cases.size(); i++) {
                    CaseInput tc = cases.get(i);
                    List<String> runCmd = List.of(
                            "docker", "run", "--rm", "-i",
                            "--network", "none",
                            "--memory", "256m",
                            "--cpus", "1.0",
                            "-v", hostPath + ":/workspace",
                            "-w", "/workspace",
                            "eclipse-temurin:21-jdk",
                            "java", "Solution"
                    );
                    ExecResult exec = runSingleCase(runCmd, tc.input());
                    CodeExecutionResponse.TestCaseResultDto dto = buildCaseResult(i + 1, tc, exec);
                    results.add(dto);

                    combinedOutput.append("Case ").append(i + 1).append(": ")
                            .append(dto.isPassed() ? "PASSED" : "FAILED").append("\n");
                    if (exec.error() != null && !exec.error().isEmpty()) {
                        combinedOutput.append(exec.error()).append("\n");
                    } else {
                        combinedOutput.append(dto.getActualOutput()).append("\n");
                    }
                }

                return new CodeExecutionResponse(combinedOutput.toString().trim(), null, results);

            } else if ("python".equals(lang)) {
                Files.writeString(tempDir.resolve("script.py"), sourceCode != null ? sourceCode : "", StandardCharsets.UTF_8);

                List<CodeExecutionResponse.TestCaseResultDto> results = new ArrayList<>();
                StringBuilder combinedOutput = new StringBuilder();

                for (int i = 0; i < cases.size(); i++) {
                    CaseInput tc = cases.get(i);
                    List<String> runCmd = List.of(
                            "docker", "run", "--rm", "-i",
                            "--network", "none",
                            "--memory", "128m",
                            "--cpus", "1.0",
                            "-v", hostPath + ":/workspace",
                            "-w", "/workspace",
                            "python:3.10-slim",
                            "python", "script.py"
                    );
                    ExecResult exec = runSingleCase(runCmd, tc.input());
                    CodeExecutionResponse.TestCaseResultDto dto = buildCaseResult(i + 1, tc, exec);
                    results.add(dto);

                    combinedOutput.append("Case ").append(i + 1).append(": ")
                            .append(dto.isPassed() ? "PASSED" : "FAILED").append("\n");
                    if (exec.error() != null && !exec.error().isEmpty()) {
                        combinedOutput.append(exec.error()).append("\n");
                    } else {
                        combinedOutput.append(dto.getActualOutput()).append("\n");
                    }
                }

                return new CodeExecutionResponse(combinedOutput.toString().trim(), null, results);
            }

            return new CodeExecutionResponse(null, "Error: Unsupported language: " + language, List.of());
        } catch (Exception e) {
            return new CodeExecutionResponse(null, "Error: Execution failed - " + e.getMessage(), List.of());
        } finally {
            if (tempDir != null) {
                deleteDirectory(tempDir.toFile());
            }
        }
    }

    public SolutionValidationResponse submitCode(String language, String sourceCode, List<TestCase> dbTestCases) {
        List<CaseInput> cases = dbTestCases.stream()
                .map(tc -> new CaseInput(tc.getInputData(), tc.getExpectedOutput()))
                .toList();

        String lang = language != null ? language.toLowerCase() : "";
        Path tempDir = null;

        try {
            tempDir = Files.createTempDirectory("executr_submit_");
            String hostPath = tempDir.toAbsolutePath().toString();

            if ("java".equals(lang)) {
                Files.writeString(tempDir.resolve("Solution.java"), sourceCode != null ? sourceCode : "", StandardCharsets.UTF_8);
                String compileError = compileJava(hostPath);
                if (compileError != null) {
                    return SolutionValidationResponse.failure(0, compileError, "", "");
                }

                for (int i = 0; i < cases.size(); i++) {
                    CaseInput tc = cases.get(i);
                    List<String> runCmd = List.of(
                            "docker", "run", "--rm", "-i",
                            "--network", "none",
                            "--memory", "256m",
                            "--cpus", "1.0",
                            "-v", hostPath + ":/workspace",
                            "-w", "/workspace",
                            "eclipse-temurin:21-jdk",
                            "java", "Solution"
                    );
                    ExecResult exec = runSingleCase(runCmd, tc.input());
                    SolutionValidationResponse failure = checkFailure(i, tc, exec);
                    if (failure != null) {
                        return failure; // Stop immediately on first failure
                    }
                }
                return SolutionValidationResponse.success();

            } else if ("python".equals(lang)) {
                Files.writeString(tempDir.resolve("script.py"), sourceCode != null ? sourceCode : "", StandardCharsets.UTF_8);

                for (int i = 0; i < cases.size(); i++) {
                    CaseInput tc = cases.get(i);
                    List<String> runCmd = List.of(
                            "docker", "run", "--rm", "-i",
                            "--network", "none",
                            "--memory", "128m",
                            "--cpus", "1.0",
                            "-v", hostPath + ":/workspace",
                            "-w", "/workspace",
                            "python:3.10-slim",
                            "python", "script.py"
                    );
                    ExecResult exec = runSingleCase(runCmd, tc.input());
                    SolutionValidationResponse failure = checkFailure(i, tc, exec);
                    if (failure != null) {
                        return failure; // Stop immediately on first failure
                    }
                }
                return SolutionValidationResponse.success();
            }

            return SolutionValidationResponse.failure(0, "Unsupported language: " + language, "", "");
        } catch (Exception e) {
            return SolutionValidationResponse.failure(0, "Submission Execution Error: " + e.getMessage(), "", "");
        } finally {
            if (tempDir != null) {
                deleteDirectory(tempDir.toFile());
            }
        }
    }

    private String compileJava(String hostPath) throws Exception {
        Process compileProcess = new ProcessBuilder(
                "docker", "run", "--rm",
                "--network", "none",
                "--memory", "256m",
                "-v", hostPath + ":/workspace",
                "-w", "/workspace",
                "eclipse-temurin:21-jdk",
                "javac", "Solution.java"
        ).start();

        boolean finished = compileProcess.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        if (!finished) {
            compileProcess.destroyForcibly();
            return "Error: Compilation Timed Out";
        }
        if (compileProcess.exitValue() != 0) {
            String err = new String(compileProcess.getErrorStream().readAllBytes(), StandardCharsets.UTF_8);
            return "Error: Compilation Failed\n" + normalizeText(err).trim();
        }
        return null;
    }

    private record ExecResult(boolean timedOut, int exitCode, String stdout, String stderr) {
        String error() {
            if (timedOut) return "Time Limit Exceeded (TLE)";
            if (exitCode != 0) return "Runtime Error: " + stderr;
            return null;
        }
    }

    private ExecResult runSingleCase(List<String> command, String stdinData) throws Exception {
        Process process = new ProcessBuilder(command).start();

        try (BufferedWriter writer = new BufferedWriter(
                new OutputStreamWriter(process.getOutputStream(), StandardCharsets.UTF_8))) {
            if (stdinData != null && !stdinData.isEmpty()) {
                writer.write(normalizeText(stdinData));
            }
            writer.flush();
        }

        boolean finished = process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        if (!finished) {
            process.destroyForcibly();
            return new ExecResult(true, -1, "", "");
        }

        String stdout = normalizeText(new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8)).stripTrailing();
        String stderr = normalizeText(new String(process.getErrorStream().readAllBytes(), StandardCharsets.UTF_8)).stripTrailing();
        return new ExecResult(false, process.exitValue(), stdout, stderr);
    }

    private CodeExecutionResponse.TestCaseResultDto buildCaseResult(int caseNumber, CaseInput tc, ExecResult exec) {
        String expected = tc.expectedOutput() != null ? normalizeText(tc.expectedOutput()).stripTrailing() : null;
        String err = exec.error();
        boolean passed = err == null && (expected == null || exec.stdout().equals(expected));
        return new CodeExecutionResponse.TestCaseResultDto(
                caseNumber,
                passed,
                tc.input(),
                exec.stdout(),
                expected,
                err
        );
    }

    private SolutionValidationResponse checkFailure(int index, CaseInput tc, ExecResult exec) {
        String expected = tc.expectedOutput() != null ? normalizeText(tc.expectedOutput()).stripTrailing() : "";
        if (exec.timedOut()) {
            return SolutionValidationResponse.failure(index, "Time Limit Exceeded (TLE)", "", expected);
        }
        if (exec.exitCode() != 0) {
            return SolutionValidationResponse.failure(index, "Runtime Error:\n" + exec.stderr(), exec.stdout(), expected);
        }
        if (!exec.stdout().equals(expected)) {
            return SolutionValidationResponse.failure(
                    index,
                    "Wrong Answer on Test Case " + (index + 1),
                    exec.stdout(),
                    expected
            );
        }
        return null;
    }

    private String normalizeText(String text) {
        return text == null ? "" : text.replace("\r\n", "\n").replace("\r", "\n");
    }

    private void deleteDirectory(File directoryToBeDeleted) {
        File[] allContents = directoryToBeDeleted.listFiles();
        if (allContents != null) {
            for (File file : allContents) {
                deleteDirectory(file);
            }
        }
        directoryToBeDeleted.delete();
    }
}