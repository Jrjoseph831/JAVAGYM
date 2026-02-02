package com.javagym.backend.service;

import com.javagym.backend.model.CardDto;
import com.javagym.backend.model.GradeRequest;
import com.javagym.backend.model.GradeResponse;
import com.javagym.backend.model.progress.ProgressState;
import com.javagym.backend.model.structure.PackDto;
import com.javagym.backend.model.structure.SectionDto;
import com.javagym.backend.model.workout.WorkoutResponse;
import com.javagym.backend.model.workout.WorkoutStartRequest;
import com.javagym.backend.model.workout.WorkoutStateDto;
import com.javagym.backend.model.workout.WorkoutSubmitRequest;
import jakarta.validation.ValidationException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

@Service
public class WorkoutService {

  private static final int SECTION_TEST_SAMPLE_COUNT_PER_PACK = 2;

  private final CardService cardService;
  private final GradeService gradeService;
  private final StructureService structureService;
  private final ProgressService progressService;
  private final Random random = new Random();

  public WorkoutService(
      CardService cardService,
      GradeService gradeService,
      StructureService structureService,
      ProgressService progressService) {
    this.cardService = cardService;
    this.gradeService = gradeService;
    this.structureService = structureService;
    this.progressService = progressService;
  }

  public WorkoutResponse getState() {
    ProgressState state = progressService.loadState();
    return buildResponse(state, null, decideUiEvent(state));
  }

  public WorkoutResponse start(WorkoutStartRequest request) {
    ProgressState state =
        progressService.updateState(
            current -> {
              if (request == null || (isBlank(request.sectionId()) && isBlank(request.packId()))) {
                return current;
              }
              String sectionId = request.sectionId();
              String packId = request.packId();
              if (isBlank(sectionId) || isBlank(packId)) {
                throw new ValidationException("Both sectionId and packId are required");
              }
              requireSection(sectionId);
              requirePackInSection(sectionId, packId);

              Map<String, ProgressState.SectionProgress> sections = new LinkedHashMap<>(current.sections());
              ProgressState.SectionProgress sectionProgress = requireSectionProgress(sections, sectionId);
              Map<String, ProgressState.PackProgress> packs = new LinkedHashMap<>(sectionProgress.packs());
              ProgressState.PackProgress packProgress = requirePackProgress(packs, packId);

              // Ensure selected pack is active/unlocked.
              if ("LOCKED".equals(packProgress.status())) {
                packs.put(packId, withStatus(packProgress, "ACTIVE"));
              }
              sections.put(sectionId, new ProgressState.SectionProgress(packs, sectionProgress.sectionTest()));

              ProgressState.Active active = new ProgressState.Active(sectionId, packId, "PACK", 0);
              return new ProgressState(active, sections);
            });

    return buildResponse(state, null, "NONE");
  }

  public WorkoutResponse submit(WorkoutSubmitRequest request) {
    if (request == null) {
      throw new ValidationException("Missing request body");
    }

    ProgressState before = progressService.loadState();
    ProgressState.Active active = before.active();
    if (!Objects.equals(active.sectionId(), request.sectionId())
        || !Objects.equals(active.packId(), request.packId())) {
      throw new ValidationException("Submission does not match active workout");
    }
    if (!"PACK".equals(active.mode())) {
      throw new ValidationException("Workout is not in PACK mode");
    }

    PackDto pack = requirePackInSection(request.sectionId(), request.packId());
    ProgressState.SectionProgress sectionProgress = requireSectionProgress(before.sections(), request.sectionId());
    ProgressState.PackProgress packProgress = requirePackProgress(sectionProgress.packs(), request.packId());
    String expectedCardId = currentPackCardId(pack, packProgress);
    if (!Objects.equals(expectedCardId, request.cardId())) {
      throw new ValidationException("Submission cardId does not match current card");
    }

    GradeResponse grade =
        gradeService.gradeSubmission(
            new GradeRequest(request.cardId(), request.files(), request.elapsedMs()));

    ProgressState after =
        progressService.updateState(
            current -> applyPackResult(current, pack, grade, request.elapsedMs()));

    String uiEvent = uiEventForPackSubmit(before, after, pack.packId());
    return buildResponse(after, grade, uiEvent);
  }

