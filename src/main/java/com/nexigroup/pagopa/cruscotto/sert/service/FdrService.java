package com.nexigroup.pagopa.cruscotto.sert.service;

import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FlowRevisionDetailDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FlowRevisionSummaryDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FlowRevisionNavigationDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrAsyncStatus;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrEventLevel;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrSearchedBy;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.IngestionDayStatusDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.IngestionEventDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.OccurrenceResultDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.ReingestionBatchDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.ReportedPaymentRowDTO;
import java.time.LocalDate;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface FdrService {

    Page<FlowRevisionSummaryDTO> searchFlows(String flowId, LocalDate businessDayFrom, LocalDate businessDayTo, String creditorInstitutionId, Pageable pageable);

    Page<FlowRevisionSummaryDTO> searchFlowsByPaymentIdentifier(
        FdrSearchedBy searchedBy,
        String searchedValue,
        LocalDate businessDayFrom,
        LocalDate businessDayTo,
        String creditorInstitutionId,
        Pageable pageable
    );

    Page<ReportedPaymentRowDTO> searchReportedPayments(
        FdrSearchedBy searchedBy,
        String searchedValue,
        LocalDate businessDayFrom,
        LocalDate businessDayTo,
        String creditorInstitutionId,
        Pageable pageable
    );

    FlowRevisionNavigationDTO listFlowRevisions(String flowId);

    FlowRevisionDetailDTO getRevision(UUID revisionId);

    Page<ReportedPaymentRowDTO> searchPayments(
        UUID revisionId,
        String iuv,
        String iur,
        BigDecimal amount,
        String creditorInstitutionId,
        Pageable pageable
    );

    Page<OccurrenceResultDTO> searchOccurrences(
        FdrSearchedBy searchedBy,
        String searchedValue,
        LocalDate businessDayFrom,
        LocalDate businessDayTo,
        Pageable pageable
    );

    void exportRevisionCsv(UUID revisionId, OutputStream outputStream) throws IOException;

    void exportRevisionExcel(UUID revisionId, OutputStream outputStream) throws IOException;

    ReingestionBatchDTO createReingestion(List<LocalDate> businessDays);

    Page<ReingestionBatchDTO> listReingestions(FdrAsyncStatus status, Pageable pageable);

    ReingestionBatchDTO getReingestion(Long requestId);

    Page<IngestionDayStatusDTO> listIngestionDays(LocalDate businessDayFrom, LocalDate businessDayTo, String status, Pageable pageable);

    IngestionDayStatusDTO getIngestionDay(LocalDate businessDay);

    Page<IngestionEventDTO> searchIngestionEvents(
        LocalDate businessDay,
        String correlationId,
        FdrEventLevel severity,
        String eventCode,
        Pageable pageable
    );
}
