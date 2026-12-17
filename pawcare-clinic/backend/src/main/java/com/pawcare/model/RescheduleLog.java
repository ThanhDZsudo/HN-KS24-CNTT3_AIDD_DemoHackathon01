package com.pawcare.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;

/** Audit log entry recording each stay check-in date reschedule. */
@Entity
@Table(name = "reschedule_logs")
public class RescheduleLog {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "stay_id", nullable = false)
  private Stay stay;

  @Column(name = "old_date", nullable = false)
  private LocalDate oldDate;

  @Column(name = "new_date", nullable = false)
  private LocalDate newDate;

  @Column(name = "days_before", nullable = false)
  private int daysBefore;

  @Column(name = "fee", nullable = false)
  private int fee;

  @Column(name = "rescheduled_at", nullable = false)
  private LocalDate rescheduledAt;

  public RescheduleLog() {}

  public RescheduleLog(
      Stay stay,
      LocalDate oldDate,
      LocalDate newDate,
      int daysBefore,
      int fee,
      LocalDate rescheduledAt) {
    this.stay = stay;
    this.oldDate = oldDate;
    this.newDate = newDate;
    this.daysBefore = daysBefore;
    this.fee = fee;
    this.rescheduledAt = rescheduledAt;
  }

  public Long getId() {
    return id;
  }

  public Stay getStay() {
    return stay;
  }

  public LocalDate getOldDate() {
    return oldDate;
  }

  public LocalDate getNewDate() {
    return newDate;
  }

  public int getDaysBefore() {
    return daysBefore;
  }

  public int getFee() {
    return fee;
  }

  public LocalDate getRescheduledAt() {
    return rescheduledAt;
  }
}
