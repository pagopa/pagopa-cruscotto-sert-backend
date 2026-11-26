package com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.hibernate.validator.constraints.UniqueElements;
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
    @UniqueElements
    private List<@NotNull LocalDate> businessDays;
}
