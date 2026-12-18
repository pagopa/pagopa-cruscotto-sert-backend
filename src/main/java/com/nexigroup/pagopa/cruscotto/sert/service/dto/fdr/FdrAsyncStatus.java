package com.nexigroup.pagopa.cruscotto.sert.service.dto.fdr;

public enum FdrAsyncStatus {
    PENDING,
    PROCESSING,
    WAITING_RETRY,
    COMPLETED,
    COMPLETED_WITH_WARNING,
    FAILED,
}
