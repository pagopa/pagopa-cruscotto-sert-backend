package com.nexigroup.pagopa.cruscotto.sert.repository.online;

import com.nexigroup.pagopa.cruscotto.sert.domain.FdrIngestionEvent;
import java.time.LocalDate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface FdrIngestionEventRepository extends JpaRepository<FdrIngestionEvent, Long> {

    @Query(
        value = """
            SELECT e
            FROM FdrIngestionEvent e
            WHERE (CAST(:businessDay AS date) IS NULL OR e.businessDay = :businessDay)
              AND (CAST(:correlationId AS string) IS NULL OR e.correlationId = :correlationId)
              AND (CAST(:severity AS string) IS NULL OR e.severity = :severity)
              AND (CAST(:eventCode AS string) IS NULL OR e.eventCode = :eventCode)
            """,
        countQuery = """
            SELECT COUNT(e.id)
            FROM FdrIngestionEvent e
            WHERE (CAST(:businessDay AS date) IS NULL OR e.businessDay = :businessDay)
              AND (CAST(:correlationId AS string) IS NULL OR e.correlationId = :correlationId)
              AND (CAST(:severity AS string) IS NULL OR e.severity = :severity)
              AND (CAST(:eventCode AS string) IS NULL OR e.eventCode = :eventCode)
            """
    )
    Page<FdrIngestionEvent> searchEvents(
        @Param("businessDay") LocalDate businessDay,
        @Param("correlationId") String correlationId,
        @Param("severity") String severity,
        @Param("eventCode") String eventCode,
        Pageable pageable
    );
}
