package com.javagym.backend.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.javagym.backend.model.structure.PackDto;
import com.javagym.backend.model.structure.SectionDto;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class StructureService {

  private final List<SectionDto> sections;
  private final List<PackDto> packs;
  private final Map<String, PackDto> packLookup;

  public StructureService(ObjectMapper objectMapper) {
    this.sections = readList(objectMapper, "structure/sections.json", new TypeReference<>() {});
    this.packs = readList(objectMapper, "structure/packs.json", new TypeReference<>() {});
    this.packLookup = packs.stream().collect(Collectors.toMap(PackDto::packId, p -> p));
    this.sections.sort(Comparator.comparingInt(SectionDto::order));
    this.packs.sort(Comparator.comparingInt(PackDto::order));
  }

  private <T> List<T> readList(ObjectMapper mapper, String resourcePath, TypeReference<List<T>> reference) {
    try (InputStream is = new ClassPathResource(resourcePath).getInputStream()) {
      List<T> list = mapper.readValue(is, reference);
      return list;
    } catch (IOException e) {
      throw new IllegalStateException("Unable to read structure resource: " + resourcePath, e);
    }
  }

  public List<SectionDto> getSections() {
    return List.copyOf(sections);
  }

  public List<PackDto> getPacksForSection(String sectionId) {
    return packs.stream()
        .filter(pack -> pack.sectionId().equals(sectionId))
        .sorted(Comparator.comparingInt(PackDto::order))
        .collect(Collectors.toList());
  }

  public PackDto getPack(String packId) {
    PackDto pack = packLookup.get(packId);
    if (pack == null) {
      throw new IllegalStateException("Pack not found: " + packId);
    }
    return pack;
  }
}
