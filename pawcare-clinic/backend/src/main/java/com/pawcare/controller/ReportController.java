package com.pawcare.controller;

import com.pawcare.dto.DailyReportResponse;
import com.pawcare.service.ReportService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** REST endpoint for daily kennel capacity and revenue reports. */
@RestController
@RequestMapping("/api/reports")
public class ReportController {

  private final ReportService reportService;

  public ReportController(ReportService reportService) {
    this.reportService = reportService;
  }

  @GetMapping("/daily")
  public DailyReportResponse getDailyReport(@RequestParam String date) {
    return reportService.getDailyReport(date);
  }
}
