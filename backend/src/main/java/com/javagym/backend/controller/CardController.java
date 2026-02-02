package com.javagym.backend.controller;

import com.javagym.backend.model.CardDto;
import com.javagym.backend.model.GradeRequest;
import com.javagym.backend.model.GradeResponse;
import com.javagym.backend.service.CardService;
import com.javagym.backend.service.GradeService;
import jakarta.validation.Valid;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@Validated
public class CardController {

  private final CardService cardService;
  private final GradeService gradeService;

  public CardController(CardService cardService, GradeService gradeService) {
    this.cardService = cardService;
    this.gradeService = gradeService;
  }

  @GetMapping("/cards/next")
  public CardDto nextCard() {
    return cardService.getCard("java-core-001");
  }

  @PostMapping("/submissions/grade")
  public GradeResponse grade(@Valid @RequestBody GradeRequest request) {
    return gradeService.gradeSubmission(request);
  }
}
