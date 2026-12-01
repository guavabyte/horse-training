package com.guavabyte.horsetraining.stay;

import com.guavabyte.horsetraining.IntegrationTestBase;
import com.guavabyte.horsetraining.client.Client;
import com.guavabyte.horsetraining.client.ClientRepository;
import com.guavabyte.horsetraining.horse.Horse;
import com.guavabyte.horsetraining.horse.HorseRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TrainingStayControllerIntegrationTest extends IntegrationTestBase {

    @Autowired private MockMvc mockMvc;
    @Autowired private HorseRepository horseRepository;
    @Autowired private ClientRepository clientRepository;
    @Autowired private TrainingStayRepository stayRepository;

    private Horse gus;
    private Client client;

    @BeforeEach
    void setUp() {
        // real rows in the test database; database assigns the IDs
        gus = horseRepository.save(new Horse("Gus", null, null, null, null, null));
        client = clientRepository.save(new Client("Test", "Client", null, null, null));
    }

    @Test
    void createStay_validRequest_returnsCreatedWithNames() throws Exception {
        String json = """
                {"horseId": %d, "clientId": %d, "arrivalDate": "2026-11-01",
                 "monthlyRate": 850.00, "feedIncluded": true}
                """.formatted(gus.getId(), client.getId());

        mockMvc.perform(post("/api/stays").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.horseName").value("Gus"))
                .andExpect(jsonPath("$.clientName").value("Test Client"));
    }

    @Test
    void createStay_missingRequiredFields_returnsBadRequest() throws Exception {
        String json = """
                {"horseId": %d}
                """.formatted(gus.getId());

        mockMvc.perform(post("/api/stays")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest());
        assertThat(stayRepository.count()).isZero();
    }

    @Test
    void createStay_secondActiveStayForSameHorse_returnsConflict() throws Exception {
        String json = """
                {"horseId": %d, "clientId": %d, "arrivalDate": "2026-11-01",
                 "monthlyRate": 850.00, "feedIncluded": true}
                """.formatted(gus.getId(), client.getId());
        // create first stay
        mockMvc.perform(post("/api/stays").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated());
        // submit the same request again
        mockMvc.perform(post("/api/stays").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("already in training")));
        // the duplicate wasn't saved: only the first stay exists
        assertThat(stayRepository.count()).isEqualTo(1);
    }

    @Test
    void endStay_validRequest_endsStay() throws Exception {
        // create a stay
        String createJson = """
                {"horseId": %d, "clientId": %d, "arrivalDate": "2026-11-01",
                 "monthlyRate": 850.00, "feedIncluded": true}
                """.formatted(gus.getId(), client.getId());

        MvcResult result = mockMvc.perform(post("/api/stays").contentType(MediaType.APPLICATION_JSON).content(createJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.horseName").value("Gus"))
                .andExpect(jsonPath("$.clientName").value("Test Client"))
                .andReturn();
        // capture stay id
        Long stayId = ((Number) JsonPath.read(result.getResponse().getContentAsString(), "$.id")).longValue();

        // end the stay
        String endJson = """
                {"departureDate": "2026-11-20"}
                """;

        mockMvc.perform(post("/api/stays/{id}/end", stayId).contentType(MediaType.APPLICATION_JSON).content(endJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.departureDate").value("2026-11-20"));
        assertThat(stayRepository.findById(stayId).orElseThrow().isActive()).isFalse();
    }
}