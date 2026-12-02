package com.nexigroup.pagopa.cruscotto.sert.repository.online;

import com.nexigroup.pagopa.cruscotto.sert.domain.FdrFlussiRendicontazione;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface FdrFlussiRendicontazioneRepository
    extends JpaRepository<FdrFlussiRendicontazione, Long> {

    @Query("""
        SELECT f
        FROM FdrFlussiRendicontazione f
        WHERE (:flowId IS NULL OR f.idFlusso = :flowId)
          AND (CAST(:businessDayFrom AS date) IS NULL OR f.dateInserted >= :businessDayFrom)
          AND (CAST(:businessDayTo AS date) IS NULL OR f.dateInserted <= :businessDayTo)
          AND (:creditorInstitutionId IS NULL OR f.idDominio = :creditorInstitutionId)
        """)
    Page<FdrFlussiRendicontazione> searchFlows(
        @Param("flowId") String flowId,
        @Param("businessDayFrom") LocalDate businessDayFrom,
        @Param("businessDayTo") LocalDate businessDayTo,
        @Param("creditorInstitutionId") String creditorInstitutionId,
        Pageable pageable
    );

    Optional<FdrFlussiRendicontazione> findByUniqueId(String uniqueId);

    long countByIdFlusso(String idFlusso);
}