  public WorkoutResponse startSectionTest() {
    ProgressState state =
        progressService.updateState(
            current -> {
              String sectionId = current.active().sectionId();
              ProgressState.SectionProgress sectionProgress = requireSectionProgress(current.sections(), sectionId);
              ProgressState.SectionTestProgress st = sectionProgress.sectionTest();
              if (!"READY".equals(st.status()) && !"ACTIVE".equals(st.status())) {
                throw new ValidationException("Section test is not ready");
              }
              List<String> queue = generateSectionTestQueue(current, sectionId);
              ProgressState.SectionTestProgress updatedTest =
                  new ProgressState.SectionTestProgress(
                      "ACTIVE",
                      queue,
                      0,
                      new ArrayList<>(),
                      0,
                      new ArrayList<>());
              Map<String, ProgressState.SectionProgress> sections = new LinkedHashMap<>(current.sections());
              sections.put(sectionId, new ProgressState.SectionProgress(sectionProgress.packs(), updatedTest));
              ProgressState.Active active =
                  new ProgressState.Active(sectionId, current.active().packId(), "SECTION_TEST", 0);
              return new ProgressState(active, sections);
            });

    return buildResponse(state, null, "SECTION_TEST");
  }

  public WorkoutResponse submitSectionTest(WorkoutSubmitRequest request) {
    if (request == null) {
      throw new ValidationException("Missing request body");
    }

    ProgressState before = progressService.loadState();
    String sectionId = before.active().sectionId();
    ProgressState.SectionProgress sectionProgress = requireSectionProgress(before.sections(), sectionId);
    ProgressState.SectionTestProgress st = sectionProgress.sectionTest();

    String mode = before.active().mode();
    if (!"SECTION_TEST".equals(mode) && !"REMEDIAL".equals(mode)) {
      throw new ValidationException("Not currently in section test");
    }

    String expectedCardId = currentSectionTestCardId(st, mode);
    if (!Objects.equals(expectedCardId, request.cardId())) {
      throw new ValidationException("Submission cardId does not match current section test card");
    }

    GradeResponse grade =
        gradeService.gradeSubmission(
            new GradeRequest(request.cardId(), request.files(), request.elapsedMs()));

    ProgressState after =
        progressService.updateState(current -> applySectionTestResult(current, grade, request.elapsedMs()));

    String uiEvent = uiEventForSectionTestSubmit(before, after);
    return buildResponse(after, grade, uiEvent);
  }

  private String decideUiEvent(ProgressState state) {
    ProgressState.Active active = state.active();
    ProgressState.SectionProgress sectionProgress = requireSectionProgress(state.sections(), active.sectionId());
    ProgressState.PackProgress packProgress = requirePackProgress(sectionProgress.packs(), active.packId());
    if ("PACK".equals(active.mode())
        && packProgress.attempts() == 0
        && packProgress.currentCardIndex() == 0
        && !packProgress.finisherActive()
        && packProgress.passedCardIds().isEmpty()) {
      return "PACK_INTRO";
    }
    if ("PACK".equals(active.mode()) && "READY".equals(sectionProgress.sectionTest().status())) {
      return "SECTION_TEST_INTRO";
    }
    return "NONE";
  }

  private WorkoutResponse buildResponse(ProgressState state, GradeResponse grade, String uiEvent) {
    ProgressState.Active active = state.active();
    ProgressState.SectionProgress sectionProgress = requireSectionProgress(state.sections(), active.sectionId());
    PackDto pack = requirePackInSection(active.sectionId(), active.packId());
    ProgressState.PackProgress packProgress = requirePackProgress(sectionProgress.packs(), active.packId());

    String cardId = currentCardId(state, pack, packProgress, sectionProgress.sectionTest());
    CardDto card = cardService.getCard(cardId);

    WorkoutStateDto dto = toDto(state, pack, packProgress, sectionProgress.sectionTest());
    return new WorkoutResponse(dto, card, grade, uiEvent);
  }

