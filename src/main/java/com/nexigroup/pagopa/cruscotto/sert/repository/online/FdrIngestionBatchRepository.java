package com.nexigroup.pagopa.cruscotto.sert.repository.online;

import com.nexigroup.pagopa.cruscotto.sert.domain.FdrIngestionBatch;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrAsyncStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface FdrIngestionBatchRepository extends JpaRepository<FdrIngestionBatch, Long> {

    Page<FdrIngestionBatch> findByWorkflow(String workflow, Pageable pageable);

    Page<FdrIngestionBatch> findByWorkflowAndStatus(String workflow, FdrAsyncStatus status, Pageable pageable);
}
