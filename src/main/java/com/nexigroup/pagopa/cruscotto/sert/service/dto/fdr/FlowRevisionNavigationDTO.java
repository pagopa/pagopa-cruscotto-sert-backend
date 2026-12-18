package com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr;

import java.io.Serializable;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FlowRevisionNavigationDTO implements Serializable {
    private String flowId;
    private long totalFlowRevisions;
    private List<FlowRevisionNavigationItemDTO> revisions;
}
