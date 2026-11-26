package com.nexigroup.pagopa.cruscotto.sert.service.impl;

import com.nexigroup.pagopa.cruscotto.sert.domain.FdrFlussiRendicontazione;
import com.nexigroup.pagopa.cruscotto.sert.repository.online.FdrFlussiRendicontazioneRepository;
import com.nexigroup.pagopa.cruscotto.sert.service.FdrService;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FlowRevisionSummaryDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FlowRevisionDetailDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrAsyncStatus;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrEventLevel;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrSearchedBy;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.IngestionDayStatusDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.IngestionEventDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.OccurrenceResultDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.ReingestionBatchDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.ReportedPaymentRowDTO;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.nexigroup.pagopa.cruscotto.sert.service.util.PaymentUtil;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
public class FdrServiceImpl implements FdrService {

    private final FdrFlussiRendicontazioneRepository flussiRepository;

    public FdrServiceImpl(FdrFlussiRendicontazioneRepository flussiRepository) {
        this.flussiRepository = flussiRepository;
    }

    @Override
    public Page<FlowRevisionSummaryDTO> searchFlows(
        String flowId,
        LocalDate businessDayFrom,
        LocalDate businessDayTo,
        String creditorInstitutionId,
        Pageable pageable
    ) {
        Pageable queryPageable = PaymentUtil.fdrConvertPageableToDBSearchFlows(pageable);

        Page<FdrFlussiRendicontazione> matching = flussiRepository.searchFlows(
            flowId,
            businessDayFrom,
            businessDayTo,
            creditorInstitutionId,
            queryPageable
        );
        return matching.map(revision -> toSummary(revision, null, (int) matching.getTotalElements()));
    }


    private FlowRevisionSummaryDTO toSummary(
        FdrFlussiRendicontazione revision,
        Integer revisionNumber,
        int totalRevisions
    ) {
        UUID revisionId = UUID.fromString(revision.getUniqueId());
        return FlowRevisionSummaryDTO.builder()
            .revisionId(revisionId)
            .flowId(revision.getIdFlusso())
            .insertedTimestamp(revision.getInsertedTimestamp())
            .revisionNumber(revisionNumber)
            .totalFlowRevisions(totalRevisions)
            .flowDateTime(revision.getDataOraFlusso())
            .settlementDate(revision.getDataRegolamento())
            .pspId(revision.getPsp())
            .pspIntermediaryId(revision.getIntPsp())
            .paidAmount(revision.getSommaVersata())
            .creditorInstitutionId(revision.getIdDominio())
            .dateInserted(revision.getDateInserted())
            .paymentsCount(revision.getNumPagamenti())
            .build();
    }

    @Override
    public FlowRevisionDetailDTO getRevision(UUID revisionId) {
        throw unsupported();
    }

    @Override
    public Page<ReportedPaymentRowDTO> searchPayments(UUID revisionId, String iuv, String iur, BigDecimal amount,
                                                       String creditorInstitutionId, Pageable pageable) {
        throw unsupported();
    }

    @Override
    public Page<OccurrenceResultDTO> searchOccurrences(FdrSearchedBy searchedBy, String searchedValue,
                                                        LocalDate businessDayFrom, LocalDate businessDayTo, Pageable pageable) {
        throw unsupported();
    }

    @Override
    public void exportRevisionCsv(UUID revisionId, OutputStream outputStream) throws IOException {
        throw unsupported();
    }

    @Override
    public ReingestionBatchDTO createReingestion(List<LocalDate> businessDays) {
        throw unsupported();
    }

    @Override
    public Page<ReingestionBatchDTO> listReingestions(FdrAsyncStatus status, Pageable pageable) {
        throw unsupported();
    }

    @Override
    public ReingestionBatchDTO getReingestion(Long requestId) {
        throw unsupported();
    }

    @Override
    public Page<IngestionDayStatusDTO> listIngestionDays(LocalDate businessDayFrom, LocalDate businessDayTo,
                                                         String status, Pageable pageable) {
        throw unsupported();
    }

    @Override
    public IngestionDayStatusDTO getIngestionDay(LocalDate businessDay) {
        throw unsupported();
    }

    @Override
    public Page<IngestionEventDTO> searchIngestionEvents(LocalDate businessDay, String correlationId,
                                                         FdrEventLevel severity, String eventCode, Pageable pageable) {
        throw unsupported();
    }

    private UnsupportedOperationException unsupported() {
        return new UnsupportedOperationException("FDR operation not implemented yet");
    }
}
