package com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.time.Instant;
import java.time.LocalDate;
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
    private Long batchId;
    private Long statusId;
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd")
    private LocalDate businessDay;
    private FdrDataset dataset;
    private String blobName;
    private String csvEntry;
    private Long rowNumber;
    private String eventCode;
    private String eventType;
    private FdrEventLevel severity;
    private String message;
    private String detail;
    private Long stagingErrorId;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant stagingErrorCreatedAt;
    private String correlationId;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant eventTimestamp;
}
