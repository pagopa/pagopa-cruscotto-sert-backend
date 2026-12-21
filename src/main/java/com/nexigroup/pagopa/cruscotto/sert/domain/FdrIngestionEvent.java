package com.nexigroup.pagopa.cruscotto.sert.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(name = "fdr_ingestion_event")
public class FdrIngestionEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "seq_fdr_ingestion_event")
    @SequenceGenerator(
        name = "seq_fdr_ingestion_event",
        sequenceName = "sq_fdr_ingestion_event",
        allocationSize = 1
    )
    @Column(name = "id", nullable = false)
    private Long id;

    @Column(name = "batch_id", nullable = false)
    private Long batchId;

    @Column(name = "status_id")
    private Long statusId;

    @Column(name = "business_day")
    private LocalDate businessDay;

    @Column(name = "dataset", length = 32)
    private String dataset;

    @Column(name = "blob_name", length = 1024)
    private String blobName;

    @Column(name = "csv_entry", length = 512)
    private String csvEntry;

    @Column(name = "row_number")
    private Long rowNumber;

    @Column(name = "event_type", nullable = false, length = 64)
    private String eventType;

    @Column(name = "severity", nullable = false, length = 16)
    private String severity;

    @Column(name = "event_code", length = 128)
    private String eventCode;

    @Column(name = "message", length = 1000)
    private String message;

    @Column(name = "detail", length = 4000)
    private String detail;

    @Column(name = "stg_error_id")
    private Long stgErrorId;

    @Column(name = "stg_error_created_at")
    private Instant stgErrorCreatedAt;

    @Column(name = "correlation_id", length = 100)
    private String correlationId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
