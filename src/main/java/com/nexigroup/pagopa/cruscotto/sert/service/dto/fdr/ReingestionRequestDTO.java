package com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReingestionRequestDTO implements Serializable {
    @NotEmpty
    @Size(max = 366)
    private List<@NotNull LocalDate> businessDays;

    @NotBlank
    @Size(min = 5, max = 255)
    private String reason;
}
