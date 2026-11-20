package com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr;

import java.io.Serializable;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OccurrenceResultDTO implements Serializable {
    private UUID occurrenceId;
    private FdrSearchedBy searchedBy;
    private String searchedValue;
    private FlowRevisionSummaryDTO flow;
    private ReportedPaymentRowDTO reportedPayment;
    private int revisionNumber;
    private int totalFlowRevisions;
}