  private WorkoutStateDto toDto(
      ProgressState state,
      PackDto pack,
      ProgressState.PackProgress packProgress,
      ProgressState.SectionTestProgress sectionTest) {
    long avgMs = packProgress.attempts() == 0 ? 0 : packProgress.totalMs() / Math.max(1, packProgress.attempts());

    PackDto nextPack = findNextPack(pack.sectionId(), pack.packId()).orElse(null);
    String nextPackId = nextPack == null ? null : nextPack.packId();
    String nextPackTitle = nextPack == null ? null : nextPack.title();

    int sectionTestTotal = sectionTest.queue() == null ? 0 : sectionTest.queue().size();
    int remedialTotal = sectionTest.remedialQueue() == null ? 0 : sectionTest.remedialQueue().size();
    int finisherTotal = packProgress.finisherQueue() == null ? 0 : packProgress.finisherQueue().size();

    return new WorkoutStateDto(
        state.active().sectionId(),
        state.active().packId(),
        packProgress.status(),
        state.active().mode(),
        packProgress.currentCardIndex(),
        pack.cardIds().size(),
        pack.title(),
        packProgress.finisherNeeded(),
        packProgress.finisherPasses(),
        packProgress.finisherActive(),
        packProgress.finisherPointer(),
        finisherTotal,
        packProgress.attempts(),
        packProgress.fails(),
        packProgress.bestMs(),
        avgMs,
        sectionTest.status(),
        sectionTest.queueIndex(),
        sectionTestTotal,
        sectionTest.remedialIndex(),
        remedialTotal,
        nextPackId,
        nextPackTitle);
  }

  private String currentCardId(
      ProgressState state,
      PackDto pack,
      ProgressState.PackProgress packProgress,
      ProgressState.SectionTestProgress sectionTest) {
    if ("SECTION_TEST".equals(state.active().mode()) || "REMEDIAL".equals(state.active().mode())) {
      return currentSectionTestCardId(sectionTest, state.active().mode());
    }
    return currentPackCardId(pack, packProgress);
  }

  private String currentPackCardId(PackDto pack, ProgressState.PackProgress packProgress) {
    if (packProgress.finisherActive()) {
      if (packProgress.finisherQueue().isEmpty()) {
        // Should not happen; fallback to first card.
        return pack.cardIds().get(0);
      }
      int idx = Math.min(packProgress.finisherPointer(), packProgress.finisherQueue().size() - 1);
      return packProgress.finisherQueue().get(idx);
    }
    int idx = Math.min(packProgress.currentCardIndex(), pack.cardIds().size() - 1);
    return pack.cardIds().get(idx);
  }

  private String currentSectionTestCardId(ProgressState.SectionTestProgress st, String mode) {
    if ("REMEDIAL".equals(mode)) {
      if (st.remedialQueue().isEmpty()) {
        throw new ValidationException("Remedial queue is empty");
      }
      int idx = Math.min(st.remedialIndex(), st.remedialQueue().size() - 1);
      return st.remedialQueue().get(idx);
    }
    if (st.queue().isEmpty()) {
      throw new ValidationException("Section test queue is empty");
    }
    int idx = Math.min(st.queueIndex(), st.queue().size() - 1);
    return st.queue().get(idx);
  }

