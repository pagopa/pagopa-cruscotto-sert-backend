package com.nexigroup.pagopa.cruscotto.sert.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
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
@Table(name = "fdr_iuv_rendicontati")
public class FdrIuvRendicontati {

    @Column(name = "date_inserted", nullable = false)
    private LocalDate dateInserted;

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "seq_fdr_iuv_rendicontati")
    @SequenceGenerator(
        name = "seq_fdr_iuv_rendicontati",
        sequenceName = "sq_fdr_iuv_rendicontati",
        allocationSize = 1
    )
    @Column(name = "id", nullable = false)
    private Long id;

    @Column(name = "iuv", length = 35)
    private String iuv;

    @Column(name = "iur", length = 35)
    private String iur;

    @Column(name = "importo")
    private BigDecimal importo;

    @Builder.Default
    @Column(name = "cod_esito")
    private Integer codEsito = 0;

    @Column(name = "data_esito_singolo_pagamento")
    private LocalDateTime dataEsitoSingoloPagamento;

    @Builder.Default
    @Column(name = "idsp")
    private Integer idsp = 0;

    @Column(name = "id_flusso", length = 50)
    private String idFlusso;

    @Column(name = "data_ora_flusso")
    private LocalDateTime dataOraFlusso;

    @Column(name = "pa_emittente_id")
    private Integer paEmittenteId;

    @Column(name = "psp_id")
    private Short pspId;

    @Column(name = "intermediario_psp_id")
    private Short intermediarioPspId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pa_emittente_id", referencedColumnName = "ID", insertable = false, updatable = false)
    private AnagPaEmittente anagPaEmittente;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "psp_id", referencedColumnName = "ID", insertable = false, updatable = false)
    private AnagPsp anagPsp;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
        name = "intermediario_psp_id",
        referencedColumnName = "ID",
        insertable = false,
        updatable = false
    )
    private AnagIntermediarioPsp anagIntermediarioPsp;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "unique_id", referencedColumnName = "unique_id", insertable = false, updatable = false)
    private FdrFlussiRendicontazione flowRevision;

    @Column(name = "unique_id", length = 36)
    private String uniqueId;

    @Column(name = "inserted_timestamp")
    private LocalDateTime insertedTimestamp;

    @Column(name = "ingested_at", nullable = false, insertable = false, updatable = false)
    private Instant ingestedAt;
}
