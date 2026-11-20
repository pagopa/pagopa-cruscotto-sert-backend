package com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr;

import java.io.Serializable;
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
public class ReingestionDayItemDTO implements Serializable {
    private LocalDate arrivalDate;
    private int sequence;
    private FdrReingestionDayStatus status;
    private UUID executionId;
    private Instant startedAt;
    private Instant completedAt;
    private String errorCode;
    private String errorMessage;
}
