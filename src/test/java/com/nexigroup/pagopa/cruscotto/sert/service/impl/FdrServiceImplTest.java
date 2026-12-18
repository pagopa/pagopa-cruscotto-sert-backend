package com.nexigroup.pagopa.cruscotto.sert.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.nexigroup.pagopa.cruscotto.sert.domain.AnagIntermediarioPsp;
import com.nexigroup.pagopa.cruscotto.sert.domain.AnagPaEmittente;
import com.nexigroup.pagopa.cruscotto.sert.domain.AnagPsp;
import com.nexigroup.pagopa.cruscotto.sert.domain.FdrFlussiRendicontazione;
import com.nexigroup.pagopa.cruscotto.sert.domain.FdrIngestionBatch;
import com.nexigroup.pagopa.cruscotto.sert.domain.FdrIngestionEvent;
import com.nexigroup.pagopa.cruscotto.sert.domain.FdrIngestionStatus;
import com.nexigroup.pagopa.cruscotto.sert.domain.FdrIuvRendicontati;
import com.nexigroup.pagopa.cruscotto.sert.repository.online.FdrFlussiRendicontazioneRepository;
import com.nexigroup.pagopa.cruscotto.sert.repository.online.FdrIngestionBatchRepository;
import com.nexigroup.pagopa.cruscotto.sert.repository.online.FdrIngestionEventRepository;
import com.nexigroup.pagopa.cruscotto.sert.repository.online.FdrIngestionStatusRepository;
import com.nexigroup.pagopa.cruscotto.sert.repository.online.FdrIuvRendicontatiRepository;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FlowRevisionDetailDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FlowRevisionSummaryDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrSearchedBy;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrAsyncStatus;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrDataset;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrEventLevel;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrReingestionDayStatus;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.IngestionDayStatusDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.IngestionDatasetStatusDTO;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.ReportedPaymentRowDTO;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.StreamSupport;
import java.util.stream.Stream;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

class FdrServiceImplTest {

    private final FdrFlussiRendicontazioneRepository repository =
        Mockito.mock(FdrFlussiRendicontazioneRepository.class);
    private final FdrIngestionStatusRepository ingestionStatusRepository =
        Mockito.mock(FdrIngestionStatusRepository.class);
    private final FdrIngestionBatchRepository ingestionBatchRepository =
        Mockito.mock(FdrIngestionBatchRepository.class);
    private final FdrIngestionEventRepository ingestionEventRepository =
        Mockito.mock(FdrIngestionEventRepository.class);
    private final FdrIuvRendicontatiRepository paymentsRepository =
        Mockito.mock(FdrIuvRendicontatiRepository.class);
    private final FdrServiceImpl service = new FdrServiceImpl(
        repository,
        ingestionStatusRepository,
        ingestionBatchRepository,
        ingestionEventRepository,
        paymentsRepository
    );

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
        when(repository.findRevisionsByFlowIds(Set.of("FLOW-42"))).thenReturn(List.of(first, second));