  private ProgressState applyPackResult(
      ProgressState current,
      PackDto pack,
      GradeResponse grade,
      long elapsedMs) {
    boolean pass = "PASS".equals(grade.status()) && grade.testSummary().failed() == 0;

    Map<String, ProgressState.SectionProgress> sections = new LinkedHashMap<>(current.sections());
    ProgressState.SectionProgress sectionProgress = requireSectionProgress(sections, pack.sectionId());

    Map<String, ProgressState.PackProgress> packs = new LinkedHashMap<>(sectionProgress.packs());
    ProgressState.PackProgress packProgress = requirePackProgress(packs, pack.packId());

    String cardId = currentPackCardId(pack, packProgress);
    ProgressState.PackProgress updatedPackProgress = recordAttempt(packProgress, cardId, pass, elapsedMs);

    if (!pass) {
      packs.put(pack.packId(), updatedPackProgress);
      sections.put(pack.sectionId(), new ProgressState.SectionProgress(packs, sectionProgress.sectionTest()));
      return new ProgressState(current.active(), sections);
    }

    // PASS path.
    updatedPackProgress = recordPassMetadata(updatedPackProgress, cardId);

    if (updatedPackProgress.finisherActive()) {
      updatedPackProgress = advanceFinisher(updatedPackProgress);
      packs.put(pack.packId(), updatedPackProgress);

      ProgressState.SectionTestProgress sectionTest = sectionProgress.sectionTest();
      if ("COMPLETE".equals(updatedPackProgress.status())) {
        // Unlock next pack if any.
        findNextPack(pack.sectionId(), pack.packId())
            .ifPresent(
                nextPack -> {
                  ProgressState.PackProgress nextProgress = packs.get(nextPack.packId());
                  if (nextProgress != null && "LOCKED".equals(nextProgress.status())) {
                    packs.put(nextPack.packId(), withStatus(nextProgress, "ACTIVE"));
                  }
                });

        boolean allPacksComplete = packs.values().stream().allMatch(p -> "COMPLETE".equals(p.status()));
        if (allPacksComplete && "LOCKED".equals(sectionTest.status())) {
          sectionTest =
              new ProgressState.SectionTestProgress(
                  "READY",
                  sectionTest.queue(),
                  sectionTest.queueIndex(),
                  sectionTest.remedialQueue(),
                  sectionTest.remedialIndex(),
                  sectionTest.lastFailedCardIds());
        }
      }

      sections.put(pack.sectionId(), new ProgressState.SectionProgress(packs, sectionTest));
      return new ProgressState(current.active(), sections);
    }

    // Normal progression.
    if (updatedPackProgress.currentCardIndex() < pack.cardIds().size() - 1) {
      updatedPackProgress =
          new ProgressState.PackProgress(
              updatedPackProgress.status(),
              updatedPackProgress.currentCardIndex() + 1,
              updatedPackProgress.passedCardIds(),
              updatedPackProgress.finisherNeeded(),
              updatedPackProgress.finisherPasses(),
              updatedPackProgress.finisherQueue(),
              updatedPackProgress.finisherPointer(),
              updatedPackProgress.finisherActive(),
              updatedPackProgress.attempts(),
              updatedPackProgress.fails(),
              updatedPackProgress.bestMs(),
              updatedPackProgress.totalMs(),
              updatedPackProgress.cardStats());
      packs.put(pack.packId(), updatedPackProgress);
      sections.put(pack.sectionId(), new ProgressState.SectionProgress(packs, sectionProgress.sectionTest()));
      ProgressState.Active updatedActive =
          new ProgressState.Active(current.active().sectionId(), current.active().packId(), "PACK", updatedPackProgress.currentCardIndex());
      return new ProgressState(updatedActive, sections);
    }

    // Last card passed -> start finisher set.
    List<String> finisherQueue = pickRandomUnique(pack.cardIds(), updatedPackProgress.finisherNeeded());
    updatedPackProgress =
        new ProgressState.PackProgress(
            updatedPackProgress.status(),
            updatedPackProgress.currentCardIndex(),
            updatedPackProgress.passedCardIds(),
            updatedPackProgress.finisherNeeded(),
            0,
            finisherQueue,
            0,
            true,
            updatedPackProgress.attempts(),
            updatedPackProgress.fails(),
            updatedPackProgress.bestMs(),
            updatedPackProgress.totalMs(),
            updatedPackProgress.cardStats());
    packs.put(pack.packId(), updatedPackProgress);
    sections.put(pack.sectionId(), new ProgressState.SectionProgress(packs, sectionProgress.sectionTest()));
    return new ProgressState(current.active(), sections);
  }

