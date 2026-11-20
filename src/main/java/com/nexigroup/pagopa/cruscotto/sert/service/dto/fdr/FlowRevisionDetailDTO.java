package com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FlowRevisionDetailDTO implements Serializable {
    private UUID revisionId;
    private String flowId;
    private String sourceUniqueId;
    private Instant insertedTimestamp;
    private LocalDate arrivalDate;
    private int revisionOrdinal;
    private int totalRevisions;
    @JsonProperty("isLatestRevision")
    private boolean isLatestRevision;
    private Instant flowDateTime;
    private LocalDate settlementDate;
    private String pspId;
    private String pspIntermediaryId;
    private Long paymentCount;
    private BigDecimal paidAmount;
    private FdrDataScope dataArea;
    private String creditorInstitutionId;
    private LocalDate dateInserted;
    private String reason;
    private List<Instant> allDates;
    private List<String> availableFilters;

    public static FlowRevisionDetailDTO from(
        FlowRevisionSummaryDTO summary,
        String reason,
        List<Instant> allDates,
        List<String> availableFilters
    ) {
        return new FlowRevisionDetailDTO(
            summary.getRevisionId(),
            summary.getFlowId(),
            summary.getSourceUniqueId(),
            summary.getInsertedTimestamp(),
            summary.getArrivalDate(),
            summary.getRevisionOrdinal(),
            summary.getTotalRevisions(),
            summary.isLatestRevision(),
            summary.getFlowDateTime(),
            summary.getSettlementDate(),
            summary.getPspId(),
            summary.getPspIntermediaryId(),
            summary.getPaymentCount(),
            summary.getPaidAmount(),
            summary.getDataArea(),
            summary.getCreditorInstitutionId(),
            summary.getDateInserted(),
            reason,
            allDates,
            availableFilters
        );
    }
}
