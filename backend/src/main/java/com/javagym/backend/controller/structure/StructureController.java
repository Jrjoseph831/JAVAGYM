package com.javagym.backend.controller.structure;

import com.javagym.backend.model.structure.PackDto;
import com.javagym.backend.model.structure.SectionDto;
import com.javagym.backend.service.StructureService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/structure")
public class StructureController {

  private final StructureService structureService;

  public StructureController(StructureService structureService) {
    this.structureService = structureService;
  }

  @GetMapping("/sections")
  public List<SectionDto> sections() {
    return structureService.getSections();
  }

  @GetMapping("/sections/{sectionId}/packs")
  public List<PackDto> packs(@PathVariable String sectionId) {
    return structureService.getPacksForSection(sectionId);
  }
}
