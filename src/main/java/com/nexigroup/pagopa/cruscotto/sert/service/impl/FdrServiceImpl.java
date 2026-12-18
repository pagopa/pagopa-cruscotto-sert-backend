package com.nexigroup.pagopa.cruscotto.sert.service.impl;

import com.nexigroup.pagopa.cruscotto.sert.domain.FdrFlussiRendicontazione;
import com.nexigroup.pagopa.cruscotto.sert.domain.FdrIngestionBatch;
import com.nexigroup.pagopa.cruscotto.sert.domain.FdrIngestionEvent;
import com.nexigroup.pagopa.cruscotto.sert.domain.FdrIngestionStatus;
import com.nexigroup.pagopa.cruscotto.sert.domain.FdrIuvRendicontati;
import com.nexigroup.pagopa.cruscotto.sert.repository.online.FdrFlussiRendicontazioneRepository;
import com.nexigroup.pagopa.cruscotto.sert.repository.online.FdrIngestionBatchRepository;
import com.nexigroup.pagopa.cruscotto.sert.repository.online.FdrIngestionEventRepository;
import com.nexigroup.pagopa.cruscotto.sert.repository.online.FdrIngestionStatusRepository;
import com.nexigroup.pagopa.cruscotto.sert.repository.online.FdrIuvRendicontatiRepository;
import com.nexigroup.pagopa.cruscotto.sert.service.FdrService;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrAsyncStatus;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrWorkflow;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrDataset;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrEventLevel;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrReingestionDayStatus;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FlowRevisionDetailDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FlowRevisionNavigationDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FlowRevisionNavigationItemDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FlowRevisionSummaryDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrSearchedBy;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.IngestionDayStatusDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.IngestionDatasetStatusDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.IngestionEventDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.ReingestionBatchDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.ReingestionDayItemDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.ReportedPaymentRowDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.util.PaymentUtil;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.apache.poi.ss.SpreadsheetVersion;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class FdrServiceImpl implements FdrService {

    private final FdrFlussiRendicontazioneRepository flussiRepository;
    private final FdrIngestionStatusRepository ingestionStatusRepository;
    private final FdrIngestionBatchRepository ingestionBatchRepository;
    private final FdrIngestionEventRepository ingestionEventRepository;
    private final FdrIuvRendicontatiRepository iuvRendicontatiRepository;

    public FdrServiceImpl(
        FdrFlussiRendicontazioneRepository flussiRepository,
        FdrIngestionStatusRepository ingestionStatusRepository,
        FdrIngestionBatchRepository ingestionBatchRepository,
        FdrIngestionEventRepository ingestionEventRepository,
        FdrIuvRendicontatiRepository iuvRendicontatiRepository
    ) {
        this.flussiRepository = flussiRepository;
        this.ingestionStatusRepository = ingestionStatusRepository;
        this.ingestionBatchRepository = ingestionBatchRepository;
        this.ingestionEventRepository = ingestionEventRepository;
        this.iuvRendicontatiRepository = iuvRendicontatiRepository;
    }

    @Override
    public Page<FlowRevisionSummaryDTO> searchFlows(
        String flowId,
        LocalDate businessDayFrom,
        LocalDate businessDayTo,
        String creditorInstitutionId,
        Pageable pageable
    ) {
        validateBusinessDayRange(businessDayFrom, businessDayTo);
        Pageable queryPageable = PaymentUtil.fdrConvertPageableToDBSearchFlows(pageable);

        Page<FdrFlussiRendicontazione> matching = flussiRepository.searchFlows(
            flowId,
            businessDayFrom,
            businessDayTo,
            creditorInstitutionId,
            queryPageable
        );
        if (matching.isEmpty()) {
            return Page.empty(queryPageable);
        }

        Set<String> flowIds = matching.getContent().stream()
            .map(FdrFlussiRendicontazione::getIdFlusso)
            .collect(Collectors.toSet());
        List<FdrFlussiRendicontazione> revisions = flussiRepository.findRevisionsByFlowIds(flowIds);
        Map<String, Integer> maxRevisionByFlow = new HashMap<>();
        Map<String, Map<Long, Integer>> revisionNumberByFlow = new HashMap<>();
        for (FdrFlussiRendicontazione revision : revisions) {
            String revisionFlowId = revision.getIdFlusso();
            int revisionNumber = maxRevisionByFlow.merge(revisionFlowId, 1, Integer::sum);
            revisionNumberByFlow.computeIfAbsent(revisionFlowId, key -> new HashMap<>())
                .put(revision.getId(), revisionNumber);
        }
        return matching.map(revision -> {
            String revisionFlowId = revision.getIdFlusso();
            return toSummary(
                revision,
                revisionNumberByFlow.get(revisionFlowId).get(revision.getId()),
                maxRevisionByFlow.get(revisionFlowId)
            );
        });
    }

    private void sortFlowRevisions(List<FdrFlussiRendicontazione> revisions) {
        revisions.sort(
            Comparator.comparing(
                    FdrFlussiRendicontazione::getInsertedTimestamp,
                    Comparator.nullsFirst(Comparator.naturalOrder())
                )
                .thenComparing(FdrFlussiRendicontazione::getId, Comparator.nullsFirst(Comparator.naturalOrder()))
        );
    }

    @Override
    public Page<FlowRevisionSummaryDTO> searchFlowsByPaymentIdentifier(
        FdrSearchedBy searchedBy,
        String searchedValue,
        LocalDate businessDayFrom,
        LocalDate businessDayTo,
        String creditorInstitutionId,
        Pageable pageable
    ) {
        validateIdentifierSearch(searchedBy, searchedValue);
        if (businessDayFrom != null && businessDayTo != null && businessDayFrom.isAfter(businessDayTo)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Intervallo businessDayFrom/businessDayTo non valido");
        }

        String iuv = searchedBy == FdrSearchedBy.IUV ? searchedValue : null;
        String iur = searchedBy == FdrSearchedBy.IUR ? searchedValue : null;
        List<FdrIuvRendicontati> matching = iuvRendicontatiRepository.searchFlowsByPaymentIdentifier(
            iuv,
            iur,
            businessDayFrom,
            businessDayTo,
            creditorInstitutionId
        );
        if (matching.isEmpty()) {
            return Page.empty(pageable);
        }

        Set<String> flowIds = matching.stream()
            .map(FdrIuvRendicontati::getIdFlusso)
            .collect(Collectors.toSet());
        Map<String, Set<String>> matchingRevisionIdsByFlow = matching.stream()
            .collect(
                Collectors.groupingBy(
                    FdrIuvRendicontati::getIdFlusso,
                    Collectors.mapping(FdrIuvRendicontati::getUniqueId, Collectors.toSet())
                )
            );
        Map<String, List<FdrFlussiRendicontazione>> revisionsByFlow = flussiRepository
            .findPaymentSearchRevisionsByFlowIds(flowIds)
            .stream()
            .collect(Collectors.groupingBy(FdrFlussiRendicontazione::getIdFlusso));

        List<FlowRevisionSummaryDTO> summaries = new ArrayList<>();
        for (String flowId : flowIds) {
            List<FdrFlussiRendicontazione> revisions = Objects.requireNonNull(
                revisionsByFlow.get(flowId),
                "Missing FDR revisions for flow " + flowId
            );
            sortFlowRevisions(revisions);

            Set<String> matchingRevisionIds = matchingRevisionIdsByFlow.get(flowId);
            int matchingRevisionIndex = -1;
            for (int index = 0; index < revisions.size(); index++) {
                if (matchingRevisionIds.contains(revisions.get(index).getUniqueId())) {
                    matchingRevisionIndex = index;
                }
            }
            if (matchingRevisionIndex < 0) {
                throw new IllegalStateException("Missing matching FDR revision for flow " + flowId);
            }
            summaries.add(toSummary(revisions.get(matchingRevisionIndex), matchingRevisionIndex + 1, revisions.size()));
        }

        return sortAndPaginateSummaries(summaries, pageable);
    }

    private Page<FlowRevisionSummaryDTO> sortAndPaginateSummaries(
        List<FlowRevisionSummaryDTO> summaries,
        Pageable pageable
    ) {
        List<Sort.Order> orders = pageable.getSort().isSorted()
            ? pageable.getSort().toList()
            : List.of(Sort.Order.desc("insertedTimestamp"), Sort.Order.desc("revisionId"));
        summaries.sort((left, right) -> {
            for (Sort.Order order : orders) {
                int comparison = compareSummaryValues(left, right, order);
                if (comparison != 0) {
                    return comparison;
                }
            }
            int flowComparison = compareStrings(left.getFlowId(), right.getFlowId(), Sort.Order.asc("flowId"));
            return flowComparison != 0
                ? flowComparison
                : compareNullable(left.getRevisionId(), right.getRevisionId(), Sort.Order.asc("revisionId"));
        });

        if (pageable.isUnpaged()) {
            return new PageImpl<>(summaries, pageable, summaries.size());
        }
        if (pageable.getOffset() >= summaries.size()) {
            return new PageImpl<>(List.of(), pageable, summaries.size());
        }
        int fromIndex = (int) pageable.getOffset();
        int toIndex = Math.min(fromIndex + pageable.getPageSize(), summaries.size());
        return new PageImpl<>(summaries.subList(fromIndex, toIndex), pageable, summaries.size());
    }

    private int compareSummaryValues(
        FlowRevisionSummaryDTO left,
        FlowRevisionSummaryDTO right,
        Sort.Order order
    ) {
        String property = order.getProperty();
        int comparison = switch (property) {
            case "revisionId", "id" -> compareNullable(left.getRevisionId(), right.getRevisionId(), order);
            case "flowId" -> compareStrings(left.getFlowId(), right.getFlowId(), order);
            case "insertedTimestamp" -> compareNullable(left.getInsertedTimestamp(), right.getInsertedTimestamp(), order);
            case "flowDateTime" -> compareNullable(left.getFlowDateTime(), right.getFlowDateTime(), order);
            case "settlementDate" -> compareNullable(left.getSettlementDate(), right.getSettlementDate(), order);
            case "pspCode" -> compareStrings(left.getPspCode(), right.getPspCode(), order);
            case "pspDescription" -> compareStrings(left.getPspDescription(), right.getPspDescription(), order);
            case "pspIntermediaryCode" -> compareStrings(
                left.getPspIntermediaryCode(),
                right.getPspIntermediaryCode(),
                order
            );
            case "pspIntermediaryDescription" -> compareStrings(
                left.getPspIntermediaryDescription(),
                right.getPspIntermediaryDescription(),
                order
            );
            case "paidAmount", "amount" -> compareNullable(left.getPaidAmount(), right.getPaidAmount(), order);
            case "creditorInstitutionId" -> compareStrings(
                left.getCreditorInstitutionId(),
                right.getCreditorInstitutionId(),
                order
            );
            case "creditorInstitutionDescription" -> compareStrings(
                left.getCreditorInstitutionDescription(),
                right.getCreditorInstitutionDescription(),
                order
            );
            case "dateInserted" -> compareNullable(left.getDateInserted(), right.getDateInserted(), order);
            case "paymentsCount" -> compareNullable(left.getPaymentsCount(), right.getPaymentsCount(), order);
            case "revisionNumber" -> compareNullable(left.getRevisionNumber(), right.getRevisionNumber(), order);
            case "totalFlowRevisions" -> compareNullable(
                left.getTotalFlowRevisions(),
                right.getTotalFlowRevisions(),
                order
            );
            default -> throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Unsupported payment identifier flow sort property: " + property
            );
        };
        return comparison;
    }

    private <T extends Comparable<? super T>> int compareNullable(T left, T right, Sort.Order order) {
        if (left == null || right == null) {
            if (left == right) {
                return 0;
            }
            boolean nullsFirst = order.getNullHandling() == Sort.NullHandling.NULLS_FIRST;
            return left == null == nullsFirst ? -1 : 1;
        }
        int comparison = left.compareTo(right);
        return order.isAscending() ? comparison : -comparison;
    }

    private int compareStrings(String left, String right, Sort.Order order) {
        if (left == null || right == null) {
            if (left == right) {
                return 0;
            }
            boolean nullsFirst = order.getNullHandling() == Sort.NullHandling.NULLS_FIRST;
            return left == null == nullsFirst ? -1 : 1;
        }
        int comparison = order.isIgnoreCase() ? left.compareToIgnoreCase(right) : left.compareTo(right);
        return order.isAscending() ? comparison : -comparison;
    }

    private int findPaymentRevisionIndex(FdrIuvRendicontati payment, List<FdrFlussiRendicontazione> revisions) {
        int revisionIndex = -1;
        for (int index = 0; index < revisions.size(); index++) {
            if (Objects.equals(revisions.get(index).getUniqueId(), payment.getUniqueId())) {
                revisionIndex = index;
            }
        }
        if (revisionIndex < 0) {
            throw new IllegalStateException("Missing FDR revision for payment " + payment.getUniqueId());
        }
        return revisionIndex;
    }

    @Override
    @Transactional(readOnly = true)
    public FlowRevisionNavigationDTO listFlowRevisions(String flowId) {
        if (flowId == null || flowId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "flowId è obbligatorio");
        }

        Map<LocalDate, Boolean> visibilityByBusinessDay = new HashMap<>();
        List<FdrFlussiRendicontazione> allRevisions = flussiRepository.findRevisionsByFlowId(flowId);
        if (allRevisions.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Flusso FDR non trovato");
        }
        List<FlowRevisionNavigationItemDTO> navigationItems = new ArrayList<>();
        for (int index = 0; index < allRevisions.size(); index++) {
            FdrFlussiRendicontazione revision = allRevisions.get(index);
                navigationItems.add(
                    FlowRevisionNavigationItemDTO.builder()
                        .revisionId(UUID.fromString(revision.getUniqueId()))
                        .revisionNumber(index + 1)
                        .insertedTimestamp(revision.getInsertedTimestamp())
                        .build()
                );
        }
        if (navigationItems.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Flusso FDR non trovato");
        }
        return FlowRevisionNavigationDTO.builder()
            .flowId(flowId)
            .totalFlowRevisions(allRevisions.size())
            .revisions(navigationItems)
            .build();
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
            .pspCode(revision.getAnagPsp() == null ? null : revision.getAnagPsp().getCodice())
            .pspDescription(revision.getAnagPsp() == null ? null : revision.getAnagPsp().getDescription())
            .pspIntermediaryCode(
                revision.getAnagIntermediarioPsp() == null ? null : revision.getAnagIntermediarioPsp().getCodice()
            )
            .allDates(revision.getAllDates())
            .pspIntermediaryDescription(
                revision.getAnagIntermediarioPsp() == null
                    ? null
                    : revision.getAnagIntermediarioPsp().getDescription()
            )
            .paidAmount(revision.getSommaVersata())
            .creditorInstitutionId(
                revision.getAnagPaEmittente() == null ? null : revision.getAnagPaEmittente().getCodice()
            )
            .creditorInstitutionDescription(
                revision.getAnagPaEmittente() == null ? null : revision.getAnagPaEmittente().getDescription()
            )
            .dateInserted(revision.getDateInserted())
            .paymentsCount(revision.getNumPagamenti())
            .build();
    }

    @Override
    public FlowRevisionDetailDTO getRevision(UUID revisionId) {
        FdrFlussiRendicontazione revision = flussiRepository
            .findFirstByUniqueIdOrderByInsertedTimestampAscIdAsc(revisionId.toString())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Revisione FDR non trovata"));



        int totalRevisions = Math.toIntExact(flussiRepository.countByIdFlusso(revision.getIdFlusso()));
        return FlowRevisionDetailDTO.from(
            toSummary(revision, null, totalRevisions),
            revision.getCausale(),
            revision.getAllDates()
        );
    }

    private boolean isBusinessDayComplete(LocalDate businessDay) {
        Set<String> visibleStatuses = Set.of(
            FdrReingestionDayStatus.COMPLETED.name(),
            FdrReingestionDayStatus.COMPLETED_WITH_WARNING.name()
        );
        Map<String, String> latestStatusByDataset = new HashMap<>();
        List<String> datasets = Arrays.stream(FdrDataset.values()).map(Enum::name).toList();

        for (FdrIngestionStatus status : ingestionStatusRepository.findByBusinessDayAndDatasetInOrderByIdDesc(
            businessDay,
            datasets
        )) {
            latestStatusByDataset.putIfAbsent(status.getDataset(), status.getStatus());
        }

        return Arrays.stream(FdrDataset.values())
            .allMatch(dataset -> {
                String latestStatus = latestStatusByDataset.get(dataset.name());
                return latestStatus != null && visibleStatuses.contains(latestStatus);
            });
    }

    @Override
    public Page<ReportedPaymentRowDTO> searchPayments(UUID revisionId, String iuv, String iur, BigDecimal amount,
                                                       String creditorInstitutionId, Pageable pageable) {


        List<FdrIuvRendicontati> matching = iuvRendicontatiRepository.searchPayments(
            revisionId.toString(),
            iuv,
            iur,
            amount,
            creditorInstitutionId
        );
        return toReportedPayments(matching, pageable);
    }

    private Page<ReportedPaymentRowDTO> toReportedPayments(List<FdrIuvRendicontati> payments, Pageable pageable) {
        if (payments.isEmpty()) {
            return sortAndPaginateReportedPayments(new ArrayList<>(), pageable);
        }

        Set<String> flowIds = payments
            .stream()
            .map(FdrIuvRendicontati::getIdFlusso)
            .collect(Collectors.toSet());
        Map<String, List<FdrFlussiRendicontazione>> revisionsByFlow = flussiRepository
            .findPaymentSearchRevisionsByFlowIds(flowIds)
            .stream()
            .collect(Collectors.groupingBy(FdrFlussiRendicontazione::getIdFlusso));
        revisionsByFlow.values().forEach(this::sortFlowRevisions);

        List<ReportedPaymentRowDTO> reportedPayments = new ArrayList<>(payments.size());
        for (FdrIuvRendicontati payment : payments) {
            List<FdrFlussiRendicontazione> revisions = Objects.requireNonNull(
                revisionsByFlow.get(payment.getIdFlusso()),
                "Missing FDR revisions for flow " + payment.getIdFlusso()
            );
            int revisionIndex = findPaymentRevisionIndex(payment, revisions);
            reportedPayments.add(toReportedPayment(payment, revisionIndex + 1, revisions.size()));
        }

        return sortAndPaginateReportedPayments(reportedPayments, pageable);
    }

    private Page<ReportedPaymentRowDTO> sortAndPaginateReportedPayments(
        List<ReportedPaymentRowDTO> reportedPayments,
        Pageable pageable
    ) {
        List<Sort.Order> orders = pageable.getSort().isSorted()
            ? pageable.getSort().toList()
            : List.of(Sort.Order.asc("recordId"));
        for (Sort.Order order : orders) {
            if (!PaymentUtil.REPORTED_PAYMENT_SORT_PROPERTIES.contains(order.getProperty())) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unsupported payment sort property: " + order.getProperty()
                );
            }
        }
        reportedPayments.sort((left, right) -> {
            for (Sort.Order order : orders) {
                int comparison = compareReportedPaymentValues(left, right, order);
                if (comparison != 0) {
                    return comparison;
                }
            }
            return 0;
        });

        if (pageable.isUnpaged()) {
            return new PageImpl<>(reportedPayments, pageable, reportedPayments.size());
        }
        if (pageable.getOffset() >= reportedPayments.size()) {
            return new PageImpl<>(List.of(), pageable, reportedPayments.size());
        }
        int fromIndex = (int) pageable.getOffset();
        int toIndex = (int) Math.min((long) fromIndex + pageable.getPageSize(), reportedPayments.size());
        return new PageImpl<>(reportedPayments.subList(fromIndex, toIndex), pageable, reportedPayments.size());
    }

    private int compareReportedPaymentValues(
        ReportedPaymentRowDTO left,
        ReportedPaymentRowDTO right,
        Sort.Order order
    ) {
        return switch (order.getProperty()) {
            case "recordId" -> compareNullable(left.getRecordId(), right.getRecordId(), order);
            case "revisionId" -> compareNullable(left.getRevisionId(), right.getRevisionId(), order);
            case "flowId" -> compareStrings(left.getFlowId(), right.getFlowId(), order);
            case "iuv" -> compareStrings(left.getIuv(), right.getIuv(), order);
            case "iur" -> compareStrings(left.getIur(), right.getIur(), order);
            case "amount" -> compareNullable(left.getAmount(), right.getAmount(), order);
            case "outcomeCode" -> compareNullable(left.getOutcomeCode(), right.getOutcomeCode(), order);
            case "paymentOutcomeDate" -> compareNullable(
                left.getPaymentOutcomeDate(),
                right.getPaymentOutcomeDate(),
                order
            );
            case "idsp" -> compareNullable(left.getIdsp(), right.getIdsp(), order);
            case "flowDateTime" -> compareNullable(left.getFlowDateTime(), right.getFlowDateTime(), order);
            case "pspCode" -> compareStrings(left.getPspCode(), right.getPspCode(), order);
            case "pspDescription" -> compareStrings(left.getPspDescription(), right.getPspDescription(), order);
            case "pspIntermediaryCode" -> compareStrings(
                left.getPspIntermediaryCode(),
                right.getPspIntermediaryCode(),
                order
            );
            case "pspIntermediaryDescription" -> compareStrings(
                left.getPspIntermediaryDescription(),
                right.getPspIntermediaryDescription(),
                order
            );
            case "insertedTimestamp" -> compareNullable(
                left.getInsertedTimestamp(),
                right.getInsertedTimestamp(),
                order
            );
            case "creditorInstitutionId" -> compareStrings(
                left.getCreditorInstitutionId(),
                right.getCreditorInstitutionId(),
                order
            );
            case "creditorInstitutionDescription" -> compareStrings(
                left.getCreditorInstitutionDescription(),
                right.getCreditorInstitutionDescription(),
                order
            );
            case "dateInserted" -> compareNullable(left.getDateInserted(), right.getDateInserted(), order);
            case "revisionNumber" -> compareNullable(left.getRevisionNumber(), right.getRevisionNumber(), order);
            case "totalFlowRevisions" -> compareNullable(
                left.getTotalFlowRevisions(),
                right.getTotalFlowRevisions(),
                order
            );
            default -> throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Unsupported payment sort property: " + order.getProperty()
            );
        };
    }

    private ReportedPaymentRowDTO toReportedPayment(
        FdrIuvRendicontati payment,
        Integer revisionNumber,
        int totalFlowRevisions
    ) {
        return ReportedPaymentRowDTO.builder()
            .recordId(payment.getId())
            .revisionId(UUID.fromString(payment.getUniqueId()))
            .flowId(payment.getIdFlusso())
            .iuv(payment.getIuv())
            .iur(payment.getIur())
            .amount(payment.getImporto())
            .outcomeCode(payment.getCodEsito())
            .paymentOutcomeDate(payment.getDataEsitoSingoloPagamento())
            .idsp(payment.getIdsp())
            .flowDateTime(payment.getDataOraFlusso())
            .pspCode(payment.getAnagPsp() == null ? null : payment.getAnagPsp().getCodice())
            .pspDescription(payment.getAnagPsp() == null ? null : payment.getAnagPsp().getDescription())
            .pspIntermediaryCode(
                payment.getAnagIntermediarioPsp() == null
                    ? null
                    : payment.getAnagIntermediarioPsp().getCodice()
            )
            .pspIntermediaryDescription(
                payment.getAnagIntermediarioPsp() == null
                    ? null
                    : payment.getAnagIntermediarioPsp().getDescription()
            )
            .insertedTimestamp(payment.getInsertedTimestamp())
            .creditorInstitutionId(
                payment.getAnagPaEmittente() == null ? null : payment.getAnagPaEmittente().getCodice()
            )
            .creditorInstitutionDescription(
                payment.getAnagPaEmittente() == null ? null : payment.getAnagPaEmittente().getDescription()
            )
            .dateInserted(payment.getDateInserted())
            .revisionNumber(revisionNumber)
            .totalFlowRevisions(totalFlowRevisions)
            .build();
    }

    @Override
    public Page<ReportedPaymentRowDTO> searchReportedPayments(
        FdrSearchedBy searchedBy,
        String searchedValue,
        LocalDate businessDayFrom,
        LocalDate businessDayTo,
        String creditorInstitutionId,
        Pageable pageable
    ) {
        validateIdentifierSearch(searchedBy, searchedValue);
        if (businessDayFrom != null && businessDayTo != null && businessDayFrom.isAfter(businessDayTo)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Intervallo businessDayFrom/businessDayTo non valido");
        }

        String iuv = searchedBy == FdrSearchedBy.IUV ? searchedValue : null;
        String iur = searchedBy == FdrSearchedBy.IUR ? searchedValue : null;
        List<FdrIuvRendicontati> matching = iuvRendicontatiRepository.searchReportedPayments(
            iuv,
            iur,
            businessDayFrom,
            businessDayTo,
            creditorInstitutionId
        );
        return toReportedPayments(matching, pageable);
    }

    private void validateIdentifierSearch(FdrSearchedBy searchedBy, String searchedValue) {
        if (searchedBy == null || searchedValue == null || searchedValue.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Identificativo di ricerca obbligatorio");
        }
    }

    private void validateBusinessDayRange(LocalDate businessDayFrom, LocalDate businessDayTo) {
        if (businessDayFrom != null && businessDayTo != null && businessDayFrom.isAfter(businessDayTo)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Intervallo businessDayFrom/businessDayTo non valido");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public void exportRevisionCsv(UUID revisionId, OutputStream outputStream) throws IOException {
        validateRevisionForExport(revisionId);
        BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(outputStream, StandardCharsets.UTF_8));
        writeCsvRow(writer, PaymentUtil.REVISION_EXPORT_HEADERS);

        try (Stream<Object[]> payments = iuvRendicontatiRepository.streamRevisionPayments(revisionId.toString())) {
            var iterator = payments.iterator();
            while (iterator.hasNext()) {
                writeCsvRow(writer, revisionPaymentValues(iterator.next()));
            }
        }
        writer.flush();
    }

    @Override
    @Transactional(readOnly = true)
    public void exportRevisionExcel(UUID revisionId, OutputStream outputStream) throws IOException {
        validateRevisionForExport(revisionId);
        SXSSFWorkbook workbook = new SXSSFWorkbook(100);
        try (workbook) {
            workbook.setCompressTempFiles(true);
            Sheet sheet = workbook.createSheet("Payments");
            Row headerRow = sheet.createRow(0);
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            var headerStyle = workbook.createCellStyle();
            headerStyle.setFont(headerFont);
            for (int columnIndex = 0; columnIndex < PaymentUtil.REVISION_EXPORT_HEADERS.size(); columnIndex++) {
                var cell = headerRow.createCell(columnIndex);
                cell.setCellValue(PaymentUtil.REVISION_EXPORT_HEADERS.get(columnIndex));
                cell.setCellStyle(headerStyle);
            }

            int rowIndex = 1;
            try (Stream<Object[]> payments = iuvRendicontatiRepository.streamRevisionPayments(revisionId.toString())) {
                var iterator = payments.iterator();
                while (iterator.hasNext()) {
                    if (rowIndex >= SpreadsheetVersion.EXCEL2007.getMaxRows()) {
                        throw new IOException("La revisione supera il numero massimo di righe supportato da Excel");
                    }
                    Row row = sheet.createRow(rowIndex++);
                    List<String> values = revisionPaymentValues(iterator.next());
                    for (int columnIndex = 0; columnIndex < values.size(); columnIndex++) {
                        row.createCell(columnIndex).setCellValue(values.get(columnIndex));
                    }
                }
            }
            workbook.write(outputStream);
            outputStream.flush();
        } finally {
            workbook.dispose();
        }
    }

    private void validateRevisionForExport(UUID revisionId) {
        FdrFlussiRendicontazione revision = flussiRepository
            .findFirstByUniqueIdOrderByInsertedTimestampAscIdAsc(revisionId.toString())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Revisione FDR non trovata"));
        if (!isBusinessDayComplete(revision.getDateInserted())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "I dati FDR della giornata non sono completi");
        }
    }

    private List<String> revisionPaymentValues(Object[] payment) {
        return List.of(
            csvValue(payment[0]),
            csvValue(payment[1]),
            csvValue(payment[2]),
            csvValue(payment[3]),
            csvValue(payment[4]),
            csvValue(payment[5]),
            csvValue(payment[6]),
            csvValue(payment[7]),
            csvValue(payment[8]),
            csvValue(payment[9]),
            csvValue(payment[10]),
            csvValue(payment[11]),
            csvValue(payment[12]),
            csvValue(payment[13]),
            csvValue(payment[14]),
            csvValue(payment[15]),
            csvValue(payment[16]),
            csvValue(payment[17])
        );
    }

    private String csvValue(Object value) {
        return value instanceof BigDecimal amount ? amount.toPlainString() : Objects.toString(value, "");
    }

    private void writeCsvRow(BufferedWriter writer, List<String> values) throws IOException {
        for (int index = 0; index < values.size(); index++) {
            if (index > 0) {
                writer.write(',');
            }
            writer.write('"');
            writer.write(values.get(index).replace("\"", "\"\""));
            writer.write('"');
        }
        writer.write("\r\n");
    }

    @Override
    @Transactional
    public ReingestionBatchDTO createReingestion(List<LocalDate> businessDays) {
        validateReingestion(businessDays);
        List<LocalDate> sortedBusinessDays = businessDays.stream().sorted().toList();
        Instant now = Instant.now();
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String requestedBy = authentication == null ? null : authentication.getName();

        FdrIngestionBatch batch = ingestionBatchRepository.save(
            FdrIngestionBatch.builder()
                .workflow(FdrWorkflow.REINGESTION.name())
                .status(FdrAsyncStatus.PENDING)
                .requestedFrom(null)
                .requestedTo(null)
                .requestedBy(requestedBy)
                .createdAt(now)
                .updatedAt(now)
                .build()
        );

        List<FdrIngestionStatus> statuses = sortedBusinessDays.stream()
            .flatMap(businessDay ->
                Arrays.stream(FdrDataset.values()).map(dataset ->
                    FdrIngestionStatus.builder()
                        .batchId(batch.getId())
                        .businessDay(businessDay)
                        .dataset(dataset.name())
                        .status(FdrReingestionDayStatus.PENDING.name())
                        .attemptCount(0)
                        .createdAt(now)
                        .updatedAt(now)
                        .build()
                )
            )
            .toList();
        ingestionStatusRepository.saveAll(statuses);

        List<ReingestionDayItemDTO> items = sortedBusinessDays.stream()
            .map(businessDay ->
                new ReingestionDayItemDTO(
                    businessDay,
                    FdrAsyncStatus.PENDING,
                    null,
                    null,
                    null,
                    null,
                    Arrays.stream(FdrDataset.values())
                        .map(dataset ->
                            IngestionDatasetStatusDTO.builder()
                                .dataset(dataset)
                                .status(FdrReingestionDayStatus.PENDING)
                                .attemptCount(0)
                                .updatedAt(now)
                                .build()
                        )
                        .toList()
                )
            )
            .toList();

        return ReingestionBatchDTO.builder()
            .requestId(batch.getId())
            .workflow(FdrWorkflow.REINGESTION)
            .status(FdrAsyncStatus.PENDING)
            .createdAt(now)
            .startedAt(null)
            .completedAt(null)
            .items(items)
            .requestedBy(requestedBy)
            .updatedAt(now)
            .build();
    }

    private void validateReingestion(List<LocalDate> businessDays) {
        if (
            businessDays == null ||
            businessDays.isEmpty() ||
            businessDays.stream().anyMatch(Objects::isNull) ||
            businessDays.stream().distinct().count() != businessDays.size()
        ) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "businessDays deve contenere date univoche");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReingestionBatchDTO> listReingestions(FdrAsyncStatus status, Pageable pageable) {
        Pageable queryPageable = defaultOperationalPageable(pageable);
        Page<FdrIngestionBatch> batches = status == null
            ? ingestionBatchRepository.findByWorkflow(FdrWorkflow.REINGESTION.name(), queryPageable)
            : ingestionBatchRepository.findByWorkflowAndStatus(FdrWorkflow.REINGESTION.name(), status, queryPageable);
        List<Long> batchIds = batches.getContent().stream().map(FdrIngestionBatch::getId).toList();
        List<FdrIngestionStatus> statuses = batchIds.isEmpty()
            ? List.of()
            : ingestionStatusRepository.findByBatchIdInOrderByBusinessDayAscDatasetAscIdAsc(batchIds);
        Map<Long, List<FdrIngestionStatus>> statusesByBatch = statuses.stream()
            .collect(Collectors.groupingBy(FdrIngestionStatus::getBatchId));

        return batches.map(batch -> toReingestionBatch(batch, statusesByBatch.getOrDefault(batch.getId(), List.of())));
    }

    private Pageable defaultOperationalPageable(Pageable pageable) {
        Sort sort = pageable.getSort().isSorted()
            ? pageable.getSort()
            : Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
        return pageable.isPaged()
            ? PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort)
            : Pageable.unpaged(sort);
    }

    private ReingestionBatchDTO toReingestionBatch(FdrIngestionBatch batch, List<FdrIngestionStatus> statuses) {
        Map<LocalDate, Map<FdrDataset, FdrIngestionStatus>> statusesByDay = new TreeMap<>();
        for (FdrIngestionStatus status : statuses) {
            FdrDataset dataset = FdrDataset.valueOf(status.getDataset());
            statusesByDay.computeIfAbsent(status.getBusinessDay(), ignored -> new HashMap<>()).put(dataset, status);
        }
        if (statusesByDay.isEmpty()) {
            throw new IllegalStateException("Reingestion batch " + batch.getId() + " has no dataset statuses");
        }

        List<ReingestionDayItemDTO> items = statusesByDay.entrySet().stream()
            .map(entry -> toReingestionDayItem(entry.getKey(), entry.getValue()))
            .toList();
        return ReingestionBatchDTO.builder()
            .requestId(batch.getId())
            .workflow(FdrWorkflow.valueOf(batch.getWorkflow()))
            .status(batch.getStatus())
            .createdAt(batch.getCreatedAt())
            .startedAt(batch.getStartedAt())
            .completedAt(batch.getCompletedAt())
            .items(items)
            .requestedBy(batch.getRequestedBy())
            .updatedAt(batch.getUpdatedAt())
            .build();
    }

    private ReingestionDayItemDTO toReingestionDayItem(
        LocalDate businessDay,
        Map<FdrDataset, FdrIngestionStatus> statusesByDataset
    ) {
        List<FdrIngestionStatus> orderedStatuses = Arrays.stream(FdrDataset.values())
            .map(statusesByDataset::get)
            .toList();
        if (orderedStatuses.stream().anyMatch(Objects::isNull)) {
            throw new IllegalStateException("Both FDR dataset statuses are required for business day " + businessDay);
        }

        List<IngestionDatasetStatusDTO> datasetDTOs = orderedStatuses.stream()
            .map(this::toIngestionDatasetStatus)
            .toList();
        FdrAsyncStatus dayStatus = aggregateIngestionDayStatus(datasetDTOs);
        Instant startedAt = orderedStatuses.stream()
            .map(FdrIngestionStatus::getStartedAt)
            .filter(Objects::nonNull)
            .min(Comparator.naturalOrder())
            .orElse(null);
        boolean allTerminal = datasetDTOs.stream().allMatch(dataset -> isTerminal(dataset.getStatus()));
        Instant completedAt = allTerminal && orderedStatuses.stream().allMatch(status -> status.getCompletedAt() != null)
            ? orderedStatuses.stream()
                .map(FdrIngestionStatus::getCompletedAt)
                .max(Comparator.naturalOrder())
                .orElse(null)
            : null;

        return new ReingestionDayItemDTO(
            businessDay,
            dayStatus,
            startedAt,
            completedAt,
            orderedStatuses.stream().map(FdrIngestionStatus::getLastErrorCode).filter(Objects::nonNull).findFirst().orElse(null),
            orderedStatuses.stream().map(FdrIngestionStatus::getLastErrorMessage).filter(Objects::nonNull).findFirst().orElse(null),
            datasetDTOs
        );
    }

    @Override
    @Transactional(readOnly = true)
    public ReingestionBatchDTO getReingestion(Long requestId) {
        FdrIngestionBatch batch = ingestionBatchRepository.findById(requestId)
            .filter(storedBatch -> FdrWorkflow.REINGESTION.name().equals(storedBatch.getWorkflow()))
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Richiesta di reingestion non trovata"));
        List<FdrIngestionStatus> statuses = ingestionStatusRepository.findByBatchIdInOrderByBusinessDayAscDatasetAscIdAsc(
            List.of(batch.getId())
        );
        return toReingestionBatch(batch, statuses);
    }

    @Override
    public Page<IngestionDayStatusDTO> listIngestionDays(LocalDate businessDayFrom, LocalDate businessDayTo,
                                                         String status, Pageable pageable) {
        Pageable queryPageable = pageable.isPaged()
            ? PageRequest.of(pageable.getPageNumber(), pageable.getPageSize())
            : Pageable.unpaged();
        Page<java.sql.Date> businessDayDates = ingestionStatusRepository.findCurrentBusinessDays(
            businessDayFrom,
            businessDayTo,
            status,
            queryPageable
        );
        Page<LocalDate> businessDays = businessDayDates.map(java.sql.Date::toLocalDate);
        List<FdrIngestionStatus> latestStatuses = businessDays.isEmpty()
            ? List.of()
            : ingestionStatusRepository.findLatestByBusinessDays(businessDays.getContent());
        Map<LocalDate, List<FdrIngestionStatus>> statusesByDay = latestStatuses.stream()
            .collect(Collectors.groupingBy(FdrIngestionStatus::getBusinessDay));

        return businessDays.map(day -> toIngestionDayStatus(day, statusesByDay.getOrDefault(day, List.of())));
    }

    private IngestionDayStatusDTO toIngestionDayStatus(LocalDate businessDay, List<FdrIngestionStatus> statuses) {
        Map<FdrDataset, FdrIngestionStatus> statusesByDataset = new HashMap<>();
        for (FdrIngestionStatus datasetStatus : statuses) {
            statusesByDataset.put(FdrDataset.valueOf(datasetStatus.getDataset()), datasetStatus);
        }
        List<FdrIngestionStatus> orderedStatuses = Arrays.stream(FdrDataset.values())
            .map(statusesByDataset::get)
            .toList();
        if (orderedStatuses.size() != 2 || orderedStatuses.stream().anyMatch(Objects::isNull)) {
            throw new IllegalStateException("Both FDR dataset statuses are required for business day " + businessDay);
        }

        List<IngestionDatasetStatusDTO> datasetDTOs = orderedStatuses.stream()
            .map(this::toIngestionDatasetStatus)
            .toList();
        FdrAsyncStatus dayStatus = aggregateIngestionDayStatus(datasetDTOs);
        Instant startedAt = orderedStatuses.stream()
            .map(FdrIngestionStatus::getStartedAt)
            .filter(Objects::nonNull)
            .min(Comparator.naturalOrder())
            .orElse(null);
        Instant updatedAt = orderedStatuses.stream()
            .map(FdrIngestionStatus::getUpdatedAt)
            .filter(Objects::nonNull)
            .max(Comparator.naturalOrder())
            .orElseThrow(() -> new IllegalStateException("Dataset updatedAt is required for business day " + businessDay));
        boolean allTerminal = datasetDTOs.stream().allMatch(dataset -> isTerminal(dataset.getStatus()));
        Instant completedAt = allTerminal && orderedStatuses.stream().allMatch(dataset -> dataset.getCompletedAt() != null)
            ? orderedStatuses.stream()
                .map(FdrIngestionStatus::getCompletedAt)
                .max(Comparator.naturalOrder())
                .orElse(null)
            : null;

        return IngestionDayStatusDTO.builder()
            .businessDay(businessDay)
            .status(dayStatus)
            .startedAt(startedAt)
            .completedAt(completedAt)
            .updatedAt(updatedAt)
            .datasets(datasetDTOs)
            .build();
    }

    private IngestionDatasetStatusDTO toIngestionDatasetStatus(FdrIngestionStatus status) {
        return IngestionDatasetStatusDTO.builder()
            .dataset(FdrDataset.valueOf(status.getDataset()))
            .status(FdrReingestionDayStatus.valueOf(status.getStatus()))
            .attemptCount(status.getAttemptCount())
            .nextAttemptAt(status.getNextAttemptAt())
            .rowsSource(status.getRowsSource())
            .rowsProcessed(status.getRowsProcessed())
            .rowsFailed(status.getRowsFailed())
            .lastErrorCode(status.getLastErrorCode())
            .lastErrorMessage(status.getLastErrorMessage())
            .startedAt(status.getStartedAt())
            .completedAt(status.getCompletedAt())
            .updatedAt(status.getUpdatedAt())
            .build();
    }

    private FdrAsyncStatus aggregateIngestionDayStatus(List<IngestionDatasetStatusDTO> datasets) {
        Set<FdrReingestionDayStatus> statuses = datasets.stream()
            .map(IngestionDatasetStatusDTO::getStatus)
            .collect(Collectors.toSet());
        if (statuses.contains(FdrReingestionDayStatus.FAILED) || statuses.contains(FdrReingestionDayStatus.MISSING)) {
            return FdrAsyncStatus.FAILED;
        }
        if (statuses.contains(FdrReingestionDayStatus.WAITING_RETRY)) {
            return FdrAsyncStatus.WAITING_RETRY;
        }
        if (statuses.contains(FdrReingestionDayStatus.PROCESSING)) {
            return FdrAsyncStatus.PROCESSING;
        }
        if (statuses.contains(FdrReingestionDayStatus.PENDING)) {
            return FdrAsyncStatus.PENDING;
        }
        if (statuses.contains(FdrReingestionDayStatus.COMPLETED_WITH_WARNING)) {
            return FdrAsyncStatus.COMPLETED_WITH_WARNING;
        }
        if (statuses.equals(Set.of(FdrReingestionDayStatus.COMPLETED))) {
            return FdrAsyncStatus.COMPLETED;
        }
        throw new IllegalStateException("Unsupported combination of FDR dataset statuses: " + statuses);
    }

    private boolean isTerminal(FdrReingestionDayStatus status) {
        return status == FdrReingestionDayStatus.COMPLETED ||
            status == FdrReingestionDayStatus.COMPLETED_WITH_WARNING ||
            status == FdrReingestionDayStatus.FAILED ||
            status == FdrReingestionDayStatus.MISSING;
    }

    @Override
    public IngestionDayStatusDTO getIngestionDay(LocalDate businessDay) {
        List<FdrIngestionStatus> latestStatuses =
            ingestionStatusRepository.findLatestByBusinessDays(List.of(businessDay));
        if (latestStatuses.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Giornata di ingestion non trovata");
        }
        return toIngestionDayStatus(businessDay, latestStatuses);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<IngestionEventDTO> searchIngestionEvents(LocalDate businessDay, String correlationId,
                                                         FdrEventLevel severity, String eventCode, Pageable pageable) {
        Pageable queryPageable = defaultOperationalPageable(pageable);
        return ingestionEventRepository.searchEvents(
            businessDay,
            correlationId,
            severity == null ? null : severity.name(),
            eventCode,
            queryPageable
        ).map(this::toIngestionEvent);
    }

    private IngestionEventDTO toIngestionEvent(FdrIngestionEvent event) {
        return IngestionEventDTO.builder()
            .eventId(event.getId())
            .batchId(event.getBatchId())
            .statusId(event.getStatusId())
            .businessDay(event.getBusinessDay())
            .dataset(event.getDataset() == null ? null : FdrDataset.valueOf(event.getDataset()))
            .blobName(event.getBlobName())
            .csvEntry(event.getCsvEntry())
            .rowNumber(event.getRowNumber())
            .eventCode(event.getEventCode())
            .eventType(event.getEventType())
            .severity(FdrEventLevel.valueOf(event.getSeverity()))
            .message(event.getMessage())
            .detail(event.getDetail())
            .correlationId(event.getCorrelationId())
            .eventTimestamp(event.getCreatedAt())
            .build();
    }

    private UnsupportedOperationException unsupported() {
        return new UnsupportedOperationException("FDR operation not implemented yet");
    }
}
