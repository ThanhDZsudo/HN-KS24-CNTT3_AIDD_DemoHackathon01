package com.pawcare.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import com.pawcare.dto.DailyReportResponse;
import com.pawcare.exception.ApiException;
import com.pawcare.model.KennelType;
import com.pawcare.model.Stay;
import com.pawcare.model.StayStatus;
import com.pawcare.repository.StayRepository;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

  @Mock private StayRepository stayRepository;

  private ReportService reportService;

  @BeforeEach
  void setUp() {
    reportService = new ReportService(stayRepository);
  }

  @Test
  void getDailyReport_computesSeparateCapacitiesAndRevenueTotals() {
    LocalDate date = LocalDate.of(2026, 12, 29);
    when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(date, KennelType.SMALL, StayStatus.BOOKED))
        .thenReturn(1L);
    when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(date, KennelType.LARGE, StayStatus.BOOKED))
        .thenReturn(2L);

    Stay completed1 = new Stay();
    completed1.setTotalPrice(600_000);
    completed1.setTotalFee(90_000);
    completed1.setDiscount(60_000);
    completed1.setFinalAmount(630_000);
    completed1.setStatus(StayStatus.COMPLETED);

    Stay seededMax = new Stay();
    seededMax.setTotalPrice(500_000);
    seededMax.setTotalFee(0);
    seededMax.setDiscount(0);
    seededMax.setFinalAmount(null);
    seededMax.setStatus(StayStatus.COMPLETED);

    when(stayRepository.findByCheckInDateAndStatus(date, StayStatus.COMPLETED))
        .thenReturn(List.of(completed1, seededMax));

    DailyReportResponse report = reportService.getDailyReport("2026-12-29");

    assertEquals("2026-12-29", report.date());
    assertEquals(1, report.small().used());
    assertEquals(3, report.small().available());
    assertEquals(4, report.small().capacity());
    assertEquals(2, report.large().used());
    assertEquals(2, report.large().available());
    assertEquals(2, report.completedCount());
    assertEquals(1_100_000, report.originalRevenue());
    assertEquals(90_000, report.totalRescheduleFee());
    assertEquals(60_000, report.totalDiscount());
    assertEquals(1_130_000, report.actualRevenue());
  }

  @Test
  void getDailyReport_rejectsInvalidDateWith400() {
    assertEquals(
        HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> reportService.getDailyReport("")).getStatus());
    assertEquals(
        HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> reportService.getDailyReport("2026-02-31")).getStatus());
  }
}
