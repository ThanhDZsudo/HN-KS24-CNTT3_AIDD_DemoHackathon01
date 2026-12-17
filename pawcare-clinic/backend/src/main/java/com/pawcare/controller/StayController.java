package com.pawcare.controller;

import com.pawcare.dto.CompleteStayRequest;
import com.pawcare.dto.CreateStayRequest;
import com.pawcare.dto.RescheduleLogDto;
import com.pawcare.dto.RescheduleRequest;
import com.pawcare.dto.RescheduleResponse;
import com.pawcare.dto.StayResponse;
import com.pawcare.service.StayService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** REST endpoints for boarding stay CRUD and lifecycle transitions. */
@RestController
@RequestMapping("/api/stays")
public class StayController {

  private final StayService stayService;

  public StayController(StayService stayService) {
    this.stayService = stayService;
  }

  @GetMapping
  public List<StayResponse> listStays(
      @RequestParam(required = false) String petName,
      @RequestParam(required = false) String status) {
    return stayService.listStays(petName, status);
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public StayResponse createStay(@RequestBody(required = false) CreateStayRequest request) {
    return stayService.createStay(request);
  }

  @PostMapping("/{id}/cancel")
  public StayResponse cancelStay(@PathVariable Long id) {
    return stayService.cancelStay(id);
  }

  @PostMapping("/{id}/reschedule")
  public RescheduleResponse rescheduleStay(
      @PathVariable Long id, @RequestBody(required = false) RescheduleRequest request) {
    return stayService.rescheduleStay(id, request);
  }

  @GetMapping("/{id}/history")
  public List<RescheduleLogDto> getHistory(@PathVariable Long id) {
    return stayService.getRescheduleHistory(id);
  }

  @PostMapping("/{id}/complete")
  public StayResponse completeStay(
      @PathVariable Long id, @RequestBody(required = false) CompleteStayRequest request) {
    return stayService.completeStay(id, request);
  }
}
