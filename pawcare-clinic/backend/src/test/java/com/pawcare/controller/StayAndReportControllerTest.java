package com.pawcare.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.pawcare.dto.CompleteStayRequest;
import com.pawcare.dto.CreateStayRequest;
import com.pawcare.dto.DailyReportResponse;
import com.pawcare.dto.KennelCapacityDto;
import com.pawcare.dto.RescheduleLogDto;
import com.pawcare.dto.RescheduleRequest;
import com.pawcare.dto.RescheduleResponse;
import com.pawcare.dto.StayResponse;
import com.pawcare.exception.ApiException;
import com.pawcare.service.ReportService;
import com.pawcare.service.StayService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest({StayController.class, ReportController.class})
class StayAndReportControllerTest {

  @Autowired private MockMvc mockMvc;
  @MockBean private StayService stayService;
  @MockBean private ReportService reportService;

  private static final StayResponse MILO =
      new StayResponse(
          1L, "Milo", "Nguyen Minh Anh", "SMALL", "2026-12-25", 2, 400_000, 0, 0, null, 0, null, "BOOKED");

  @Test
  void listStays_forwardsQueryParamsAndReturns200() throws Exception {
    when(stayService.listStays(" milo ", "BOOKED")).thenReturn(List.of(MILO));

    mockMvc
        .perform(get("/api/stays").param("petName", " milo ").param("status", "BOOKED"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].petName").value("Milo"));
  }

  @Test
  void createStay_returns201AndRejectsNonIntegerNightsWith400() throws Exception {
    when(stayService.createStay(any(CreateStayRequest.class))).thenReturn(MILO);

    mockMvc
        .perform(
            post("/api/stays")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"petName":"Milo","ownerName":"Nguyen Minh Anh","kennelType":"SMALL","checkInDate":"2026-12-25","nights":2}
                    """))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.id").value(1));

    mockMvc
        .perform(
            post("/api/stays")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"petName":"Milo","ownerName":"Owner","kennelType":"SMALL","checkInDate":"2026-12-25","nights":1.5}
                    """))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").exists());

    mockMvc
        .perform(
            post("/api/stays")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"petName":"Milo","ownerName":"Owner","kennelType":"SMALL","checkInDate":"2026-12-25","nights":"abc"}
                    """))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").exists());

    mockMvc
        .perform(
            post("/api/stays")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{bad"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").exists());

    when(stayService.createStay(null))
        .thenThrow(new ApiException(HttpStatus.BAD_REQUEST, "Request body is required"));
    mockMvc
        .perform(post("/api/stays"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("Request body is required"));
  }

  @Test
  void invalidPathIdAndMissingStay_return400And404JsonErrors() throws Exception {
    mockMvc
        .perform(post("/api/stays/abc/cancel"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").exists());

    when(stayService.cancelStay(999L))
        .thenThrow(new ApiException(HttpStatus.NOT_FOUND, "Stay not found: 999"));
    mockMvc
        .perform(post("/api/stays/999/cancel"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("Stay not found: 999"));

    when(stayService.getRescheduleHistory(999L))
        .thenThrow(new ApiException(HttpStatus.NOT_FOUND, "Stay not found: 999"));
    mockMvc
        .perform(get("/api/stays/999/history"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("Stay not found: 999"));
  }

  @Test
  void cancelRescheduleAndHistory_returnExpectedStatuses() throws Exception {
    when(stayService.cancelStay(4L))
        .thenThrow(new ApiException(HttpStatus.CONFLICT, "Only BOOKED stays can be cancelled"));

    mockMvc
        .perform(post("/api/stays/4/cancel"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("Only BOOKED stays can be cancelled"));

    RescheduleLogDto log =
        new RescheduleLogDto(1L, 1L, "2026-12-25", "2026-12-28", 5, 0, "2026-12-20");
    when(stayService.rescheduleStay(eq(1L), any(RescheduleRequest.class)))
        .thenReturn(new RescheduleResponse(MILO, 0, List.of(log)));

    mockMvc
        .perform(
            post("/api/stays/1/reschedule")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"newDate":"2026-12-28"}
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.fee").value(0))
        .andExpect(jsonPath("$.history[0].newDate").value("2026-12-28"));

    when(stayService.getRescheduleHistory(1L)).thenReturn(List.of(log));
    mockMvc
        .perform(get("/api/stays/1/history"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].daysBefore").value(5));
  }

  @Test
  void completeStay_acceptsOptionalBodyAndDailyReportRejectsMissingDate() throws Exception {
    StayResponse completed =
        new StayResponse(
            1L, "Milo", "Nguyen Minh Anh", "SMALL", "2026-12-25", 2, 400_000, 0, 0, null, 0, 400_000, "COMPLETED");
    when(stayService.completeStay(eq(1L), any())).thenReturn(completed);

    mockMvc
        .perform(post("/api/stays/1/complete"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("COMPLETED"));

    when(stayService.completeStay(eq(2L), eq(new CompleteStayRequest("PAW10"))))
        .thenReturn(completed);
    mockMvc
        .perform(
            post("/api/stays/2/complete")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"loyaltyCode":"PAW10"}
                    """))
        .andExpect(status().isOk());

    mockMvc
        .perform(get("/api/reports/daily"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").exists());

    when(reportService.getDailyReport("2026-12-26"))
        .thenReturn(
            new DailyReportResponse(
                "2026-12-26",
                new KennelCapacityDto(4, 0, 4),
                new KennelCapacityDto(0, 4, 4),
                0,
                0,
                0,
                0,
                0));

    mockMvc
        .perform(get("/api/reports/daily").param("date", "2026-12-26"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.small.used").value(4))
        .andExpect(jsonPath("$.large.available").value(4));
  }
}
