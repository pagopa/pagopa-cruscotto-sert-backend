package com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr;

import java.io.Serializable;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IngestionEventDTO implements Serializable {
    private Long eventId;
    private LocalDate arrivalDate;
    private UUID executionId;
    private Instant eventTimestamp;
    private String eventCode;
    private FdrEventLevel level;
    private FdrEventSourceCode sourceCode;
    private String fileName;
    private String blobEtag;
    private Long rowsRead;
    private Long rowsWritten;
    private Long rowsRejected;
    private Long durationMs;
    private String errorCode;
    private String errorMessage;
    private Map<String, Object> details;
}
