package com.javagym.backend.service;

import com.javagym.backend.model.CardDto;
import com.javagym.backend.model.GradeRequest;
import com.javagym.backend.model.GradeResponse;
import jakarta.validation.ValidationException;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class GradeService {

  private static final int MAX_CONSOLE_LINES = 300;
  private static final Pattern JAVAC_ERROR_PATTERN =
      Pattern.compile("\\[ERROR] (.+):(\\d+):(\\d+) (.*)");
  private static final Pattern JAVAC_BRACKET_ERROR_PATTERN =
      Pattern.compile("\\[ERROR] (.+):\\[(\\d+),(\\d+)\\] (.*)");
  private static final Pattern SUMMARY_PATTERN =
      Pattern.compile("\\[(?:INFO|ERROR)] Tests run: (\\d+), Failures: (\\d+), Errors: (\\d+), Skipped: (\\d+), .*");
  private static final Pattern FAILURE_PATTERN =
      Pattern.compile("\\[ERROR] (\\S+)\\s+-- Time elapsed: .*<<< (?:FAILURE!|ERROR!)");
  private static final Pattern TOKEN_PATTERN =
      Pattern.compile("[A-Za-z_$][A-Za-z0-9_$]*|\\d+|\"(?:\\\\.|[^\"\\\\])*\"|'(?:\\\\.|[^'\\\\])*'|==|!=|<=|>=|&&|\\|\\||::|->|[{}()\\[\\];,\\.<>+\\-*/%=&|!?:]");

  private final CardService cardService;
  private final Path repoCache;

  public GradeService(CardService cardService) {
    this.cardService = cardService;
    this.repoCache = Paths.get(".grader-cache", "m2");
    try {
      Files.createDirectories(this.repoCache);
    } catch (IOException e) {
      throw new IllegalStateException("Unable to prepare grader repository cache", e);
    }
  }

  public GradeResponse gradeSubmission(GradeRequest request) {
    if (request.files().isEmpty()) {
      throw new ValidationException("Submission must include at least one file");
    }
    CardDto card = cardService.getCard(request.cardId());
    validateSubmissionPaths(card, request);
    Path templateRoot = Paths.get("src", "main", "resources", "grader-template");
    if (!Files.exists(templateRoot)) {
      throw new IllegalStateException("Grader template not found: " + templateRoot);
    }

    Path workspace = null;
    try {
      workspace = Files.createTempDirectory("java-gym-grader");
      copyTemplate(templateRoot, workspace);
      writeSubmittedFiles(workspace, request);
      String testClass = resolveTestClass(card);
      GradeOutcome outcome = runMaven(workspace, repoCache, testClass);
      List<String> limitedConsole = limitConsole(outcome.consoleLines());
      List<GradeResponse.CompileError> compileErrors = parseCompileErrors(limitedConsole);
      GradeResponse.TestSummary testSummary = parseTestSummary(limitedConsole);
      boolean hasFailures = outcome.exitCode() != 0 || testSummary.failed() > 0;
      List<String> ruleViolations = new ArrayList<>();
      if (!hasFailures) {
        if (card.rules() != null) {
          ruleViolations.addAll(evaluateRules(card.rules(), request.files()));
        }
        ruleViolations.addAll(evaluateCopyCheck(card, request.files()));
        if (!ruleViolations.isEmpty()) {
          limitedConsole = addRuleConsole(limitedConsole, ruleViolations);
          hasFailures = true;
        }
      }
      String status = hasFailures ? "FAIL" : "PASS";
      return new GradeResponse(status, compileErrors, testSummary, limitedConsole, ruleViolations);
    } catch (IOException e) {
      throw new IllegalStateException("Unable to prepare grading workspace", e);
    } finally {
      if (workspace != null) {
        deleteWorkspace(workspace);
      }
    }
  }

  private void copyTemplate(Path templateRoot, Path targetRoot) throws IOException {
    Files.walk(templateRoot).forEach(
        source -> {
          try {
            Path relative = templateRoot.relativize(source);
            Path resolved = targetRoot.resolve(relative.toString());
            if (Files.isDirectory(source)) {
              Files.createDirectories(resolved);
            } else {
              Files.copy(source, resolved);
            }
          } catch (IOException e) {
            throw new IllegalStateException("Unable to copy grader template", e);
          }
        });
  }

  private void writeSubmittedFiles(Path workspace, GradeRequest request) throws IOException {
    for (GradeRequest.FileSubmission submission : request.files()) {
      Path relative = Paths.get(submission.path()).normalize();
      Path destination = workspace.resolve(relative.toString());
      Files.createDirectories(destination.getParent());
      Files.writeString(destination, submission.content());
    }
  }

  private String resolveTestClass(CardDto card) {
    if (card.testClass() != null && !card.testClass().isBlank()) {
      String raw = card.testClass().trim();
      int idx = raw.lastIndexOf('.');
      return idx >= 0 ? raw.substring(idx + 1) : raw;
    }
    return testClassForCard(card.cardId());
  }

  private void validateSubmissionPaths(CardDto card, GradeRequest request) {
    Set<Path> allowedPaths = card.starterFiles().stream()
        .map(file -> Paths.get(file.path()).normalize())
        .collect(Collectors.toUnmodifiableSet());
    for (GradeRequest.FileSubmission submission : request.files()) {
      Path normalized;
      try {
        normalized = Paths.get(submission.path()).normalize();
      } catch (InvalidPathException e) {
        throw new ValidationException("Invalid file path: " + submission.path());
      }
      if (normalized.isAbsolute() || normalized.startsWith(Paths.get(".."))) {
        throw new ValidationException("Invalid file path: " + submission.path());
      }
      if (!allowedPaths.contains(normalized)) {
        throw new ValidationException("File path not allowed: " + submission.path());
      }
    }
  }

  private GradeOutcome runMaven(Path workspace, Path repoCache, String testClass) throws IOException {
    Path backendRoot = Paths.get("").toAbsolutePath();
    Path pomPath = workspace.resolve("pom.xml").toAbsolutePath();
    List<String> command = buildMavenCommand(pomPath, repoCache, testClass);

    ProcessBuilder builder = new ProcessBuilder(command);
    builder.directory(backendRoot.toFile());
    builder.redirectErrorStream(true);
    Process process = builder.start();
    List<String> console = Collections.synchronizedList(new ArrayList<>());
    Thread readerThread = new Thread(() -> {
      try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
        String line;
        while ((line = reader.readLine()) != null) {
          console.add(line);
        }
      } catch (IOException ignored) {
      }
    }, "maven-console-reader");
    readerThread.start();
    boolean finished;
    try {
      finished = process.waitFor(10, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      finished = true;
      console.add("Grading interrupted");
    }
    if (!finished) {
      process.destroyForcibly();
      console.add("Timed out");
      try {
        process.waitFor(1, TimeUnit.SECONDS);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
    }
    try {
      readerThread.join(1000);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
    int exitCode;
    try {
      exitCode = process.exitValue();
    } catch (IllegalThreadStateException e) {
      exitCode = -1;
    }
    return new GradeOutcome(new ArrayList<>(console), exitCode);
  }

  private List<String> buildMavenCommand(Path pomPath, Path repoCache, String testClass) {
    String repoArg = "-Dmaven.repo.local=" + repoCache.toAbsolutePath();
    String testArg = "-Dtest=" + testClass;
    if (isWindows()) {
      return List.of(
          "cmd",
          "/c",
          "mvnw.cmd",
          "-q",
          "-f",
          pomPath.toString(),
          testArg,
          repoArg,
          "test");
    }
    return List.of(
        "./mvnw",
        "-q",
        "-f",
        pomPath.toString(),
        testArg,
        repoArg,
        "test");
  }

  private String testClassForCard(String cardId) {
    return switch (cardId) {
      case "java-core-001" -> "UserMapCardTest";
      case "java-core-002" -> "VowelCounterCardTest";
      case "java-core-003" -> "MultipleFilterCardTest";
      case "java-core-004" -> "ClampIntCardTest";
      case "java-core-005" -> "SafeParseIntCardTest";
      case "java-core-006" -> "StringJoinCardTest";
      case "java-core-007" -> "UniqueSortedCardTest";
      case "java-core-008" -> "GroupByFirstLetterCardTest";
      case "java-core-009" -> "TopNCardTest";
      case "java-core-010" -> "MoneyParseCardTest";
      case "java-core-011" -> "RetryExecutorCardTest";
      case "java-core-012" -> "OptionalFindCardTest";
      default -> throw new ValidationException("Unknown cardId: " + cardId);
    };
  }

  private boolean isWindows() {
    String os = System.getProperty("os.name");
    return os != null && os.toLowerCase().contains("win");
  }

  private List<String> evaluateRules(CardDto.DrillRules rules, List<GradeRequest.FileSubmission> files) {
    String combined =
        files.stream()
            .map(GradeRequest.FileSubmission::content)
            .filter(Objects::nonNull)
            .collect(Collectors.joining("\n"));

    List<String> violations = new ArrayList<>();

    List<String> requiredAll = rules.requiredAll() == null ? List.of() : rules.requiredAll();
    for (String required : requiredAll) {
      if (required == null || required.isBlank()) {
        continue;
      }
      if (!combined.contains(required)) {
        String note = rules.notes() != null ? rules.notes().requiredAll() : null;
        violations.add(note != null && !note.isBlank()
            ? note + " (missing: " + required + ")"
            : "Missing required element: " + required);
      }
    }

    List<List<String>> requiredAny = rules.requiredAny() == null ? List.of() : rules.requiredAny();
    for (List<String> group : requiredAny) {
      if (group == null || group.isEmpty()) {
        continue;
      }
      boolean ok = false;
      for (String candidate : group) {
        if (candidate != null && !candidate.isBlank() && combined.contains(candidate)) {
          ok = true;
          break;
        }
      }
      if (!ok) {
        String note = rules.notes() != null ? rules.notes().requiredAny() : null;
        violations.add(note != null && !note.isBlank()
            ? note + " (missing one of: " + String.join(" OR ", group) + ")"
            : "Missing one of: " + String.join(" OR ", group));
      }
    }

    List<String> forbidden = rules.forbidden() == null ? List.of() : rules.forbidden();
    for (String banned : forbidden) {
      if (banned == null || banned.isBlank()) {
        continue;
      }
      if (combined.contains(banned)) {
        String note = rules.notes() != null ? rules.notes().forbidden() : null;
        violations.add(note != null && !note.isBlank()
            ? note + " (found: " + banned + ")"
            : "Forbidden element found: " + banned);
      }
    }

    return violations;
  }

  private List<String> addRuleConsole(List<String> console, List<String> violations) {
    List<String> next = new ArrayList<>(console);
    next.add("[JAVA-GYM] Drill checks failed:");
    for (String v : violations) {
      next.add("[JAVA-GYM] - " + v);
    }
    return limitConsole(next);
  }

  private List<String> evaluateCopyCheck(CardDto card, List<GradeRequest.FileSubmission> files) {
    if (card.drill() == null) {
      return List.of();
    }
    String strictness = card.drill().strictness();
    if (strictness == null || !strictness.equalsIgnoreCase("copy")) {
      return List.of();
    }
    Double threshold = card.drill().similarityThreshold();
    if (threshold == null) {
      return List.of("Copy check misconfigured: missing similarityThreshold");
    }
    String example = card.exampleSnippet();
    if (example == null || example.isBlank()) {
      return List.of("Copy check misconfigured: missing exampleSnippet");
    }

    String submitted = files.stream()
        .map(GradeRequest.FileSubmission::content)
        .filter(Objects::nonNull)
        .collect(Collectors.joining("\n"));

    double score = tokenBigramSimilarity(example, submitted);
    if (score + 1e-9 < threshold) {
      return List.of(String.format(Locale.ROOT, "Copy check failed: similarity %.2f < %.2f", score, threshold));
    }
    return List.of();
  }

  private double tokenBigramSimilarity(String a, String b) {
    List<String> ta = tokenizeJava(stripComments(a));
    List<String> tb = tokenizeJava(stripComments(b));
    if (ta.size() < 2 || tb.size() < 2) {
      return ta.equals(tb) ? 1.0 : 0.0;
    }
    Map<String, Integer> ca = bigramCounts(ta);
    Map<String, Integer> cb = bigramCounts(tb);
    int inter = 0;
    int totalA = ta.size() - 1;
    int totalB = tb.size() - 1;
    for (Map.Entry<String, Integer> e : ca.entrySet()) {
      Integer other = cb.get(e.getKey());
      if (other == null) continue;
      inter += Math.min(e.getValue(), other);
    }
    return (2.0 * inter) / (totalA + totalB);
  }

  private Map<String, Integer> bigramCounts(List<String> tokens) {
    Map<String, Integer> counts = new HashMap<>();
    for (int i = 0; i + 1 < tokens.size(); i++) {
      String key = tokens.get(i) + "\u0001" + tokens.get(i + 1);
      counts.merge(key, 1, Integer::sum);
    }
    return counts;
  }

  private List<String> tokenizeJava(String input) {
    if (input == null || input.isBlank()) {
      return List.of();
    }
    Matcher m = TOKEN_PATTERN.matcher(input);
    List<String> out = new ArrayList<>();
    while (m.find()) {
      out.add(m.group());
    }
    return out;
  }

  // Strip // and /* */ comments while preserving string/char literals.
  private String stripComments(String input) {
    if (input == null || input.isEmpty()) {
      return "";
    }
    StringBuilder out = new StringBuilder(input.length());
    final int n = input.length();
    int i = 0;
    boolean inLine = false;
    boolean inBlock = false;
    boolean inString = false;
    boolean inChar = false;
    boolean escaped = false;
    while (i < n) {
      char c = input.charAt(i);
      char next = (i + 1 < n) ? input.charAt(i + 1) : '\0';

      if (inLine) {
        if (c == '\n') {
          inLine = false;
          out.append(c);
        }
        i++;
        continue;
      }

      if (inBlock) {
        if (c == '*' && next == '/') {
          inBlock = false;
          i += 2;
        } else {
          i++;
        }
        continue;
      }

      if (inString) {
        out.append(c);
        if (escaped) {
          escaped = false;
        } else if (c == '\\') {
          escaped = true;
        } else if (c == '"') {
          inString = false;
        }
        i++;
        continue;
      }

      if (inChar) {
        out.append(c);
        if (escaped) {
          escaped = false;
        } else if (c == '\\') {
          escaped = true;
        } else if (c == '\'') {
          inChar = false;
        }
        i++;
        continue;
      }

      if (c == '/' && next == '/') {
        inLine = true;
        i += 2;
        continue;
      }
      if (c == '/' && next == '*') {
        inBlock = true;
        i += 2;
        continue;
      }
      if (c == '"') {
        inString = true;
        out.append(c);
        i++;
        continue;
      }
      if (c == '\'') {
        inChar = true;
        out.append(c);
        i++;
        continue;
      }

      out.append(c);
      i++;
    }
    return out.toString();
  }

  private List<String> limitConsole(List<String> console) {
    if (console.size() <= MAX_CONSOLE_LINES) {
      return console;
    }
    return console.subList(console.size() - MAX_CONSOLE_LINES, console.size());
  }

  private List<GradeResponse.CompileError> parseCompileErrors(List<String> consoleLines) {
    List<GradeResponse.CompileError> errors = new ArrayList<>();
    for (String raw : consoleLines) {
      String line = raw.trim();
      if (!line.startsWith("[ERROR] ")) {
        continue;
      }
      GradeResponse.CompileError err = parseCompileError(line);
      if (err != null) {
        errors.add(err);
      }
    }
    return errors;
  }

  private GradeResponse.CompileError parseCompileError(String line) {
    if (line.contains("Tests run:")) {
      return null;
    }
    Matcher matcher = JAVAC_ERROR_PATTERN.matcher(line);
    if (matcher.matches()) {
      String path = matcher.group(1);
      Integer lineNum = parseInt(matcher.group(2));
      Integer col = parseInt(matcher.group(3));
      String message = matcher.group(4).trim();
      return new GradeResponse.CompileError(path, lineNum, col, message);
    }
    Matcher bracketMatcher = JAVAC_BRACKET_ERROR_PATTERN.matcher(line);
    if (bracketMatcher.matches()) {
      String path = bracketMatcher.group(1);
      Integer lineNum = parseInt(bracketMatcher.group(2));
      Integer col = parseInt(bracketMatcher.group(3));
      String message = bracketMatcher.group(4).trim();
      return new GradeResponse.CompileError(path, lineNum, col, message);
    }
    String payload = line.substring("[ERROR] ".length());
    String[] parts = payload.split(":", 4);
    if (parts.length >= 3) {
      if (!payload.contains(".java")) {
        return null;
      }
      String path = parts[0];
      Integer lineNum = parseInt(parts[1]);
      Integer col = parts.length >= 4 ? parseInt(parts[2]) : null;
      String message = parts.length == 4 ? parts[3] : parts[2];
      return new GradeResponse.CompileError(path, lineNum, col, message);
    }
    return null;
  }

  private GradeResponse.TestSummary parseTestSummary(List<String> consoleLines) {
    int runs = 0;
    int failures = 0;
    List<GradeResponse.TestFailure> failureList = new ArrayList<>();
    for (int i = 0; i < consoleLines.size(); i++) {
      String line = consoleLines.get(i);
      Matcher summaryMatcher = SUMMARY_PATTERN.matcher(line);
      if (summaryMatcher.matches()) {
        runs = Integer.parseInt(summaryMatcher.group(1));
        failures =
            Integer.parseInt(summaryMatcher.group(2))
                + Integer.parseInt(summaryMatcher.group(3));
      }
      Matcher failureMatcher = FAILURE_PATTERN.matcher(line);
      if (failureMatcher.matches()) {
        String testName = failureMatcher.group(1);
        String message = "";
        if (i + 1 < consoleLines.size()) {
          String next = consoleLines.get(i + 1).replace("[ERROR]", "").trim();
          if (!next.isBlank()) {
            message = next;
          }
        }
        failureList.add(new GradeResponse.TestFailure(testName, message));
      }
    }
    int passed = Math.max(0, runs - failures);
    return new GradeResponse.TestSummary(passed, failures, failureList);
  }

  private Integer parseInt(String candidate) {
    try {
      return Integer.parseInt(candidate.replaceAll("[^0-9]", ""));
    } catch (NumberFormatException e) {
      return null;
    }
  }

  private void deleteWorkspace(Path workspace) {
    try {
      Files.walk(workspace)
          .sorted(Comparator.reverseOrder())
          .forEach(
              path -> {
                try {
                  Files.deleteIfExists(path);
                } catch (IOException e) {
                  // ignore
                }
              });
    } catch (IOException e) {
      // ignore
    }
  }

  private record GradeOutcome(List<String> consoleLines, int exitCode) {}
}
