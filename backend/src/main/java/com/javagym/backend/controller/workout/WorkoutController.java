package com.javagym.backend.controller.workout;

import com.javagym.backend.model.workout.WorkoutResponse;
import com.javagym.backend.model.workout.WorkoutStartRequest;
import com.javagym.backend.model.workout.WorkoutSubmitRequest;
import com.javagym.backend.service.WorkoutService;
import jakarta.validation.Valid;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/workout")
@Validated
public class WorkoutController {

  private final WorkoutService workoutService;

  public WorkoutController(WorkoutService workoutService) {
    this.workoutService = workoutService;
  }

  @GetMapping("/state")
  public WorkoutResponse state() {
    return workoutService.getState();
  }

  @PostMapping("/start")
  public WorkoutResponse start(@RequestBody(required = false) WorkoutStartRequest request) {
    return workoutService.start(request);
  }

  @PostMapping("/submit")
  public WorkoutResponse submit(@Valid @RequestBody WorkoutSubmitRequest request) {
    return workoutService.submit(request);
  }
}

