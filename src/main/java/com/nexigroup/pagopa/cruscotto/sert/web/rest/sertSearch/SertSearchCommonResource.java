package com.nexigroup.pagopa.cruscotto.sert.web.rest.sertSearch;

import com.nexigroup.pagopa.cruscotto.sert.service.SertService;
import com.nexigroup.pagopa.cruscotto.sert.service.dto.*;
import com.nexigroup.pagopa.cruscotto.sert.service.exception.HistoryDatabaseUnavailableException;
import com.nexigroup.pagopa.cruscotto.sert.service.impl.SertHistoryDataServiceImpl;
import com.nexigroup.pagopa.cruscotto.sert.service.impl.SertOnlineServiceImpl;
import com.nexigroup.pagopa.cruscotto.sert.service.util.PaymentUtil;
import jakarta.persistence.PersistenceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.TransactionException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tech.jhipster.web.util.PaginationUtil;

import java.util.List;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;


public class SertSearchCommonResource {

    private final Logger log = LoggerFactory.getLogger(SertSearchCommonResource.class);

    private final SertService sertOnlineService;
    private final SertService sertHistoryDataService;
    private final int dateRangeDeltaDays;

    // Valid sort fields for search API



    public SertSearchCommonResource(
        SertOnlineServiceImpl sertOnlineService,
        SertHistoryDataServiceImpl sertHistoryDataService,
        int dateRangeDeltaDays
    ) {
        this.sertOnlineService = sertOnlineService;
        this.sertHistoryDataService = sertHistoryDataService;
        this.dateRangeDeltaDays = dateRangeDeltaDays;
    }

    /**
     * Validates that the sort fields in Pageable are allowed.
     * Only "nav" and "paEmittente" are allowed for sorting.
     */


    /**
     * {@code GET  /search} : Unified search API.
     *
     * @param pa the Codice Fiscale Ente Creditore.
     * @param nav the Codice Avviso.
     * @param iuv the IUV o Creditor Reference ID.
     * @param token the Token di pagamento.
     * @param idCarrello the ID Carrello.
     * @param info the Valore per ricerca extra.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and with body the search results.
     */
    public ResponseEntity<List<PositionPaymentExtraDTO>> search(
        String pa,
        String nav,
        String iuv,
        String token,
        String idCarrello,
        String info,
        Pageable pageable
    ){
        return search(pa, nav, iuv, token, idCarrello, info, false, null, null, pageable);
    }

    public ResponseEntity<List<PositionPaymentExtraDTO>> search(
        String pa,
        String nav,
        String iuv,
        String token,
        String idCarrello,
        String info,
        boolean searchFromHistory,
        LocalDate dateFrom,
        LocalDate dateTo,
        Pageable pageable
    ){
        return search(pa, nav, iuv, token, idCarrello, info, searchFromHistory, true, dateFrom, dateTo, pageable);
    }

    public ResponseEntity<List<PositionPaymentExtraDTO>> search(
        String pa,
        String nav,
        String iuv,
        String token,
        String idCarrello,
        String info,
        boolean searchFromHistory,
        boolean searchFromOnline,
        LocalDate dateFrom,
        LocalDate dateTo,
        Pageable pageable
    ){
        try {
            if (searchFromHistory) {
                cheackSearchHistory(dateFrom, dateTo);
            }
            // Validate sort fields
            PaymentUtil.validatePageable(pageable, PaymentUtil.SEARCH_SORT_MAPPING);

            pageable =PaymentUtil.remapSorting(pageable, null, PaymentUtil.SEARCH_SORT_MAPPING, List.of(Sort.Order.desc("paEmittente")));
            Pageable searchPageable = pageable;
            if (searchFromHistory) {
                long requestedEnd = pageable.getOffset() + pageable.getPageSize();
                if (requestedEnd > Integer.MAX_VALUE) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Requested page is too large.");
                }
                int fetchSize = (int) requestedEnd;
                searchPageable = PageRequest.of(0, Math.max(fetchSize, 1), pageable.getSort());
            }

            int presentGroups = 0;

            if (iuv != null) presentGroups++;
            if (token != null) presentGroups++;
            if (idCarrello != null) presentGroups++;
            if (info != null) presentGroups++;

            if (presentGroups > 1) {
                log.error("Invalid search parameters: exactly one search group must be provided.");
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid search parameters: exactly one search group must be provided."
                );
            }

            Page<PositionPaymentExtraDTO> page = null;

            if (searchFromOnline) {
                page = searchPositionPayment(pa, nav, iuv, token, idCarrello, info, presentGroups, page, searchPageable,sertOnlineService, null,null);
            }

