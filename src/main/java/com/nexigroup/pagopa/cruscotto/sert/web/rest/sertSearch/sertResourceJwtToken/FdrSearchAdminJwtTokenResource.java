package com.nexigroup.pagopa.cruscotto.sert.web.rest.sertSearch.sertResourceJwtToken;

import com.nexigroup.pagopa.cruscotto.sert.security.AuthoritiesConstants;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FlowRevisionDetailDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FlowRevisionNavigationDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FlowRevisionSummaryDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrAsyncStatus;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrEventLevel;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrSearchedBy;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.IngestionDayStatusDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.IngestionEventDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.ReingestionBatchDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.ReingestionRequestDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.ReportedPaymentRowDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.impl.FdrServiceImpl;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tech.jhipster.web.util.PaginationUtil;

@Validated
@RestController
@RequestMapping(value = "/api")
public class FdrSearchAdminJwtTokenResource {

    private final FdrServiceImpl fdrService;

    public FdrSearchAdminJwtTokenResource(FdrServiceImpl fdrService) {
        this.fdrService = fdrService;
    }

    @GetMapping("/fdr/flows")
    @PreAuthorize("hasAuthority(\"" + AuthoritiesConstants.FDR_SEARCH_FLOWS + "\")")
    public ResponseEntity<List<FlowRevisionSummaryDTO>> searchFlows(
        @RequestParam(required = false) @Size(min = 1, max = 50) String flowId,
        @RequestParam(required = false) @Size(min = 1, max = 35) String iuv,
        @RequestParam(required = false) @Size(min = 1, max = 35) String iur,
        @RequestParam(required = false) @Size(min = 1, max = 11) String creditorInstitutionId,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate businessDayFrom,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate businessDayTo,
        @Parameter(description = "Pageable", required = true) @ParameterObject @PageableDefault(size = 50) Pageable pageable
    ) {
        if ((flowId != null ? 1 : 0) + (iuv != null ? 1 : 0) + (iur != null ? 1 : 0) != 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Specificare esattamente uno tra flowId, iuv e iur");
        }
        Page<FlowRevisionSummaryDTO> result = flowId != null
            ? fdrService.searchFlows(flowId, businessDayFrom, businessDayTo, creditorInstitutionId, pageable)
            : fdrService.searchFlowsByPaymentIdentifier(
                iuv != null ? FdrSearchedBy.IUV : FdrSearchedBy.IUR,
                iuv != null ? iuv : iur,
                businessDayFrom,
                businessDayTo,
                creditorInstitutionId,
                pageable
            );
        return paginatedResponse(result);
    }

    @GetMapping("/fdr/flows/{flowId}/revisions")
    @PreAuthorize("hasAuthority(\"" + AuthoritiesConstants.FDR_GET_FLOW_REVISION + "\")")
    public ResponseEntity<FlowRevisionNavigationDTO> listFlowRevisions(
        @PathVariable @NotBlank @Size(max = 50) String flowId
    ) {
        return ResponseEntity.ok(fdrService.listFlowRevisions(flowId));
    }

    @GetMapping("/fdr/flow-revisions/{revisionId}")
    @PreAuthorize("hasAuthority(\"" + AuthoritiesConstants.FDR_GET_FLOW_REVISION + "\")")
    public ResponseEntity<FlowRevisionDetailDTO> getRevision(@PathVariable UUID revisionId) {
        return ResponseEntity.ok(fdrService.getRevision(revisionId));
    }

    @GetMapping("/fdr/flow-revisions/{revisionId}/payments")
    @PreAuthorize("hasAuthority(\"" + AuthoritiesConstants.FDR_SEARCH_REVISION_PAYMENTS + "\")")
    public ResponseEntity<List<ReportedPaymentRowDTO>> searchPayments(
        @PathVariable UUID revisionId,
        @Parameter(description = "Pageable", required = true) @ParameterObject @PageableDefault(size = 50) Pageable pageable
    ) {
        return paginatedResponse(fdrService.searchPayments(revisionId, null, null, null, null, pageable));
    }

    @GetMapping("/fdr/payments")
    @PreAuthorize(
        "hasAnyAuthority(\"" +
        AuthoritiesConstants.FDR_SEARCH_OCCURRENCES_BY_IUV +
        "\", \"" +
        AuthoritiesConstants.FDR_SEARCH_OCCURRENCES_BY_IUR +
        "\")"
    )
    public ResponseEntity<List<ReportedPaymentRowDTO>> searchReportedPayments(
        @RequestParam(required = false) @Size(min = 1, max = 35) String iuv,
        @RequestParam(required = false) @Size(min = 1, max = 35) String iur,
        @RequestParam(required = false) @Size(min = 1, max = 11) String creditorInstitutionId,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate businessDayFrom,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate businessDayTo,
        @Parameter(description = "Pageable", required = true) @ParameterObject @PageableDefault(size = 50) Pageable pageable
    ) {
        if ((iuv != null ? 1 : 0) + (iur != null ? 1 : 0) != 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Specificare esattamente uno tra iuv e iur");
        }
        return paginatedResponse(
            fdrService.searchReportedPayments(
                iuv != null ? FdrSearchedBy.IUV : FdrSearchedBy.IUR,
                iuv != null ? iuv : iur,
                businessDayFrom,
                businessDayTo,
                creditorInstitutionId,
                pageable
            )
        );
    }

