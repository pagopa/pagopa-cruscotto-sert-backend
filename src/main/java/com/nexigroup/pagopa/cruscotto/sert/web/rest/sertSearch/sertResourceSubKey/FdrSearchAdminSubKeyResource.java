package com.nexigroup.pagopa.cruscotto.sert.web.rest.sertSearch.sertResourceSubKey;

import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FlowRevisionDetailDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FlowRevisionSummaryDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrAsyncStatus;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrEventLevel;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrSearchedBy;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.IngestionDayStatusDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.IngestionEventDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.OccurrenceResultDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.ReingestionBatchDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.ReingestionRequestDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.ReportedPaymentRowDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.impl.FdrServiceMockImpl;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tech.jhipster.web.util.PaginationUtil;

@Validated
@RestController
@RequestMapping(value = "/sub/api")
public class FdrSearchAdminSubKeyResource {

    private final FdrServiceMockImpl fdrMockService;

    public FdrSearchAdminSubKeyResource(FdrServiceMockImpl fdrMockService) {
        this.fdrMockService = fdrMockService;
    }

    @GetMapping("/fdr/flows")
    public ResponseEntity<List<FlowRevisionSummaryDTO>> searchFlows(
        @RequestParam @NotBlank @Size(max = 50) String flowId,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate businessDayFrom,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate businessDayTo,
        @RequestParam(required = false) @Size(min = 1) String creditorInstitutionId,
        @Parameter(description = "Pageable", required = true) @ParameterObject @PageableDefault(size = 50) Pageable pageable
    ) {
        return paginatedResponse(fdrMockService.searchFlows(flowId, businessDayFrom, businessDayTo, creditorInstitutionId, pageable));
    }

    @GetMapping("/fdr/flow-revisions/{revisionId}")
    public ResponseEntity<FlowRevisionDetailDTO> getRevision(@PathVariable UUID revisionId) {
        return ResponseEntity.ok(fdrMockService.getRevision(revisionId));
    }

    @GetMapping("/fdr/flow-revisions/{revisionId}/payments")
    public ResponseEntity<List<ReportedPaymentRowDTO>> searchPayments(
        @PathVariable UUID revisionId,
        @RequestParam(required = false) String iuv,
        @RequestParam(required = false) String iur,
        @RequestParam(required = false) BigDecimal amount,
        @RequestParam(required = false) @Size(min = 1) String creditorInstitutionId,
        @Parameter(description = "Pageable", required = true) @ParameterObject @PageableDefault(size = 50) Pageable pageable
    ) {
        return paginatedResponse(fdrMockService.searchPayments(revisionId, iuv, iur, amount, creditorInstitutionId, pageable));
    }

    @GetMapping("/fdr/occurrences/by-iuv")
    public ResponseEntity<List<OccurrenceResultDTO>> searchByIuv(
        @RequestParam @NotBlank String iuv,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate businessDayFrom,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate businessDayTo,
        @Parameter(description = "Pageable", required = true) @ParameterObject @PageableDefault(size = 50) Pageable pageable
    ) {
        return paginatedResponse(
            fdrMockService.searchOccurrences(FdrSearchedBy.IUV, iuv, businessDayFrom, businessDayTo, pageable)
        );
    }

    @GetMapping("/fdr/occurrences/by-iur")
    public ResponseEntity<List<OccurrenceResultDTO>> searchByIur(
        @RequestParam @NotBlank String iur,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate businessDayFrom,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate businessDayTo,
        @Parameter(description = "Pageable", required = true) @ParameterObject @PageableDefault(size = 50) Pageable pageable
    ) {
        return paginatedResponse(
            fdrMockService.searchOccurrences(FdrSearchedBy.IUR, iur, businessDayFrom, businessDayTo, pageable)
        );
    }

    @GetMapping("/fdr/ingestion-days")
    public ResponseEntity<List<IngestionDayStatusDTO>> listIngestionDays(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate businessDayFrom,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate businessDayTo,
        @RequestParam(required = false) String status,
        @Parameter(description = "Pageable", required = true) @ParameterObject @PageableDefault(size = 50) Pageable pageable
    ) {
        return paginatedResponse(fdrMockService.listIngestionDays(businessDayFrom, businessDayTo, status, pageable));
    }

    @GetMapping("/fdr/ingestion-days/{businessDay}")
    public ResponseEntity<IngestionDayStatusDTO> getIngestionDay(
        @PathVariable("businessDay") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate businessDay
    ) {
        return ResponseEntity.ok(fdrMockService.getIngestionDay(businessDay));
    }

    @PostMapping(value = "/admin/fdr/reingestions", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ReingestionBatchDTO> requestReingestion(
        @RequestHeader("Idempotency-Key") String idempotencyKey,
        @Valid @RequestBody ReingestionRequestDTO request
    ) {
        return ResponseEntity.status(HttpStatus.ACCEPTED)
            .body(fdrMockService.createReingestion(idempotencyKey, request.getBusinessDays(), request.getReason()));
    }

    @GetMapping("/admin/fdr/reingestions")
    public ResponseEntity<List<ReingestionBatchDTO>> listReingestions(
        @RequestParam(required = false) FdrAsyncStatus status,
        @Parameter(description = "Pageable", required = true) @ParameterObject @PageableDefault(size = 50) Pageable pageable
    ) {
        return paginatedResponse(fdrMockService.listReingestions(status, pageable));
    }

    @GetMapping("/admin/fdr/reingestions/{requestId}")
    public ResponseEntity<ReingestionBatchDTO> getReingestion(@PathVariable("requestId") Long requestId) {
        return ResponseEntity.ok(fdrMockService.getReingestion(requestId));
    }

    @GetMapping("/admin/fdr/ingestion-events")
    public ResponseEntity<List<IngestionEventDTO>> searchIngestionEvents(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate businessDay,
        @RequestParam(required = false) @Size(max = 100) String correlationId,
        @RequestParam(required = false) FdrEventLevel severity,
        @RequestParam(required = false) String eventCode,
        @Parameter(description = "Pageable", required = true) @ParameterObject @PageableDefault(size = 50) Pageable pageable
    ) {
        return paginatedResponse(fdrMockService.searchIngestionEvents(businessDay, correlationId, severity, eventCode, pageable));
    }

    @GetMapping(value = "/fdr/flow-revisions/{revisionId}/export", produces = "text/csv")
    public ResponseEntity<StreamingResponseBody> exportRevision(@PathVariable UUID revisionId) {
        StreamingResponseBody body = outputStream -> fdrMockService.exportRevisionCsv(revisionId, outputStream);
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"fdr-revision-" + revisionId + ".csv\"")
            .contentType(MediaType.parseMediaType("text/csv"))
            .body(body);
    }

    private <T> ResponseEntity<List<T>> paginatedResponse(Page<T> page) {
        HttpHeaders headers = PaginationUtil.generatePaginationHttpHeaders(ServletUriComponentsBuilder.fromCurrentRequest(), page);
        return ResponseEntity.ok().headers(headers).body(page.getContent());
    }
}
