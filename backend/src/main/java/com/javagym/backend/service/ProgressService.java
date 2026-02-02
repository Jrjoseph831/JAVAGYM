package com.javagym.backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.javagym.backend.model.progress.ProgressState;
import com.javagym.backend.model.structure.PackDto;
import com.javagym.backend.model.structure.SectionDto;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.function.Function;
import java.util.function.UnaryOperator;

@Service
public class ProgressService {

  private final ObjectMapper objectMapper;
  private final StructureService structureService;
  private final Path storagePath;
  private final Object lock = new Object();

  public ProgressService(ObjectMapper objectMapper, StructureService structureService) {
    this.objectMapper = objectMapper;
    this.structureService = structureService;
    this.storagePath = Path.of(".java-gym", "progress.json");
  }

  public ProgressState loadState() {
    synchronized (lock) {
      if (Files.exists(storagePath)) {
        try {
          return objectMapper.readValue(storagePath.toFile(), ProgressState.class);
        } catch (IOException e) {
          throw new IllegalStateException("Unable to read progress file", e);
        }
      }
      ProgressState state = createDefaultState();
      saveState(state);
      return state;
    }
  }

  public void saveState(ProgressState state) {
    synchronized (lock) {
      try {
        Files.createDirectories(storagePath.getParent());
        objectMapper.writerWithDefaultPrettyPrinter().writeValue(storagePath.toFile(), state);
      } catch (IOException e) {
        throw new IllegalStateException("Unable to write progress file", e);
      }
    }
  }

  public ProgressState updateState(UnaryOperator<ProgressState> updater) {
    synchronized (lock) {
      ProgressState current;
      if (Files.exists(storagePath)) {
        try {
          current = objectMapper.readValue(storagePath.toFile(), ProgressState.class);
        } catch (IOException e) {
          throw new IllegalStateException("Unable to read progress file", e);
        }
      } else {
        current = createDefaultState();
      }
      ProgressState updated = updater.apply(current);
      saveState(updated);
      return updated;
    }
  }

  public <T> T updateStateWithResult(Function<ProgressState, UpdateResult<T>> updater) {
    synchronized (lock) {
      ProgressState current;
      if (Files.exists(storagePath)) {
        try {
          current = objectMapper.readValue(storagePath.toFile(), ProgressState.class);
        } catch (IOException e) {
          throw new IllegalStateException("Unable to read progress file", e);
        }
      } else {
        current = createDefaultState();
      }
      UpdateResult<T> result = updater.apply(current);
      saveState(result.state());
      return result.result();
    }
  }

  public record UpdateResult<T>(ProgressState state, T result) {}

  private ProgressState createDefaultState() {
    List<SectionDto> sections = structureService.getSections();
    if (sections.isEmpty()) {
      throw new IllegalStateException("No sections available");
    }
    Map<String, ProgressState.SectionProgress> sectionMap = new LinkedHashMap<>();
    SectionDto firstSection = sections.get(0);
    PackDto firstPack = structureService.getPacksForSection(firstSection.sectionId()).stream().findFirst()
        .orElseThrow(() -> new IllegalStateException("No packs in section " + firstSection.sectionId()));
    for (SectionDto section : sections) {
      Map<String, ProgressState.PackProgress> packMap = new LinkedHashMap<>();
      List<PackDto> packs = structureService.getPacksForSection(section.sectionId());
      for (int idx = 0; idx < packs.size(); idx++) {
        PackDto pack = packs.get(idx);
        String status = section.sectionId().equals(firstSection.sectionId()) && pack.packId().equals(firstPack.packId())
            ? "ACTIVE" : "LOCKED";
        packMap.put(pack.packId(), createPackProgress(pack, status));
      }
      sectionMap.put(section.sectionId(), new ProgressState.SectionProgress(packMap,
          new ProgressState.SectionTestProgress("LOCKED", new ArrayList<>(), 0, new ArrayList<>(), 0, new ArrayList<>())));
    }
    ProgressState.Active active = new ProgressState.Active(firstSection.sectionId(), firstPack.packId(), "PACK", 0);
    return new ProgressState(active, sectionMap);
  }

  private ProgressState.PackProgress createPackProgress(PackDto pack, String status) {
    Map<String, ProgressState.CardStats> stats = pack.cardIds().stream()
        .collect(Collectors.toMap(id -> id,
            id -> new ProgressState.CardStats(0, 0, Long.MAX_VALUE, "NONE"),
            (a, b) -> a,
            LinkedHashMap::new));
    return new ProgressState.PackProgress(
        status,
        0,
        new ArrayList<>(),
        pack.finisherCount(),
        0,
        new ArrayList<>(),
        0,
        false,
        0,
        0,
        Long.MAX_VALUE,
        0,
        stats);
  }
}
