package com.nexigroup.pagopa.cruscotto.sert.service.fdr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nexigroup.pagopa.cruscotto.sert.service.FdrService;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrSearchedBy;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FlowRevisionSummaryDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.OccurrenceResultDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.ReingestionBatchDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.ReportedPaymentRowDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.impl.FdrServiceMockImpl;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.server.ResponseStatusException;

class FdrServiceTest {

    private final FdrService service = new FdrServiceMockImpl();

    @Test
    void returnsFlowRevisionPageWithContractMetadata() {
        Page<FlowRevisionSummaryDTO> response = service.searchFlows("FLOW-42", null, null, null, PageRequest.of(0, 1));

        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getNumber()).isZero();
        assertThat(response.getSize()).isEqualTo(1);
        assertThat(response.getTotalElements()).isEqualTo(2);
        assertThat(response.getTotalPages()).isEqualTo(2);
        assertThat(response.getContent().get(0).getFlowId()).isEqualTo("FLOW-42");
        assertThat(response.getContent().get(0).getRevisionId()).isNotNull();
    }

    @Test
    void filtersOccurrenceMockByBusinessDay() {
        Page<OccurrenceResultDTO> response = service.searchOccurrences(
            FdrSearchedBy.IUV,
            "IUV-42",
            LocalDate.of(2026, 11, 15),
            LocalDate.of(2026, 11, 15),
            PageRequest.of(0, 50)
        );

        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getContent().get(0).getFlow().getDateInserted()).isEqualTo(LocalDate.of(2026, 11, 15));
    }

    @Test
    void returnsEveryMatchingRevisionForSingleIdentifierSearch() {
        Page<OccurrenceResultDTO> response = service.searchOccurrences(
            FdrSearchedBy.IUV,
            "IUV-42",
            null,
            null,
            PageRequest.of(0, 50)
        );
        assertThat(response.getContent()).hasSize(2);
        assertThat(response.getContent().get(0).getFlow().isLatestRevision()).isTrue();
        assertThat(response.getContent().get(1).getFlow().isLatestRevision()).isFalse();
    }

    @Test
    void searchesPaymentsAsAPageOfRows() {
        Page<ReportedPaymentRowDTO> response = service.searchPayments(
            java.util.UUID.fromString("9b70cfa7-299b-42da-b5c8-000000000001"),
            null,
            null,
            null,
            null,
            PageRequest.of(0, 50)
        );

        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getContent().get(0).getRecordId()).isEqualTo(8L);
    }

    @Test
    void exportsRevisionCsv() throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        service.exportRevisionCsv(java.util.UUID.fromString("9b70cfa7-299b-42da-b5c8-000000000001"), output);
        String csv = output.toString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(csv).contains("\"recordId\",\"revisionId\"").contains("\"12.50\"").contains("\"dateInserted\"");
    }

    @Test
    void createsIdempotentInMemoryReingestionMocks() {
        List<LocalDate> businessDays = List.of(LocalDate.of(2026, 11, 16), LocalDate.of(2026, 11, 15));
        ReingestionBatchDTO first = service.createReingestion("mock-key-001", businessDays, "Mock request");
        ReingestionBatchDTO repeated = service.createReingestion("mock-key-001", businessDays, "Mock request");

        assertThat(first.getRequestId()).isEqualTo(repeated.getRequestId());
        assertThat(first.getStatus()).isEqualTo(com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrAsyncStatus.PENDING);
        assertThat(first.getItems().get(0).getDatasets()).hasSize(2);
        List<LocalDate> sortedDates = first.getItems().stream().map(item -> item.getBusinessDay()).toList();
        assertThat(sortedDates).isEqualTo(List.of(LocalDate.of(2026, 11, 15), LocalDate.of(2026, 11, 16)));
        assertThatThrownBy(() -> service.createReingestion("mock-key-001", businessDays, "Different request"))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(error -> assertThat(((ResponseStatusException) error).getStatusCode().value()).isEqualTo(409));
    }
}
