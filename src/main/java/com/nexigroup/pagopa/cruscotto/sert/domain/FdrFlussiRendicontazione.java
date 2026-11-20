package com.nexigroup.pagopa.cruscotto.sert.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(name = "fdr_flussi_rendicontazione")
public class FdrFlussiRendicontazione {

    @Column(name = "date_inserted", nullable = false)
    private LocalDate dateInserted;

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "seq_fdr_flussi_rendicontazione")
    @SequenceGenerator(
        name = "seq_fdr_flussi_rendicontazione",
        sequenceName = "sq_fdr_flussi_rendicontazione",
        allocationSize = 1
    )
    @Column(name = "id", nullable = false)
    private Long id;

    @Column(name = "inserted_timestamp")
    private LocalDateTime insertedTimestamp;

    @Column(name = "id_flusso", length = 50)
    private String idFlusso;

    @Column(name = "data_ora_flusso")
    private LocalDateTime dataOraFlusso;

    @Column(name = "data_regolamento")
    private LocalDateTime dataRegolamento;

    @Column(name = "causale", length = 70)
    private String causale;

    @Column(name = "num_pagamenti")
    private Integer numPagamenti;

    @Column(name = "somma_versata")
    private BigDecimal sommaVersata;

    @Column(name = "id_dominio", length = 11)
    private String idDominio;

    @Column(name = "psp", length = 15)
    private String psp;

    @Column(name = "int_psp", length = 35)
    private String intPsp;

    @Column(name = "unique_id", length = 36)
    private String uniqueId;

    @Column(name = "all_dates", columnDefinition = "text")
    private String allDates;
}
