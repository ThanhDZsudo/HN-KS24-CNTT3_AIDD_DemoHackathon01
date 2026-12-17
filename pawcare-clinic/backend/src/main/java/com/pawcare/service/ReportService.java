package com.pawcare.service;

import com.pawcare.dto.DailyReportResponse;
import com.pawcare.dto.KennelCapacityDto;
import com.pawcare.model.KennelType;
import com.pawcare.model.Stay;
import com.pawcare.model.StayStatus;
import com.pawcare.repository.StayRepository;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Computes daily kennel occupancy and completed-stay revenue totals. */
@Service
public class ReportService {

  private final StayRepository stayRepository;

  public ReportService(StayRepository stayRepository) {
    this.stayRepository = stayRepository;
  }

  @Transactional(readOnly = true)
  public DailyReportResponse getDailyReport(String rawDate) {
    LocalDate date = DateParser.parseStrictDate(rawDate, "date");

    KennelCapacityDto small = computeCapacity(date, KennelType.SMALL);
    KennelCapacityDto large = computeCapacity(date, KennelType.LARGE);

    List<Stay> completedStays =
        stayRepository.findByCheckInDateAndStatus(date, StayStatus.COMPLETED);

    int originalRevenue = 0;
    int totalRescheduleFee = 0;
    int totalDiscount = 0;
    int actualRevenue = 0;

    for (Stay stay : completedStays) {
      originalRevenue += stay.getTotalPrice();
      totalRescheduleFee += stay.getTotalFee();
      totalDiscount += stay.getDiscount();
      actualRevenue += stay.getEffectiveFinalAmount();
    }

    return new DailyReportResponse(
        date.toString(),
        small,
        large,
        completedStays.size(),
        originalRevenue,
        totalRescheduleFee,
        totalDiscount,
        actualRevenue);
  }

  private KennelCapacityDto computeCapacity(LocalDate date, KennelType kennelType) {
    int used =
        (int)
            stayRepository.countByCheckInDateAndKennelTypeAndStatus(
                date, kennelType, StayStatus.BOOKED);
    int available = Math.max(0, StayService.MAX_CAPACITY_PER_TYPE - used);
    return new KennelCapacityDto(used, available, StayService.MAX_CAPACITY_PER_TYPE);
  }
}
