package com.nexigroup.pagopa.cruscotto.sert.service.util;

import com.nexigroup.pagopa.cruscotto.sert.domain.FdrFlussiRendicontazione;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.ExtraInfoObjectDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.PositionPaymentExtraDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FlowRevisionSummaryDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.ReportedPaymentRowDTO;
import io.undertow.util.BadRequestException;
import jakarta.validation.constraints.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;
import java.util.stream.Collectors;

public final class PaymentUtil {

    private final static  Logger log = LoggerFactory.getLogger(PaymentUtil.class);

    public static final List<String> REVISION_EXPORT_HEADERS = List.of(
        "recordId",
        "revisionId",
        "flowId",
        "iuv",
        "iur",
        "amount",
        "outcomeCode",
        "paymentOutcomeDate",
        "idsp",
        "flowDateTime",
        "pspCode",
        "pspDescription",
        "pspIntermediaryCode",
        "pspIntermediaryDescription",
        "insertedTimestamp",
        "creditorInstitutionId",
        "creditorInstitutionDescription",
        "dateInserted"
    );

    public static final Set<String> REPORTED_PAYMENT_SORT_PROPERTIES = Set.of(
        "recordId",
        "revisionId",
        "flowId",
        "iuv",
        "iur",
        "amount",
        "outcomeCode",
        "paymentOutcomeDate",
        "idsp",
        "flowDateTime",
        "pspCode",
        "pspDescription",
        "pspIntermediaryCode",
        "pspIntermediaryDescription",
        "insertedTimestamp",
        "creditorInstitutionId",
        "creditorInstitutionDescription",
        "dateInserted",
        "revisionNumber",
        "totalFlowRevisions"
    );
    public static final String INSERTED_TIMESTAMP = "insertedTimestamp";
    public static final String FLOW_ID = "flowId";
    public static final String REVISION_ID = "revisionId";
    public static final String FLOW_DATE_TIME = "flowDateTime";
    public static final String SETTLEMENT_DATE = "settlementDate";
    public static final String PSP_CODE = "pspCode";
    public static final String PSP_DESCRIPTION = "pspDescription";
    public static final String PSP_INTERMEDIARY_CODE = "pspIntermediaryCode";
    public static final String PSP_INTERMEDIARY_DESCRIPTION = "pspIntermediaryDescription";
    public static final String PAID_AMOUNT = "paidAmount";
    public static final String AMOUNT = "amount";
    public static final String CREDITOR_INSTITUTION_ID = "creditorInstitutionId";
    public static final String CREDITOR_INSTITUTION_DESCRIPTION = "creditorInstitutionDescription";
    public static final String DATE_INSERTED = "dateInserted";
    public static final String PAYMENTS_COUNT = "paymentsCount";
    public static final String REVISION_NUMBER = "revisionNumber";
    public static final String TOTAL_FLOW_REVISIONS = "totalFlowRevisions";
    public static final String RECORD_ID = "recordId";
    public static final String IUV = "iuv";
    public static final String IUR = "iur";
    public static final String OUTCOME_CODE = "outcomeCode";
    public static final String PAYMENT_OUTCOME_DATE = "paymentOutcomeDate";
    public static final String IDSP = "idsp";

    private PaymentUtil() {
        // Utility class
    }

    public static void sortFlowRevisions(List<FdrFlussiRendicontazione> revisions) {
        revisions.sort(
            Comparator.comparing(
                    FdrFlussiRendicontazione::getInsertedTimestamp,
                    Comparator.nullsFirst(Comparator.naturalOrder())
                )
                .thenComparing(FdrFlussiRendicontazione::getId, Comparator.nullsFirst(Comparator.naturalOrder()))
        );
    }