        Page<FlowRevisionSummaryDTO> result =
            service.searchFlows("FLOW-42", null, null, null, pageable);

        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getContent().get(0).getRevisionId())
            .isEqualTo(java.util.UUID.fromString("9b70cfa7-299b-42da-b5c8-000000000002"));
        assertThat(result.getContent().get(0).getRevisionNumber()).isEqualTo(2);
        assertThat(result.getContent().get(0).getTotalFlowRevisions()).isEqualTo(2);
        assertThat(result.getContent().get(0).getPspCode()).isEqualTo("PSP-1");
        assertThat(result.getContent().get(0).getPspDescription()).isEqualTo("Payment service provider");
        assertThat(result.getContent().get(0).getPspIntermediaryCode()).isEqualTo("INTERMEDIARY-1");
        assertThat(result.getContent().get(0).getPspIntermediaryDescription()).isEqualTo("PSP intermediary");
        assertThat(result.getContent().get(0).getCreditorInstitutionId()).isEqualTo("80000000001");
        assertThat(result.getContent().get(0).getCreditorInstitutionDescription()).isEqualTo("Creditor institution");
    }

    @Test
    void searchFlowsRejectsReversedDateRange() {
        PageRequest pageable = PageRequest.of(
            0,
            50,
            Sort.by(Sort.Order.desc("insertedTimestamp"), Sort.Order.desc("id"))
        );
        LocalDate from = LocalDate.of(2026, 11, 20);
        LocalDate to = LocalDate.of(2026, 11, 10);

        assertThatThrownBy(() -> service.searchFlows(null, from, to, null, pageable))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(exception ->
                assertThat(((ResponseStatusException) exception).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST)
            );
    }

    @Test
    void searchFlowsByPaymentIdentifierMapsFlowRevisionData() {
        FdrFlussiRendicontazione first = revision(
            2L,
            "FLOW-42",
            "9b70cfa7-299b-42da-b5c8-000000000002",
            LocalDate.of(2026, 11, 16),
            LocalDateTime.of(2026, 11, 16, 10, 0)
        );
        LocalDateTime flowDateTime = LocalDateTime.of(2026, 11, 17, 10, 0);
        FdrFlussiRendicontazione second = FdrFlussiRendicontazione.builder()
            .id(3L)
            .idFlusso("FLOW-42")
            .uniqueId("9b70cfa7-299b-42da-b5c8-000000000003")
            .dateInserted(LocalDate.of(2026, 11, 17))
            .insertedTimestamp(flowDateTime.plusHours(1))
            .dataOraFlusso(flowDateTime)
            .dataRegolamento(LocalDateTime.of(2026, 11, 18, 12, 30))
            .paEmittenteId(2)
            .pspId((short) 2)
            .intermediarioPspId((short) 2)
            .anagPaEmittente(anagPa("FLOW-PA"))
            .anagPsp(anagPsp("FLOW-PSP"))
            .anagIntermediarioPsp(anagIntermediario("FLOW-INTERMEDIARY"))
            .numPagamenti(42)
            .sommaVersata(new BigDecimal("900.00"))
            .build();
        FdrIuvRendicontati payment = FdrIuvRendicontati.builder()
            .id(17L)
            .uniqueId(second.getUniqueId())
            .idFlusso(second.getIdFlusso())
            .iuv("IUV-42")
            .importo(new BigDecimal("18.75"))
            .dateInserted(LocalDate.of(2026, 11, 17))
            .insertedTimestamp(LocalDateTime.of(2026, 11, 19, 8, 15))
            .dataOraFlusso(flowDateTime)
            .paEmittenteId(3)
            .pspId((short) 3)
            .intermediarioPspId((short) 3)
            .anagPaEmittente(anagPa("PAYMENT-PA"))
            .anagPsp(anagPsp("PAYMENT-PSP"))
            .anagIntermediarioPsp(anagIntermediario("PAYMENT-INTERMEDIARY"))
            .build();
        PageRequest pageable = PageRequest.of(0, 20);
        when(paymentsRepository.searchFlowsByPaymentIdentifier("IUV-42", null, null, null, "PAYMENT-PA"))
            .thenReturn(List.of(payment));
        when(repository.findPaymentSearchRevisionsByFlowIds(Set.of("FLOW-42")))
            .thenReturn(List.of(first, second));

        Page<FlowRevisionSummaryDTO> result = service.searchFlowsByPaymentIdentifier(
            FdrSearchedBy.IUV,
            "IUV-42",
            null,
            null,
            "PAYMENT-PA",
            pageable
        );

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getRevisionId()).isEqualTo(UUID.fromString(payment.getUniqueId()));
        assertThat(result.getContent().get(0).getFlowId()).isEqualTo(second.getIdFlusso());
        assertThat(result.getContent().get(0).getInsertedTimestamp()).isEqualTo(second.getInsertedTimestamp());
        assertThat(result.getContent().get(0).getFlowDateTime()).isEqualTo(second.getDataOraFlusso());
        assertThat(result.getContent().get(0).getPspCode()).isEqualTo("FLOW-PSP");
        assertThat(result.getContent().get(0).getPspDescription()).isEqualTo("Payment service provider");
        assertThat(result.getContent().get(0).getPspIntermediaryCode()).isEqualTo("FLOW-INTERMEDIARY");
        assertThat(result.getContent().get(0).getCreditorInstitutionId()).isEqualTo("FLOW-PA");
        assertThat(result.getContent().get(0).getCreditorInstitutionDescription()).isEqualTo("Creditor institution");
        assertThat(result.getContent().get(0).getDateInserted()).isEqualTo(second.getDateInserted());
        assertThat(result.getContent().get(0).getRevisionNumber()).isEqualTo(2);
        assertThat(result.getContent().get(0).getTotalFlowRevisions()).isEqualTo(2);
        assertThat(result.getContent().get(0).getSettlementDate()).isEqualTo(second.getDataRegolamento());
        assertThat(result.getContent().get(0).getPaidAmount()).isEqualByComparingTo("900.00");
        assertThat(result.getContent().get(0).getPaymentsCount()).isEqualTo(42);
    }

    @Test
    void searchFlowsByPaymentIdentifierKeepsHighestMatchingRevisionPerFlowThenSortsAndPaginates() {
        FdrFlussiRendicontazione firstRevision = revision(
            1L,
            "FLOW-A",
            "9b70cfa7-299b-42da-b5c8-000000000011",
            LocalDate.of(2026, 11, 15),
            LocalDateTime.of(2026, 11, 15, 10, 0)
        );
        FdrFlussiRendicontazione latestRevision = revision(
            2L,
            "FLOW-A",
            "9b70cfa7-299b-42da-b5c8-000000000012",
            LocalDate.of(2026, 11, 16),
            LocalDateTime.of(2026, 11, 16, 10, 0)
        );
        FdrFlussiRendicontazione latestNonMatchingRevision = revision(
            4L,
            "FLOW-A",
            "9b70cfa7-299b-42da-b5c8-000000000014",
            LocalDate.of(2026, 11, 18),
            LocalDateTime.of(2026, 11, 18, 10, 0)
        );
        FdrFlussiRendicontazione otherFlowRevision = revision(
            3L,
            "FLOW-B",
            "9b70cfa7-299b-42da-b5c8-000000000013",
            LocalDate.of(2026, 11, 17),
            LocalDateTime.of(2026, 11, 17, 10, 0)
        );
        FdrIuvRendicontati matchFirstRevision = paymentMatch(firstRevision);
        FdrIuvRendicontati matchLatestRevision = paymentMatch(latestRevision);
        FdrIuvRendicontati matchOtherFlow = paymentMatch(otherFlowRevision);
        when(paymentsRepository.searchFlowsByPaymentIdentifier("IUV-42", null, null, null, null))
            .thenReturn(List.of(matchFirstRevision, matchLatestRevision, matchOtherFlow));
        when(repository.findPaymentSearchRevisionsByFlowIds(Set.of("FLOW-A", "FLOW-B")))
            .thenReturn(List.of(latestNonMatchingRevision, latestRevision, otherFlowRevision, firstRevision));

        Page<FlowRevisionSummaryDTO> firstPage = service.searchFlowsByPaymentIdentifier(
            FdrSearchedBy.IUV,
            "IUV-42",
            null,
            null,
            null,
            PageRequest.of(0, 1, Sort.by(Sort.Order.desc("flowId")))
        );
        Page<FlowRevisionSummaryDTO> secondPage = service.searchFlowsByPaymentIdentifier(
            FdrSearchedBy.IUV,
            "IUV-42",
            null,
            null,
            null,
            PageRequest.of(1, 1, Sort.by(Sort.Order.desc("flowId")))
        );

        assertThat(firstPage.getTotalElements()).isEqualTo(2);
        assertThat(firstPage.getContent()).extracting(FlowRevisionSummaryDTO::getFlowId).containsExactly("FLOW-B");
        assertThat(secondPage.getContent()).extracting(FlowRevisionSummaryDTO::getFlowId).containsExactly("FLOW-A");
        assertThat(secondPage.getContent().get(0).getRevisionId())
            .isEqualTo(UUID.fromString(latestRevision.getUniqueId()));
        assertThat(secondPage.getContent().get(0).getRevisionNumber()).isEqualTo(2);
        assertThat(secondPage.getContent().get(0).getTotalFlowRevisions()).isEqualTo(3);
    }

    private FdrIuvRendicontati paymentMatch(FdrFlussiRendicontazione revision) {
        return FdrIuvRendicontati.builder()
            .idFlusso(revision.getIdFlusso())
            .uniqueId(revision.getUniqueId())
            .iuv("IUV-42")
            .build();
    }

    @Test
    void listFlowRevisionsPreservesChronologicalOrder() {
        LocalDate firstDay = LocalDate.of(2026, 11, 15);
        LocalDate secondDay = LocalDate.of(2026, 11, 16);
        FdrFlussiRendicontazione first = revision(
            1L,
            "FLOW-42",
            "9b70cfa7-299b-42da-b5c8-000000000001",
            firstDay,
            LocalDateTime.of(2026, 11, 15, 10, 0)
        );
        FdrFlussiRendicontazione second = revision(
            2L,
            "FLOW-42",
            "9b70cfa7-299b-42da-b5c8-000000000002",
            secondDay,
            LocalDateTime.of(2026, 11, 16, 10, 0)
        );
        when(repository.findRevisionsByFlowId("FLOW-42")).thenReturn(List.of(first, second));

        var navigation = service.listFlowRevisions("FLOW-42");

        assertThat(navigation.getTotalFlowRevisions()).isEqualTo(2);
        assertThat(navigation.getRevisions()).extracting("revisionNumber").containsExactly(1, 2);
        assertThat(navigation.getRevisions()).extracting("revisionId")
            .containsExactly(UUID.fromString(first.getUniqueId()), UUID.fromString(second.getUniqueId()));
    }

    @Test
    void getRevisionMapsSourceFields() {
        UUID revisionId = UUID.fromString("9b70cfa7-299b-42da-b5c8-000000000001");
        LocalDate businessDay = LocalDate.of(2026, 11, 15);
        FdrFlussiRendicontazione revision = revision(
            1L,
            "FLOW-42",
            revisionId.toString(),
            businessDay,
            LocalDateTime.of(2026, 11, 15, 10, 0)
        );
        revision.setCausale("Settlement");
        revision.setAllDates("2026-11-15,2026-11-16");

        when(repository.findFirstByUniqueIdOrderByInsertedTimestampAscIdAsc(revisionId.toString())).thenReturn(Optional.of(revision));
        when(repository.countByIdFlusso("FLOW-42")).thenReturn(2L);

        FlowRevisionDetailDTO result = service.getRevision(revisionId);

        assertThat(result.getRevisionId()).isEqualTo(revisionId);
        assertThat(result.getFlowId()).isEqualTo("FLOW-42");
        assertThat(result.getTotalFlowRevisions()).isEqualTo(2);
        assertThat(result.getReason()).isEqualTo("Settlement");
        assertThat(result.getAllDates()).isEqualTo("2026-11-15,2026-11-16");
    }

    @Test
    void getRevisionReturnsNotFoundWhenUniqueIdDoesNotExist() {
        UUID revisionId = UUID.fromString("9b70cfa7-299b-42da-b5c8-000000000001");
        when(repository.findFirstByUniqueIdOrderByInsertedTimestampAscIdAsc(revisionId.toString())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getRevision(revisionId))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(exception ->
                assertThat(((ResponseStatusException) exception).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND)
            );
    }

    @Test
    void searchPaymentsUsesHighestRevisionForMatchingFlowAndUniqueId() {
        UUID revisionId = UUID.fromString("9b70cfa7-299b-42da-b5c8-000000000001");
        LocalDate businessDay = LocalDate.of(2026, 11, 15);
        FdrFlussiRendicontazione revision = revision(
            1L,
            "FLOW-42",
            revisionId.toString(),
            businessDay,
            LocalDateTime.of(2026, 11, 15, 10, 0)
        );
        FdrFlussiRendicontazione secondRevision = revision(
            2L,
            "FLOW-42",
            "9b70cfa7-299b-42da-b5c8-000000000002",
            businessDay,
            LocalDateTime.of(2026, 11, 16, 10, 0)
        );
        FdrFlussiRendicontazione latestDuplicateRevision = revision(
            3L,
            "FLOW-42",
            secondRevision.getUniqueId(),
            businessDay,
            LocalDateTime.of(2026, 11, 17, 10, 0)
        );
        UUID paymentRevisionId = UUID.fromString(secondRevision.getUniqueId());

        BigDecimal amount = new BigDecimal("15.20");
        PageRequest pageable = PageRequest.of(
            0,
            10,
            Sort.by(Sort.Order.desc("amount"), Sort.Order.asc("recordId"))
        );
        FdrIuvRendicontati payment = FdrIuvRendicontati.builder()
            .id(17L)
            .dateInserted(businessDay)
            .iuv("IUV-01")
            .iur("IUR-01")
            .importo(amount)
            .codEsito(0)
            .dataEsitoSingoloPagamento(LocalDateTime.of(2026, 11, 15, 10, 35))
            .idsp(2)
            .idFlusso("FLOW-42")
            .dataOraFlusso(LocalDateTime.of(2026, 11, 15, 9, 0))
            .paEmittenteId(1)
            .pspId((short) 1)
            .intermediarioPspId((short) 1)
            .anagPaEmittente(anagPa("80000000001"))
            .anagPsp(anagPsp("PSP-1"))
            .anagIntermediarioPsp(anagIntermediario("INTERMEDIARY-1"))
            .uniqueId(secondRevision.getUniqueId())
            .insertedTimestamp(LocalDateTime.of(2026, 11, 15, 10, 0))
            .build();
        when(paymentsRepository.searchPayments(
            paymentRevisionId.toString(),
            "IUV-01",
            "IUR-01",
            amount,
            "80000000001"
        )).thenReturn(List.of(payment));
        when(repository.findPaymentSearchRevisionsByFlowIds(Set.of("FLOW-42")))
            .thenReturn(List.of(latestDuplicateRevision, secondRevision, revision));

        Page<ReportedPaymentRowDTO> result = service.searchPayments(
            paymentRevisionId,
            "IUV-01",
            "IUR-01",
            amount,
            "80000000001",
            pageable
        );

        assertThat(result.getContent()).hasSize(1);
        ReportedPaymentRowDTO row = result.getContent().get(0);
        assertThat(row.getRecordId()).isEqualTo(17L);
        assertThat(row.getRevisionId()).isEqualTo(paymentRevisionId);
        assertThat(row.getFlowId()).isEqualTo("FLOW-42");
        assertThat(row.getIuv()).isEqualTo("IUV-01");
        assertThat(row.getIur()).isEqualTo("IUR-01");
        assertThat(row.getAmount()).isEqualByComparingTo(amount);
        assertThat(row.getOutcomeCode()).isZero();
        assertThat(row.getPaymentOutcomeDate()).isEqualTo(LocalDateTime.of(2026, 11, 15, 10, 35));
        assertThat(row.getIdsp()).isEqualTo(2);
        assertThat(row.getPspCode()).isEqualTo("PSP-1");
        assertThat(row.getPspDescription()).isEqualTo("Payment service provider");
        assertThat(row.getPspIntermediaryCode()).isEqualTo("INTERMEDIARY-1");
        assertThat(row.getPspIntermediaryDescription()).isEqualTo("PSP intermediary");
        assertThat(row.getCreditorInstitutionId()).isEqualTo("80000000001");
        assertThat(row.getCreditorInstitutionDescription()).isEqualTo("Creditor institution");
        assertThat(row.getDateInserted()).isEqualTo(businessDay);
        assertThat(row.getRevisionNumber()).isEqualTo(3);
        assertThat(row.getTotalFlowRevisions()).isEqualTo(3);
    }

    @Test
    void searchPaymentsReturnsEmptyWhenNoPaymentsMatchRevision() {
        UUID revisionId = UUID.fromString("9b70cfa7-299b-42da-b5c8-000000000001");
        Pageable pageable = PageRequest.of(0, 50);
        when(paymentsRepository.searchPayments(revisionId.toString(), null, null, null, null))
            .thenReturn(List.of());

        Page<ReportedPaymentRowDTO> result = service.searchPayments(revisionId, null, null, null, null, pageable);

        assertThat(result.getContent()).isEmpty();
    }

    @Test
    void exportRevisionCsvStreamsAllRevisionPaymentsAsUtf8Csv() throws Exception {
        UUID revisionId = UUID.fromString("9b70cfa7-299b-42da-b5c8-000000000001");
        LocalDate businessDay = LocalDate.of(2026, 11, 15);
        FdrFlussiRendicontazione revision = revision(
            1L,
            "FLOW-42",
            revisionId.toString(),
            businessDay,
            LocalDateTime.of(2026, 11, 15, 10, 0)
        );
        when(repository.findFirstByUniqueIdOrderByInsertedTimestampAscIdAsc(revisionId.toString())).thenReturn(Optional.of(revision));
        when(ingestionStatusRepository.findByBusinessDayAndDatasetInOrderByIdDesc(
            businessDay,
            List.of("FLUSSI_RENDICONTAZIONE", "IUV_RENDICONTATI")
        )).thenReturn(List.of(
            ingestionStatus(2L, "IUV_RENDICONTATI", "COMPLETED_WITH_WARNING"),
            ingestionStatus(1L, "FLUSSI_RENDICONTAZIONE", "COMPLETED")
        ));
        when(paymentsRepository.streamRevisionPayments(revisionId.toString())).thenReturn(Stream.<Object[]>of(new Object[] {
            17L,
            revisionId.toString(),
            "FLOW-42",
            "IUV,\"01",
            "IUR-01",
            new BigDecimal("12.50"),
            0,
            LocalDateTime.of(2026, 11, 15, 10, 35),
            2,
            LocalDateTime.of(2026, 11, 15, 9, 0),
            "PSP-1",
            "Payment service provider",
            "INTERMEDIARY-1",
            "PSP intermediary",
            LocalDateTime.of(2026, 11, 15, 10, 0),
            "80000000001",
            "Creditor institution",
            businessDay
        }));

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        service.exportRevisionCsv(revisionId, output);

        String csv = output.toString(StandardCharsets.UTF_8);
        assertThat(csv).contains("\"recordId\",\"revisionId\",\"flowId\"");
        assertThat(csv).contains("\"17\",\"" + revisionId + "\",\"FLOW-42\",\"IUV,\"\"01\"");
        assertThat(csv).contains("\"12.50\"");
        assertThat(csv).contains("\"80000000001\",\"Creditor institution\",\"2026-11-15\"");
    }

    @Test
    void exportRevisionExcelStreamsPaymentsInXlsxWorkbook() throws Exception {
        UUID revisionId = UUID.fromString("9b70cfa7-299b-42da-b5c8-000000000001");
        LocalDate businessDay = LocalDate.of(2026, 11, 15);
        FdrFlussiRendicontazione revision = revision(
            1L,
            "FLOW-42",
            revisionId.toString(),
            businessDay,
            LocalDateTime.of(2026, 11, 15, 10, 0)
        );
        when(repository.findFirstByUniqueIdOrderByInsertedTimestampAscIdAsc(revisionId.toString())).thenReturn(Optional.of(revision));
        when(ingestionStatusRepository.findByBusinessDayAndDatasetInOrderByIdDesc(
            businessDay,
            List.of("FLUSSI_RENDICONTAZIONE", "IUV_RENDICONTATI")
        )).thenReturn(List.of(
            ingestionStatus(2L, "IUV_RENDICONTATI", "COMPLETED_WITH_WARNING"),
            ingestionStatus(1L, "FLUSSI_RENDICONTAZIONE", "COMPLETED")
        ));
        when(paymentsRepository.streamRevisionPayments(revisionId.toString())).thenReturn(Stream.<Object[]>of(new Object[] {
            17L,
            revisionId.toString(),
            "FLOW-42",
            "IUV-01",
            "IUR-01",
            new BigDecimal("12.50"),
            0,
            LocalDateTime.of(2026, 11, 15, 10, 35),
            2,
            LocalDateTime.of(2026, 11, 15, 9, 0),
            "PSP-1",
            "Payment service provider",
            "INTERMEDIARY-1",
            "PSP intermediary",
            LocalDateTime.of(2026, 11, 15, 10, 0),
            "80000000001",
            "Creditor institution",
            businessDay
        }));

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        service.exportRevisionExcel(revisionId, output);

        try (var workbook = WorkbookFactory.create(new ByteArrayInputStream(output.toByteArray()))) {
            var sheet = workbook.getSheet("Payments");
            assertThat(sheet.getPhysicalNumberOfRows()).isEqualTo(2);
            assertThat(sheet.getRow(0).getCell(0).getStringCellValue()).isEqualTo("recordId");
            assertThat(sheet.getRow(0).getCell(17).getStringCellValue()).isEqualTo("dateInserted");
            assertThat(sheet.getRow(1).getCell(0).getStringCellValue()).isEqualTo("17");
            assertThat(sheet.getRow(1).getCell(5).getStringCellValue()).isEqualTo("12.50");
            assertThat(sheet.getRow(1).getCell(17).getStringCellValue()).isEqualTo("2026-11-15");
        }
    }

    @Test
    void exportRevisionCsvReturnsConflictBeforeWritingForIncompleteDay() {
        UUID revisionId = UUID.fromString("9b70cfa7-299b-42da-b5c8-000000000001");
        LocalDate businessDay = LocalDate.of(2026, 11, 15);
        when(repository.findFirstByUniqueIdOrderByInsertedTimestampAscIdAsc(revisionId.toString())).thenReturn(Optional.of(
            revision(
                1L,
                "FLOW-42",
                revisionId.toString(),
                businessDay,
                LocalDateTime.of(2026, 11, 15, 10, 0)
            )
        ));
        when(ingestionStatusRepository.findByBusinessDayAndDatasetInOrderByIdDesc(
            businessDay,
            List.of("FLUSSI_RENDICONTAZIONE", "IUV_RENDICONTATI")
        )).thenReturn(List.of(ingestionStatus(1L, "FLUSSI_RENDICONTAZIONE", "COMPLETED")));

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        assertThatThrownBy(() -> service.exportRevisionCsv(revisionId, output))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(exception ->
                assertThat(((ResponseStatusException) exception).getStatusCode()).isEqualTo(HttpStatus.CONFLICT)
            );
        assertThat(output.size()).isZero();
    }

    @Test
    void createsReingestionBatchAndBothPendingDatasetsForSortedSparseDays() {
        LocalDate firstDay = LocalDate.of(2026, 11, 12);
        LocalDate laterDay = LocalDate.of(2026, 11, 19);
        when(ingestionBatchRepository.save(Mockito.any(FdrIngestionBatch.class))).thenAnswer(invocation -> {
            FdrIngestionBatch batch = invocation.getArgument(0);
            batch.setId(42L);
            return batch;
        });
        when(ingestionStatusRepository.saveAll(Mockito.any())).thenAnswer(invocation -> invocation.getArgument(0));
        SecurityContextHolder.getContext().setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated("operator", null, List.of())
        );

        try {
            var result = service.createReingestion(List.of(laterDay, firstDay));

            assertThat(result.getRequestId()).isEqualTo(42L);
            assertThat(result.getWorkflow()).isEqualTo(com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrWorkflow.REINGESTION);
            assertThat(result.getStatus()).isEqualTo(FdrAsyncStatus.PENDING);
            assertThat(result.getRequestedBy()).isEqualTo("operator");
            assertThat(result.getCreatedAt()).isNotNull();
            assertThat(result.getUpdatedAt()).isEqualTo(result.getCreatedAt());
            assertThat(result.getItems()).extracting(item -> item.getBusinessDay())
                .containsExactly(firstDay, laterDay);
            assertThat(result.getItems()).allSatisfy(item -> {
                assertThat(item.getStatus()).isEqualTo(FdrAsyncStatus.PENDING);
                assertThat(item.getDatasets()).extracting(IngestionDatasetStatusDTO::getDataset)
                    .containsExactly(FdrDataset.FLUSSI_RENDICONTAZIONE, FdrDataset.IUV_RENDICONTATI);
                assertThat(item.getDatasets()).extracting(IngestionDatasetStatusDTO::getStatus)
                    .containsOnly(FdrReingestionDayStatus.PENDING);
            });

            Mockito.verify(ingestionBatchRepository).save(Mockito.argThat(batch ->
                batch.getWorkflow().equals("REINGESTION") &&
                batch.getStatus() == FdrAsyncStatus.PENDING &&
                batch.getRequestedFrom() == null &&
                batch.getRequestedTo() == null &&
                batch.getRequestedBy().equals("operator")
            ));
            Mockito.verify(ingestionStatusRepository).saveAll(Mockito.argThat((Iterable<FdrIngestionStatus> statuses) -> {
                var persisted = StreamSupport.stream(statuses.spliterator(), false).toList();
                assertThat(persisted).hasSize(4);
                assertThat(persisted).extracting(FdrIngestionStatus::getBatchId).containsOnly(42L);
                assertThat(persisted).extracting(FdrIngestionStatus::getBusinessDay)
                    .containsExactly(firstDay, firstDay, laterDay, laterDay);
                assertThat(persisted).extracting(FdrIngestionStatus::getDataset)
                    .containsExactly(
                        FdrDataset.FLUSSI_RENDICONTAZIONE.name(),
                        FdrDataset.IUV_RENDICONTATI.name(),
                        FdrDataset.FLUSSI_RENDICONTAZIONE.name(),
                        FdrDataset.IUV_RENDICONTATI.name()
                    );
                assertThat(persisted).extracting(FdrIngestionStatus::getStatus)
                    .containsOnly(FdrReingestionDayStatus.PENDING.name());
                assertThat(persisted).extracting(FdrIngestionStatus::getAttemptCount).containsOnly(0);
                return true;
            }));
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void rejectsInvalidReingestionDaysWithoutPersistingBatch() {
        assertThatThrownBy(() -> service.createReingestion(List.of()))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(exception ->
                assertThat(((ResponseStatusException) exception).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST)
            );
        assertThatThrownBy(() -> service.createReingestion(List.of(
            LocalDate.of(2026, 11, 15),
            LocalDate.of(2026, 11, 15)
        )))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(exception ->
                assertThat(((ResponseStatusException) exception).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST)
            );
        Mockito.verifyNoInteractions(ingestionBatchRepository, ingestionStatusRepository);
    }

    @Test
    void listReingestionsFiltersAndMapsPersistedBatchAndDatasetStatuses() {
        Instant createdAt = Instant.parse("2026-11-15T10:00:00Z");
        Instant startedAt = Instant.parse("2026-11-15T10:01:00Z");
        Instant updatedAt = Instant.parse("2026-11-15T10:02:00Z");
        LocalDate businessDay = LocalDate.of(2026, 11, 15);
        FdrIngestionBatch batch = FdrIngestionBatch.builder()
            .id(42L)
            .workflow("REINGESTION")
            .status(FdrAsyncStatus.PROCESSING)
            .createdAt(createdAt)
            .startedAt(startedAt)
            .updatedAt(updatedAt)
            .requestedBy("operator")
            .build();
        PageRequest pageable = PageRequest.of(0, 10);
        PageRequest queryPageable = PageRequest.of(
            0,
            10,
            Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))
        );
        when(ingestionBatchRepository.findByWorkflowAndStatus("REINGESTION", FdrAsyncStatus.PROCESSING, queryPageable))
            .thenReturn(new PageImpl<>(List.of(batch), queryPageable, 1));
        when(ingestionStatusRepository.findByBatchIdInOrderByBusinessDayAscDatasetAscIdAsc(List.of(42L)))
            .thenReturn(List.of(
                FdrIngestionStatus.builder()
                    .id(1L)
                    .batchId(42L)
                    .businessDay(businessDay)
                    .dataset(FdrDataset.FLUSSI_RENDICONTAZIONE.name())
                    .status(FdrReingestionDayStatus.PROCESSING.name())
                    .attemptCount(2)
                    .startedAt(startedAt)
                    .updatedAt(updatedAt)
                    .lastErrorCode("SOURCE_RETRY")
                    .lastErrorMessage("Retrying source")
                    .build(),
                FdrIngestionStatus.builder()
                    .id(2L)
                    .batchId(42L)
                    .businessDay(businessDay)
                    .dataset(FdrDataset.IUV_RENDICONTATI.name())
                    .status(FdrReingestionDayStatus.PENDING.name())
                    .attemptCount(0)
                    .createdAt(createdAt)
                    .updatedAt(createdAt)
                    .build()
            ));

        Page<com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.ReingestionBatchDTO> result =
            service.listReingestions(FdrAsyncStatus.PROCESSING, pageable);

        assertThat(result.getContent()).hasSize(1);
        var resultBatch = result.getContent().get(0);
        assertThat(resultBatch.getRequestId()).isEqualTo(42L);
        assertThat(resultBatch.getWorkflow()).isEqualTo(com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrWorkflow.REINGESTION);
        assertThat(resultBatch.getStatus()).isEqualTo(FdrAsyncStatus.PROCESSING);
        assertThat(resultBatch.getCreatedAt()).isEqualTo(createdAt);
        assertThat(resultBatch.getStartedAt()).isEqualTo(startedAt);
        assertThat(resultBatch.getUpdatedAt()).isEqualTo(updatedAt);
        assertThat(resultBatch.getRequestedBy()).isEqualTo("operator");
        assertThat(resultBatch.getItems()).hasSize(1);
        var item = resultBatch.getItems().get(0);
        assertThat(item.getBusinessDay()).isEqualTo(businessDay);
        assertThat(item.getStatus()).isEqualTo(FdrAsyncStatus.PROCESSING);
        assertThat(item.getStartedAt()).isEqualTo(startedAt);
        assertThat(item.getErrorCode()).isEqualTo("SOURCE_RETRY");
        assertThat(item.getErrorMessage()).isEqualTo("Retrying source");
        assertThat(item.getDatasets()).extracting(IngestionDatasetStatusDTO::getDataset)
            .containsExactly(FdrDataset.FLUSSI_RENDICONTAZIONE, FdrDataset.IUV_RENDICONTATI);
        assertThat(item.getDatasets()).extracting(IngestionDatasetStatusDTO::getStatus)
            .containsExactly(FdrReingestionDayStatus.PROCESSING, FdrReingestionDayStatus.PENDING);
        assertThat(item.getDatasets()).extracting(IngestionDatasetStatusDTO::getAttemptCount)
            .containsExactly(2, 0);
        Mockito.verify(ingestionBatchRepository)
            .findByWorkflowAndStatus("REINGESTION", FdrAsyncStatus.PROCESSING, queryPageable);
        Mockito.verify(ingestionBatchRepository, Mockito.never()).findByWorkflow("REINGESTION", queryPageable);
    }

    @Test
    void listReingestionsUsesPagedQueryAndSkipsStatusLookupWhenNoBatchesExist() {
        Pageable pageable = PageRequest.of(1, 5, Sort.by(Sort.Order.asc("createdAt")));
        when(ingestionBatchRepository.findByWorkflow("REINGESTION", pageable)).thenReturn(Page.empty(pageable));

        Page<?> result = service.listReingestions(null, pageable);

        assertThat(result).isEmpty();
        Mockito.verify(ingestionBatchRepository).findByWorkflow("REINGESTION", pageable);
        Mockito.verifyNoInteractions(ingestionStatusRepository);
    }

    @Test
    void getReingestionReturnsBatchAndItsPersistedDatasetStatuses() {
        Instant createdAt = Instant.parse("2026-11-15T10:00:00Z");
        Instant startedAt = Instant.parse("2026-11-15T10:01:00Z");
        Instant updatedAt = Instant.parse("2026-11-15T10:02:00Z");
        Instant completedAt = Instant.parse("2026-11-15T10:03:00Z");
        LocalDate businessDay = LocalDate.of(2026, 11, 15);
        FdrIngestionBatch batch = FdrIngestionBatch.builder()
            .id(42L)
            .workflow("REINGESTION")
            .status(FdrAsyncStatus.COMPLETED)
            .createdAt(createdAt)
            .startedAt(startedAt)
            .completedAt(completedAt)
            .updatedAt(updatedAt)
            .requestedBy("operator")
            .build();
        when(ingestionBatchRepository.findById(42L)).thenReturn(Optional.of(batch));
        when(ingestionStatusRepository.findByBatchIdInOrderByBusinessDayAscDatasetAscIdAsc(List.of(42L)))
            .thenReturn(List.of(
                FdrIngestionStatus.builder()
                    .id(1L)
                    .batchId(42L)
                    .businessDay(businessDay)
                    .dataset(FdrDataset.FLUSSI_RENDICONTAZIONE.name())
                    .status(FdrReingestionDayStatus.COMPLETED.name())
                    .attemptCount(1)
                    .startedAt(startedAt)
                    .completedAt(completedAt)
                    .updatedAt(completedAt)
                    .build(),
                FdrIngestionStatus.builder()
                    .id(2L)
                    .batchId(42L)
                    .businessDay(businessDay)
                    .dataset(FdrDataset.IUV_RENDICONTATI.name())
                    .status(FdrReingestionDayStatus.COMPLETED_WITH_WARNING.name())
                    .attemptCount(2)
                    .startedAt(startedAt)
                    .completedAt(updatedAt)
                    .updatedAt(updatedAt)
                    .lastErrorCode("ROWS_DISCARDED")
                    .lastErrorMessage("Some rows were discarded")
                    .build()
            ));

        var result = service.getReingestion(42L);

        assertThat(result.getRequestId()).isEqualTo(42L);
        assertThat(result.getWorkflow()).isEqualTo(com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.FdrWorkflow.REINGESTION);
        assertThat(result.getStatus()).isEqualTo(FdrAsyncStatus.COMPLETED);
        assertThat(result.getCreatedAt()).isEqualTo(createdAt);
        assertThat(result.getStartedAt()).isEqualTo(startedAt);
        assertThat(result.getCompletedAt()).isEqualTo(completedAt);
        assertThat(result.getUpdatedAt()).isEqualTo(updatedAt);
        assertThat(result.getRequestedBy()).isEqualTo("operator");
        assertThat(result.getItems()).hasSize(1);
        var item = result.getItems().get(0);
        assertThat(item.getBusinessDay()).isEqualTo(businessDay);
        assertThat(item.getStatus()).isEqualTo(FdrAsyncStatus.COMPLETED_WITH_WARNING);
        assertThat(item.getStartedAt()).isEqualTo(startedAt);
        assertThat(item.getCompletedAt()).isEqualTo(completedAt);
        assertThat(item.getErrorCode()).isEqualTo("ROWS_DISCARDED");
        assertThat(item.getErrorMessage()).isEqualTo("Some rows were discarded");
        assertThat(item.getDatasets()).extracting(IngestionDatasetStatusDTO::getDataset)
            .containsExactly(FdrDataset.FLUSSI_RENDICONTAZIONE, FdrDataset.IUV_RENDICONTATI);
        assertThat(item.getDatasets()).extracting(IngestionDatasetStatusDTO::getStatus)
            .containsExactly(FdrReingestionDayStatus.COMPLETED, FdrReingestionDayStatus.COMPLETED_WITH_WARNING);
    }

    @Test
    void getReingestionReturnsNotFoundForMissingOrNonReingestionBatch() {
        when(ingestionBatchRepository.findById(404L)).thenReturn(Optional.empty());
        when(ingestionBatchRepository.findById(43L)).thenReturn(Optional.of(
            FdrIngestionBatch.builder().id(43L).workflow("DAILY").build()
        ));

        assertThatThrownBy(() -> service.getReingestion(404L))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(exception ->
                assertThat(((ResponseStatusException) exception).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND)
            );
        assertThatThrownBy(() -> service.getReingestion(43L))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(exception ->
                assertThat(((ResponseStatusException) exception).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND)
            );
        Mockito.verifyNoInteractions(ingestionStatusRepository);
    }

    @Test
    void searchIngestionEventsMapsEventAndPassesFiltersAndPagingToRepository() {
        LocalDate businessDay = LocalDate.of(2026, 11, 15);
        Instant eventTimestamp = Instant.parse("2026-11-15T10:05:00Z");
        FdrIngestionEvent event = FdrIngestionEvent.builder()
            .id(91L)
            .batchId(42L)
            .statusId(17L)
            .businessDay(businessDay)
            .dataset(FdrDataset.IUV_RENDICONTATI.name())
            .blobName("fdr/20261115/payments.csv.gz")
            .csvEntry("payments.csv")
            .rowNumber(12L)
            .eventType("ROWS_DISCARDED")
            .severity(FdrEventLevel.ERROR.name())
            .eventCode("ROW_VALIDATION")
            .message("Invalid source rows")
            .detail("rowsFailed=3")
            .correlationId("corr-123")
            .createdAt(eventTimestamp)
            .build();
        Pageable pageable = PageRequest.of(0, 10);
        Pageable queryPageable = PageRequest.of(
            0,
            10,
            Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))
        );
        when(ingestionEventRepository.searchEvents(
            businessDay,
            "corr-123",
            FdrEventLevel.ERROR.name(),
            "ROW_VALIDATION",
            queryPageable
        )).thenReturn(new PageImpl<>(List.of(event), queryPageable, 1));

        Page<com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr.IngestionEventDTO> result =
            service.searchIngestionEvents(
                businessDay,
                "corr-123",
                FdrEventLevel.ERROR,
                "ROW_VALIDATION",
                pageable
            );

        assertThat(result.getContent()).hasSize(1);
        var dto = result.getContent().get(0);
        assertThat(dto.getEventId()).isEqualTo(91L);
        assertThat(dto.getBatchId()).isEqualTo(42L);
        assertThat(dto.getStatusId()).isEqualTo(17L);
        assertThat(dto.getBusinessDay()).isEqualTo(businessDay);
        assertThat(dto.getDataset()).isEqualTo(FdrDataset.IUV_RENDICONTATI);
        assertThat(dto.getBlobName()).isEqualTo("fdr/20261115/payments.csv.gz");
        assertThat(dto.getCsvEntry()).isEqualTo("payments.csv");
        assertThat(dto.getRowNumber()).isEqualTo(12L);
        assertThat(dto.getEventCode()).isEqualTo("ROW_VALIDATION");
        assertThat(dto.getEventType()).isEqualTo("ROWS_DISCARDED");
        assertThat(dto.getSeverity()).isEqualTo(FdrEventLevel.ERROR);
        assertThat(dto.getMessage()).isEqualTo("Invalid source rows");
        assertThat(dto.getDetail()).isEqualTo("rowsFailed=3");
        assertThat(dto.getCorrelationId()).isEqualTo("corr-123");
        assertThat(dto.getEventTimestamp()).isEqualTo(eventTimestamp);
    }

    @Test
    void searchReportedPaymentsMapsPaymentAndFiltersByPaymentAnagrafica() {
        UUID revisionId = UUID.fromString("9b70cfa7-299b-42da-b5c8-000000000001");
        LocalDate businessDay = LocalDate.of(2026, 11, 15);
        FdrIuvRendicontati payment = FdrIuvRendicontati.builder()
            .id(17L)
            .dateInserted(businessDay)
            .iuv("IUV-01")
            .iur("IUR-01")
            .importo(new BigDecimal("15.20"))
            .codEsito(0)
            .dataEsitoSingoloPagamento(LocalDateTime.of(2026, 11, 15, 10, 35))
            .idsp(2)
            .idFlusso("FLOW-42")
            .dataOraFlusso(LocalDateTime.of(2026, 11, 15, 9, 0))
            .paEmittenteId(1)
            .pspId((short) 1)
            .intermediarioPspId((short) 1)
            .anagPaEmittente(anagPa("80000000001"))
            .anagPsp(anagPsp("PSP-1"))
            .anagIntermediarioPsp(anagIntermediario("INTERMEDIARY-1"))
            .uniqueId(revisionId.toString())
            .insertedTimestamp(LocalDateTime.of(2026, 11, 15, 10, 0))
            .build();
        PageRequest pageable = PageRequest.of(0, 50);
        when(paymentsRepository.searchReportedPayments(
            "IUV-01",
            null,
            businessDay,
            businessDay,
            "80000000001"
        )).thenReturn(List.of(payment));
        when(repository.findPaymentSearchRevisionsByFlowIds(Set.of("FLOW-42"))).thenReturn(List.of(
            revision(
                1L,
                "FLOW-42",
                revisionId.toString(),
                businessDay,
                LocalDateTime.of(2026, 11, 15, 10, 0)
            )
        ));

        Page<ReportedPaymentRowDTO> result = service.searchReportedPayments(
            FdrSearchedBy.IUV,
            "IUV-01",
            businessDay,
            businessDay,
            "80000000001",
            pageable
        );

        assertThat(result.getContent()).hasSize(1);
        ReportedPaymentRowDTO resultRow = result.getContent().get(0);
        assertThat(resultRow.getRecordId()).isEqualTo(17L);
        assertThat(resultRow.getRevisionId()).isEqualTo(revisionId);
        assertThat(resultRow.getIuv()).isEqualTo("IUV-01");
        assertThat(resultRow.getPspCode()).isEqualTo("PSP-1");
        assertThat(resultRow.getCreditorInstitutionId()).isEqualTo("80000000001");
        assertThat(resultRow.getRevisionNumber()).isEqualTo(1);
        assertThat(resultRow.getTotalFlowRevisions()).isEqualTo(1);
    }

    @Test
    void searchReportedPaymentsSortsByRevisionNumberBeforePaginating() {
        LocalDate businessDay = LocalDate.of(2026, 11, 15);
        String firstRevisionId = "9b70cfa7-299b-42da-b5c8-000000000001";
        String secondRevisionId = "9b70cfa7-299b-42da-b5c8-000000000002";
        FdrIuvRendicontati firstPayment = FdrIuvRendicontati.builder()
            .id(1L)
            .idFlusso("FLOW-42")
            .uniqueId(firstRevisionId)
            .build();
        FdrIuvRendicontati secondPayment = FdrIuvRendicontati.builder()
            .id(2L)
            .idFlusso("FLOW-42")
            .uniqueId(secondRevisionId)
            .build();
        FdrFlussiRendicontazione firstRevision = revision(
            1L,
            "FLOW-42",
            firstRevisionId,
            businessDay,
            LocalDateTime.of(2026, 11, 15, 10, 0)
        );
        FdrFlussiRendicontazione secondRevision = revision(
            2L,
            "FLOW-42",
            secondRevisionId,
            businessDay,
            LocalDateTime.of(2026, 11, 16, 10, 0)
        );
        PageRequest pageable = PageRequest.of(0, 1, Sort.by(Sort.Order.desc("revisionNumber")));
        when(paymentsRepository.searchReportedPayments("IUV-01", null, null, null, null))
            .thenReturn(List.of(firstPayment, secondPayment));
        when(repository.findPaymentSearchRevisionsByFlowIds(Set.of("FLOW-42")))
            .thenReturn(List.of(firstRevision, secondRevision));

        Page<ReportedPaymentRowDTO> result = service.searchReportedPayments(
            FdrSearchedBy.IUV,
            "IUV-01",
            null,
            null,
            null,
            pageable
        );

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getRecordId()).isEqualTo(2L);
        assertThat(result.getContent().get(0).getRevisionNumber()).isEqualTo(2);
        assertThat(result.getTotalElements()).isEqualTo(2);
    }

    @Test
    void listIngestionDaysAggregatesLatestDatasetStatusesAndTimestamps() {
        LocalDate businessDay = LocalDate.of(2026, 11, 15);
        PageRequest pageable = PageRequest.of(0, 20);
        Instant firstStartedAt = Instant.parse("2026-11-15T10:00:00Z");
        Instant secondStartedAt = Instant.parse("2026-11-15T10:05:00Z");
        Instant firstCompletedAt = Instant.parse("2026-11-15T10:10:00Z");
        Instant secondCompletedAt = Instant.parse("2026-11-15T10:15:00Z");
        Instant firstUpdatedAt = Instant.parse("2026-11-15T10:12:00Z");
        Instant secondUpdatedAt = Instant.parse("2026-11-15T10:20:00Z");
        when(ingestionStatusRepository.findCurrentBusinessDays(null, null, "COMPLETED_WITH_WARNING", pageable))
            .thenReturn(new PageImpl<>(List.of(java.sql.Date.valueOf(businessDay)), pageable, 1));
        when(ingestionStatusRepository.findLatestByBusinessDays(List.of(businessDay))).thenReturn(List.of(
            FdrIngestionStatus.builder()
                .id(2L)
                .businessDay(businessDay)
                .dataset(FdrDataset.IUV_RENDICONTATI.name())
                .status(FdrReingestionDayStatus.COMPLETED_WITH_WARNING.name())
                .attemptCount(2)
                .rowsSource(4L)
                .rowsProcessed(4L)
                .rowsFailed(0L)
                .startedAt(secondStartedAt)
                .completedAt(secondCompletedAt)
                .updatedAt(secondUpdatedAt)
                .build(),
            FdrIngestionStatus.builder()
                .id(1L)
                .businessDay(businessDay)
                .dataset(FdrDataset.FLUSSI_RENDICONTAZIONE.name())
                .status(FdrReingestionDayStatus.COMPLETED.name())
                .attemptCount(1)
                .rowsSource(1L)
                .rowsProcessed(1L)
                .rowsFailed(0L)
                .startedAt(firstStartedAt)
                .completedAt(firstCompletedAt)
                .updatedAt(firstUpdatedAt)
                .build()
        ));

        Page<IngestionDayStatusDTO> result = service.listIngestionDays(
            null,
            null,
            "COMPLETED_WITH_WARNING",
            pageable
        );

        assertThat(result.getContent()).hasSize(1);
        IngestionDayStatusDTO day = result.getContent().get(0);
        assertThat(day.getBusinessDay()).isEqualTo(businessDay);
        assertThat(day.getStatus()).isEqualTo(FdrAsyncStatus.COMPLETED_WITH_WARNING);
        assertThat(day.getStartedAt()).isEqualTo(firstStartedAt);
        assertThat(day.getCompletedAt()).isEqualTo(secondCompletedAt);
        assertThat(day.getUpdatedAt()).isEqualTo(secondUpdatedAt);
        assertThat(day.getDatasets()).extracting(IngestionDatasetStatusDTO::getDataset)
            .containsExactly(FdrDataset.FLUSSI_RENDICONTAZIONE, FdrDataset.IUV_RENDICONTATI);
        assertThat(day.getDatasets().get(1).getAttemptCount()).isEqualTo(2);
        assertThat(result.getTotalElements()).isEqualTo(1);
    }

    @Test
    void getIngestionDayReturnsCurrentDatasetStatusesAndAggregatedTimestamps() {
        LocalDate businessDay = LocalDate.of(2026, 11, 15);
        Instant firstStartedAt = Instant.parse("2026-11-15T10:00:00Z");
        Instant secondStartedAt = Instant.parse("2026-11-15T10:05:00Z");
        Instant firstCompletedAt = Instant.parse("2026-11-15T10:10:00Z");
        Instant secondCompletedAt = Instant.parse("2026-11-15T10:15:00Z");
        Instant firstUpdatedAt = Instant.parse("2026-11-15T10:12:00Z");
        Instant secondUpdatedAt = Instant.parse("2026-11-15T10:20:00Z");
        when(ingestionStatusRepository.findLatestByBusinessDays(List.of(businessDay))).thenReturn(List.of(
            FdrIngestionStatus.builder()
                .id(2L)
                .businessDay(businessDay)
                .dataset(FdrDataset.IUV_RENDICONTATI.name())
                .status(FdrReingestionDayStatus.COMPLETED_WITH_WARNING.name())
                .attemptCount(2)
                .rowsSource(4L)
                .rowsProcessed(4L)
                .rowsFailed(0L)
                .startedAt(secondStartedAt)
                .completedAt(secondCompletedAt)
                .updatedAt(secondUpdatedAt)
                .build(),
            FdrIngestionStatus.builder()
                .id(1L)
                .businessDay(businessDay)
                .dataset(FdrDataset.FLUSSI_RENDICONTAZIONE.name())
                .status(FdrReingestionDayStatus.COMPLETED.name())
                .attemptCount(1)
                .rowsSource(1L)
                .rowsProcessed(1L)
                .rowsFailed(0L)
                .startedAt(firstStartedAt)
                .completedAt(firstCompletedAt)
                .updatedAt(firstUpdatedAt)
                .build()
        ));

        IngestionDayStatusDTO result = service.getIngestionDay(businessDay);

        assertThat(result.getBusinessDay()).isEqualTo(businessDay);
        assertThat(result.getStatus()).isEqualTo(FdrAsyncStatus.COMPLETED_WITH_WARNING);
        assertThat(result.getStartedAt()).isEqualTo(firstStartedAt);
        assertThat(result.getCompletedAt()).isEqualTo(secondCompletedAt);
        assertThat(result.getUpdatedAt()).isEqualTo(secondUpdatedAt);
        assertThat(result.getDatasets()).extracting(IngestionDatasetStatusDTO::getDataset)
            .containsExactly(FdrDataset.FLUSSI_RENDICONTAZIONE, FdrDataset.IUV_RENDICONTATI);
    }

    @Test
    void getIngestionDayReturnsNotFoundWhenThereAreNoStatuses() {
        LocalDate businessDay = LocalDate.of(2026, 11, 15);
        when(ingestionStatusRepository.findLatestByBusinessDays(List.of(businessDay))).thenReturn(List.of());

        assertThatThrownBy(() -> service.getIngestionDay(businessDay))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(exception ->
                assertThat(((ResponseStatusException) exception).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND)
            );
    }

    private FdrIngestionStatus ingestionStatus(Long id, String dataset, String status) {
        return FdrIngestionStatus.builder().id(id).dataset(dataset).status(status).build();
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
            .paEmittenteId(1)
            .pspId((short) 1)
            .intermediarioPspId((short) 1)
            .anagPaEmittente(anagPa("80000000001"))
            .anagPsp(anagPsp("PSP-1"))
            .anagIntermediarioPsp(anagIntermediario("INTERMEDIARY-1"))
            .numPagamenti(3)
            .sommaVersata(new BigDecimal("12.50"))
            .build();
    }

    private AnagPaEmittente anagPa(String codice) {
        return AnagPaEmittente.builder().id(1L).codice(codice).description("Creditor institution").build();
    }

    private AnagPsp anagPsp(String codice) {
        return AnagPsp.builder().id((short) 1).codice(codice).description("Payment service provider").build();
    }

    private AnagIntermediarioPsp anagIntermediario(String codice) {
        return AnagIntermediarioPsp.builder().id((short) 1).codice(codice).description("PSP intermediary").build();
    }
}
