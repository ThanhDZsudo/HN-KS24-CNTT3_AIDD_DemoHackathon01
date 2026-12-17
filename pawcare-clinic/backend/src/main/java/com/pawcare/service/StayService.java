package com.pawcare.service;

import com.pawcare.dto.CompleteStayRequest;
import com.pawcare.dto.CreateStayRequest;
import com.pawcare.dto.RescheduleLogDto;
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
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Core business rules for boarding stays, rescheduling, cancellation, and checkout completion. */
@Service
public class StayService {

  public static final int MAX_CAPACITY_PER_TYPE = 4;
  private static final int MAX_RESCHEDULE_COUNT = 2;
  private static final int MIN_NIGHTS = 1;
  private static final int MAX_NIGHTS = 30;
  private static final int MAX_NAME_LENGTH = 100;
  private static final String LOYALTY_CODE_PAW10 = "PAW10";
  private static final int MAX_PAW10_DISCOUNT = 100_000;

  private final StayRepository stayRepository;
  private final RescheduleLogRepository rescheduleLogRepository;
  private final TodayProvider todayProvider;

  public StayService(
      StayRepository stayRepository,
      RescheduleLogRepository rescheduleLogRepository,
      TodayProvider todayProvider) {
    this.stayRepository = stayRepository;
    this.rescheduleLogRepository = rescheduleLogRepository;
    this.todayProvider = todayProvider;
  }

  @Transactional(readOnly = true)
  public List<StayResponse> listStays(String rawPetName, String rawStatus) {
    String petNameFilter = normalizePetNameFilter(rawPetName);
    StayStatus statusFilter = parseOptionalStatus(rawStatus);
    return stayRepository.searchStays(petNameFilter, statusFilter).stream()
        .map(StayResponse::from)
        .toList();
  }

