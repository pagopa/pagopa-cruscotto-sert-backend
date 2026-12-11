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
        LEFT JOIN FETCH p.anagPaEmittente ape
        LEFT JOIN FETCH p.anagPsp apsp
        LEFT JOIN FETCH p.anagIntermediarioPsp aipsp
        WHERE p.uniqueId = :revisionId
          AND (CAST(:iuv AS string) IS NULL OR p.iuv = :iuv)
          AND (CAST(:iur AS string) IS NULL OR p.iur = :iur)
          AND (CAST(:amount AS BigDecimal) IS NULL OR p.importo = :amount)
          AND (CAST(:creditorInstitutionId AS string) IS NULL OR ape.codice = :creditorInstitutionId)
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
            LEFT JOIN FETCH p.anagPaEmittente ape
            LEFT JOIN FETCH p.anagPsp apsp
            LEFT JOIN FETCH p.anagIntermediarioPsp aipsp
            WHERE ((CAST(:iuv AS string) IS NOT NULL AND p.iuv = :iuv)
                   OR (CAST(:iur AS string) IS NOT NULL AND p.iur = :iur))
              AND (CAST(:businessDayFrom AS date) IS NULL OR p.dateInserted >= :businessDayFrom)
              AND (CAST(:businessDayTo AS date) IS NULL OR p.dateInserted <= :businessDayTo)
              AND (CAST(:creditorInstitutionId AS string) IS NULL OR ape.codice = :creditorInstitutionId)
            """,
        countQuery = """
            SELECT COUNT(p.id)
            FROM FdrIuvRendicontati p
            LEFT JOIN p.anagPaEmittente ape
            LEFT JOIN p.anagPsp apsp
            LEFT JOIN p.anagIntermediarioPsp aipsp
            WHERE ((CAST(:iuv AS string) IS NOT NULL AND p.iuv = :iuv)
                   OR (CAST(:iur AS string) IS NOT NULL AND p.iur = :iur))
              AND (CAST(:businessDayFrom AS date) IS NULL OR p.dateInserted >= :businessDayFrom)
              AND (CAST(:businessDayTo AS date) IS NULL OR p.dateInserted <= :businessDayTo)
              AND (CAST(:creditorInstitutionId AS string) IS NULL OR ape.codice = :creditorInstitutionId)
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
               p.dataEsitoSingoloPagamento, p.idsp, p.dataOraFlusso,
               apsp.codice, apsp.description, aipsp.codice, aipsp.description,
               p.insertedTimestamp, ape.codice, ape.description, p.dateInserted
        FROM FdrIuvRendicontati p
        LEFT JOIN p.anagPsp apsp
        LEFT JOIN p.anagIntermediarioPsp aipsp
        LEFT JOIN p.anagPaEmittente ape
        WHERE p.uniqueId = :revisionId
        ORDER BY p.id
        """)
    @QueryHints(@QueryHint(name = "org.hibernate.fetchSize", value = "500"))
    Stream<Object[]> streamRevisionPayments(@Param("revisionId") String revisionId);

    @Query(
        value = """
            SELECT p
            FROM FdrIuvRendicontati p
            LEFT JOIN FETCH p.anagPaEmittente ape
            LEFT JOIN FETCH p.anagPsp apsp
            LEFT JOIN FETCH p.anagIntermediarioPsp aipsp
            WHERE ((CAST(:iuv AS string) IS NOT NULL AND p.iuv = :iuv)
                   OR (CAST(:iur AS string) IS NOT NULL AND p.iur = :iur))
              AND (CAST(:businessDayFrom AS date) IS NULL OR p.dateInserted >= :businessDayFrom)
              AND (CAST(:businessDayTo AS date) IS NULL OR p.dateInserted <= :businessDayTo)
              AND (CAST(:creditorInstitutionId AS string) IS NULL OR ape.codice = :creditorInstitutionId)
            """,
        countQuery = """
            SELECT COUNT(p.id)
            FROM FdrIuvRendicontati p
            LEFT JOIN p.anagPaEmittente ape
            WHERE ((CAST(:iuv AS string) IS NOT NULL AND p.iuv = :iuv)
                   OR (CAST(:iur AS string) IS NOT NULL AND p.iur = :iur))
              AND (CAST(:businessDayFrom AS date) IS NULL OR p.dateInserted >= :businessDayFrom)
              AND (CAST(:businessDayTo AS date) IS NULL OR p.dateInserted <= :businessDayTo)
              AND (CAST(:creditorInstitutionId AS string) IS NULL OR ape.codice = :creditorInstitutionId)
            """
    )
    Page<FdrIuvRendicontati> searchReportedPayments(
        @Param("iuv") String iuv,
        @Param("iur") String iur,
        @Param("businessDayFrom") LocalDate businessDayFrom,
        @Param("businessDayTo") LocalDate businessDayTo,
        @Param("creditorInstitutionId") String creditorInstitutionId,
        Pageable pageable
    );
}
