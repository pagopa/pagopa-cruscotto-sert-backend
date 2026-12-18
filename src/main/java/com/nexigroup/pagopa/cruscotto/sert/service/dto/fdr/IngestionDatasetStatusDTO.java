package com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IngestionDatasetStatusDTO implements Serializable {
    private FdrDataset dataset;
    private FdrReingestionDayStatus status;
    private int attemptCount;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant nextAttemptAt;
    private Long rowsSource;
    private Long rowsProcessed;
    private Long rowsFailed;
    private String lastErrorCode;
    private String lastErrorMessage;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant startedAt;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant completedAt;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant updatedAt;
}