            if (searchFromHistory) {
                Page<PositionPaymentExtraDTO> oldPage = searchHistoryPositionPayment(
                    pa,
                    nav,
                    iuv,
                    token,
                    idCarrello,
                    info,
                    presentGroups,
                    page,
                    searchPageable,
                    dateFrom,
                    dateTo
                );
                if (page == null) {
                    page = new PageImpl<>(List.of(), searchPageable, 0);
                }
                page = mergeSearchResults(page, oldPage, pageable);
            }

            if (page == null || page.getContent()==null || page.getContent().isEmpty()) {
                throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    ""
                );
            }

            HttpHeaders headers = PaginationUtil.generatePaginationHttpHeaders(ServletUriComponentsBuilder.fromCurrentRequest(), page);
            return ResponseEntity.ok().headers(headers).body(page.getContent());
        } catch (Exception e) {
            throw handleRequestException("search", e, false);
        }
    }

    private Page<PositionPaymentExtraDTO> searchPositionPayment(String pa, String nav, String iuv, String token, String idCarrello, String info, int presentGroups, Page<PositionPaymentExtraDTO> page, Pageable searchPageable,
                                                                SertService sertService,
                                                                LocalDate dateFrom,
                                                                LocalDate dateTo) {
        if (presentGroups == 0){
            if (pa != null ||  nav != null) {
                page = sertService.searchByNav(nav, pa,  dateFrom, dateTo,searchPageable);
            } else  {
                log.error("Provide PA or NAV for PA+NAV search.");
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Provide PA or NAV for PA+NAV search."
                );
            }
        } else if (iuv != null) {
            page = sertService.searchByIuv(pa, nav, iuv,  dateFrom, dateTo,searchPageable);
        } else if (token != null) {
            page = sertService.searchByToken(pa, nav, token,  dateFrom, dateTo,searchPageable);
        } else if (idCarrello != null) {
            page = sertService.searchByCart(pa, nav, idCarrello,  dateFrom, dateTo,searchPageable);
        } else if (info != null) {
            page = sertService.searchExtra(pa, nav, info,  dateFrom, dateTo,searchPageable);
        }
        return page;
    }

    private Page<PositionPaymentExtraDTO> searchHistoryPositionPayment(
        String pa,
        String nav,
        String iuv,
        String token,
        String idCarrello,
        String info,
        int presentGroups,
        Page<PositionPaymentExtraDTO> page,
        Pageable searchPageable,
        LocalDate dateFrom,
        LocalDate dateTo
    ) {
        try {
            return searchPositionPayment(
                pa,
                nav,
                iuv,
                token,
                idCarrello,
                info,
                presentGroups,
                page,
                searchPageable,
                sertHistoryDataService,
                dateFrom,
                dateTo
            );
        } catch (Exception e) {
            throw handleRequestException("search", e, true);
        }
    }

    private void cheackSearchHistory(LocalDate dateFrom, LocalDate dateTo) {
        if (dateFrom == null || dateTo == null || !dateFrom.isBefore(dateTo)) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "dateFrom and dateTo are required and dateFrom must be before dateTo when fromHistory is enabled."
            );
        }
        if (dateTo.isAfter(LocalDate.now().minusMonths(6).plusDays(dateRangeDeltaDays))) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "dateTo must  be earlier than six months ago plus the configured date range delta."
            );
        }
        if (dateFrom.plusMonths(6).isBefore(dateTo)) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "The date range between dateFrom and dateTo must not exceed six months."
            );
        }
    }

    private Page<PositionPaymentExtraDTO> mergeSearchResults(
        Page<PositionPaymentExtraDTO> currentPage,
        Page<PositionPaymentExtraDTO> oldPage,
        Pageable pageable
    ) {
        List<PositionPaymentExtraDTO> merged = new ArrayList<>(currentPage.getContent());
        Map<SearchResultKey, PositionPaymentExtraDTO> currentByPosition = new LinkedHashMap<>();
        currentPage.getContent().forEach(item -> {
            if (item.getFromHistory() == null) {
                item.setFromHistory(false);
            }
            currentByPosition.put(new SearchResultKey(item.getNav(), item.getPaEmittente()), item);
        });
        oldPage.getContent().forEach(item -> {
            item.setFromHistory(true);
            SearchResultKey key = new SearchResultKey(item.getNav(), item.getPaEmittente());
            PositionPaymentExtraDTO existing = currentByPosition.get(key);
            if (existing == null) {
                merged.add(item);
            } else {
                mergeHistoryFlag(existing, item);
            }
        });

        merged.sort(searchComparator(pageable.getSort()));

        int fromIndex = (int) Math.min(pageable.getOffset(), merged.size());
        int toIndex = Math.min(fromIndex + pageable.getPageSize(), merged.size());
        return new PageImpl<>(
            merged.subList(fromIndex, toIndex),
            pageable,
            currentPage.getTotalElements() + oldPage.getTotalElements()
        );
    }

    private record SearchResultKey(String nav, String paEmittente) {}

    private void mergeHistoryFlag(PositionPaymentExtraDTO existing, PositionPaymentExtraDTO candidate) {
        existing.setFromHistory(
            Boolean.TRUE.equals(existing.getFromHistory()) || Boolean.TRUE.equals(candidate.getFromHistory())
        );
    }

    private Comparator<PositionPaymentExtraDTO> searchComparator(Sort sort) {
        Comparator<PositionPaymentExtraDTO> comparator = (left, right) -> 0;
        for (Sort.Order order : sort) {
            Comparator<String> valueComparator = order.isAscending()
                ? Comparator.nullsLast(String::compareTo)
                : Comparator.nullsLast((left, right) -> right.compareTo(left));
            Comparator<String> finalValueComparator = valueComparator;
            comparator = comparator.thenComparing(
                row -> searchSortValue(row, order.getProperty()),
                finalValueComparator
            );
        }
        return comparator;
    }

    private String searchSortValue(PositionPaymentExtraDTO row, String property) {
        return switch (property) {
            case "nav" -> row.getNav();
            case "paEmittente", "paEmittenteDesc" -> row.getPaEmittente();
            default -> null;
        };
    }



    public ResponseEntity<PositionPaymentDTO> getPosition(
        String nav,
        String paEmittente,
        boolean searchFromOnline, boolean searchFromHistory,
        LocalDate dateFrom, LocalDate dateTo, Pageable pageable
    ) {
        try {
            PaymentUtil.validatePageable(pageable, PaymentUtil.POSITION_TOKEN_SORT_MAPPING);

            Pageable remappedPageable =PaymentUtil.remapSorting(pageable,null,PaymentUtil.POSITION_TOKEN_SORT_MAPPING,
                List.of(Sort.Order.desc("tokenDateEvent")));

            Page<PositionPaymentDTO> page = searchFromHistory
                ? sertHistoryDataService.getPosition(nav, paEmittente, searchFromOnline, dateFrom, dateTo, remappedPageable)
                : sertOnlineService.getPosition(nav, paEmittente, searchFromOnline, dateFrom, dateTo, remappedPageable);
            if (page == null || page.getContent()==null || page.getContent().isEmpty()) {
                throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    ""
                );
            }

            HttpHeaders headers = PaginationUtil.generatePaginationHttpHeaders(ServletUriComponentsBuilder.fromCurrentRequest(), page);
            return ResponseEntity.ok().headers(headers).body(page.getContent().get(0));

        } catch (Exception e) {
            throw handleRequestException("getPosition", e, searchFromHistory);
        }
    }


    public ResponseEntity<TokenInfoDTO> getTokenInfo(String token, boolean searchFromOnline, boolean searchFromHistory, LocalDate dateFrom, LocalDate dateTo) {
        try {
            TokenInfoDTO tokenInfo = searchFromHistory
                ? sertHistoryDataService.getTokenInfo(token, searchFromOnline, dateFrom, dateTo)
                : sertOnlineService.getTokenInfo(token, searchFromOnline, dateFrom, dateTo);
            if (tokenInfo == null) {
                throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    ""
                );
            }
            return ResponseEntity.ok(tokenInfo);
        } catch (Exception e) {
            throw handleRequestException("getTokenInfo", e, searchFromHistory);
        }
    }



    public ResponseEntity<TransferPaymentDTO> getTransfers(
        String nav,
        String paEmittente,
        String token,
        boolean searchFromOnline, boolean searchFromHistory,
        LocalDate dateFrom, LocalDate dateTo,
        Pageable pageable
    ) {
        try {
            // Validate transfer sort fields (frontend names) and check idTransfer is not passed
            PaymentUtil.validatePageable(pageable, PaymentUtil.TRANSFER_SORT_MAPPING);


            Pageable remappedPageable =PaymentUtil.remapSorting(pageable,List.of(Sort.Order.asc("idTransfer")),PaymentUtil.TRANSFER_SORT_MAPPING,
                List.of(Sort.Order.asc("idTransfer"),Sort.Order.desc("paTransfer")));
            Page<TransferPaymentDTO> page = searchFromHistory
                ? sertHistoryDataService.getTransfers(nav, paEmittente, token, searchFromOnline, dateFrom, dateTo, remappedPageable)
                : sertOnlineService.getTransfers(nav, paEmittente, token, searchFromOnline, dateFrom, dateTo, remappedPageable);

            if (page == null || page.getContent()==null || page.getContent().isEmpty()) {
                throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    ""
                );
            }

            HttpHeaders headers = PaginationUtil.generatePaginationHttpHeaders(ServletUriComponentsBuilder.fromCurrentRequest(), page);
            return ResponseEntity.ok().headers(headers).body(page.getContent().get(0));

        } catch (Exception e) {
            throw handleRequestException("getTransfers", e, searchFromHistory);
        }
    }

    public ResponseEntity<List<WorkflowObjectDTO>> getWorkflows(
        String nav,
        String paEmittente,
        boolean searchFromOnline, boolean searchFromHistory, LocalDate dateFrom, LocalDate dateTo, Pageable pageable
    ) {
        try {

           PaymentUtil.validatePageable(pageable, PaymentUtil.WORKFLOW_QUERY_TO_DTO_MAPPING);

            List<Sort.Order> orderSecondColumn = List.of(Sort.Order.asc("insertedtimestamp"));

            Sort.Order sortSottotipoEvento = pageable.getSort()
                .getOrderFor("sottotipoevento");

            if (sortSottotipoEvento != null) {
                orderSecondColumn = List.of(
                    new Sort.Order(sortSottotipoEvento.getDirection(), "reqResp"),
                    Sort.Order.asc("insertedtimestamp")
                );
            }


            Pageable remappedPageable =PaymentUtil.remapSorting(pageable, orderSecondColumn,
                PaymentUtil.WORKFLOW_QUERY_TO_DTO_MAPPING,
                List.of(Sort.Order.asc("insertedtimestamp") ,Sort.Order.asc("corr-id")));

            Page<WorkflowResponseDTO> page = searchFromHistory
                ? sertHistoryDataService.getWorkflows(nav, paEmittente, searchFromOnline, dateFrom, dateTo, remappedPageable)
                : sertOnlineService.getWorkflows(nav, paEmittente, searchFromOnline, dateFrom, dateTo, remappedPageable);

            if (page == null || page.getContent()==null || page.getContent().isEmpty()) {
                throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    ""
                );
            }

            HttpHeaders headers = PaginationUtil.generatePaginationHttpHeaders(ServletUriComponentsBuilder.fromCurrentRequest(), page);
            return ResponseEntity.ok().headers(headers).body(page.getContent().get(0).getEventsPosition());


        } catch (Exception e) {
            throw handleRequestException("getWorkflows", e, searchFromHistory);
        }
    }

    public ResponseEntity<ExtraInfoResponseDTO> getExtraInfo(
        String token,
        boolean searchFromOnline, boolean searchFromHistory,
        LocalDate dateFrom,
        LocalDate dateTo,
        Pageable pageable) {

        try {
            PaymentUtil.validatePageable(pageable, PaymentUtil.EXTRA_INFO_SORT_MAPPING);


            Pageable remappedPageable =PaymentUtil.remapSorting(pageable, null, PaymentUtil.EXTRA_INFO_SORT_MAPPING,
                List.of(Sort.Order.desc("infoName")));
            Page<ExtraInfoResponseDTO> page = searchFromHistory
                ? sertHistoryDataService.getExtraInfo(token, searchFromOnline, dateFrom, dateTo, remappedPageable)
                : sertOnlineService.getExtraInfo(token, searchFromOnline, dateFrom, dateTo, remappedPageable);

            if (page == null || page.getContent()==null || page.getContent().isEmpty()) {
                throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    ""
                );
            }
            HttpHeaders headers = PaginationUtil.generatePaginationHttpHeaders(ServletUriComponentsBuilder.fromCurrentRequest(), page);

            return ResponseEntity.ok().headers(headers).body(page.getContent().get(0));

        } catch (Exception e) {
            throw handleRequestException("getExtraInfo", e, searchFromHistory);
        }
    }

    private RuntimeException handleRequestException(String operation, Exception exception, boolean historyRequest) {
        if (exception instanceof ResponseStatusException responseStatusException) return responseStatusException;
        if (exception instanceof HistoryDatabaseUnavailableException historyException) return historyException;
        if (historyRequest && isHistoryDatabaseException(exception)) {
            log.error("History database unavailable during {} ", operation, exception);
            return new HistoryDatabaseUnavailableException(exception);
        }

        log.error("Error in {} ", operation, exception);
        return new ResponseStatusException(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "An error occurred while processing your request. Please try again later.",
            exception
        );
    }

    private boolean isHistoryDatabaseException(Throwable exception) {
        Throwable current = exception;
        while (current != null) {
            if (
                current instanceof DataAccessException ||
                current instanceof PersistenceException ||
                current instanceof TransactionException
            ) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
