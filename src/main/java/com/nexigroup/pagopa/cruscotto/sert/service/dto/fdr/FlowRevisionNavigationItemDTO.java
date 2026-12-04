package com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FlowRevisionNavigationItemDTO implements Serializable {
    private UUID revisionId;
    private int revisionNumber;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private LocalDateTime insertedTimestamp;
}
