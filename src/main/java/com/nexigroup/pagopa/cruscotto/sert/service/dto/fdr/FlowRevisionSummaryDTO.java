package com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FlowRevisionSummaryDTO implements Serializable {
    private UUID revisionId;
    private String flowId;
    private String sourceUniqueId;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant insertedTimestamp;
    private int revisionOrdinal;
    private int totalRevisions;
    @JsonProperty("isLatestRevision")
    private boolean isLatestRevision;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant flowDateTime;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant settlementDate;
    private String pspId;
    private String pspIntermediaryId;
    private Long paymentCount;
    private BigDecimal paidAmount;
    private String creditorInstitutionId;
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd")
    private LocalDate dateInserted;
}
