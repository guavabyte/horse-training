package com.guavabyte.horsetraining.stay;

import com.guavabyte.horsetraining.IntegrationTestBase;
import com.guavabyte.horsetraining.client.Client;
import com.guavabyte.horsetraining.client.ClientRepository;
import com.guavabyte.horsetraining.horse.Horse;
import com.guavabyte.horsetraining.horse.HorseRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TrainingStayRepositoryIntegrationTest extends IntegrationTestBase {

    @Autowired private HorseRepository horseRepository;
    @Autowired private ClientRepository clientRepository;
    @Autowired private TrainingStayRepository stayRepository;

    @Test
    void secondActiveStayForSameHorse_isRejectedByDatabase() {
        // Arrange: real rows in a real database
        Horse gus = horseRepository.save(new Horse("Gus", null, null, null, null, null));
        Client client = clientRepository.save(new Client("Test", "Client", null, null, null));
        stayRepository.saveAndFlush(new TrainingStay(gus, client,
                LocalDate.of(2026, 11, 1), new BigDecimal("850.00"), true, null));

        // Act + Assert: bypass the service entirely, so only the database's
        // unique index stands in the way
        assertThatThrownBy(() -> stayRepository.saveAndFlush(new TrainingStay(gus, client,
                LocalDate.of(2026, 11, 5), new BigDecimal("850.00"), true, null)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}