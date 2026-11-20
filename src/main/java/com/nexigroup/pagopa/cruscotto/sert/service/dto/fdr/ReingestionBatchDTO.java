package com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr;

import java.io.Serializable;
import java.time.Instant;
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
public class ReingestionBatchDTO implements Serializable {
    private UUID requestId;
    private FdrAsyncStatus status;
    private Instant createdAt;
    private Instant startedAt;
    private Instant completedAt;
    private List<ReingestionDayItemDTO> items;
}