  @Transactional
  public StayResponse createStay(CreateStayRequest request) {
    if (request == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Request body is required");
    }
    String petName = requireText(request.petName(), "petName");
    String ownerName = requireText(request.ownerName(), "ownerName");
    KennelType kennelType = parseKennelType(request.kennelType());
    LocalDate checkInDate = DateParser.parseStrictDate(request.checkInDate(), "checkInDate");
    if (checkInDate.isBefore(todayProvider.getToday())) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "checkInDate cannot be before TODAY");
    }
    if (request.nights() == null || request.nights() < MIN_NIGHTS || request.nights() > MAX_NIGHTS) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "nights must be an integer between 1 and 30");
    }

    assertCapacityAvailable(checkInDate, kennelType);

    Stay stay = new Stay();
    stay.setPetName(petName);
    stay.setOwnerName(ownerName);
    stay.setKennelType(kennelType);
    stay.setCheckInDate(checkInDate);
    stay.setNights(request.nights());
    stay.setTotalPrice(kennelType.getPricePerNight() * request.nights());
    stay.setStatus(StayStatus.BOOKED);

    return StayResponse.from(stayRepository.save(stay));
  }

  @Transactional
  public StayResponse cancelStay(Long stayId) {
    Stay stay = findStayOrThrow(stayId);
    requireBooked(stay, "Only BOOKED stays can be cancelled");
    stay.setStatus(StayStatus.CANCELLED);
    return StayResponse.from(stayRepository.save(stay));
  }

  @Transactional
  public RescheduleResponse rescheduleStay(Long stayId, RescheduleRequest request) {
    if (request == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Request body is required");
    }
    LocalDate newDate = DateParser.parseStrictDate(request.newDate(), "newDate");
    Stay stay = findStayOrThrow(stayId);
    requireBooked(stay, "Only BOOKED stays can be rescheduled");

    LocalDate today = todayProvider.getToday();
    if (newDate.isBefore(today)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "newDate cannot be before TODAY");
    }
    LocalDate oldDate = stay.getCheckInDate();
    if (newDate.equals(oldDate)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "newDate must differ from current checkInDate");
    }

    long daysBefore = ChronoUnit.DAYS.between(today, oldDate);
    if (daysBefore < 0) {
      throw new ApiException(HttpStatus.CONFLICT, "Cannot reschedule stay past its checkInDate");
    }
    if (stay.getRescheduleCount() >= MAX_RESCHEDULE_COUNT) {
      throw new ApiException(HttpStatus.CONFLICT, "Maximum reschedule limit (2) reached");
    }

    assertCapacityAvailable(newDate, stay.getKennelType());

    int fee = calculateRescheduleFee(daysBefore, stay.getTotalPrice());
    stay.setCheckInDate(newDate);
    stay.setRescheduleCount(stay.getRescheduleCount() + 1);
    stay.setTotalFee(stay.getTotalFee() + fee);
    Stay saved = stayRepository.save(stay);

    rescheduleLogRepository.save(
        new RescheduleLog(saved, oldDate, newDate, (int) daysBefore, fee, today));
    List<RescheduleLogDto> history =
        rescheduleLogRepository.findByStayIdOrderByIdAsc(stayId).stream()
            .map(RescheduleLogDto::from)
            .toList();

    return new RescheduleResponse(StayResponse.from(saved), fee, history);
  }

  @Transactional(readOnly = true)
  public List<RescheduleLogDto> getRescheduleHistory(Long stayId) {
    findStayOrThrow(stayId);
    return rescheduleLogRepository.findByStayIdOrderByIdAsc(stayId).stream()
        .map(RescheduleLogDto::from)
        .toList();
  }

  @Transactional
  public StayResponse completeStay(Long stayId, CompleteStayRequest request) {
    Stay stay = findStayOrThrow(stayId);
    requireBooked(stay, "Only BOOKED stays can be completed");

    String rawCode = request == null ? null : request.loyaltyCode();
    String loyaltyCode =
        (rawCode == null || rawCode.trim().isEmpty()) ? null : rawCode.trim();
    int discount = calculateLoyaltyDiscount(loyaltyCode, stay.getNights(), stay.getTotalPrice());
    int finalAmount = stay.getTotalPrice() + stay.getTotalFee() - discount;

    stay.setLoyaltyCode(loyaltyCode);
    stay.setDiscount(discount);
    stay.setFinalAmount(finalAmount);
    stay.setStatus(StayStatus.COMPLETED);

    return StayResponse.from(stayRepository.save(stay));
  }

  private Stay findStayOrThrow(Long stayId) {
    return stayRepository
        .findById(stayId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Stay not found: " + stayId));
  }

  private void requireBooked(Stay stay, String message) {
    if (stay.getStatus() != StayStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, message);
    }
  }

  private void assertCapacityAvailable(LocalDate date, KennelType kennelType) {
    long used =
        stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            date, kennelType, StayStatus.BOOKED);
    if (used >= MAX_CAPACITY_PER_TYPE) {
      throw new ApiException(
          HttpStatus.CONFLICT,
          "Full capacity for " + kennelType.name() + " on " + date);
    }
  }

  private static String normalizePetNameFilter(String rawPetName) {
    if (rawPetName == null) {
      return null;
    }
    String trimmed = rawPetName.trim();
    if (trimmed.isEmpty()) {
      return null;
    }
    return trimmed
        .toLowerCase(Locale.ROOT)
        .replace("!", "!!")
        .replace("%", "!%")
        .replace("_", "!_");
  }

  private static StayStatus parseOptionalStatus(String rawStatus) {
    if (rawStatus == null || rawStatus.isEmpty()) {
      return null;
    }
    String trimmed = rawStatus.trim();
    if (trimmed.isEmpty()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "status must be BOOKED, CANCELLED, or COMPLETED");
    }
    try {
      return StayStatus.valueOf(trimmed);
    } catch (IllegalArgumentException ex) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST,
          "Invalid status '" + trimmed + "'. Allowed: BOOKED, CANCELLED, COMPLETED");
    }
  }

  private static String requireText(String value, String fieldName) {
    if (value == null || value.trim().isEmpty()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is required");
    }
    String trimmed = value.trim();
    if (trimmed.length() > MAX_NAME_LENGTH) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, fieldName + " must not exceed " + MAX_NAME_LENGTH + " characters");
    }
    return trimmed;
  }

  private static KennelType parseKennelType(String rawType) {
    if (rawType == null || rawType.trim().isEmpty()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "kennelType is required (SMALL or LARGE)");
    }
    try {
      return KennelType.valueOf(rawType.trim());
    } catch (IllegalArgumentException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "kennelType must be SMALL or LARGE");
    }
  }

  private static int calculateRescheduleFee(long daysBefore, int totalPrice) {
    if (daysBefore >= 3) {
      return 0;
    }
    if (daysBefore >= 1) {
      return (int) Math.round(totalPrice * 0.15);
    }
    return (int) Math.round(totalPrice * 0.30);
  }

  private static int calculateLoyaltyDiscount(String loyaltyCode, int nights, int totalPrice) {
    if (loyaltyCode == null) {
      return 0;
    }
    if (!LOYALTY_CODE_PAW10.equals(loyaltyCode)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid loyaltyCode: " + loyaltyCode);
    }
    if (nights < 2) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "PAW10 requires at least 2 nights");
    }
    return Math.min((int) Math.round(totalPrice * 0.10), MAX_PAW10_DISCOUNT);
  }
}
