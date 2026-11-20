package com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr;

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
public class ReportedPaymentRowDTO implements Serializable {
    private UUID recordId;
    private UUID revisionId;
    private String flowId;
    private String sourceUniqueId;
    private String iuv;
    private String iur;
    private BigDecimal amount;
    private String outcomeCode;
    private Instant singlePaymentOutcomeTimestamp;
    private Integer idsp;
    private Instant flowDateTime;
    private String pspId;
    private String pspIntermediaryId;
    private Instant insertedTimestamp;
    private String creditorInstitutionId;
    private LocalDate dateInserted;
}
