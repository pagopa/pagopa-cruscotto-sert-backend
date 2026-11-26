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
public class ReportedPaymentRowDTO implements Serializable {
    private Long recordId;
    private UUID revisionId;
    private String flowId;
    private String iuv;
    private String iur;
    private BigDecimal amount;
    private Integer outcomeCode;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private LocalDateTime paymentOutcomeDate;
    private Integer idsp;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private LocalDateTime flowDateTime;
    private String pspId;
    private String pspIntermediaryId;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private LocalDateTime insertedTimestamp;
    private String creditorInstitutionId;
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd")
    private LocalDate dateInserted;
}