  private ProgressState.PackProgress recordAttempt(
      ProgressState.PackProgress packProgress,
      String cardId,
      boolean pass,
      long elapsedMs) {
    Map<String, ProgressState.CardStats> cardStats = new LinkedHashMap<>(packProgress.cardStats());
    ProgressState.CardStats stats = cardStats.getOrDefault(cardId, new ProgressState.CardStats(0, 0, Long.MAX_VALUE, "NONE"));
    int attempts = stats.attempts() + 1;
    int fails = stats.fails() + (pass ? 0 : 1);
    long fastest = pass ? Math.min(stats.fastestMs(), elapsedMs) : stats.fastestMs();
    String last = pass ? "PASS" : "FAIL";
    cardStats.put(cardId, new ProgressState.CardStats(attempts, fails, fastest, last));

    int packAttempts = packProgress.attempts() + 1;
    int packFails = packProgress.fails() + (pass ? 0 : 1);
    long bestMs = pass ? Math.min(packProgress.bestMs(), elapsedMs) : packProgress.bestMs();
    long totalMs = packProgress.totalMs() + elapsedMs;

    return new ProgressState.PackProgress(
        packProgress.status(),
        packProgress.currentCardIndex(),
        packProgress.passedCardIds(),
        packProgress.finisherNeeded(),
        packProgress.finisherPasses(),
        packProgress.finisherQueue(),
        packProgress.finisherPointer(),
        packProgress.finisherActive(),
        packAttempts,
        packFails,
        bestMs,
        totalMs,
        cardStats);
  }

  private ProgressState.PackProgress recordPassMetadata(ProgressState.PackProgress packProgress, String cardId) {
    if (packProgress.passedCardIds().contains(cardId)) {
      return packProgress;
    }
    List<String> passed = new ArrayList<>(packProgress.passedCardIds());
    passed.add(cardId);
    return new ProgressState.PackProgress(
        packProgress.status(),
        packProgress.currentCardIndex(),
        passed,
        packProgress.finisherNeeded(),
        packProgress.finisherPasses(),
        packProgress.finisherQueue(),
        packProgress.finisherPointer(),
        packProgress.finisherActive(),
        packProgress.attempts(),
        packProgress.fails(),
        packProgress.bestMs(),
        packProgress.totalMs(),
        packProgress.cardStats());
  }

  private ProgressState.PackProgress advanceFinisher(ProgressState.PackProgress packProgress) {
    int nextPointer = packProgress.finisherPointer() + 1;
    int finisherPasses = packProgress.finisherPasses() + 1;
    if (nextPointer >= packProgress.finisherQueue().size()) {
      // Finisher complete -> pack complete.
      return new ProgressState.PackProgress(
          "COMPLETE",
          packProgress.currentCardIndex(),
          packProgress.passedCardIds(),
          packProgress.finisherNeeded(),
          finisherPasses,
          packProgress.finisherQueue(),
          nextPointer,
          false,
          packProgress.attempts(),
          packProgress.fails(),
          packProgress.bestMs(),
          packProgress.totalMs(),
          packProgress.cardStats());
    }

    return new ProgressState.PackProgress(
        packProgress.status(),
        packProgress.currentCardIndex(),
        packProgress.passedCardIds(),
        packProgress.finisherNeeded(),
        finisherPasses,
        packProgress.finisherQueue(),
        nextPointer,
        true,
        packProgress.attempts(),
        packProgress.fails(),
        packProgress.bestMs(),
        packProgress.totalMs(),
        packProgress.cardStats());
  }

