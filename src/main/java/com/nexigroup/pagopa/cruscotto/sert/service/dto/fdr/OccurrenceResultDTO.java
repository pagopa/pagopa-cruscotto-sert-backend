package com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OccurrenceResultDTO implements Serializable {
    private FdrSearchedBy searchedBy;
    private String searchedValue;
    private FlowRevisionSummaryDTO flow;
    private ReportedPaymentRowDTO reportedPayment;
    private int totalFlowRevisions;
}
