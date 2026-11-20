package com.nexigroup.pagopa.cruscotto.sert.repository.online;

import com.nexigroup.pagopa.cruscotto.sert.domain.FdrFlussiRendicontazione;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface FdrFlussiRendicontazioneRepository
    extends JpaRepository<FdrFlussiRendicontazione, Long> {
}
