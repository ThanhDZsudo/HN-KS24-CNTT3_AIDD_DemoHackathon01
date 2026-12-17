package com.pawcare.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pawcare.dto.CompleteStayRequest;
import com.pawcare.dto.CreateStayRequest;
import com.pawcare.dto.RescheduleRequest;
import com.pawcare.dto.RescheduleResponse;
import com.pawcare.dto.StayResponse;
import com.pawcare.exception.ApiException;
import com.pawcare.model.KennelType;
import com.pawcare.model.RescheduleLog;
import com.pawcare.model.Stay;
import com.pawcare.model.StayStatus;
import com.pawcare.repository.RescheduleLogRepository;
import com.pawcare.repository.StayRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class StayServiceTest {

  @Mock private StayRepository stayRepository;
  @Mock private RescheduleLogRepository rescheduleLogRepository;

  private StayService stayService;

  @BeforeEach
  void setUp() {
    stayService = new StayService(stayRepository, rescheduleLogRepository, new TodayProvider("2026-12-20"));
  }

  private Stay buildStay(
      Long id, String petName, KennelType type, LocalDate checkIn, int nights, int totalPrice, StayStatus status) {
    Stay stay = new Stay();
    stay.setId(id);
    stay.setPetName(petName);
    stay.setOwnerName("Owner");
    stay.setKennelType(type);
    stay.setCheckInDate(checkIn);
    stay.setNights(nights);
    stay.setTotalPrice(totalPrice);
    stay.setStatus(status);
    return stay;
  }

  @Test
  void listStays_trimsPetNameAndAcceptsEmptyStatus() {
    Stay milo = buildStay(1L, "Milo", KennelType.SMALL, LocalDate.of(2026, 12, 25), 2, 400_000, StayStatus.BOOKED);
    when(stayRepository.searchStays("milo", null)).thenReturn(List.of(milo));

    List<StayResponse> result = stayService.listStays(" milo ", "");

    assertEquals(1, result.size());
    assertEquals("Milo", result.get(0).petName());
    verify(stayRepository).searchStays("milo", null);
  }

  @Test
  void listStays_escapesSqlLikeWildcardsInPetNameFilter() {
    when(stayRepository.searchStays("50!%!_!!", null)).thenReturn(List.of());

    List<StayResponse> result = stayService.listStays(" 50%_! ", null);

    assertEquals(0, result.size());
    verify(stayRepository).searchStays("50!%!_!!", null);
  }

  @Test
  void listStays_rejectsInvalidStatusWith400() {
    ApiException ex = assertThrows(ApiException.class, () -> stayService.listStays(null, "PENDING"));
    assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());

    ApiException blankEx = assertThrows(ApiException.class, () -> stayService.listStays(null, "   "));
    assertEquals(HttpStatus.BAD_REQUEST, blankEx.getStatus());
  }

  @Test
  void createStay_calculatesTotalPriceAndPersistsBookedStay() {
    when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            LocalDate.of(2026, 12, 24), KennelType.LARGE, StayStatus.BOOKED))
        .thenReturn(2L);
    when(stayRepository.save(any(Stay.class)))
        .thenAnswer(inv -> {
          Stay s = inv.getArgument(0);
          s.setId(10L);
          return s;
        });

    StayResponse created =
        stayService.createStay(new CreateStayRequest("  Biscuit ", " Lan ", "LARGE", "2026-12-24", 3));

    assertEquals(10L, created.id());
    assertEquals("Biscuit", created.petName());
    assertEquals("Lan", created.ownerName());
    assertEquals(750_000, created.totalPrice());
    assertEquals("BOOKED", created.status());
  }

  @Test
  void createStay_rejectsInvalidInputsWith400() {
    assertEquals(
        HttpStatus.BAD_REQUEST,
        assertThrows(
                ApiException.class,
                () -> stayService.createStay(new CreateStayRequest("  ", "Owner", "SMALL", "2026-12-24", 2)))
            .getStatus());
    assertEquals(
        HttpStatus.BAD_REQUEST,
        assertThrows(
                ApiException.class,
                () -> stayService.createStay(new CreateStayRequest("Milo", "Owner", "MEDIUM", "2026-12-24", 2)))
            .getStatus());
    assertEquals(
        HttpStatus.BAD_REQUEST,
        assertThrows(
                ApiException.class,
                () -> stayService.createStay(new CreateStayRequest("Milo", "Owner", "SMALL", "2026-02-31", 2)))
            .getStatus());
    assertEquals(
        HttpStatus.BAD_REQUEST,
        assertThrows(
                ApiException.class,
                () -> stayService.createStay(new CreateStayRequest("Milo", "Owner", "SMALL", "2026-12-19", 2)))
            .getStatus());
    assertEquals(
        HttpStatus.BAD_REQUEST,
        assertThrows(
                ApiException.class,
                () -> stayService.createStay(new CreateStayRequest("Milo", "Owner", "SMALL", "2026-12-24", 0)))
            .getStatus());
    assertEquals(
        HttpStatus.BAD_REQUEST,
        assertThrows(
                ApiException.class,
                () -> stayService.createStay(new CreateStayRequest("Milo", "Owner", "SMALL", "2026-12-24", 31)))
            .getStatus());
  }

  @Test
  void createStay_rejectsWhenCapacityFullWith409() {
    when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            LocalDate.of(2026, 12, 26), KennelType.SMALL, StayStatus.BOOKED))
        .thenReturn(4L);

    ApiException ex =
        assertThrows(
            ApiException.class,
            () -> stayService.createStay(new CreateStayRequest("Milo", "Owner", "SMALL", "2026-12-26", 1)));
    assertEquals(HttpStatus.CONFLICT, ex.getStatus());
  }

  @Test
  void cancelStay_transitionsBookedToCancelledAndRejectsOthers() {
    Stay booked = buildStay(1L, "Milo", KennelType.SMALL, LocalDate.of(2026, 12, 25), 2, 400_000, StayStatus.BOOKED);
    when(stayRepository.findById(1L)).thenReturn(Optional.of(booked));
    when(stayRepository.save(any(Stay.class))).thenAnswer(inv -> inv.getArgument(0));

    StayResponse res = stayService.cancelStay(1L);
    assertEquals("CANCELLED", res.status());

    Stay cancelled = buildStay(4L, "Kiki", KennelType.SMALL, LocalDate.of(2026, 12, 28), 1, 200_000, StayStatus.CANCELLED);
    when(stayRepository.findById(4L)).thenReturn(Optional.of(cancelled));
    assertEquals(
        HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> stayService.cancelStay(4L)).getStatus());

    when(stayRepository.findById(999L)).thenReturn(Optional.empty());
    assertEquals(
        HttpStatus.NOT_FOUND,
        assertThrows(ApiException.class, () -> stayService.cancelStay(999L)).getStatus());
  }

  @Test
  void rescheduleStay_appliesTieredFeesAndPersistsHistory() {
    Stay milo = buildStay(1L, "Milo", KennelType.SMALL, LocalDate.of(2026, 12, 25), 2, 400_000, StayStatus.BOOKED);
    when(stayRepository.findById(1L)).thenReturn(Optional.of(milo));
    when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            LocalDate.of(2026, 12, 28), KennelType.SMALL, StayStatus.BOOKED))
        .thenReturn(1L);
    when(stayRepository.save(any(Stay.class))).thenAnswer(inv -> inv.getArgument(0));
    when(rescheduleLogRepository.save(any(RescheduleLog.class))).thenAnswer(inv -> inv.getArgument(0));
    when(rescheduleLogRepository.findByStayIdOrderByIdAsc(1L))
        .thenAnswer(
            inv -> List.of(
                new RescheduleLog(
                    milo, LocalDate.of(2026, 12, 25), LocalDate.of(2026, 12, 28), 5, 0, LocalDate.of(2026, 12, 20))));

    RescheduleResponse zeroFee = stayService.rescheduleStay(1L, new RescheduleRequest("2026-12-28"));
    assertEquals(0, zeroFee.fee());
    assertEquals(1, zeroFee.stay().rescheduleCount());
    assertEquals(0, zeroFee.stay().totalFee());
    assertEquals("2026-12-28", zeroFee.stay().checkInDate());
    assertEquals(1, zeroFee.history().size());

    Stay bong = buildStay(2L, "Bong", KennelType.SMALL, LocalDate.of(2026, 12, 22), 3, 600_000, StayStatus.BOOKED);
    when(stayRepository.findById(2L)).thenReturn(Optional.of(bong));
    when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            LocalDate.of(2026, 12, 29), KennelType.SMALL, StayStatus.BOOKED))
        .thenReturn(0L);
    when(rescheduleLogRepository.findByStayIdOrderByIdAsc(2L)).thenReturn(List.of());

    RescheduleResponse fee15 = stayService.rescheduleStay(2L, new RescheduleRequest("2026-12-29"));
    assertEquals(90_000, fee15.fee());
    assertEquals(90_000, fee15.stay().totalFee());

    Stay lucky = buildStay(3L, "Lucky", KennelType.LARGE, LocalDate.of(2026, 12, 20), 2, 500_000, StayStatus.BOOKED);
    when(stayRepository.findById(3L)).thenReturn(Optional.of(lucky));
    when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            LocalDate.of(2026, 12, 26), KennelType.LARGE, StayStatus.BOOKED))
        .thenReturn(0L);
    when(rescheduleLogRepository.findByStayIdOrderByIdAsc(3L)).thenReturn(List.of());

    RescheduleResponse fee30 = stayService.rescheduleStay(3L, new RescheduleRequest("2026-12-26"));
    assertEquals(150_000, fee30.fee());

    ArgumentCaptor<RescheduleLog> logCaptor = ArgumentCaptor.forClass(RescheduleLog.class);
    verify(rescheduleLogRepository, org.mockito.Mockito.times(3)).save(logCaptor.capture());
    assertEquals(0, logCaptor.getAllValues().get(2).getDaysBefore());
  }

  @Test
  void rescheduleStay_rejectsOverdueThirdAttemptFullCapacitySameDateAndPastDate() {
    Stay overdue = buildStay(10L, "Old", KennelType.SMALL, LocalDate.of(2026, 12, 19), 1, 200_000, StayStatus.BOOKED);
    when(stayRepository.findById(10L)).thenReturn(Optional.of(overdue));
    assertEquals(
        HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> stayService.rescheduleStay(10L, new RescheduleRequest("2026-12-25")))
            .getStatus());

    Stay maxed = buildStay(11L, "Maxed", KennelType.SMALL, LocalDate.of(2026, 12, 25), 1, 200_000, StayStatus.BOOKED);
    maxed.setRescheduleCount(2);
    when(stayRepository.findById(11L)).thenReturn(Optional.of(maxed));
    assertEquals(
        HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> stayService.rescheduleStay(11L, new RescheduleRequest("2026-12-29")))
            .getStatus());

    Stay booked = buildStay(12L, "Test", KennelType.SMALL, LocalDate.of(2026, 12, 25), 1, 200_000, StayStatus.BOOKED);
    when(stayRepository.findById(12L)).thenReturn(Optional.of(booked));
    when(stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            LocalDate.of(2026, 12, 26), KennelType.SMALL, StayStatus.BOOKED))
        .thenReturn(4L);
    assertEquals(
        HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> stayService.rescheduleStay(12L, new RescheduleRequest("2026-12-26")))
            .getStatus());

    assertEquals(
        HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> stayService.rescheduleStay(12L, new RescheduleRequest("2026-12-25")))
            .getStatus());
    assertEquals(
        HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> stayService.rescheduleStay(12L, new RescheduleRequest("2026-12-19")))
            .getStatus());
  }

  @Test
  void completeStay_appliesOptionalPaw10WithCapAndRejectsInvalidCases() {
    Stay bong = buildStay(2L, "Bong", KennelType.SMALL, LocalDate.of(2026, 12, 29), 3, 600_000, StayStatus.BOOKED);
    bong.setTotalFee(90_000);
    when(stayRepository.findById(2L)).thenReturn(Optional.of(bong));
    when(stayRepository.save(any(Stay.class))).thenAnswer(inv -> inv.getArgument(0));

    StayResponse res = stayService.completeStay(2L, new CompleteStayRequest("PAW10"));
    assertEquals("COMPLETED", res.status());
    assertEquals("PAW10", res.loyaltyCode());
    assertEquals(60_000, res.discount());
    assertEquals(630_000, res.finalAmount());

    Stay big = buildStay(15L, "Big", KennelType.LARGE, LocalDate.of(2026, 12, 29), 6, 1_500_000, StayStatus.BOOKED);
    when(stayRepository.findById(15L)).thenReturn(Optional.of(big));
    StayResponse capped = stayService.completeStay(15L, new CompleteStayRequest("PAW10"));
    assertEquals(100_000, capped.discount());
    assertEquals(1_400_000, capped.finalAmount());

    Stay plain = buildStay(16L, "Plain", KennelType.SMALL, LocalDate.of(2026, 12, 29), 1, 200_000, StayStatus.BOOKED);
    when(stayRepository.findById(16L)).thenReturn(Optional.of(plain));
    assertEquals(
        HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> stayService.completeStay(16L, new CompleteStayRequest("PAW10")))
            .getStatus());
    assertEquals(
        HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> stayService.completeStay(16L, new CompleteStayRequest("WRONG")))
            .getStatus());

    StayResponse noCode = stayService.completeStay(16L, new CompleteStayRequest("  "));
    assertNull(noCode.loyaltyCode());
    assertEquals(0, noCode.discount());
    assertEquals(200_000, noCode.finalAmount());

    assertEquals(
        HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> stayService.completeStay(2L, null)).getStatus());
    assertEquals(
        HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> stayService.cancelStay(2L)).getStatus());
    assertEquals(
        HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> stayService.rescheduleStay(2L, new RescheduleRequest("2026-12-30")))
            .getStatus());
  }
}
