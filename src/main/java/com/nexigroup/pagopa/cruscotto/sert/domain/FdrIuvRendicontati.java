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

    @Column(name = "id_dominio", length = 11)
    private String idDominio;

    @Column(name = "psp", length = 15)
    private String psp;

    @Column(name = "int_psp", length = 35)
    private String intPsp;

    @Column(name = "unique_id", length = 36)
    private String uniqueId;

    @Column(name = "inserted_timestamp")
    private LocalDateTime insertedTimestamp;
}
