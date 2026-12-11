package com.nexigroup.pagopa.cruscotto.sert.web.rest.fdr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexigroup.pagopa.cruscotto.sert.security.AuthoritiesConstants;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrAsyncStatus;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrDataset;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrEventLevel;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrReingestionDayStatus;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrSearchedBy;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrWorkflow;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FlowRevisionDetailDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FlowRevisionNavigationDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FlowRevisionNavigationItemDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FlowRevisionSummaryDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.IngestionDatasetStatusDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.IngestionDayStatusDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.IngestionEventDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.ReingestionBatchDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.ReingestionDayItemDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.ReportedPaymentRowDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.impl.FdrServiceImpl;
import com.nexigroup.pagopa.cruscotto.sert.web.rest.sertSearch.sertResourceJwtToken.FdrSearchAdminJwtTokenResource;
import java.time.LocalDate;
import java.util.ArrayList;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.time.Instant;
import java.util.stream.Collectors;

import com.nexigroup.pagopa.cruscotto.sert.web.rest.sertSearch.sertResourceSubKey.FdrSearchAdminSubKeyResource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.io.OutputStream;
import java.time.LocalDateTime;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class FdrSearchAdminJwtTokenResourceTest {

    private MockMvc mockMvc;
    private FdrServiceImpl fdrService;

    @BeforeEach
    void setUp() throws Exception {
        fdrService = mock(FdrServiceImpl.class);
        when(fdrService.searchFlows(
            anyString(),
            nullable(LocalDate.class),
            nullable(LocalDate.class),
            isNull(),
            any(Pageable.class)
        )).thenAnswer(invocation -> {
            Pageable pageable = invocation.getArgument(4);
            List<FlowRevisionSummaryDTO> revisions = new ArrayList<>(List.of(
                flowSummary(2, LocalDate.of(2026, 11, 16)),
                flowSummary(1, LocalDate.of(2026, 11, 15))
            ));
            Sort.Order insertedTimestampOrder = pageable.getSort().getOrderFor("insertedTimestamp");
            if (insertedTimestampOrder != null && insertedTimestampOrder.isAscending()) {
                java.util.Collections.reverse(revisions);
            }
            int start = (int) Math.min(pageable.getOffset(), revisions.size());
            int end = (int) Math.min(pageable.getOffset() + pageable.getPageSize(), revisions.size());
            return new PageImpl<>(revisions.subList(start, end), pageable, revisions.size());
        });
        when(fdrService.searchFlowsByPaymentIdentifier(
            any(FdrSearchedBy.class),
            anyString(),
            nullable(LocalDate.class),
            nullable(LocalDate.class),
            nullable(String.class),
            any(Pageable.class)
        )).thenAnswer(invocation -> emptyPage(invocation.getArgument(5)));
        when(fdrService.searchReportedPayments(
            any(FdrSearchedBy.class),
            anyString(),
            nullable(LocalDate.class),
            nullable(LocalDate.class),
            nullable(String.class),
            any(Pageable.class)
        )).thenAnswer(invocation -> {
            String value = invocation.getArgument(1);
            FdrSearchedBy searchedBy = invocation.getArgument(0);
            List<ReportedPaymentRowDTO> payments = List.of(
                paymentRow(5L, searchedBy == FdrSearchedBy.IUV ? value : "IUV-MOCK-001"),
                paymentRow(8L, searchedBy == FdrSearchedBy.IUV ? value : "IUV-MOCK-001")
            );
            return new PageImpl<>(payments, invocation.getArgument(5), payments.size());
        });
        when(fdrService.listFlowRevisions(anyString())).thenAnswer(invocation ->
            FlowRevisionNavigationDTO.builder()
                .flowId(invocation.getArgument(0))
                .totalFlowRevisions(2)
                .revisions(List.of(
                    new FlowRevisionNavigationItemDTO(
                        UUID.fromString("9b70cfa7-299b-42da-b5c8-000000000001"),
                        1,
                        LocalDateTime.of(2026, 11, 15, 10, 0)
                    ),
                    new FlowRevisionNavigationItemDTO(
                        UUID.fromString("9b70cfa7-299b-42da-b5c8-000000000002"),
                        2,
                        LocalDateTime.of(2026, 11, 16, 10, 0)
                    )
                ))
                .build()
        );
        when(fdrService.getRevision(any(UUID.class))).thenReturn(
            FlowRevisionDetailDTO.from(
                flowSummary(1, LocalDate.of(2026, 11, 15)),
                "Mock response FDR",
                "2026-11-15,2026-11-16"
            )
        );
        when(fdrService.createReingestion(any())).thenAnswer(invocation ->
            reingestionBatch(3L, invocation.getArgument(0))
        );
        when(fdrService.listReingestions(nullable(FdrAsyncStatus.class), any(Pageable.class))).thenAnswer(invocation -> {
            Pageable pageable = invocation.getArgument(1);
            return new PageImpl<>(List.of(reingestionBatch(3L, List.of(LocalDate.of(2026, 11, 15)))), pageable, 1);
        });
        when(fdrService.getReingestion(any(Long.class))).thenAnswer(invocation ->
            reingestionBatch(invocation.getArgument(0), List.of(LocalDate.of(2026, 11, 15)))
        );
        doAnswer(invocation -> {
            OutputStream outputStream = invocation.getArgument(1);
            outputStream.write("\"recordId\",\"revisionId\"\r\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return null;
        }).when(fdrService).exportRevisionCsv(any(UUID.class), any(OutputStream.class));
        doAnswer(invocation -> {
            OutputStream outputStream = invocation.getArgument(1);
            outputStream.write("xlsx".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return null;
        }).when(fdrService).exportRevisionExcel(any(UUID.class), any(OutputStream.class));
        when(fdrService.searchPayments(
            any(UUID.class),
            nullable(String.class),
            nullable(String.class),
            nullable(BigDecimal.class),
            isNull(),
            any(Pageable.class)
        )).thenAnswer(invocation -> {
            Pageable pageable = invocation.getArgument(5);
            return new PageImpl<>(
                List.of(paymentRow(8L, "IUV-MOCK-001")),
                pageable,
                1
            );
        });
        when(fdrService.listIngestionDays(
            nullable(LocalDate.class),
            nullable(LocalDate.class),
            nullable(String.class),
            any(Pageable.class)
        )).thenAnswer(invocation -> {
            Pageable pageable = invocation.getArgument(3);
            return new PageImpl<>(List.of(ingestionDay(LocalDate.of(2026, 11, 15))), pageable, 1);
        });
        when(fdrService.getIngestionDay(any(LocalDate.class))).thenAnswer(invocation ->
            ingestionDay(invocation.getArgument(0))
        );
        when(fdrService.searchIngestionEvents(
            nullable(LocalDate.class),
            nullable(String.class),
            nullable(FdrEventLevel.class),
            nullable(String.class),
            any(Pageable.class)
        )).thenAnswer(invocation -> {
            Pageable pageable = invocation.getArgument(4);
            return new PageImpl<>(List.of(ingestionEvent()), pageable, 1);
        });
        mockMvc = MockMvcBuilders.standaloneSetup(
            new FdrSearchAdminJwtTokenResource(fdrService),
            new FdrSearchAdminSubKeyResource(fdrService)
        )
            .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
            .build();
    }

    private <T> Page<T> emptyPage(Pageable pageable) {
        return new PageImpl<>(List.of(), pageable, 0);
    }

    private ReportedPaymentRowDTO paymentRow(Long recordId, String iuv) {
        return ReportedPaymentRowDTO.builder()
            .recordId(recordId)
            .revisionId(UUID.fromString("9b70cfa7-299b-42da-b5c8-000000000001"))
            .flowId("MOCK-FLOW-001")
            .iuv(iuv)
            .iur("IUR-MOCK-001")
            .amount(new BigDecimal("12.50"))
            .outcomeCode(0)
            .paymentOutcomeDate(LocalDateTime.of(2026, 11, 15, 10, 35))
            .dateInserted(LocalDate.of(2026, 11, 15))
            .creditorInstitutionId("80000000001")
            .build();
    }

    private ReingestionBatchDTO reingestionBatch(Long requestId, List<LocalDate> businessDays) {
        Instant updatedAt = Instant.parse("2026-11-15T10:05:00Z");
        List<ReingestionDayItemDTO> items = businessDays.stream()
            .map(businessDay ->
                ReingestionDayItemDTO.builder()
                    .businessDay(businessDay)
                    .status(FdrAsyncStatus.PENDING)
                    .datasets(List.of(
                        datasetStatus(FdrDataset.FLUSSI_RENDICONTAZIONE),
                        datasetStatus(FdrDataset.IUV_RENDICONTATI)
                    ))
                    .build()
            )
            .toList();
        return ReingestionBatchDTO.builder()
            .requestId(requestId)
            .workflow(FdrWorkflow.REINGESTION)
            .status(FdrAsyncStatus.PENDING)
            .createdAt(updatedAt)
            .updatedAt(updatedAt)
            .items(items)
            .build();
    }

    private IngestionDayStatusDTO ingestionDay(LocalDate businessDay) {
        Instant timestamp = Instant.parse("2026-11-15T10:05:00Z");
        return IngestionDayStatusDTO.builder()
            .businessDay(businessDay)
            .status(FdrAsyncStatus.COMPLETED)
            .startedAt(timestamp.minusSeconds(300))
            .completedAt(timestamp)
            .updatedAt(timestamp)
            .datasets(List.of(
                datasetStatus(FdrDataset.FLUSSI_RENDICONTAZIONE),
                datasetStatus(FdrDataset.IUV_RENDICONTATI)
            ))
            .build();
    }

    private IngestionDatasetStatusDTO datasetStatus(FdrDataset dataset) {
        return IngestionDatasetStatusDTO.builder()
            .dataset(dataset)
            .status(FdrReingestionDayStatus.COMPLETED)
            .attemptCount(1)
            .rowsSource(1L)
            .rowsProcessed(1L)
            .rowsFailed(0L)
            .build();
    }

    private IngestionEventDTO ingestionEvent() {
        return IngestionEventDTO.builder()
            .eventId(1L)
            .batchId(3L)
            .statusId(1L)
            .businessDay(LocalDate.of(2026, 11, 15))
            .dataset(FdrDataset.FLUSSI_RENDICONTAZIONE)
            .blobName("fdr/20261115/mock-fdr.csv.gz")
            .csvEntry("mock-fdr.csv")
            .rowNumber(1L)
            .eventCode("INGESTION_COMPLETED")
            .eventType("INGESTION")
            .severity(FdrEventLevel.INFO)
            .message("Ingestion completed")
            .correlationId("mock-correlation-id")
            .eventTimestamp(Instant.parse("2026-11-15T10:05:00Z"))
            .build();
    }

    private FlowRevisionSummaryDTO flowSummary(int revisionNumber, LocalDate businessDay) {
        return FlowRevisionSummaryDTO.builder()
            .revisionId(UUID.fromString(
                revisionNumber == 1
                    ? "9b70cfa7-299b-42da-b5c8-000000000001"
                    : "9b70cfa7-299b-42da-b5c8-000000000002"
            ))
            .flowId("FLOW-42")
            .insertedTimestamp(businessDay.atTime(12, 30))
            .flowDateTime(businessDay.atTime(9, 0))
            .settlementDate(businessDay.atStartOfDay())
            .pspCode("MOCK-PSP-001")
            .pspDescription("Mock PSP")
            .pspIntermediaryCode("MOCK-INTERMEDIARY-001")
            .pspIntermediaryDescription("Mock intermediary")
            .paidAmount(new BigDecimal("12.50"))
            .creditorInstitutionId("80000000001")
            .dateInserted(businessDay)
            .paymentsCount(1)
            .revisionNumber(revisionNumber)
            .totalFlowRevisions(2)
            .build();
    }

    @Test
    void delegatesFlowSearchFromBothResourcesToFdrServiceImpl() throws Exception {
        mockMvc.perform(get("/api/fdr/flows").param("flowId", "FLOW-42"))
            .andExpect(status().isOk());
        mockMvc.perform(get("/sub/api/fdr/flows").param("flowId", "FLOW-42"))
            .andExpect(status().isOk());

        verify(fdrService, times(2)).searchFlows(
            eq("FLOW-42"),
            isNull(),
            isNull(),
            isNull(),
            any(Pageable.class)
        );
    }

    @Test
    void delegatesPaymentIdentifierFlowSearchFromBothResources() throws Exception {
        mockMvc.perform(get("/api/fdr/flows").param("iuv", "IUV-42"))
            .andExpect(status().isOk());
        mockMvc.perform(get("/sub/api/fdr/flows").param("iur", "IUR-42"))
            .andExpect(status().isOk());

        verify(fdrService).searchFlowsByPaymentIdentifier(
            eq(FdrSearchedBy.IUV),
            eq("IUV-42"),
            isNull(),
            isNull(),
            isNull(),
            any(Pageable.class)
        );
        verify(fdrService).searchFlowsByPaymentIdentifier(
            eq(FdrSearchedBy.IUR),
            eq("IUR-42"),
            isNull(),
            isNull(),
            isNull(),
            any(Pageable.class)
        );
    }

    @Test
    void requiresExactlyOneFlowSearchIdentifier() throws Exception {
        mockMvc.perform(get("/api/fdr/flows")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/sub/api/fdr/flows").param("flowId", "FLOW-42").param("iuv", "IUV-42"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void delegatesRevisionLookupFromBothResourcesToFdrServiceImpl() throws Exception {
        UUID revisionId = UUID.fromString("9b70cfa7-299b-42da-b5c8-000000000001");
        mockMvc.perform(get("/api/fdr/flow-revisions/" + revisionId))
            .andExpect(status().isOk());
        mockMvc.perform(get("/sub/api/fdr/flow-revisions/" + revisionId))
            .andExpect(status().isOk());

        verify(fdrService, times(2)).getRevision(revisionId);
    }

    @Test
    void delegatesPaymentSearchFromBothResourcesToFdrServiceImpl() throws Exception {
        UUID revisionId = UUID.fromString("9b70cfa7-299b-42da-b5c8-000000000001");
        mockMvc.perform(get("/api/fdr/flow-revisions/" + revisionId + "/payments"))
            .andExpect(status().isOk());
        mockMvc.perform(get("/sub/api/fdr/flow-revisions/" + revisionId + "/payments"))
            .andExpect(status().isOk());

        verify(fdrService, times(2)).searchPayments(
            eq(revisionId),
            isNull(),
            isNull(),
            isNull(),
            isNull(),
            any(Pageable.class)
        );
    }

    @Test
    void delegatesGlobalPaymentSearchFromBothResourcesToFdrServiceImpl() throws Exception {
        mockMvc.perform(get("/api/fdr/payments").param("iuv", "IUV-42"))
            .andExpect(status().isOk());
        mockMvc.perform(get("/sub/api/fdr/payments").param("iur", "IUR-42"))
            .andExpect(status().isOk());

        verify(fdrService).searchReportedPayments(
            eq(FdrSearchedBy.IUV),
            eq("IUV-42"),
            isNull(),
            isNull(),
            isNull(),
            any(Pageable.class)
        );
        verify(fdrService).searchReportedPayments(
            eq(FdrSearchedBy.IUR),
            eq("IUR-42"),
            isNull(),
            isNull(),
            isNull(),
            any(Pageable.class)
        );
    }

    @Test
    void rejectsMissingOrConflictingPaymentIdentifiers() throws Exception {
        mockMvc.perform(get("/api/fdr/payments")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/sub/api/fdr/payments").param("iuv", "IUV-42").param("iur", "IUR-42"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void delegatesRevisionNavigationFromBothResources() throws Exception {
        mockMvc.perform(get("/api/fdr/flows/FLOW-42/revisions"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.flowId").value("FLOW-42"))
            .andExpect(jsonPath("$.totalFlowRevisions").value(2));
        mockMvc.perform(get("/sub/api/fdr/flows/FLOW-42/revisions"))
            .andExpect(status().isOk());
        verify(fdrService, times(2)).listFlowRevisions("FLOW-42");
    }

    @Test
    void servesContractShapedSearchResponsesOnBothAuthenticationPaths() throws Exception {
        mockMvc.perform(get("/api/fdr/flows").param("flowId", "FLOW-42"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].flowId").value("FLOW-42"))
            .andExpect(jsonPath("$[0].revisionNumber").value(2))
            .andExpect(jsonPath("$[0].totalFlowRevisions").value(2))
            .andExpect(jsonPath("$[0].dateInserted").value("2026-11-16"))
            .andExpect(jsonPath("$[0].insertedTimestamp").value("2026-11-16T12:30:00"))
            .andExpect(jsonPath("$[0].sourceUniqueId").doesNotExist())
            .andExpect(jsonPath("$[0].revisionOrdinal").doesNotExist())
            .andExpect(jsonPath("$[0].isLatestRevision").doesNotExist())
            .andExpect(header().string("X-Total-Count", "2"));

        mockMvc.perform(get("/api/fdr/flow-revisions/9b70cfa7-299b-42da-b5c8-000000000001"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.allDates").value("2026-11-15,2026-11-16"))
            .andExpect(jsonPath("$.availableFilters").doesNotExist());

        mockMvc.perform(get("/api/fdr/flow-revisions/9b70cfa7-299b-42da-b5c8-000000000001/payments"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].recordId").value(8))
            .andExpect(jsonPath("$[0].outcomeCode").value(0))
            .andExpect(jsonPath("$[0].paymentOutcomeDate").value("2026-11-15T10:35:00"))
            .andExpect(jsonPath("$[0].singlePaymentOutcomeTimestamp").doesNotExist())
            .andExpect(header().string("X-Total-Count", "1"));

        mockMvc.perform(
            get("/api/fdr/flows")
                .param("flowId", "FLOW-42")
                .param("page", "1")
                .param("size", "1")
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].revisionNumber").value(1))
            .andExpect(header().string("X-Total-Count", "2"));

        mockMvc.perform(
            get("/api/fdr/flows")
                .param("flowId", "FLOW-42")
                .param("size", "1")
                .param("sort", "insertedTimestamp,asc")
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].revisionNumber").value(1));

        mockMvc.perform(get("/sub/api/fdr/payments").param("iuv", "IUV-42"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].iuv").value("IUV-42"))
            .andExpect(jsonPath("$[0].flowId").value("MOCK-FLOW-001"))
            .andExpect(jsonPath("$[0].revisionId").exists())
            .andExpect(header().string("X-Total-Count", "2"));
    }

    @Test
    void acceptsReingestionAndReturnsAcceptedBatch() throws Exception {
        mockMvc.perform(
            post("/api/admin/fdr/reingestions")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"businessDays\":[\"2026-11-15\"]}")
        )
            .andExpect(status().isAccepted())
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andExpect(jsonPath("$.workflow").value("REINGESTION"))
            .andExpect(jsonPath("$.updatedAt").exists())
            .andExpect(jsonPath("$.reason").doesNotExist())
            .andExpect(jsonPath("$.items[0].businessDay").value("2026-11-15"))
            .andExpect(jsonPath("$.items[0].sequence").doesNotExist())
            .andExpect(jsonPath("$.items[0].datasets.length()").value(2));
        verify(fdrService).createReingestion(List.of(LocalDate.of(2026, 11, 15)));
    }

    @Test
    void exposesSearchAndIngestionOperationsOnSubscriptionKeyResource() {
        var subKeyOperations = Arrays.stream(FdrSearchAdminSubKeyResource.class.getDeclaredMethods())
            .filter(method -> Modifier.isPublic(method.getModifiers()))
            .map(java.lang.reflect.Method::getName)
            .collect(Collectors.toSet());

        assertThat(subKeyOperations).containsExactlyInAnyOrder(
            "searchFlows",
            "listFlowRevisions",
            "getRevision",
            "searchPayments",
            "searchReportedPayments",
            "listIngestionDays",
            "getIngestionDay",
            "requestReingestion",
            "listReingestions",
            "getReingestion",
            "searchIngestionEvents",
            "exportRevisionCsv",
            "exportRevisionExcel"
        );
    }

    @Test
    void servesAdministrativeOperationsWithJwtContractShapes() throws Exception {
        mockMvc.perform(
            post("/api/admin/fdr/reingestions")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"businessDays\":[\"2026-11-15\"]}")
        )
            .andExpect(status().isAccepted())
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andExpect(jsonPath("$.workflow").value("REINGESTION"));
        verify(fdrService).createReingestion(List.of(LocalDate.of(2026, 11, 15)));

        mockMvc.perform(get("/api/admin/fdr/reingestions").param("size", "10"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].requestId").exists())
            .andExpect(header().exists("X-Total-Count"));
        verify(fdrService).listReingestions(isNull(), any(Pageable.class));

        mockMvc.perform(get("/api/fdr/ingestion-days").param("size", "10"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].businessDay").value("2026-11-15"))
            .andExpect(jsonPath("$[0].datasets.length()").value(2));

        mockMvc.perform(get("/api/fdr/ingestion-days/2026-11-15"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.businessDay").value("2026-11-15"));

        mockMvc.perform(get("/api/admin/fdr/ingestion-events").param("size", "10"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].eventCode").value("INGESTION_COMPLETED"))
            .andExpect(jsonPath("$[0].stagingErrorId").doesNotExist())
            .andExpect(jsonPath("$[0].stagingErrorCreatedAt").doesNotExist())
            .andExpect(jsonPath("$[0].severity").value("INFO"))
            .andExpect(jsonPath("$[0].eventTimestamp").value("2026-11-15T10:05:00Z"));
        verify(
            fdrService
        ).searchIngestionEvents(isNull(), isNull(), isNull(), isNull(), any(Pageable.class));

        mockMvc.perform(get("/api/admin/fdr/reingestions/3"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.requestId").value(3));
        verify(fdrService).getReingestion(3L);
    }

    @Test
    void delegatesIngestionDayListingFromBothResourcesToFdrServiceImpl() throws Exception {
        mockMvc.perform(get("/api/fdr/ingestion-days").param("size", "10"))
            .andExpect(status().isOk());
        mockMvc.perform(get("/sub/api/fdr/ingestion-days").param("size", "10"))
            .andExpect(status().isOk());

        verify(fdrService, times(2)).listIngestionDays(
            isNull(),
            isNull(),
            isNull(),
            any(Pageable.class)
        );
    }

    @Test
    void delegatesIngestionDayLookupFromBothResourcesToFdrServiceImpl() throws Exception {
        LocalDate businessDay = LocalDate.of(2026, 11, 15);
        mockMvc.perform(get("/api/fdr/ingestion-days/" + businessDay))
            .andExpect(status().isOk());
        mockMvc.perform(get("/sub/api/fdr/ingestion-days/" + businessDay))
            .andExpect(status().isOk());

        verify(fdrService, times(2)).getIngestionDay(businessDay);
    }

    @Test
    void servesIngestionDayOperationsOnSubscriptionKeyResource() throws Exception {
        mockMvc.perform(get("/sub/api/fdr/ingestion-days").param("size", "10"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].businessDay").value("2026-11-15"))
            .andExpect(jsonPath("$[0].datasets.length()").value(2))
            .andExpect(header().exists("X-Total-Count"));

        mockMvc.perform(get("/sub/api/fdr/ingestion-days/2026-11-15"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.businessDay").value("2026-11-15"));
    }

    @Test
    void servesReingestionAndIngestionEventOperationsOnSubscriptionKeyResource() throws Exception {
        mockMvc.perform(
            post("/sub/api/admin/fdr/reingestions")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"businessDays\":[\"2026-11-15\"]}")
        )
            .andExpect(status().isAccepted())
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andExpect(jsonPath("$.workflow").value("REINGESTION"))
            .andExpect(jsonPath("$.items[0].businessDay").value("2026-11-15"));
        verify(fdrService).createReingestion(List.of(LocalDate.of(2026, 11, 15)));

        mockMvc.perform(get("/sub/api/admin/fdr/reingestions").param("status", "PENDING").param("size", "10"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].requestId").exists())
            .andExpect(header().exists("X-Total-Count"));
        verify(fdrService).listReingestions(eq(FdrAsyncStatus.PENDING), any(Pageable.class));

        mockMvc.perform(get("/sub/api/admin/fdr/reingestions/3"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.requestId").value(3));
        verify(fdrService).getReingestion(3L);

        mockMvc.perform(get("/sub/api/admin/fdr/ingestion-events").param("size", "10"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].eventCode").value("INGESTION_COMPLETED"))
            .andExpect(jsonPath("$[0].stagingErrorId").doesNotExist())
            .andExpect(jsonPath("$[0].stagingErrorCreatedAt").doesNotExist())
            .andExpect(jsonPath("$[0].severity").value("INFO"));
        verify(
            fdrService
        ).searchIngestionEvents(isNull(), isNull(), isNull(), isNull(), any(Pageable.class));
    }

    @Test
    void streamsRevisionCsvOnJwtAndSubscriptionKeyPaths() throws Exception {
        var result = mockMvc.perform(
            get("/api/fdr/flow-revisions/9b70cfa7-299b-42da-b5c8-000000000001/export/csv")
        ).andExpect(status().isOk()).andReturn();

        mockMvc.perform(asyncDispatch(result))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith("text/csv"))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("\"recordId\",\"revisionId\"")));

        var subKeyResult = mockMvc.perform(
            get("/sub/api/fdr/flow-revisions/9b70cfa7-299b-42da-b5c8-000000000001/export/csv")
        ).andExpect(status().isOk()).andReturn();

        mockMvc.perform(asyncDispatch(subKeyResult))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith("text/csv"))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("\"recordId\",\"revisionId\"")));
    }

    @Test
    void streamsRevisionExcelOnJwtAndSubscriptionKeyPaths() throws Exception {
        var result = mockMvc.perform(
            get("/api/fdr/flow-revisions/9b70cfa7-299b-42da-b5c8-000000000001/export/excel")
        ).andExpect(status().isOk()).andReturn();

        mockMvc.perform(asyncDispatch(result))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
            .andExpect(content().bytes("xlsx".getBytes(java.nio.charset.StandardCharsets.UTF_8)));

        var subKeyResult = mockMvc.perform(
            get("/sub/api/fdr/flow-revisions/9b70cfa7-299b-42da-b5c8-000000000001/export/excel")
        ).andExpect(status().isOk()).andReturn();

        mockMvc.perform(asyncDispatch(subKeyResult))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
            .andExpect(content().bytes("xlsx".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    @Test
    void protectsEveryJwtEndpointWithAnApiSpecificAuthority() throws NoSuchMethodException {
        assertAuthority(
            "searchFlows",
            String.class,
            String.class,
            String.class,
            String.class,
            LocalDate.class,
            LocalDate.class,
            Pageable.class
        );
        assertAuthority("listFlowRevisions", String.class);
        assertAuthority("getRevision", java.util.UUID.class);
        assertAuthority("searchPayments", java.util.UUID.class, Pageable.class);
        assertAuthority("searchReportedPayments", String.class, String.class, String.class, LocalDate.class, LocalDate.class, Pageable.class);
        assertAuthority("exportRevisionCsv", java.util.UUID.class);
        assertAuthority("exportRevisionExcel", java.util.UUID.class);
        assertAuthority("requestReingestion", com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.ReingestionRequestDTO.class);
        assertAuthority("listReingestions", FdrAsyncStatus.class, Pageable.class);
        assertAuthority("getReingestion", Long.class);
        assertAuthority("listIngestionDays", LocalDate.class, LocalDate.class, String.class, Pageable.class);
        assertAuthority("getIngestionDay", LocalDate.class);
        assertAuthority("searchIngestionEvents", LocalDate.class, String.class, FdrEventLevel.class, String.class, Pageable.class);
    }

    @Test
    void subscriptionKeyEndpointsDoNotUsePreAuthorize() throws NoSuchMethodException {
        Class<?> resource = FdrSearchAdminSubKeyResource.class;
        assertThat(resource.getDeclaredMethods()).allSatisfy(method -> assertThat(method.isAnnotationPresent(PreAuthorize.class)).isFalse());
    }

    private void assertAuthority(String methodName, Class<?>... parameterTypes) throws NoSuchMethodException {
        PreAuthorize annotation = FdrSearchAdminJwtTokenResource.class.getDeclaredMethod(methodName, parameterTypes).getAnnotation(PreAuthorize.class);
        assertThat(annotation).isNotNull();
        assertThat(annotation.value()).contains("GTW.FDR_");
        assertThat(annotation.value()).doesNotContain(AuthoritiesConstants.SERT_SEARCH);
    }
}
