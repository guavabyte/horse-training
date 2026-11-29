package com.gabemorajr.horse_training.stay;
import static org.junit.jupiter.api.Assertions.*;
import com.gabemorajr.horse_training.client.Client;
import com.gabemorajr.horse_training.client.ClientRepository;
import com.gabemorajr.horse_training.horse.Horse;
import com.gabemorajr.horse_training.horse.HorseRepository;
import com.gabemorajr.horse_training.session.TrainingSessionRepository;
import com.gabemorajr.horse_training.stay.dto.EndStayRequest;
import com.gabemorajr.horse_training.stay.dto.StayResponse;
import com.gabemorajr.horse_training.stay.dto.UpdateStayRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TrainingStayServiceTest {

    @Mock private TrainingStayRepository stayRepository;
    @Mock private HorseRepository horseRepository;
    @Mock private ClientRepository clientRepository;
    @Mock private TrainingSessionRepository sessionRepository;

    @InjectMocks
    private TrainingStayService stayService;

    private Horse gus;
    private Horse willow;
    private Client client;
    private TrainingStay stay;

    @BeforeEach
    void setUp() {
        gus = new Horse("Gus", null, null, null, null, null);
        willow = new Horse("Willow", null, null, null, null, null);
        client = new Client("Test", "Client", null, null, null);

        // Entities normally get their IDs from the database. There's no database
        // in a unit test, so set them directly.
        ReflectionTestUtils.setField(gus, "id", 1L);
        ReflectionTestUtils.setField(willow, "id", 2L);
        ReflectionTestUtils.setField(client, "id", 10L);

        // An active stay for Gus, arriving Nov 1
        stay = new TrainingStay(gus, client, LocalDate.of(2026, 11, 1),
                new BigDecimal("850.00"), true, null);
        ReflectionTestUtils.setField(stay, "id", 100L);
    }

    @Test
    void updateStay_activeStaySwitchedToHorseInAnotherActiveStay_throwsConflict() {
        // Arrange: tell each mock what to return for this scenario
        when(stayRepository.findById(100L)).thenReturn(Optional.of(stay));
        when(horseRepository.findById(2L)).thenReturn(Optional.of(willow));
        when(clientRepository.findById(10L)).thenReturn(Optional.of(client));
        // willow is already in another active stay (simulated by the mock)
        when(stayRepository.existsByHorseIdAndDepartureDateIsNull(2L)).thenReturn(true);

        UpdateStayRequest request = new UpdateStayRequest(
                2L, 10L, LocalDate.of(2026, 11, 1),
                new BigDecimal("850.00"), true, null, null);

        // Act: call the method, expecting it to throw
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> stayService.updateStay(100L, request));

        // Assert: the right error, and nothing changed
        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(ex.getReason()).contains("Willow");
        assertThat(stay.getHorse()).isEqualTo(gus);
    }

    @Test
    void updateStay_endedStaySwitchedToHorseInAnotherActiveStay_succeeds() {
        // Arrange:
        // end the stay
        stay.end(LocalDate.of(2026, 11, 22));
        // tell each mock what to return for this scenario
        when(stayRepository.findById(100L)).thenReturn(Optional.of(stay));
        when(horseRepository.findById(2L)).thenReturn(Optional.of(willow));
        when(clientRepository.findById(10L)).thenReturn(Optional.of(client));
        // note: we can omit stubbing willow's active stay since condition
        // will short circuit after checking if current stay is active

        UpdateStayRequest request = new UpdateStayRequest(
                2L, 10L, LocalDate.of(2026, 11, 1),
                new BigDecimal("900.00"), true, null, LocalDate.of(2026, 11, 22));

        // Act: call the method
        StayResponse response = stayService.updateStay(100L, request);

        // Assert: successful update
        assertThat(response.monthlyRate()).isEqualByComparingTo("900.00");
        assertThat(stay.getHorse()).isEqualTo(willow);
        assertThat(response.horseName()).isEqualTo("Willow");
        assertThat(response.departureDate()).isEqualTo(LocalDate.of(2026, 11, 22));
        // verify the repository's existsBy... method was never called, with any argument
        verify(stayRepository, never()).existsByHorseIdAndDepartureDateIsNull(any());
    }

    @Test
    void updateStay_newArrivalDateIsAfterEarliestSession_throwsBadRequest() {
        // Arrange: tell each mock what to return for this scenario
        when(stayRepository.findById(100L)).thenReturn(Optional.of(stay));
        when(horseRepository.findById(1L)).thenReturn(Optional.of(gus));
        when(clientRepository.findById(10L)).thenReturn(Optional.of(client));
        // stub earliest session date to November 2, 2026
        when(sessionRepository.findEarliestSessionDate(100L)).thenReturn(LocalDate.of(2026, 11, 2));

        UpdateStayRequest request = new UpdateStayRequest(
                1L, 10L, LocalDate.of(2026, 11, 3),
                new BigDecimal("850.00"), true, null, null);

        // Act: call the method, expecting it to throw
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> stayService.updateStay(100L, request));

        // Assert: the right error, and nothing changed
        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(ex.getReason()).contains("2026-11-02");
        assertThat(stay.getArrivalDate()).isEqualTo(LocalDate.of(2026, 11, 1));
    }

    @Test
    void updateStay_newArrivalDateIsSameDayAsEarliestSession_succeeds() {
        // Arrange: tell each mock what to return for this scenario
        when(stayRepository.findById(100L)).thenReturn(Optional.of(stay));
        when(horseRepository.findById(1L)).thenReturn(Optional.of(gus));
        when(clientRepository.findById(10L)).thenReturn(Optional.of(client));
        // stub earliest session date to November 2, 2026
        when(sessionRepository.findEarliestSessionDate(100L)).thenReturn(LocalDate.of(2026, 11, 2));

        UpdateStayRequest request = new UpdateStayRequest(
                1L, 10L, LocalDate.of(2026, 11, 2),
                new BigDecimal("850.00"), true, null, null);

        // Act: call the method
        StayResponse response = stayService.updateStay(100L, request);

        // Assert: success
        assertThat(stay.getArrivalDate()).isEqualTo(LocalDate.of(2026, 11, 2));
        assertThat(response.arrivalDate()).isEqualTo(LocalDate.of(2026, 11, 2));
    }

    @Test
    void updateStay_activeStayGivenADepartureDate_throwsConflict() {
        // Arrange: tell each mock what to return for this scenario
        when(stayRepository.findById(100L)).thenReturn(Optional.of(stay));
        when(horseRepository.findById(1L)).thenReturn(Optional.of(gus));
        when(clientRepository.findById(10L)).thenReturn(Optional.of(client));

        UpdateStayRequest request = new UpdateStayRequest(
                1L, 10L, LocalDate.of(2026, 11, 1),
                new BigDecimal("850.00"), true, null, LocalDate.of(2026, 11, 20));

        // Act: call the method, expecting it to throw
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> stayService.updateStay(100L, request));

        // Assert: the right error, and nothing changed
        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(ex.getReason()).contains("end endpoint");
        assertThat(stay.isActive()).isTrue();
    }

    @Test
    void endStay_newDepartureDateIsBeforeLastSession_throwsBadRequest() {
        // Arrange: tell each mock what to return for this scenario
        when(stayRepository.findById(100L)).thenReturn(Optional.of(stay));
        // stub latest session date to November 10, 2026
        when(sessionRepository.findLatestSessionDate(100L)).thenReturn(LocalDate.of(2026, 11, 10));

        EndStayRequest request = new EndStayRequest(LocalDate.of(2026, 11, 8));

        // Act: call the method, expecting it to throw
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> stayService.endStay(100L, request));

        // Assert: the right error, and nothing changed
        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(ex.getReason()).contains("2026-11-10");
        assertThat(stay.isActive()).isTrue();
    }

    @Test
    void endStay_endingAStayTwice_throwsConflict() {
        // Arrange:
        // end the stay
        stay.end(LocalDate.of(2026, 11, 20));
        // repository returns the ended stay
        when(stayRepository.findById(100L)).thenReturn(Optional.of(stay));

        // request to end stay again
        EndStayRequest request = new EndStayRequest(LocalDate.of(2026, 11, 21));

        // Act: call the method, expecting it to throw
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> stayService.endStay(100L, request));

        // Assert: the right error, and nothing changed
        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(ex.getReason()).contains("2026-11-20");
        assertThat(stay.getDepartureDate()).isEqualTo(LocalDate.of(2026, 11, 20));
    }
}