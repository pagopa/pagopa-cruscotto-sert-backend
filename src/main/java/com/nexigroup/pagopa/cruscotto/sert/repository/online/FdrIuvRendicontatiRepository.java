package com.nexigroup.pagopa.cruscotto.sert.repository.online;

import com.nexigroup.pagopa.cruscotto.sert.domain.FdrIuvRendicontati;
import jakarta.persistence.QueryHint;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.stream.Stream;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface FdrIuvRendicontatiRepository
    extends JpaRepository<FdrIuvRendicontati, Long> {

    @Query("""
        SELECT p
        FROM FdrIuvRendicontati p
        WHERE p.uniqueId = :revisionId
          AND (CAST(:iuv AS string) IS NULL OR p.iuv = :iuv)
          AND (CAST(:iur AS string) IS NULL OR p.iur = :iur)
          AND (CAST(:amount AS BigDecimal) IS NULL OR p.importo = :amount)
          AND (CAST(:creditorInstitutionId AS string) IS NULL OR p.idDominio = :creditorInstitutionId)
        """)
    Page<FdrIuvRendicontati> searchPayments(
        @Param("revisionId") String revisionId,
        @Param("iuv") String iuv,
        @Param("iur") String iur,
        @Param("amount") BigDecimal amount,
        @Param("creditorInstitutionId") String creditorInstitutionId,
        Pageable pageable
    );

    @Query(
        value = """
            SELECT p
            FROM FdrIuvRendicontati p
            WHERE ((CAST(:iuv AS string) IS NOT NULL AND p.iuv = :iuv)
                   OR (CAST(:iur AS string) IS NOT NULL AND p.iur = :iur))
              AND (CAST(:businessDayFrom AS date) IS NULL OR p.dateInserted >= :businessDayFrom)
              AND (CAST(:businessDayTo AS date) IS NULL OR p.dateInserted <= :businessDayTo)
              AND (CAST(:creditorInstitutionId AS string) IS NULL OR p.idDominio = :creditorInstitutionId)
            """,
        countQuery = """
            SELECT COUNT(p.id)
            FROM FdrIuvRendicontati p
            WHERE ((CAST(:iuv AS string) IS NOT NULL AND p.iuv = :iuv)
                   OR (CAST(:iur AS string) IS NOT NULL AND p.iur = :iur))
              AND (CAST(:businessDayFrom AS date) IS NULL OR p.dateInserted >= :businessDayFrom)
              AND (CAST(:businessDayTo AS date) IS NULL OR p.dateInserted <= :businessDayTo)
              AND (CAST(:creditorInstitutionId AS string) IS NULL OR p.idDominio = :creditorInstitutionId)
            """
    )
    Page<FdrIuvRendicontati> searchFlowsByPaymentIdentifier(
        @Param("iuv") String iuv,
        @Param("iur") String iur,
        @Param("businessDayFrom") LocalDate businessDayFrom,
        @Param("businessDayTo") LocalDate businessDayTo,
        @Param("creditorInstitutionId") String creditorInstitutionId,
        Pageable pageable
    );

    @Query("""
        SELECT p.id, p.uniqueId, p.idFlusso, p.iuv, p.iur, p.importo, p.codEsito,
               p.dataEsitoSingoloPagamento, p.idsp, p.dataOraFlusso, p.psp, p.intPsp,
               p.insertedTimestamp, p.idDominio, p.dateInserted
        FROM FdrIuvRendicontati p
        WHERE p.uniqueId = :revisionId
        ORDER BY p.id
        """)
    @QueryHints(@QueryHint(name = "org.hibernate.fetchSize", value = "500"))
    Stream<Object[]> streamRevisionPayments(@Param("revisionId") String revisionId);

    @Query(
        value = """
            SELECT p, f,
                (SELECT COUNT(f2.id)
                 FROM FdrFlussiRendicontazione f2
                 WHERE f2.idFlusso = f.idFlusso)
            FROM FdrIuvRendicontati p, FdrFlussiRendicontazione f
            WHERE f.uniqueId = p.uniqueId
              AND (
                    (CAST(:iuv AS string) IS NOT NULL AND p.iuv = :iuv)
                    OR (CAST(:iur AS string) IS NOT NULL AND p.iur = :iur)
                  )
              AND (CAST(:businessDayFrom AS date) IS NULL OR p.dateInserted >= :businessDayFrom)
              AND (CAST(:businessDayTo AS date) IS NULL OR p.dateInserted <= :businessDayTo)
              AND (CAST(:creditorInstitutionId AS string) IS NULL OR p.idDominio = :creditorInstitutionId)
              AND 2 = (
                    SELECT COUNT(DISTINCT s.dataset)
                    FROM FdrIngestionStatus s
                    WHERE s.businessDay = p.dateInserted
                      AND s.dataset IN ('FLUSSI_RENDICONTAZIONE', 'IUV_RENDICONTATI')
                      AND s.status IN ('COMPLETED', 'COMPLETED_WITH_WARNING')
                      AND s.id = (
                            SELECT MAX(latest.id)
                            FROM FdrIngestionStatus latest
                            WHERE latest.businessDay = p.dateInserted
                              AND latest.dataset = s.dataset
                      )
                  )
            """,
        countQuery = """
            SELECT COUNT(DISTINCT p.id)
            FROM FdrIuvRendicontati p, FdrFlussiRendicontazione f
            WHERE f.uniqueId = p.uniqueId
              AND (
                    (CAST(:iuv AS string) IS NOT NULL AND p.iuv = :iuv)
                    OR (CAST(:iur AS string) IS NOT NULL AND p.iur = :iur)
                  )
              AND (CAST(:businessDayFrom AS date) IS NULL OR p.dateInserted >= :businessDayFrom)
              AND (CAST(:businessDayTo AS date) IS NULL OR p.dateInserted <= :businessDayTo)
              AND (CAST(:creditorInstitutionId AS string) IS NULL OR p.idDominio = :creditorInstitutionId)
              AND 2 = (
                    SELECT COUNT(DISTINCT s.dataset)
                    FROM FdrIngestionStatus s
                    WHERE s.businessDay = p.dateInserted
                      AND s.dataset IN ('FLUSSI_RENDICONTAZIONE', 'IUV_RENDICONTATI')
                      AND s.status IN ('COMPLETED', 'COMPLETED_WITH_WARNING')
                      AND s.id = (
                            SELECT MAX(latest.id)
                            FROM FdrIngestionStatus latest
                            WHERE latest.businessDay = p.dateInserted
                              AND latest.dataset = s.dataset
                      )
                  )
            """
    )
    Page<Object[]> searchOccurrences(
        @Param("iuv") String iuv,
        @Param("iur") String iur,
        @Param("businessDayFrom") LocalDate businessDayFrom,
        @Param("businessDayTo") LocalDate businessDayTo,
        @Param("creditorInstitutionId") String creditorInstitutionId,
        Pageable pageable
    );
}
