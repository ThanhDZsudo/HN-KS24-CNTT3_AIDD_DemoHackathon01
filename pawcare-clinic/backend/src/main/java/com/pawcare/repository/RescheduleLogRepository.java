package com.pawcare.repository;

import com.pawcare.model.RescheduleLog;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data repository for {@link RescheduleLog} entries. */
public interface RescheduleLogRepository extends JpaRepository<RescheduleLog, Long> {

  List<RescheduleLog> findByStayIdOrderByIdAsc(Long stayId);
}
