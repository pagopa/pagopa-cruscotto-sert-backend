package com.nexigroup.pagopa.cruscotto.sert.service.impl;

import com.nexigroup.pagopa.cruscotto.sert.service.FdrService;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrAsyncStatus;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrDataset;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrEventLevel;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrReingestionDayStatus;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrSearchedBy;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FlowRevisionDetailDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FlowRevisionSummaryDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.IngestionDatasetStatusDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.IngestionDayStatusDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.IngestionEventDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.OccurrenceResultDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.ReingestionBatchDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.ReingestionDayItemDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.ReportedPaymentRowDTO;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class FdrServiceMockImpl implements FdrService {

    private static final UUID REVISION_1 = UUID.fromString("9b70cfa7-299b-42da-b5c8-000000000001");
    private static final UUID REVISION_2 = UUID.fromString("9b70cfa7-299b-42da-b5c8-000000000002");
    private static final long MOCK_BATCH_ID = 3L;
    private static final long MOCK_OCCURRENCE_ID = 4L;
    private static final long MOCK_PAYMENT_ID = 5L;
    private static final long MOCK_HISTORICAL_OCCURRENCE_ID = 7L;
    private static final long MOCK_HISTORICAL_PAYMENT_ID = 8L;
    private static final LocalDate BUSINESS_DAY_1 = LocalDate.of(2026, 11, 15);
    private static final LocalDate BUSINESS_DAY_2 = LocalDate.of(2026, 11, 16);
    private static final String MOCK_CREDITOR_ID = "80000000001";

    private final ConcurrentMap<String, StoredBatch> batchesByKey = new ConcurrentHashMap<>();
    private final ConcurrentMap<Long, ReingestionBatchDTO> batchesById = new ConcurrentHashMap<>();
    private final AtomicLong nextBatchId = new AtomicLong(100);

    @Override
    public Page<FlowRevisionSummaryDTO> searchFlows(
        String flowId,
        LocalDate businessDayFrom,
        LocalDate businessDayTo,
        String creditorInstitutionId,
        Pageable pageable
    ) {
        validateSearchValue(flowId, "flowId");
        validateBusinessDayRange(businessDayFrom, businessDayTo);
        validatePageable(pageable);
        List<FlowRevisionSummaryDTO> revisions = new ArrayList<>(List.of(
            flowSummary(REVISION_2, flowId, BUSINESS_DAY_2, 2, true, MOCK_CREDITOR_ID),
            flowSummary(REVISION_1, flowId, BUSINESS_DAY_1, 1, false, MOCK_CREDITOR_ID)
        ));
        revisions.removeIf(revision -> !matchesFilters(revision, businessDayFrom, businessDayTo, creditorInstitutionId));
        sortFlowRevisions(revisions, pageable.getSort());
        return toPage(revisions, pageable);
    }

    @Override
    public FlowRevisionDetailDTO getRevision(UUID revisionId) {
        return FlowRevisionDetailDTO.from(summaryForRevision(revisionId), "Mock response FDR", "2026-11-15,2026-11-16");
    }

    @Override
    public Page<ReportedPaymentRowDTO> searchPayments(
        UUID revisionId,
        String iuv,
        String iur,
        BigDecimal amount,
        String creditorInstitutionId,
        Pageable pageable
    ) {
        validatePageable(pageable);
        FlowRevisionSummaryDTO revision = summaryForRevision(revisionId);
        ReportedPaymentRowDTO payment = paymentRow(
            revisionId,
            revision.getFlowId(),
            "IUV-MOCK-001",
            "IUR-MOCK-001",
            new BigDecimal("12.50"),
            MOCK_CREDITOR_ID
        );
        List<ReportedPaymentRowDTO> filtered = List.of(payment).stream()
            .filter(row -> iuv == null || iuv.equals(row.getIuv()))
            .filter(row -> iur == null || iur.equals(row.getIur()))
            .filter(row -> amount == null || amount.compareTo(row.getAmount()) == 0)
            .filter(row -> creditorInstitutionId == null || creditorInstitutionId.equals(row.getCreditorInstitutionId()))
            .toList();
        return toPage(filtered, pageable);
    }

    @Override
    public Page<OccurrenceResultDTO> searchOccurrences(
        FdrSearchedBy searchedBy,
        String searchedValue,
        LocalDate businessDayFrom,
        LocalDate businessDayTo,
        Pageable pageable
    ) {
        validateBusinessDayRange(businessDayFrom, businessDayTo);
        validatePageable(pageable);
        validateSearchValue(searchedValue, "searchedValue");

        List<RevisionMock> matchingRevisions = List.of(
            new RevisionMock(REVISION_2, BUSINESS_DAY_2, 2, true),
            new RevisionMock(REVISION_1, BUSINESS_DAY_1, 1, false)
        );
        List<OccurrenceResultDTO> occurrences = new ArrayList<>();
        for (RevisionMock revision : matchingRevisions) {
            if (!matchesDate(revision.businessDay(), businessDayFrom, businessDayTo)) {
                continue;
            }
            FlowRevisionSummaryDTO flow = flowSummary(
                revision.revisionId(),
                "MOCK-FLOW-001",
                revision.businessDay(),
                revision.ordinal(),
                revision.latest(),
                MOCK_CREDITOR_ID
            );
            ReportedPaymentRowDTO payment = paymentRow(
                revision.revisionId(),
                "MOCK-FLOW-001",
                searchedBy == FdrSearchedBy.IUR ? "IUV-MOCK-001" : searchedValue,
                searchedBy == FdrSearchedBy.IUR ? searchedValue : "IUR-MOCK-001",
                new BigDecimal("12.50"),
                MOCK_CREDITOR_ID
            );
            long occurrenceId = revision.revisionId().equals(REVISION_1) ? MOCK_HISTORICAL_OCCURRENCE_ID : MOCK_OCCURRENCE_ID;
            occurrences.add(new OccurrenceResultDTO(occurrenceId, searchedBy, searchedValue, flow, payment, revision.ordinal(), 2));
        }
        return toPage(occurrences, pageable);
    }

    @Override
    public void exportRevisionCsv(UUID revisionId, OutputStream outputStream) throws IOException {
        summaryForRevision(revisionId);
        ReportedPaymentRowDTO payment = paymentRow(
            revisionId,
            "MOCK-FLOW-001",
            "IUV-MOCK-001",
            "IUR-MOCK-001",
            new BigDecimal("12.50"),
            MOCK_CREDITOR_ID
        );
        BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(outputStream, StandardCharsets.UTF_8));
        writeCsvRow(
            writer,
            List.of(
                "recordId",
                "revisionId",
                "flowId",
                "sourceUniqueId",
                "iuv",
                "iur",
                "amount",
                "outcomeCode",
                "singlePaymentOutcomeTimestamp",
                "idsp",
                "flowDateTime",
                "pspId",
                "pspIntermediaryId",
                "insertedTimestamp",
                "creditorInstitutionId",
                "dateInserted"
            )
        );
        writeCsvRow(
            writer,
            Arrays.asList(
                payment.getRecordId().toString(),
                payment.getRevisionId().toString(),
                payment.getFlowId(),
                payment.getSourceUniqueId(),
                payment.getIuv(),
                payment.getIur(),
                payment.getAmount().toPlainString(),
                payment.getOutcomeCode().toString(),
                payment.getSinglePaymentOutcomeTimestamp().toString(),
                payment.getIdsp().toString(),
                payment.getFlowDateTime().toString(),
                payment.getPspId(),
                payment.getPspIntermediaryId(),
                payment.getInsertedTimestamp().toString(),
                payment.getCreditorInstitutionId(),
                payment.getDateInserted().toString()
            )
        );
        writer.flush();
    }

    @Override
    public ReingestionBatchDTO createReingestion(String idempotencyKey, List<LocalDate> businessDays, String reason) {
        validateIdempotencyKey(idempotencyKey);
        validateReingestion(businessDays, reason);
        List<LocalDate> sortedBusinessDays = businessDays.stream().sorted().toList();
        String requestFingerprint = sortedBusinessDays + "|" + reason;
        StoredBatch stored = batchesByKey.compute(idempotencyKey, (key, existing) -> {
            if (existing != null && !existing.fingerprint().equals(requestFingerprint)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Idempotency-Key già utilizzata per una richiesta diversa");
            }
            if (existing != null) {
                return existing;
            }
            return new StoredBatch(requestFingerprint, createBatch(nextBatchId.incrementAndGet(), sortedBusinessDays, reason));
        });
        ReingestionBatchDTO response = stored.batch();
        batchesById.putIfAbsent(response.getRequestId(), response);
        return response;
    }

    @Override
    public Page<ReingestionBatchDTO> listReingestions(FdrAsyncStatus status, Pageable pageable) {
        validatePageable(pageable);
        List<ReingestionBatchDTO> batches = new ArrayList<>(batchesById.values());
        if (batches.stream().noneMatch(batch -> Long.valueOf(MOCK_BATCH_ID).equals(batch.getRequestId()))) {
            batches.add(mockBatch());
        }
        if (status != null) {
            batches.removeIf(batch -> status != batch.getStatus());
        }
        batches.sort(Comparator.comparing(ReingestionBatchDTO::getCreatedAt).reversed());
        return toPage(batches, pageable);
    }

    @Override
    public ReingestionBatchDTO getReingestion(Long requestId) {
        ReingestionBatchDTO batch = batchesById.get(requestId);
        if (batch != null) {
            return batch;
        }
        if (Long.valueOf(MOCK_BATCH_ID).equals(requestId)) {
            return mockBatch();
        }
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Richiesta di reingestion non trovata");
    }

    @Override
    public Page<IngestionDayStatusDTO> listIngestionDays(
        LocalDate businessDayFrom,
        LocalDate businessDayTo,
        String status,
        Pageable pageable
    ) {
        validateBusinessDayRange(businessDayFrom, businessDayTo);
        validatePageable(pageable);
        List<IngestionDayStatusDTO> days = List.of(ingestionDay(BUSINESS_DAY_1));
        List<IngestionDayStatusDTO> filtered = days.stream()
            .filter(day -> matchesDate(day.getBusinessDay(), businessDayFrom, businessDayTo))
            .filter(day -> status == null || status.equals(day.getStatus().name()))
            .toList();
        return toPage(filtered, pageable);
    }

    @Override
    public IngestionDayStatusDTO getIngestionDay(LocalDate businessDay) {
        if (!BUSINESS_DAY_1.equals(businessDay)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Giornata di ingestion non trovata");
        }
        return ingestionDay(businessDay);
    }

    @Override
    public Page<IngestionEventDTO> searchIngestionEvents(
        LocalDate businessDay,
        String correlationId,
        FdrEventLevel severity,
        String eventCode,
        Pageable pageable
    ) {
        validatePageable(pageable);
        List<IngestionEventDTO> events = List.of(ingestionEvent());
        List<IngestionEventDTO> filtered = events.stream()
            .filter(event -> businessDay == null || businessDay.equals(event.getBusinessDay()))
            .filter(event -> correlationId == null || correlationId.equals(event.getCorrelationId()))
            .filter(event -> severity == null || severity == event.getSeverity())
            .filter(event -> eventCode == null || eventCode.equals(event.getEventCode()))
            .toList();
        return toPage(filtered, pageable);
    }

    private FlowRevisionSummaryDTO flowSummary(
        UUID revisionId,
        String flowId,
        LocalDate businessDay,
        int ordinal,
        boolean latest,
        String creditorInstitutionId
    ) {
        return new FlowRevisionSummaryDTO(
            revisionId,
            flowId,
            revisionId.toString(),
            businessDay.atTime(10 + ordinal, 30).toInstant(java.time.ZoneOffset.UTC),
            ordinal,
            2,
            latest,
            businessDay.atTime(9, 0).toInstant(java.time.ZoneOffset.UTC),
            businessDay.atStartOfDay().toInstant(java.time.ZoneOffset.UTC),
            "MOCK-PSP-001",
            "MOCK-INTERMEDIARY-001",
            1L,
            new BigDecimal("12.50"),
            creditorInstitutionId,
            businessDay
        );
    }

    private FlowRevisionSummaryDTO summaryForRevision(UUID revisionId) {
        if (REVISION_1.equals(revisionId)) {
            return flowSummary(REVISION_1, "MOCK-FLOW-001", BUSINESS_DAY_1, 1, false, MOCK_CREDITOR_ID);
        }
        if (REVISION_2.equals(revisionId)) {
            return flowSummary(REVISION_2, "MOCK-FLOW-001", BUSINESS_DAY_2, 2, true, MOCK_CREDITOR_ID);
        }
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Revisione FDR non trovata");
    }

    private ReportedPaymentRowDTO paymentRow(
        UUID revisionId,
        String flowId,
        String iuv,
        String iur,
        BigDecimal amount,
        String creditorInstitutionId
    ) {
        LocalDate businessDay = revisionId.equals(REVISION_1) ? BUSINESS_DAY_1 : BUSINESS_DAY_2;
        return new ReportedPaymentRowDTO(
            revisionId.equals(REVISION_1) ? MOCK_HISTORICAL_PAYMENT_ID : MOCK_PAYMENT_ID,
            revisionId,
            flowId,
            revisionId.toString(),
            iuv,
            iur,
            amount,
            0,
            businessDay.atTime(10, 35).toInstant(java.time.ZoneOffset.UTC),
            1,
            businessDay.atTime(9, 0).toInstant(java.time.ZoneOffset.UTC),
            "MOCK-PSP-001",
            "MOCK-INTERMEDIARY-001",
            businessDay.atTime(12, 30).toInstant(java.time.ZoneOffset.UTC),
            creditorInstitutionId,
            businessDay
        );
    }

    private void writeCsvRow(BufferedWriter writer, List<String> values) throws IOException {
        for (int index = 0; index < values.size(); index++) {
            if (index > 0) {
                writer.write(',');
            }
            String value = values.get(index);
            writer.write('"');
            writer.write(value == null ? "" : value.replace("\"", "\"\""));
            writer.write('"');
        }
        writer.write("\r\n");
    }

    private ReingestionBatchDTO createBatch(Long id, List<LocalDate> businessDays, String reason) {
        Instant now = Instant.now();
        List<ReingestionDayItemDTO> items = new ArrayList<>();
        for (int index = 0; index < businessDays.size(); index++) {
            items.add(
                new ReingestionDayItemDTO(
                    businessDays.get(index),
                    index + 1,
                    FdrReingestionDayStatus.PENDING,
                    null,
                    null,
                    null,
                    null,
                    datasetStatuses(now, FdrReingestionDayStatus.PENDING)
                )
            );
        }
        return new ReingestionBatchDTO(id, FdrAsyncStatus.PENDING, now, null, null, items, null, reason);
    }

    private ReingestionBatchDTO mockBatch() {
        Instant completedAt = Instant.parse("2026-11-15T10:05:00Z");
        return new ReingestionBatchDTO(
            MOCK_BATCH_ID,
            FdrAsyncStatus.COMPLETED,
            Instant.parse("2026-11-15T10:00:00Z"),
            Instant.parse("2026-11-15T10:01:00Z"),
            completedAt,
            List.of(
                new ReingestionDayItemDTO(
                    BUSINESS_DAY_1,
                    1,
                    FdrReingestionDayStatus.COMPLETED,
                    Instant.parse("2026-11-15T10:01:00Z"),
                    completedAt,
                    null,
                    null,
                    datasetStatuses(completedAt, FdrReingestionDayStatus.COMPLETED)
                )
            ),
            "mock-user",
            "Mock request"
        );
    }

    private IngestionDayStatusDTO ingestionDay(LocalDate businessDay) {
        Instant completedAt = Instant.parse("2026-11-15T10:05:00Z");
        return new IngestionDayStatusDTO(
            businessDay,
            FdrAsyncStatus.COMPLETED,
            Instant.parse("2026-11-15T10:00:00Z"),
            completedAt,
            completedAt,
            datasetStatuses(completedAt, FdrReingestionDayStatus.COMPLETED)
        );
    }

    private IngestionEventDTO ingestionEvent() {
        return new IngestionEventDTO(
            1L,
            MOCK_BATCH_ID,
            1L,
            BUSINESS_DAY_1,
            FdrDataset.FLUSSI_RENDICONTAZIONE,
            "fdr/20261115/mock-fdr.csv.gz",
            "mock-fdr.csv",
            1L,
            "INGESTION_COMPLETED",
            "INGESTION",
            FdrEventLevel.INFO,
            "Ingestion completed",
            null,
            null,
            null,
            "mock-correlation-id",
            Instant.parse("2026-11-15T10:05:00Z")
        );
    }

    private List<IngestionDatasetStatusDTO> datasetStatuses(Instant updatedAt, FdrReingestionDayStatus status) {
        return List.of(
            datasetStatus(FdrDataset.FLUSSI_RENDICONTAZIONE, status, updatedAt),
            datasetStatus(FdrDataset.IUV_RENDICONTATI, status, updatedAt)
        );
    }

    private IngestionDatasetStatusDTO datasetStatus(FdrDataset dataset, FdrReingestionDayStatus status, Instant updatedAt) {
        boolean completed = status == FdrReingestionDayStatus.COMPLETED;
        return new IngestionDatasetStatusDTO(
            dataset,
            status,
            completed ? 1 : 0,
            null,
            completed ? 1L : 0L,
            completed ? 1L : 0L,
            0L,
            null,
            null,
            completed ? updatedAt.minus(5, ChronoUnit.MINUTES) : null,
            completed ? updatedAt : null,
            updatedAt
        );
    }

    private <T> Page<T> toPage(List<T> items, Pageable pageable) {
        long offset = pageable.getOffset();
        if (offset >= items.size()) {
            return new PageImpl<>(List.of(), pageable, items.size());
        }
        int start = (int) offset;
        int end = (int) Math.min(offset + pageable.getPageSize(), items.size());
        return new PageImpl<>(items.subList(start, end), pageable, items.size());
    }

    private boolean matchesFilters(FlowRevisionSummaryDTO summary, LocalDate from, LocalDate to, String creditorInstitutionId) {
        return matchesDate(summary.getDateInserted(), from, to) &&
            (creditorInstitutionId == null || creditorInstitutionId.equals(summary.getCreditorInstitutionId()));
    }

    private void sortFlowRevisions(List<FlowRevisionSummaryDTO> revisions, Sort sort) {
        Comparator<FlowRevisionSummaryDTO> comparator = null;
        for (Sort.Order order : sort) {
            Comparator<FlowRevisionSummaryDTO> fieldComparator = switch (order.getProperty()) {
                case "revisionId" -> Comparator.comparing(FlowRevisionSummaryDTO::getRevisionId);
                case "flowId" -> Comparator.comparing(FlowRevisionSummaryDTO::getFlowId);
                case "sourceUniqueId" -> Comparator.comparing(FlowRevisionSummaryDTO::getSourceUniqueId);
                case "insertedTimestamp" -> Comparator.comparing(FlowRevisionSummaryDTO::getInsertedTimestamp);
                case "revisionOrdinal" -> Comparator.comparingInt(FlowRevisionSummaryDTO::getRevisionOrdinal);
                case "totalRevisions" -> Comparator.comparingInt(FlowRevisionSummaryDTO::getTotalRevisions);
                case "isLatestRevision" -> Comparator.comparing(FlowRevisionSummaryDTO::isLatestRevision);
                case "flowDateTime" -> Comparator.comparing(FlowRevisionSummaryDTO::getFlowDateTime);
                case "settlementDate" -> Comparator.comparing(FlowRevisionSummaryDTO::getSettlementDate);
                case "pspId" -> Comparator.comparing(FlowRevisionSummaryDTO::getPspId);
                case "pspIntermediaryId" -> Comparator.comparing(FlowRevisionSummaryDTO::getPspIntermediaryId);
                case "paymentCount" -> Comparator.comparing(FlowRevisionSummaryDTO::getPaymentCount);
                case "paidAmount" -> Comparator.comparing(FlowRevisionSummaryDTO::getPaidAmount);
                case "creditorInstitutionId" -> Comparator.comparing(FlowRevisionSummaryDTO::getCreditorInstitutionId);
                case "dateInserted" -> Comparator.comparing(FlowRevisionSummaryDTO::getDateInserted);
                default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Campo sort non valido: " + order.getProperty());
            };
            if (order.isDescending()) {
                fieldComparator = fieldComparator.reversed();
            }
            comparator = comparator == null ? fieldComparator : comparator.thenComparing(fieldComparator);
        }
        if (comparator != null) {
            revisions.sort(comparator);
        }
    }

    private boolean matchesDate(LocalDate date, LocalDate from, LocalDate to) {
        return (from == null || !date.isBefore(from)) && (to == null || !date.isAfter(to));
    }

    private void validateBusinessDayRange(LocalDate from, LocalDate to) {
        if (from != null && to != null && (from.isAfter(to) || ChronoUnit.DAYS.between(from, to) > 31)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Intervallo businessDayFrom/businessDayTo non valido");
        }
    }

    private void validatePageable(Pageable pageable) {
        if (pageable == null || pageable.isUnpaged() || pageable.getPageNumber() < 0 || pageable.getPageSize() < 1 || pageable.getPageSize() > 200) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Paginazione non valida");
        }
    }

    private void validateSearchValue(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " è obbligatorio");
        }
    }

    private void validateIdempotencyKey(String key) {
        if (key == null || key.length() < 8 || key.length() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Idempotency-Key non valida");
        }
    }

    private void validateReingestion(List<LocalDate> businessDays, String reason) {
        if (
            businessDays == null ||
            businessDays.isEmpty() ||
            businessDays.size() > 366 ||
            businessDays.stream().anyMatch(day -> day == null) ||
            businessDays.stream().distinct().count() != businessDays.size()
        ) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "businessDays deve contenere da 1 a 366 date univoche");
        }
        if (reason == null || reason.trim().length() < 5 || reason.length() > 255) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "reason deve contenere da 5 a 255 caratteri");
        }
    }

    private record StoredBatch(String fingerprint, ReingestionBatchDTO batch) {}

    private record RevisionMock(UUID revisionId, LocalDate businessDay, int ordinal, boolean latest) {}
}