    @PostMapping(value = "/admin/fdr/reingestions", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAuthority(\"" + AuthoritiesConstants.FDR_REQUEST_REINGESTION + "\")")
    public ResponseEntity<ReingestionBatchDTO> requestReingestion(
        @Valid @RequestBody ReingestionRequestDTO request
    ) {
        return ResponseEntity.status(HttpStatus.ACCEPTED)
            .body(fdrService.createReingestion(request.getBusinessDays()));
    }

    @GetMapping("/admin/fdr/reingestions")
    @PreAuthorize("hasAuthority(\"" + AuthoritiesConstants.FDR_LIST_REINGESTIONS + "\")")
    public ResponseEntity<List<ReingestionBatchDTO>> listReingestions(
        @RequestParam(required = false) FdrAsyncStatus status,
        @Parameter(description = "Pageable", required = true) @ParameterObject @PageableDefault(size = 50) Pageable pageable
    ) {
        return paginatedResponse(fdrService.listReingestions(status, pageable));
    }

    @GetMapping("/admin/fdr/reingestions/{requestId}")
    @PreAuthorize("hasAuthority(\"" + AuthoritiesConstants.FDR_GET_REINGESTION + "\")")
    public ResponseEntity<ReingestionBatchDTO> getReingestion(@PathVariable("requestId") @Positive Long requestId) {
        return ResponseEntity.ok(fdrService.getReingestion(requestId));
    }

    @GetMapping("/fdr/ingestion-days")
    @PreAuthorize("hasAuthority(\"" + AuthoritiesConstants.FDR_LIST_INGESTION_DAYS + "\")")
    public ResponseEntity<List<IngestionDayStatusDTO>> listIngestionDays(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate businessDayFrom,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate businessDayTo,
        @RequestParam(required = false) String status,
        @Parameter(description = "Pageable", required = true) @ParameterObject @PageableDefault(size = 50) Pageable pageable
    ) {
        return paginatedResponse(fdrService.listIngestionDays(businessDayFrom, businessDayTo, status, pageable));
    }

    @GetMapping("/fdr/ingestion-days/{businessDay}")
    @PreAuthorize("hasAuthority(\"" + AuthoritiesConstants.FDR_GET_INGESTION_DAY + "\")")
    public ResponseEntity<IngestionDayStatusDTO> getIngestionDay(
        @PathVariable("businessDay") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate businessDay
    ) {
        return ResponseEntity.ok(fdrService.getIngestionDay(businessDay));
    }

    @GetMapping("/admin/fdr/ingestion-events")
    @PreAuthorize("hasAuthority(\"" + AuthoritiesConstants.FDR_SEARCH_INGESTION_EVENTS + "\")")
    public ResponseEntity<List<IngestionEventDTO>> searchIngestionEvents(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate businessDay,
        @RequestParam(required = false) @Size(max = 100) String correlationId,
        @RequestParam(required = false) FdrEventLevel severity,
        @RequestParam(required = false) String eventCode,
        @Parameter(description = "Pageable", required = true) @ParameterObject @PageableDefault(size = 50) Pageable pageable
    ) {
        return paginatedResponse(
            fdrService.searchIngestionEvents(businessDay, correlationId, severity, eventCode, pageable)
        );
    }

    @GetMapping(value = "/fdr/flow-revisions/{revisionId}/export/csv", produces = "text/csv")
    @PreAuthorize("hasAuthority(\"" + AuthoritiesConstants.FDR_EXPORT_FLOW_REVISION + "\")")
    public ResponseEntity<StreamingResponseBody> exportRevisionCsv(@PathVariable UUID revisionId) {
        fdrService.getRevision(revisionId);
        StreamingResponseBody body = outputStream -> fdrService.exportRevisionCsv(revisionId, outputStream);
        return ResponseEntity.ok()
            .header(
                HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition.builder("attachment").filename("fdr-revision-" + revisionId + ".csv").build().toString()
            )
            .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
            .body(body);
    }

    @GetMapping(
        value = "/fdr/flow-revisions/{revisionId}/export/excel",
        produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    )
    @PreAuthorize("hasAuthority(\"" + AuthoritiesConstants.FDR_EXPORT_FLOW_REVISION + "\")")
    public ResponseEntity<StreamingResponseBody> exportRevisionExcel(@PathVariable UUID revisionId) {
        fdrService.getRevision(revisionId);
        StreamingResponseBody body = outputStream -> fdrService.exportRevisionExcel(revisionId, outputStream);
        return ResponseEntity.ok()
            .header(
                HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition.builder("attachment").filename("fdr-revision-" + revisionId + ".xlsx").build().toString()
            )
            .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
            .body(body);
    }

    private <T> ResponseEntity<List<T>> paginatedResponse(Page<T> page) {
        HttpHeaders headers = PaginationUtil.generatePaginationHttpHeaders(ServletUriComponentsBuilder.fromCurrentRequest(), page);
        return ResponseEntity.ok().headers(headers).body(page.getContent());
    }
}
