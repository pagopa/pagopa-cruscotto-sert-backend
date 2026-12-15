package com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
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
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private LocalDateTime insertedTimestamp;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private LocalDateTime flowDateTime;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private LocalDateTime settlementDate;
    private String pspCode;
    private String pspDescription;
    private String pspIntermediaryCode;
    private String pspIntermediaryDescription;
    private BigDecimal paidAmount;
    private String creditorInstitutionId;
    private String creditorInstitutionDescription;
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd")
    private LocalDate dateInserted;
    private Integer paymentsCount;
    private Integer revisionNumber;
    private int totalFlowRevisions;
    private String allDates;
}
