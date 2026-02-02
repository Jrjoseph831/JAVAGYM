package com.javagym.backend.model;

import java.util.List;

public record GradeResponse(
    String status,
    List<CompileError> compileErrors,
    TestSummary testSummary,
    List<String> console,
    List<String> ruleViolations) {

  public record CompileError(String path, Integer line, Integer col, String message) {}

  public record TestSummary(int passed, int failed, List<TestFailure> failures) {}

  public record TestFailure(String testName, String message) {}
}
