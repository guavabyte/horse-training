package com.guavabyte.horsetraining.stay;

import com.guavabyte.horsetraining.IntegrationTestBase;
import com.guavabyte.horsetraining.client.Client;
import com.guavabyte.horsetraining.client.ClientRepository;
import com.guavabyte.horsetraining.horse.Horse;
import com.guavabyte.horsetraining.horse.HorseRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TrainingStayControllerIntegrationTest extends IntegrationTestBase {

    @Autowired private MockMvc mockMvc;
    @Autowired private HorseRepository horseRepository;
    @Autowired private ClientRepository clientRepository;

    private Horse gus;
    private Client client;

    @BeforeEach
    void setUp() {
        // Real rows in the test database; the database assigns the IDs
        gus = horseRepository.save(new Horse("Gus", null, null, null, null, null));
        client = clientRepository.save(new Client("Test", "Client", null, null, null));
    }

    @Test
    void createStay_validRequest_returnsCreatedWithNames() throws Exception {
        String json = """
                {"horseId": %d, "clientId": %d, "arrivalDate": "2026-11-01",
                 "monthlyRate": 850.00, "feedIncluded": true}
                """.formatted(gus.getId(), client.getId());

        mockMvc.perform(post("/api/stays")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.horseName").value("Gus"))
                .andExpect(jsonPath("$.clientName").value("Test Client"));
    }
}