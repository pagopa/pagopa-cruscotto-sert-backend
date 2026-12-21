package com.nexigroup.pagopa.cruscotto.sert.repository.online;

import com.nexigroup.pagopa.cruscotto.sert.domain.FdrFlussiRendicontazione;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface FdrFlussiRendicontazioneRepository
    extends JpaRepository<FdrFlussiRendicontazione, Long> {

    @Query(
        value = """
            SELECT f
            FROM FdrFlussiRendicontazione f
            LEFT JOIN FETCH f.anagPaEmittente ape
            LEFT JOIN FETCH f.anagPsp apsp
            LEFT JOIN FETCH f.anagIntermediarioPsp aipsp
            WHERE (:flowId IS NULL OR f.idFlusso = :flowId)
              AND (CAST(:businessDayFrom AS date) IS NULL OR f.dateInserted >= :businessDayFrom)
              AND (CAST(:businessDayTo AS date) IS NULL OR f.dateInserted <= :businessDayTo)
              AND (:creditorInstitutionId IS NULL OR ape.codice = :creditorInstitutionId)
            """,
        countQuery = """
            SELECT COUNT(f.id)
            FROM FdrFlussiRendicontazione f
            LEFT JOIN f.anagPaEmittente ape
            WHERE (:flowId IS NULL OR f.idFlusso = :flowId)
              AND (CAST(:businessDayFrom AS date) IS NULL OR f.dateInserted >= :businessDayFrom)
              AND (CAST(:businessDayTo AS date) IS NULL OR f.dateInserted <= :businessDayTo)
              AND (:creditorInstitutionId IS NULL OR ape.codice = :creditorInstitutionId)
            """
    )
    Page<FdrFlussiRendicontazione> searchFlows(
        @Param("flowId") String flowId,
        @Param("businessDayFrom") LocalDate businessDayFrom,
        @Param("businessDayTo") LocalDate businessDayTo,
        @Param("creditorInstitutionId") String creditorInstitutionId,
        Pageable pageable
    );

    @Query("""
        SELECT f
        FROM FdrFlussiRendicontazione f
        LEFT JOIN FETCH f.anagPaEmittente
        LEFT JOIN FETCH f.anagPsp
        LEFT JOIN FETCH f.anagIntermediarioPsp
        WHERE f.idFlusso = :flowId
        ORDER BY f.insertedTimestamp, f.id
        """)
    java.util.List<FdrFlussiRendicontazione> findRevisionsByFlowId(@Param("flowId") String flowId);

    @Query("""
        SELECT f
        FROM FdrFlussiRendicontazione f
        LEFT JOIN FETCH f.anagPaEmittente
        LEFT JOIN FETCH f.anagPsp
        LEFT JOIN FETCH f.anagIntermediarioPsp
        WHERE f.idFlusso IN :flowIds
        ORDER BY  f.insertedTimestamp asc, f.id asc
        """)
    java.util.List<FdrFlussiRendicontazione> findRevisionsByFlowIds(@Param("flowIds") java.util.Collection<String> flowIds);

    @Query("""
        SELECT f
        FROM FdrFlussiRendicontazione f
        LEFT JOIN FETCH f.anagPaEmittente
        LEFT JOIN FETCH f.anagPsp
        LEFT JOIN FETCH f.anagIntermediarioPsp
        WHERE f.idFlusso IN :flowIds
        ORDER BY f.idFlusso, f.dataOraFlusso ASC, f.uniqueId ASC
        """)
    java.util.List<FdrFlussiRendicontazione> findPaymentSearchRevisionsByFlowIds(
        @Param("flowIds") java.util.Collection<String> flowIds
    );

    @EntityGraph(attributePaths = { "anagPaEmittente", "anagPsp", "anagIntermediarioPsp" })
    Optional<FdrFlussiRendicontazione> findFirstByUniqueIdOrderByInsertedTimestampAscIdAsc(String uniqueId);

    long countByIdFlusso(String idFlusso);
}
