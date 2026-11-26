package com.nexigroup.pagopa.cruscotto.sert.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.nexigroup.pagopa.cruscotto.sert.domain.FdrFlussiRendicontazione;
import com.nexigroup.pagopa.cruscotto.sert.repository.online.FdrFlussiRendicontazioneRepository;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FlowRevisionSummaryDTO;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Sort;

class FdrServiceImplTest {

    private final FdrFlussiRendicontazioneRepository repository =
        Mockito.mock(FdrFlussiRendicontazioneRepository.class);
    private final FdrServiceImpl service = new FdrServiceImpl(repository);

    @Test
    void searchFlowsMapsUniqueIdAndRevisionMetadata() {
        FdrFlussiRendicontazione first = revision(
            1L,
            "FLOW-42",
            "9b70cfa7-299b-42da-b5c8-000000000001",
            LocalDate.of(2026, 11, 15),
            LocalDateTime.of(2026, 11, 15, 10, 0)
        );
        FdrFlussiRendicontazione second = revision(
            2L,
            "FLOW-42",
            "9b70cfa7-299b-42da-b5c8-000000000002",
            LocalDate.of(2026, 11, 16),
            LocalDateTime.of(2026, 11, 16, 10, 0)
        );

        PageRequest pageable = PageRequest.of(0, 50, Sort.by(Sort.Order.desc("insertedTimestamp")));
        when(repository.searchFlows("FLOW-42", null, null, null, pageable))
            .thenReturn(new PageImpl<>(List.of(second, first), pageable, 2));

        Page<FlowRevisionSummaryDTO> result =
            service.searchFlows("FLOW-42", null, null, null, pageable);

        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getContent().get(0).getRevisionId())
            .isEqualTo(java.util.UUID.fromString("9b70cfa7-299b-42da-b5c8-000000000002"));
        assertThat(result.getContent().get(0).getRevisionNumber()).isNull();
        assertThat(result.getContent().get(0).getTotalFlowRevisions()).isEqualTo(2);
    }

    @Test
    void searchFlowsAllowsOptionalFlowIdAndDoesNotRejectDateRange() {
        PageRequest pageable = PageRequest.of(
            0,
            50,
            Sort.by(Sort.Order.desc("insertedTimestamp"), Sort.Order.desc("id"))
        );
        LocalDate from = LocalDate.of(2026, 11, 20);
        LocalDate to = LocalDate.of(2026, 11, 10);
        when(repository.searchFlows(null, from, to, null, pageable))
            .thenReturn(Page.empty(pageable));

        Page<FlowRevisionSummaryDTO> result = service.searchFlows(null, from, to, null, pageable);

        assertThat(result).isEmpty();
    }

    private FdrFlussiRendicontazione revision(
        Long id,
        String flowId,
        String uniqueId,
        LocalDate dateInserted,
        LocalDateTime insertedTimestamp
    ) {
        return FdrFlussiRendicontazione.builder()
            .id(id)
            .idFlusso(flowId)
            .uniqueId(uniqueId)
            .dateInserted(dateInserted)
            .insertedTimestamp(insertedTimestamp)
            .dataOraFlusso(insertedTimestamp)
            .dataRegolamento(insertedTimestamp)
            .idDominio("80000000001")
            .psp("PSP-1")
            .intPsp("INTERMEDIARY-1")
            .numPagamenti(3)
            .sommaVersata(new BigDecimal("12.50"))
            .build();
    }
}