  private ProgressState applySectionTestResult(ProgressState current, GradeResponse grade, long elapsedMs) {
    boolean pass = "PASS".equals(grade.status()) && grade.testSummary().failed() == 0;

    String sectionId = current.active().sectionId();
    ProgressState.SectionProgress sectionProgress = requireSectionProgress(current.sections(), sectionId);
    ProgressState.SectionTestProgress st = sectionProgress.sectionTest();
    String mode = current.active().mode();
    String cardId = currentSectionTestCardId(st, mode);

    // Update stats in whichever pack owns the card (first match).
    Map<String, ProgressState.SectionProgress> sections = new LinkedHashMap<>(current.sections());
    Map<String, ProgressState.PackProgress> packs = new LinkedHashMap<>(sectionProgress.packs());
    PackDto owningPack = findOwningPack(sectionId, cardId).orElse(null);
    if (owningPack != null) {
      ProgressState.PackProgress packProgress = requirePackProgress(packs, owningPack.packId());
      packs.put(owningPack.packId(), recordAttempt(packProgress, cardId, pass, elapsedMs));
    }

    ProgressState.SectionTestProgress updatedTest = st;
    ProgressState.Active updatedActive = current.active();

    if (!pass) {
      List<String> failed = new ArrayList<>(st.lastFailedCardIds());
      if (!failed.contains(cardId)) {
        failed.add(cardId);
      }
      if ("SECTION_TEST".equals(mode)) {
        updatedTest =
            new ProgressState.SectionTestProgress(
                st.status(),
                st.queue(),
                st.queueIndex(),
                List.copyOf(failed),
                0,
                failed);
        updatedActive = new ProgressState.Active(sectionId, current.active().packId(), "REMEDIAL", 0);
      } else {
        // REMEDIAL fail => stay on same remedial card.
        updatedTest =
            new ProgressState.SectionTestProgress(
                st.status(),
                st.queue(),
                st.queueIndex(),
                st.remedialQueue(),
                st.remedialIndex(),
                failed);
      }
    } else {
      if ("REMEDIAL".equals(mode)) {
        int nextIdx = st.remedialIndex() + 1;
        if (nextIdx >= st.remedialQueue().size()) {
          // Remedial done -> retake only failed cards as short test.
          updatedTest =
              new ProgressState.SectionTestProgress(
                  "ACTIVE",
                  st.lastFailedCardIds(),
                  0,
                  new ArrayList<>(),
                  0,
                  new ArrayList<>());
          updatedActive = new ProgressState.Active(sectionId, current.active().packId(), "SECTION_TEST", 0);
        } else {
          updatedTest =
              new ProgressState.SectionTestProgress(
                  st.status(),
                  st.queue(),
                  st.queueIndex(),
                  st.remedialQueue(),
                  nextIdx,
                  st.lastFailedCardIds());
        }
      } else {
        int next = st.queueIndex() + 1;
        if (next >= st.queue().size()) {
          // Section test passed (no failures because we switch to remedial immediately on fail).
          updatedTest =
              new ProgressState.SectionTestProgress(
                  "PASSED",
                  st.queue(),
                  next,
                  new ArrayList<>(),
                  0,
                  new ArrayList<>());
          updatedActive = new ProgressState.Active(sectionId, current.active().packId(), "PACK", 0);
          // Unlock next section if any (simple: set its first pack ACTIVE if locked).
          ProgressState unlocked = unlockNextSection(new ProgressState(updatedActive, sections), sectionId);
          sections = new LinkedHashMap<>(unlocked.sections());
          updatedActive = unlocked.active();
        } else {
          updatedTest =
              new ProgressState.SectionTestProgress(
                  st.status(),
                  st.queue(),
                  next,
                  st.remedialQueue(),
                  st.remedialIndex(),
                  st.lastFailedCardIds());
        }
      }
    }

    sections.put(sectionId, new ProgressState.SectionProgress(packs, updatedTest));
    return new ProgressState(updatedActive, sections);
  }

