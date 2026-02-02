package com.javagym.backend.controller.workout;

import com.javagym.backend.model.workout.WorkoutResponse;
import com.javagym.backend.model.workout.WorkoutSubmitRequest;
import com.javagym.backend.service.WorkoutService;
import jakarta.validation.Valid;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/section-test")
@Validated
public class SectionTestController {

  private final WorkoutService workoutService;

  public SectionTestController(WorkoutService workoutService) {
    this.workoutService = workoutService;
  }

  @PostMapping("/start")
  public WorkoutResponse start() {
    return workoutService.startSectionTest();
  }

  @PostMapping("/submit")
  public WorkoutResponse submit(@Valid @RequestBody WorkoutSubmitRequest request) {
    return workoutService.submitSectionTest(request);
  }
}

