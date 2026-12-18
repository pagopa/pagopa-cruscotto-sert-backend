package com.nexigroup.pagopa.cruscotto.sert.repository.online;

import com.nexigroup.pagopa.cruscotto.sert.domain.FdrIngestionStatus;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface FdrIngestionStatusRepository extends JpaRepository<FdrIngestionStatus, Long> {

    List<FdrIngestionStatus> findByBusinessDayAndDatasetInOrderByIdDesc(
        LocalDate businessDay,
        Collection<String> datasets
    );

    List<FdrIngestionStatus> findByBatchIdInOrderByBusinessDayAscDatasetAscIdAsc(Collection<Long> batchIds);

    @Query(
        value = """
            WITH ranked_status AS (
                SELECT s.business_day, s.dataset, s.status,
                       ROW_NUMBER() OVER (
                           PARTITION BY s.business_day, s.dataset
                           ORDER BY s.id DESC
                       ) AS row_num
                FROM sert_ingestor.fdr_ingestion_status s
                WHERE s.dataset IN ('FLUSSI_RENDICONTAZIONE', 'IUV_RENDICONTATI')
            ),
            latest_status AS (
                SELECT business_day, dataset, status
                FROM ranked_status
                WHERE row_num = 1
            ),
            day_status AS (
                SELECT business_day,
                       CASE
                           WHEN SUM(CASE WHEN status IN ('FAILED', 'MISSING') THEN 1 ELSE 0 END) > 0 THEN 'FAILED'
                           WHEN SUM(CASE WHEN status = 'WAITING_RETRY' THEN 1 ELSE 0 END) > 0 THEN 'WAITING_RETRY'
                           WHEN SUM(CASE WHEN status = 'PROCESSING' THEN 1 ELSE 0 END) > 0 THEN 'PROCESSING'
                           WHEN SUM(CASE WHEN status = 'PENDING' THEN 1 ELSE 0 END) > 0 THEN 'PENDING'
                           WHEN SUM(CASE WHEN status = 'COMPLETED_WITH_WARNING' THEN 1 ELSE 0 END) > 0
                               THEN 'COMPLETED_WITH_WARNING'
                           WHEN SUM(CASE WHEN status = 'COMPLETED' THEN 1 ELSE 0 END) = 2 THEN 'COMPLETED'
                           ELSE 'FAILED'
                       END AS day_state
                FROM latest_status
                GROUP BY business_day
                HAVING COUNT(DISTINCT dataset) = 2
            )
            SELECT business_day
            FROM day_status
            WHERE (CAST(:businessDayFrom AS date) IS NULL OR business_day >= CAST(:businessDayFrom AS date))
              AND (CAST(:businessDayTo AS date) IS NULL OR business_day <= CAST(:businessDayTo AS date))
              AND (CAST(:status AS text) IS NULL OR day_state = :status)
            ORDER BY business_day DESC
            """,
        countQuery = """
            WITH ranked_status AS (
                SELECT s.business_day, s.dataset, s.status,
                       ROW_NUMBER() OVER (
                           PARTITION BY s.business_day, s.dataset
                           ORDER BY s.id DESC
                       ) AS row_num
                FROM sert_ingestor.fdr_ingestion_status s
                WHERE s.dataset IN ('FLUSSI_RENDICONTAZIONE', 'IUV_RENDICONTATI')
            ),
            latest_status AS (
                SELECT business_day, dataset, status
                FROM ranked_status
                WHERE row_num = 1
            ),
            day_status AS (
                SELECT business_day,
                       CASE
                           WHEN SUM(CASE WHEN status IN ('FAILED', 'MISSING') THEN 1 ELSE 0 END) > 0 THEN 'FAILED'
                           WHEN SUM(CASE WHEN status = 'WAITING_RETRY' THEN 1 ELSE 0 END) > 0 THEN 'WAITING_RETRY'
                           WHEN SUM(CASE WHEN status = 'PROCESSING' THEN 1 ELSE 0 END) > 0 THEN 'PROCESSING'
                           WHEN SUM(CASE WHEN status = 'PENDING' THEN 1 ELSE 0 END) > 0 THEN 'PENDING'
                           WHEN SUM(CASE WHEN status = 'COMPLETED_WITH_WARNING' THEN 1 ELSE 0 END) > 0
                               THEN 'COMPLETED_WITH_WARNING'
                           WHEN SUM(CASE WHEN status = 'COMPLETED' THEN 1 ELSE 0 END) = 2 THEN 'COMPLETED'
                           ELSE 'FAILED'
                       END AS day_state
                FROM latest_status
                GROUP BY business_day
                HAVING COUNT(DISTINCT dataset) = 2
            )
            SELECT COUNT(*)
            FROM day_status
            WHERE (CAST(:businessDayFrom AS date) IS NULL OR business_day >= CAST(:businessDayFrom AS date))
              AND (CAST(:businessDayTo AS date) IS NULL OR business_day <= CAST(:businessDayTo AS date))
              AND (CAST(:status AS text) IS NULL OR day_state = :status)
            """,
        nativeQuery = true
    )
    Page<java.sql.Date> findCurrentBusinessDays(
        @Param("businessDayFrom") LocalDate businessDayFrom,
        @Param("businessDayTo") LocalDate businessDayTo,
        @Param("status") String status,
        Pageable pageable
    );

    @Query("""
        SELECT s
        FROM FdrIngestionStatus s
        WHERE s.businessDay IN :businessDays
          AND s.id = (
              SELECT MAX(latest.id)
              FROM FdrIngestionStatus latest
              WHERE latest.businessDay = s.businessDay
                AND latest.dataset = s.dataset
          )
        """)
    List<FdrIngestionStatus> findLatestByBusinessDays(@Param("businessDays") Collection<LocalDate> businessDays);
}