  private ProgressState unlockNextSection(ProgressState state, String completedSectionId) {
    List<SectionDto> sections = structureService.getSections();
    int idx = -1;
    for (int i = 0; i < sections.size(); i++) {
      if (Objects.equals(sections.get(i).sectionId(), completedSectionId)) {
        idx = i;
        break;
      }
    }
    if (idx < 0 || idx + 1 >= sections.size()) {
      return state;
    }
    SectionDto nextSection = sections.get(idx + 1);
    List<PackDto> nextPacks = structureService.getPacksForSection(nextSection.sectionId());
    if (nextPacks.isEmpty()) {
      return state;
    }
    PackDto firstNextPack = nextPacks.get(0);

    Map<String, ProgressState.SectionProgress> sectionMap = new LinkedHashMap<>(state.sections());
    ProgressState.SectionProgress nextSectionProgress = sectionMap.get(nextSection.sectionId());
    if (nextSectionProgress == null) {
      return state;
    }
    Map<String, ProgressState.PackProgress> packMap = new LinkedHashMap<>(nextSectionProgress.packs());
    ProgressState.PackProgress packProgress = packMap.get(firstNextPack.packId());
    if (packProgress != null && "LOCKED".equals(packProgress.status())) {
      packMap.put(firstNextPack.packId(), withStatus(packProgress, "ACTIVE"));
      sectionMap.put(nextSection.sectionId(), new ProgressState.SectionProgress(packMap, nextSectionProgress.sectionTest()));
    }
    ProgressState.Active active =
        new ProgressState.Active(nextSection.sectionId(), firstNextPack.packId(), "PACK", 0);
    return new ProgressState(active, sectionMap);
  }

  private List<String> generateSectionTestQueue(ProgressState state, String sectionId) {
    ProgressState.SectionProgress sectionProgress = requireSectionProgress(state.sections(), sectionId);
    List<PackDto> packs = structureService.getPacksForSection(sectionId);
    Set<String> already = new HashSet<>();
    List<String> queue = new ArrayList<>();
    for (PackDto pack : packs) {
      ProgressState.PackProgress packProgress = requirePackProgress(sectionProgress.packs(), pack.packId());
      for (int i = 0; i < SECTION_TEST_SAMPLE_COUNT_PER_PACK; i++) {
        String pick = pickWeightedCard(pack.cardIds(), packProgress, already);
        if (pick != null) {
          already.add(pick);
          queue.add(pick);
        }
      }
    }
    if (queue.isEmpty()) {
      // Fallback: at least one card from first pack.
      if (!packs.isEmpty() && !packs.get(0).cardIds().isEmpty()) {
        queue.add(packs.get(0).cardIds().get(0));
      }
    }
    return queue;
  }

  private String pickWeightedCard(List<String> candidates, ProgressState.PackProgress packProgress, Set<String> excluded) {
    List<String> pool = candidates.stream().filter(id -> !excluded.contains(id)).toList();
    if (pool.isEmpty()) {
      return null;
    }
    long total = 0;
    for (String id : pool) {
      ProgressState.CardStats stats = packProgress.cardStats().get(id);
      int fails = stats == null ? 0 : stats.fails();
      total += (1L + fails);
    }
    long roll = (long) (random.nextDouble() * total);
    for (String id : pool) {
      ProgressState.CardStats stats = packProgress.cardStats().get(id);
      int fails = stats == null ? 0 : stats.fails();
      long w = 1L + fails;
      if (roll < w) {
        return id;
      }
      roll -= w;
    }
    return pool.get(pool.size() - 1);
  }

  private List<String> pickRandomUnique(List<String> population, int count) {
    List<String> pool = new ArrayList<>(population);
    List<String> out = new ArrayList<>();
    for (int i = 0; i < count && !pool.isEmpty(); i++) {
      int idx = random.nextInt(pool.size());
      out.add(pool.remove(idx));
    }
    return out;
  }