    public static Pageable defaultOperationalPageable(Pageable pageable) {
        Sort sort = pageable.getSort().isSorted()
            ? pageable.getSort()
            : Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
        return pageable.isPaged()
            ? PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort)
            : Pageable.unpaged(sort);
    }

    public static Page<FlowRevisionSummaryDTO> sortAndPaginateSummaries(
        List<FlowRevisionSummaryDTO> summaries,
        Pageable pageable
    ) {
        List<Sort.Order> orders = pageable.getSort().isSorted()
            ? pageable.getSort().toList()
            : List.of(Sort.Order.desc(INSERTED_TIMESTAMP), Sort.Order.desc(REVISION_ID));
        summaries.sort((left, right) -> {
            for (Sort.Order order : orders) {
                int comparison = compareSummaryValues(left, right, order);
                if (comparison != 0) {
                    return comparison;
                }
            }
            int flowComparison = compareStrings(left.getFlowId(), right.getFlowId(), Sort.Order.asc(FLOW_ID));
            return flowComparison != 0
                ? flowComparison
                : compareNullable(left.getRevisionId(), right.getRevisionId(), Sort.Order.asc(REVISION_ID));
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

    public static Page<ReportedPaymentRowDTO> sortAndPaginateReportedPayments(
        List<ReportedPaymentRowDTO> reportedPayments,
        Pageable pageable
    ) {
        List<Sort.Order> orders = pageable.getSort().isSorted()
            ? pageable.getSort().toList()
            : List.of(Sort.Order.asc(RECORD_ID));
        for (Sort.Order order : orders) {
            if (!REPORTED_PAYMENT_SORT_PROPERTIES.contains(order.getProperty())) {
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

    private static int compareSummaryValues(
        FlowRevisionSummaryDTO left,
        FlowRevisionSummaryDTO right,
        Sort.Order order
    ) {
        String property = order.getProperty();
        return switch (property) {
            case REVISION_ID, "id" -> compareNullable(left.getRevisionId(), right.getRevisionId(), order);
            case FLOW_ID -> compareStrings(left.getFlowId(), right.getFlowId(), order);
            case INSERTED_TIMESTAMP -> compareNullable(left.getInsertedTimestamp(), right.getInsertedTimestamp(), order);
            case FLOW_DATE_TIME -> compareNullable(left.getFlowDateTime(), right.getFlowDateTime(), order);
            case SETTLEMENT_DATE -> compareNullable(left.getSettlementDate(), right.getSettlementDate(), order);
            case PSP_CODE -> compareStrings(left.getPspCode(), right.getPspCode(), order);
            case PSP_DESCRIPTION -> compareStrings(left.getPspDescription(), right.getPspDescription(), order);
            case PSP_INTERMEDIARY_CODE -> compareStrings(left.getPspIntermediaryCode(), right.getPspIntermediaryCode(), order);
            case PSP_INTERMEDIARY_DESCRIPTION -> compareStrings(
                left.getPspIntermediaryDescription(),
                right.getPspIntermediaryDescription(),
                order
            );
            case PAID_AMOUNT, AMOUNT -> compareNullable(left.getPaidAmount(), right.getPaidAmount(), order);
            case CREDITOR_INSTITUTION_ID -> compareStrings(left.getCreditorInstitutionId(), right.getCreditorInstitutionId(), order);
            case CREDITOR_INSTITUTION_DESCRIPTION -> compareStrings(
                left.getCreditorInstitutionDescription(),
                right.getCreditorInstitutionDescription(),
                order
            );
            case DATE_INSERTED -> compareNullable(left.getDateInserted(), right.getDateInserted(), order);
            case PAYMENTS_COUNT -> compareNullable(left.getPaymentsCount(), right.getPaymentsCount(), order);
            case REVISION_NUMBER -> compareNullable(left.getRevisionNumber(), right.getRevisionNumber(), order);
            case TOTAL_FLOW_REVISIONS -> compareNullable(
                left.getTotalFlowRevisions(),
                right.getTotalFlowRevisions(),
                order
            );
            default -> throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Unsupported payment identifier flow sort property: " + property
            );
        };
    }

    private static int compareReportedPaymentValues(
        ReportedPaymentRowDTO left,
        ReportedPaymentRowDTO right,
        Sort.Order order
    ) {
        return switch (order.getProperty()) {
            case RECORD_ID -> compareNullable(left.getRecordId(), right.getRecordId(), order);
            case REVISION_ID -> compareNullable(left.getRevisionId(), right.getRevisionId(), order);
            case FLOW_ID -> compareStrings(left.getFlowId(), right.getFlowId(), order);
            case IUV -> compareStrings(left.getIuv(), right.getIuv(), order);
            case IUR -> compareStrings(left.getIur(), right.getIur(), order);
            case AMOUNT -> compareNullable(left.getAmount(), right.getAmount(), order);
            case OUTCOME_CODE -> compareNullable(left.getOutcomeCode(), right.getOutcomeCode(), order);
            case PAYMENT_OUTCOME_DATE -> compareNullable(left.getPaymentOutcomeDate(), right.getPaymentOutcomeDate(), order);
            case IDSP -> compareNullable(left.getIdsp(), right.getIdsp(), order);
            case FLOW_DATE_TIME -> compareNullable(left.getFlowDateTime(), right.getFlowDateTime(), order);
            case PSP_CODE -> compareStrings(left.getPspCode(), right.getPspCode(), order);
            case PSP_DESCRIPTION -> compareStrings(left.getPspDescription(), right.getPspDescription(), order);
            case PSP_INTERMEDIARY_CODE -> compareStrings(left.getPspIntermediaryCode(), right.getPspIntermediaryCode(), order);
            case PSP_INTERMEDIARY_DESCRIPTION -> compareStrings(
                left.getPspIntermediaryDescription(),
                right.getPspIntermediaryDescription(),
                order
            );
            case INSERTED_TIMESTAMP -> compareNullable(left.getInsertedTimestamp(), right.getInsertedTimestamp(), order);
            case CREDITOR_INSTITUTION_ID -> compareStrings(left.getCreditorInstitutionId(), right.getCreditorInstitutionId(), order);
            case CREDITOR_INSTITUTION_DESCRIPTION -> compareStrings(
                left.getCreditorInstitutionDescription(),
                right.getCreditorInstitutionDescription(),
                order
            );
            case DATE_INSERTED -> compareNullable(left.getDateInserted(), right.getDateInserted(), order);
            case REVISION_NUMBER -> compareNullable(left.getRevisionNumber(), right.getRevisionNumber(), order);
            case TOTAL_FLOW_REVISIONS -> compareNullable(left.getTotalFlowRevisions(), right.getTotalFlowRevisions(), order);
            default -> throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Unsupported payment sort property: " + order.getProperty()
            );
        };
    }

    private static <T extends Comparable<? super T>> int compareNullable(T left, T right, Sort.Order order) {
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

    private static int compareStrings(String left, String right, Sort.Order order) {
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

    public static String asString(Object value) {
        return value == null ? null : value.toString();
    }

    public static String tokenAsHex(Object value) {
        String token = asString(value);
        if (token == null || token.isBlank() || !isHex(token) || token.length() % 2 != 0) {
            return token;
        }

        try {
            String decodedToken = new String(HexFormat.of().parseHex(token), StandardCharsets.UTF_8);
            return isHex(decodedToken) ? decodedToken : token;
        } catch (IllegalArgumentException e) {
            return token;
        }
    }

    private static boolean isHex(String value) {
        return value.chars().allMatch(character ->
            (character >= '0' && character <= '9') ||
            (character >= 'a' && character <= 'f') ||
            (character >= 'A' && character <= 'F')
        );
    }

    public static Double toDouble(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof BigDecimal bigDecimal) {
            return bigDecimal.doubleValue();
        }
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        return Double.valueOf(value.toString());
    }

    public static Instant toInstant(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Instant instant) {
            return instant;
        }
        if (value instanceof Timestamp timestamp) {
            return timestamp.toInstant();
        }
        if (value instanceof LocalDateTime localDateTime) {
            return localDateTime.toInstant(ZoneOffset.UTC);
        }
        if (value instanceof Date date) {
            return date.toLocalDate().atStartOfDay().toInstant(ZoneOffset.UTC);
        }
        if (value instanceof LocalDate localDate) {
            return localDate.atStartOfDay().toInstant(ZoneOffset.UTC);
        }
        return null;
    }

    public static Instant toInstantFromDate(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Date date) {
            return date.toLocalDate().atStartOfDay().toInstant(ZoneOffset.UTC);
        }
        if (value instanceof LocalDate localDate) {
            return localDate.atStartOfDay().toInstant(ZoneOffset.UTC);
        }
        return toInstant(value);
    }

    public static List<String> parseInfoMatch(Object aggregatedInfoNames) {
        if (aggregatedInfoNames == null) {
            return Collections.emptyList();
        }
        String value = aggregatedInfoNames.toString().trim();
        if (value.isEmpty()) {
            return Collections.emptyList();
        }
        return Arrays.stream(value.split(","))
            .map(String::trim)
            .filter(part -> !part.isEmpty())
            .collect(Collectors.toList());
    }
    public static Pageable remapSorting(Pageable pageable, List<Sort.Order> orderSecondColumn, Map<String, String> sortMapping, List<Sort.Order> orderDefault) {
        List<Sort.Order> orders = new ArrayList<>();

        if (pageable != null && pageable.getSort().isSorted()) {
            pageable.getSort().stream()
                .map(order -> {
                    String prop = order.getProperty();
                    String mapped = sortMapping.getOrDefault(prop, prop);
                    return new Sort.Order(order.getDirection(), mapped);
                })
                .forEach(orders::add);
        }else {
            orders.addAll(orderDefault);
        }

        if (orderSecondColumn != null) {
            orders.addAll(orderSecondColumn);
        }

        Sort mappedSort = Sort.by(orders);

        if (pageable == null) {
            return PageRequest.of(0, 20, mappedSort);
        }

        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), mappedSort);
    }

    public  static final Map<String, String> TRANSFER_SORT_MAPPING = Map.of(
        "idTransfer", "idTransfer",
        "typeTransfer", "isBollo",
        "iban", "ibanTransfer",
        "amount", "amountTransfer",
        "paFiscalCode", "paTransfer"
    );

    public  static Object transferSortValue(Object[] row, String property) {
        return switch (property) {
            case "idTransfer" -> row[10];
            case "typeTransfer" -> Boolean.TRUE.equals(row[11]) ? "bollo" : "sepa";
            case "isBollo" -> row[11];
            case "iban", "ibanTransfer" -> row[12];
            case "amount", "amountTransfer" -> row[13];
            case "paFiscalCode", "paTransfer" -> row[14];
            case "transferDateEvent", "dateEvent" -> row.length > 15 ? row[15] : null;
            default -> null;
        };
    }

    public  static final Map<String, String> POSITION_TOKEN_SORT_MAPPING = Map.of(
        "tokenDateEvent", "tokenDateEvent",
        "psp", "psp",
        "ptPsp", "ptPsp",
        "amount", "amount",
        "paymentMethod", "paymentMethod",
        "paymentDate","paymentDate",
        "touchpoint", "touchpoint",
        "pt-pa-description", "ptPaDesc",
        "token","tokenHex"

    );

    public  static Object positionSortValue(Object[] row, String property) {
        return switch (property) {
            case "tokenDateEvent" -> toInstantFromDate(row[8]);
            case "paymentDate" -> toInstant(row[9]);
            case "psp" -> asString(row[13]);
            case "ptPsp" -> asString(row[15]);
            case "amount" -> row[11] instanceof Number number ? number.doubleValue() : null;
            case "paymentMethod" -> asString(row[19]);
            case "touchpoint" -> asString(row[18]);
            case "pt-pa-description", "ptPaDesc" -> asString(row[22]);
            case "tokenHex" -> asString(row[7]);
            default -> null;
        };
    }

    public static final Map<String, String> EXTRA_INFO_SORT_MAPPING = Map.of(
        "nav", "nav",
        "pa-emittente", "paEmittente",
        "token", "token",
        "name", "infoName",
        "value", "infoValue",
        "tipoevento", "tipoEvento"
    );

    public static String extraInfoSortValue(ExtraInfoObjectDTO result, String property) {
        return switch (property) {
            case "nav" -> result.getNav();
            case "paEmittente", "pa-emittente" -> result.getPaEmittente();
            case "token" -> result.getToken();
            case "name", "infoName" -> result.getName();
            case "value", "infoValue" -> result.getValue();
            case "tipoevento", "tipoEvento" -> result.getTipoevento();
            default -> null;
        };

    }

    public static final Map<String, String> SEARCH_SORT_MAPPING = Map.of(
        "nav", "nav",
        "pa-emittente", "paEmittente",
        "pa-emittente-desc", "paEmittenteDesc",
        "paEmittente", "paEmittente"
    );

    public static String extraSortValue(PositionPaymentExtraDTO row, String property) {
        return switch (property) {
            case "nav" -> row.getNav();
            case "pa-emittente", "paEmittente" -> row.getPaEmittente();
            case "pa-emittente-desc", "paEmittenteDesc" -> row.getPaEmittenteDsc();
            default -> null;
        };
    }

    public static final Map<String, String> SEARCH_INSTANCE_SORT_MAPPINGS = Map.ofEntries(
        Map.entry("id", "id"),
        Map.entry("name", "name"),
        Map.entry("inputType", "input_type"),
        Map.entry("selectedReports", "selected_reports"),
        Map.entry("status", "status"),
        Map.entry("createdAt", "created_at"),
        Map.entry("updatedAt", "updated_at")
    );

    public static final Map<String, String> WORKFLOW_QUERY_TO_DTO_MAPPING = Map.of(
        "insertedtimestamp", "insertedtimestamp",
        "tipoevento", "nomeevento",
        "sottotipoevento", "tipoevento",
        "outcome", "outcome",
        "faultcode", "faultcode",
        "event-id", "eventid",
        "token", "token",
        "corr-id","id"
    );

    public static Object workflowSortValue(Object[] row, String property) {
        return switch (property) {
            case "insertedtimestamp", "insertedTimestamp" -> row[0];
            case "nomeevento" -> row[1];
            case "reqResp", "sottotipoEvento" -> row[7];
            case "outcome" -> row[3];
            case "eventId", "event-id" -> row[4];
            case "faultcode", "faultCode" -> row[5];
            case "token" -> row[6];
            case "corr-id","id" -> row[8];
            default -> null;

        };
    }

    public  static ResponseEntity<String> validatePageable(Pageable pageable, Map<String, String> mapAttribute) throws BadRequestException {
        if (pageable.getSort().isSorted()) {
            Set<String> invalid = pageable.getSort().stream()
                .map(Sort.Order::getProperty)
                .filter(p -> !mapAttribute.containsKey(p))
                .collect(Collectors.toSet());
            if (!invalid.isEmpty()) {
                String errorMessage = String.format("Invalid sort fields for transfers: %s. Allowed fields are: %s. Mapping to query properties: %s",
                    invalid, mapAttribute.keySet(), mapAttribute);
                log.error(errorMessage);
                throw new BadRequestException(errorMessage);
            }

            // Check that idTransfer is NOT passed by frontend
            boolean hasIdTransfer = pageable.getSort().stream()
                .anyMatch(order -> "idTransfer".equals(order.getProperty()));
            if (hasIdTransfer) {
                String errorMessage = "idTransfer cannot be passed in sort. It is automatically prepended as first sort in DESC order.";
                log.error(errorMessage);
                throw new BadRequestException(errorMessage);
            }
        }
        return null;
    }

    public  static  Pageable fdrConvertPageableToDBSearchFlows(Pageable pageable) {
        Sort sort = pageable.getSort();
        if (sort.isUnsorted()) {
            sort = Sort.by(Sort.Order.desc("insertedTimestamp"), Sort.Order.desc("id"));
        } else {
            Sort mappedSort = Sort.unsorted();
            for (Sort.Order order : sort) {
                String property = switch (order.getProperty()) {
                    case "revisionId" -> "uniqueId";
                    case "flowId" -> "idFlusso";
                    case "flowDateTime" -> "dataOraFlusso";
                    case "settlementDate" -> "dataRegolamento";
                    case "pspCode" -> "apsp.codice";
                    case "pspDescription" -> "apsp.description";
                    case "pspIntermediaryCode" -> "aipsp.codice";
                    case "pspIntermediaryDescription" -> "aipsp.description";
                    case "paymentsCount" -> "numPagamenti";
                    case "paidAmount" -> "sommaVersata";
                    case "creditorInstitutionId" -> "ape.codice";
                    case "creditorInstitutionDescription" -> "ape.description";
                    case "revisionNumber" -> "insertedTimestamp";
                    case "totalFlowRevisions" -> "idFlusso";
                    case "insertedTimestamp", "dateInserted", "id" -> order.getProperty();
                    default -> throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Unsupported flow sort property: " + order.getProperty()
                    );
                };
                Sort.Order mappedOrder = new Sort.Order(order.getDirection(), property, order.getNullHandling());
                if (order.isIgnoreCase()) {
                    mappedOrder = mappedOrder.ignoreCase();
                }
                mappedSort = mappedSort.and(Sort.by(mappedOrder));
                if ("revisionNumber".equals(order.getProperty())) {
                    mappedSort = mappedSort.and(Sort.by(new Sort.Order(order.getDirection(), "id")));
                }
            }
            sort = mappedSort;
        }
        return pageable.isPaged()
            ? PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort)
            : Pageable.unpaged(sort);
    }

    public static Pageable fdrConvertPageableToDBSearchFlowsByPaymentIdentifier(Pageable pageable) {
        Sort sort = pageable.getSort();
        if (sort.isUnsorted()) {
            sort = Sort.by(Sort.Order.desc("insertedTimestamp"), Sort.Order.desc("id"));
        } else {
            Sort mappedSort = Sort.unsorted();
            for (Sort.Order order : sort) {
                String property = switch (order.getProperty()) {
                    case "revisionId" -> "uniqueId";
                    case "flowId" -> "idFlusso";
                    case "flowDateTime" -> "dataOraFlusso";
                    case "iuv" -> "iuv";
                    case "iur" -> "iur";
                    case "amount" -> "importo";
                    case "pspCode" -> "apsp.codice";
                    case "pspDescription" -> "apsp.description";
                    case "pspIntermediaryCode" -> "aipsp.codice";
                    case "pspIntermediaryDescription" -> "aipsp.description";
                    case "paidAmount" -> "importo";
                    case "paymentsCount" -> "flowRevision.numPagamenti";
                    case "creditorInstitutionId" -> "ape.codice";
                    case "creditorInstitutionDescription" -> "ape.description";
                    case "revisionNumber" -> "dataOraFlusso";
                    case "insertedTimestamp", "dateInserted", "id" -> order.getProperty();
                    default -> throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Unsupported payment identifier flow sort property: " + order.getProperty()
                    );
                };
                Sort.Order mappedOrder = new Sort.Order(order.getDirection(), property, order.getNullHandling());
                if (order.isIgnoreCase()) {
                    mappedOrder = mappedOrder.ignoreCase();
                }
                mappedSort = mappedSort.and(Sort.by(mappedOrder));
                if ("revisionNumber".equals(order.getProperty())) {
                    mappedSort = mappedSort.and(Sort.by(new Sort.Order(order.getDirection(), "id")));
                }
            }
            sort = mappedSort;
        }
        return pageable.isPaged()
            ? PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort)
            : Pageable.unpaged(sort);
    }

    public static Pageable fdrConvertPageableToDBSearchPayments(Pageable pageable) {
        Sort sort = pageable.getSort();
        if (sort.isUnsorted()) {
            sort = Sort.by(Sort.Order.asc("id"));
        } else {
            Sort mappedSort = Sort.unsorted();
            for (Sort.Order order : sort) {
                String property = switch (order.getProperty()) {
                    case "recordId" -> "id";
                    case "revisionId" -> "uniqueId";
                    case "flowId" -> "idFlusso";
                    case "iuv", "iur" -> order.getProperty();
                    case "amount" -> "importo";
                    case "outcomeCode" -> "codEsito";
                    case "paymentOutcomeDate" -> "dataEsitoSingoloPagamento";
                    case "idsp" -> "idsp";
                    case "flowDateTime" -> "dataOraFlusso";
                    case "pspCode" -> "apsp.codice";
                    case "pspDescription" -> "apsp.description";
                    case "pspIntermediaryCode" -> "aipsp.codice";
                    case "pspIntermediaryDescription" -> "aipsp.description";
                    case "insertedTimestamp" -> "insertedTimestamp";
                    case "creditorInstitutionId" -> "ape.codice";
                    case "creditorInstitutionDescription" -> "ape.description";
                    case "dateInserted" -> "dateInserted";
                    default -> throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Unsupported payment sort property: " + order.getProperty()
                    );
                };
                Sort.Order mappedOrder = new Sort.Order(order.getDirection(), property, order.getNullHandling());
                if (order.isIgnoreCase()) {
                    mappedOrder = mappedOrder.ignoreCase();
                }
                mappedSort = mappedSort.and(Sort.by(mappedOrder));
            }
            sort = mappedSort;
        }
        return pageable.isPaged()
            ? PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort)
            : Pageable.unpaged(sort);
    }


}

