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
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrEventLevel;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrSearchedBy;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FlowRevisionDetailDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FlowRevisionSummaryDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.impl.FdrServiceImpl;
import com.nexigroup.pagopa.cruscotto.sert.service.impl.FdrServiceMockImpl;
import com.nexigroup.pagopa.cruscotto.sert.web.rest.sertSearch.sertResourceJwtToken.FdrSearchAdminJwtTokenResource;
import java.time.LocalDate;
import java.util.ArrayList;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import com.nexigroup.pagopa.cruscotto.sert.web.rest.sertSearch.sertResourceSubKey.FdrSearchAdminSubKeyResource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.io.OutputStream;
import java.io.UncheckedIOException;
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
        FdrServiceMockImpl mockService = new FdrServiceMockImpl();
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
        when(fdrService.getRevision(any(UUID.class))).thenReturn(
            FlowRevisionDetailDTO.from(
                flowSummary(1, LocalDate.of(2026, 11, 15)),
                "Mock response FDR",
                "2026-11-15,2026-11-16"
            )
        );
        when(fdrService.createReingestion(any())).thenAnswer(invocation ->
            mockService.createReingestion(invocation.getArgument(0))
        );
        when(fdrService.listReingestions(nullable(FdrAsyncStatus.class), any(Pageable.class))).thenAnswer(invocation ->
            mockService.listReingestions(invocation.getArgument(0), invocation.getArgument(1))
        );
        when(fdrService.getReingestion(any(Long.class))).thenAnswer(invocation ->
            mockService.getReingestion(invocation.getArgument(0))
        );
        doAnswer(invocation -> {
            try {
                mockService.exportRevisionCsv(invocation.getArgument(0), invocation.getArgument(1));
            } catch (java.io.IOException exception) {
                throw new UncheckedIOException(exception);
            }
            return null;
        }).when(fdrService).exportRevisionCsv(any(UUID.class), any(OutputStream.class));
        when(fdrService.searchPayments(
            any(UUID.class),
            nullable(String.class),
            nullable(String.class),
            nullable(BigDecimal.class),
            isNull(),
            any(Pageable.class)
        )).thenAnswer(invocation ->
            mockService.searchPayments(
                invocation.getArgument(0),
                invocation.getArgument(1),
                invocation.getArgument(2),
                invocation.getArgument(3),
                invocation.getArgument(4),
                invocation.getArgument(5)
            )
        );
        when(fdrService.searchOccurrences(
            any(FdrSearchedBy.class),
            anyString(),
            nullable(LocalDate.class),
            nullable(LocalDate.class),
            any(Pageable.class)
        )).thenAnswer(invocation ->
            mockService.searchOccurrences(
                invocation.getArgument(0),
                invocation.getArgument(1),
                invocation.getArgument(2),
                invocation.getArgument(3),
                invocation.getArgument(4)
            )
        );
        when(fdrService.listIngestionDays(
            nullable(LocalDate.class),
            nullable(LocalDate.class),
            nullable(String.class),
            any(Pageable.class)
        )).thenAnswer(invocation ->
            mockService.listIngestionDays(
                invocation.getArgument(0),
                invocation.getArgument(1),
                invocation.getArgument(2),
                invocation.getArgument(3)
            )
        );
        when(fdrService.getIngestionDay(any(LocalDate.class))).thenAnswer(invocation ->
            mockService.getIngestionDay(invocation.getArgument(0))
        );
        when(fdrService.searchIngestionEvents(
            nullable(LocalDate.class),
            nullable(String.class),
            nullable(FdrEventLevel.class),
            nullable(String.class),
            any(Pageable.class)
        )).thenAnswer(invocation ->
            mockService.searchIngestionEvents(
                invocation.getArgument(0),
                invocation.getArgument(1),
                invocation.getArgument(2),
                invocation.getArgument(3),
                invocation.getArgument(4)
            )
        );
        mockMvc = MockMvcBuilders.standaloneSetup(
            new FdrSearchAdminJwtTokenResource(fdrService, mockService),
            new FdrSearchAdminSubKeyResource(fdrService, mockService)
        )
            .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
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
            .pspId("MOCK-PSP-001")
            .pspIntermediaryId("MOCK-INTERMEDIARY-001")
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
    void delegatesOccurrenceSearchFromBothResourcesToFdrServiceImpl() throws Exception {
        mockMvc.perform(get("/api/fdr/occurrences/by-iuv").param("iuv", "IUV-42"))
            .andExpect(status().isOk());
        mockMvc.perform(get("/sub/api/fdr/occurrences/by-iur").param("iur", "IUR-42"))
            .andExpect(status().isOk());

        verify(fdrService).searchOccurrences(
            eq(FdrSearchedBy.IUV),
            eq("IUV-42"),
            isNull(),
            isNull(),
            any(Pageable.class)
        );
        verify(fdrService).searchOccurrences(
            eq(FdrSearchedBy.IUR),
            eq("IUR-42"),
            isNull(),
            isNull(),
            any(Pageable.class)
        );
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

        mockMvc.perform(get("/sub/api/fdr/occurrences/by-iuv").param("iuv", "IUV-42"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].searchedBy").value("IUV"))
            .andExpect(jsonPath("$[0].searchedValue").value("IUV-42"))
            .andExpect(jsonPath("$[0].flow.revisionNumber").value(2))
            .andExpect(jsonPath("$[0].totalFlowRevisions").value(2))
            .andExpect(jsonPath("$[0].occurrenceId").doesNotExist())
            .andExpect(jsonPath("$[0].revisionNumber").doesNotExist())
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
            "getRevision",
            "searchPayments",
            "searchByIuv",
            "searchByIur",
            "listIngestionDays",
            "getIngestionDay",
            "requestReingestion",
            "listReingestions",
            "getReingestion",
            "searchIngestionEvents",
            "exportRevision"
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

        mockMvc.perform(get("/api/admin/fdr/ingestion-days").param("size", "10"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].businessDay").value("2026-11-15"))
            .andExpect(jsonPath("$[0].datasets.length()").value(2));

        mockMvc.perform(get("/api/admin/fdr/ingestion-days/2026-11-15"))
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
        mockMvc.perform(get("/api/admin/fdr/ingestion-days").param("size", "10"))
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
        mockMvc.perform(get("/api/admin/fdr/ingestion-days/" + businessDay))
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
            get("/api/fdr/flow-revisions/9b70cfa7-299b-42da-b5c8-000000000001/export")
        ).andExpect(status().isOk()).andReturn();

        mockMvc.perform(asyncDispatch(result))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith("text/csv"))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("\"recordId\",\"revisionId\"")));

        var subKeyResult = mockMvc.perform(
            get("/sub/api/fdr/flow-revisions/9b70cfa7-299b-42da-b5c8-000000000001/export")
        ).andExpect(status().isOk()).andReturn();

        mockMvc.perform(asyncDispatch(subKeyResult))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith("text/csv"))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("\"recordId\",\"revisionId\"")));
    }

    @Test
    void protectsEveryJwtEndpointWithAnApiSpecificAuthority() throws NoSuchMethodException {
        assertAuthority("searchFlows", String.class, LocalDate.class, LocalDate.class, Pageable.class);
        assertAuthority("getRevision", java.util.UUID.class);
        assertAuthority(
            "searchPayments",
            java.util.UUID.class,
            String.class,
            String.class,
            BigDecimal.class,
            Pageable.class
        );
        assertAuthority("searchByIuv", String.class, LocalDate.class, LocalDate.class, Pageable.class);
        assertAuthority("searchByIur", String.class, LocalDate.class, LocalDate.class, Pageable.class);
        assertAuthority("exportRevision", java.util.UUID.class);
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