  private Optional<PackDto> findNextPack(String sectionId, String currentPackId) {
    List<PackDto> packs = structureService.getPacksForSection(sectionId);
    for (int i = 0; i < packs.size(); i++) {
      if (Objects.equals(packs.get(i).packId(), currentPackId)) {
        if (i + 1 < packs.size()) {
          return Optional.of(packs.get(i + 1));
        }
        return Optional.empty();
      }
    }
    return Optional.empty();
  }

  private Optional<PackDto> findOwningPack(String sectionId, String cardId) {
    for (PackDto pack : structureService.getPacksForSection(sectionId)) {
      if (pack.cardIds().contains(cardId)) {
        return Optional.of(pack);
      }
    }
    return Optional.empty();
  }

  private SectionDto requireSection(String sectionId) {
    return structureService.getSections().stream()
        .filter(s -> Objects.equals(s.sectionId(), sectionId))
        .findFirst()
        .orElseThrow(() -> new ValidationException("Unknown sectionId: " + sectionId));
  }

  private PackDto requirePackInSection(String sectionId, String packId) {
    return structureService.getPacksForSection(sectionId).stream()
        .filter(p -> Objects.equals(p.packId(), packId))
        .findFirst()
        .orElseThrow(() -> new ValidationException("Unknown packId: " + packId));
  }

  private ProgressState.SectionProgress requireSectionProgress(Map<String, ProgressState.SectionProgress> sections, String sectionId) {
    ProgressState.SectionProgress progress = sections.get(sectionId);
    if (progress == null) {
      throw new ValidationException("No progress for section: " + sectionId);
    }
    return progress;
  }

  private ProgressState.PackProgress requirePackProgress(Map<String, ProgressState.PackProgress> packs, String packId) {
    ProgressState.PackProgress progress = packs.get(packId);
    if (progress == null) {
      throw new ValidationException("No progress for pack: " + packId);
    }
    return progress;
  }

  private ProgressState.PackProgress withStatus(ProgressState.PackProgress p, String status) {
    return new ProgressState.PackProgress(
        status,
        p.currentCardIndex(),
        p.passedCardIds(),
        p.finisherNeeded(),
        p.finisherPasses(),
        p.finisherQueue(),
        p.finisherPointer(),
        p.finisherActive(),
        p.attempts(),
        p.fails(),
        p.bestMs(),
        p.totalMs(),
        p.cardStats());
  }

  private static boolean isBlank(String value) {
    return value == null || value.isBlank();
  }

  private String uiEventForPackSubmit(ProgressState before, ProgressState after, String packId) {
    ProgressState.SectionProgress beforeSection = requireSectionProgress(before.sections(), before.active().sectionId());
    ProgressState.SectionProgress afterSection = requireSectionProgress(after.sections(), after.active().sectionId());
    ProgressState.PackProgress beforePack = requirePackProgress(beforeSection.packs(), packId);
    ProgressState.PackProgress afterPack = requirePackProgress(afterSection.packs(), packId);
    if (!"COMPLETE".equals(beforePack.status()) && "COMPLETE".equals(afterPack.status())) {
      return "PACK_COMPLETE";
    }
    return "NONE";
  }

  private String uiEventForSectionTestSubmit(ProgressState before, ProgressState after) {
    ProgressState.SectionProgress beforeSection = requireSectionProgress(before.sections(), before.active().sectionId());
    ProgressState.SectionProgress afterSection = requireSectionProgress(after.sections(), after.active().sectionId());
    String beforeStatus = beforeSection.sectionTest().status();
    String afterStatus = afterSection.sectionTest().status();
    if (!"PASSED".equals(beforeStatus) && "PASSED".equals(afterStatus)) {
      return "SECTION_COMPLETE";
    }
    return "SECTION_TEST";
  }
}
