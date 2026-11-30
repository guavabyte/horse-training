package com.gabemorajr.horse_training.session;

import com.gabemorajr.horse_training.client.Client;
import com.gabemorajr.horse_training.horse.Horse;
import com.gabemorajr.horse_training.session.dto.SessionRequest;
import com.gabemorajr.horse_training.session.dto.SessionResponse;
import com.gabemorajr.horse_training.stay.TrainingStay;
import com.gabemorajr.horse_training.stay.TrainingStayRepository;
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
class TrainingSessionServiceTest {

    @Mock
    private TrainingStayRepository stayRepository;
    @Mock
    private TrainingSessionRepository sessionRepository;

    @InjectMocks
    private TrainingSessionService sessionService;

    private Horse gus;
    private Client client;
    private TrainingStay stay;
    private TrainingSession session;

    @BeforeEach
    void setUp() {
        gus = new Horse("Gus", null, null, null, null, null);
        client = new Client("Test", "Client", null, null, null);
        // set IDs
        ReflectionTestUtils.setField(gus, "id", 1L);
        ReflectionTestUtils.setField(client, "id", 10L);

        // An active stay for Gus, arriving Nov 1
        stay = new TrainingStay(gus, client, LocalDate.of(2026, 11, 1),
                new BigDecimal("850.00"), true, null);
        ReflectionTestUtils.setField(stay, "id", 100L);

        // An existing session on Nov 10, for the update, get, and delete tests
        session = new TrainingSession(stay, LocalDate.of(2026, 11, 10), 45, "Groundwork", null);
        ReflectionTestUtils.setField(session, "id", 1000L);
    }

    @Test
    void createSession_sessionDateIsBeforeArrivalDate_throwsBadRequest() {
        // Arrange:
        when(stayRepository.findById(100L)).thenReturn(Optional.of(stay));
        SessionRequest request = new SessionRequest(LocalDate.of(2026, 10, 31),
                null, null, null);
        // Act:
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> sessionService.createSession(100L, request));
        // Assert:
        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(ex.getReason()).contains("2026-11-01");
        // ensure nothing was saved
        verify(sessionRepository, never()).save(any());
    }

    @Test
    void createSession_sessionDateIsSameDayAsArrivalDate_succeeds() {
        // Arrange:
        when(stayRepository.findById(100L)).thenReturn(Optional.of(stay));
        // createSession uses save's return value, so return the session it was given
        when(sessionRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        SessionRequest request = new SessionRequest(LocalDate.of(2026, 11, 1),
                null, null, null);
        // Act:
        SessionResponse response = sessionService.createSession(100L, request);
        // Assert:
        assertThat(response.sessionDate()).isEqualTo(LocalDate.of(2026, 11, 1));
        assertThat(response.stayId()).isEqualTo(100L);
        // ensure save was called
        verify(sessionRepository).save(any());
    }

    @Test
    void createSession_sessionDateIsAfterDepartureDate_throwsBadRequest() {
        // Arrange:
        // end stay with a departure date of November 20, 2026
        stay.end(LocalDate.of(2026, 11, 20));
        when(stayRepository.findById(100L)).thenReturn(Optional.of(stay));
        SessionRequest request = new SessionRequest(LocalDate.of(2026, 11, 21),
                null, null, null);
        // Act:
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> sessionService.createSession(100L, request));
        // Assert:
        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(ex.getReason()).contains("2026-11-20");
        // ensure nothing was saved
        verify(sessionRepository, never()).save(any());
    }

    @Test
    void createSession_sessionDateIsWithinArrivalAndDepartureDatesOfAnEndedStay_succeeds() {
        // Arrange:
        // end stay with a departure date of November 20, 2026
        stay.end(LocalDate.of(2026, 11, 20));
        when(stayRepository.findById(100L)).thenReturn(Optional.of(stay));
        // createSession uses save's return value, so return the session it was given
        when(sessionRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        SessionRequest request = new SessionRequest(LocalDate.of(2026, 11, 19),
                null, null, null);
        // Act:
        SessionResponse response = sessionService.createSession(100L, request);
        // Assert:
        assertThat(response.sessionDate()).isEqualTo(LocalDate.of(2026, 11, 19));
        assertThat(response.stayId()).isEqualTo(100L);
        // ensure save was called
        verify(sessionRepository).save(any());
    }

    @Test
    void createSession_blankFocusAndNotes_storedAsNull() {
        // Arrange:
        when(stayRepository.findById(100L)).thenReturn(Optional.of(stay));
        // createSession uses save's return value, so return the session it was given
        when(sessionRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        SessionRequest request = new SessionRequest(LocalDate.of(2026, 11, 19),
                null, "", "   ");
        // Act:
        SessionResponse response = sessionService.createSession(100L, request);
        // Assert:
        assertThat(response.focus()).isNull();
        assertThat(response.notes()).isNull();
        // ensure save was called
        verify(sessionRepository).save(any());
    }

    @Test
    void listSessions_nonexistentStay_throwsNotFound() {
        // Arrange:
        // no stay with this ID exists
        when(stayRepository.existsById(999L)).thenReturn(false);
        // Act:
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> sessionService.listSessions(999L));
        // Assert:
        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(ex.getReason()).contains("999");
        verify(sessionRepository, never()).findByStayIdOrderBySessionDateDescIdDesc(any());
    }

    @Test
    void updateSession_sessionDateChangedToBeforeArrivalDate_throwsBadRequest() {
        // Arrange:
        when(sessionRepository.findById(1000L)).thenReturn(Optional.of(session));
        SessionRequest request = new SessionRequest(LocalDate.of(2026, 10, 31),
                null, null, null);
        // Act:
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> sessionService.updateSession(1000L, request));
        // Assert:
        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(ex.getReason()).contains("2026-11-01");
        // ensure the session wasn't changed
        assertThat(session.getSessionDate()).isEqualTo(LocalDate.of(2026, 11, 10));
        assertThat(session.getFocus()).isEqualTo("Groundwork");
    }

    @Test
    void deleteSession_nonexistentSession_throwsNotFound() {
        // Arrange:
        // no session with this ID exists
        when(sessionRepository.findById(999L)).thenReturn(Optional.empty());
        // Act:
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> sessionService.deleteSession(999L));
        // Assert:
        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(ex.getReason()).contains("999");
        verify(sessionRepository, never()).delete(any());
    }

    @Test
    void deleteSession_existingSession_deletesIt() {
        // Arrange:
        when(sessionRepository.findById(1000L)).thenReturn(Optional.of(session));
        // Act:
        sessionService.deleteSession(1000L);
        // Assert:
        verify(sessionRepository).delete(session);
    }
}
