package ua.cdu.edu.fotius.fspm.valorant.analytics.application;

import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.client.exceptions.HttpClientResponseException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ua.cdu.edu.fotius.fspm.valorant.analytics.application.MatchApplicationService.SubmitMatchCommand;
import ua.cdu.edu.fotius.fspm.valorant.analytics.application.MatchApplicationService.SubmitMatchResult;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.exception.DomainException;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.Match;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.repository.MatchRepository;
import ua.cdu.edu.fotius.fspm.valorant.analytics.infrastructure.client.RankCalculatorClient;
import ua.cdu.edu.fotius.fspm.valorant.analytics.infrastructure.client.RosterServiceClient;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class MatchApplicationServiceTest {

    private MatchRepository matchRepository;
    private RankCalculatorClient rankClient;
    private RosterServiceClient rosterClient;
    private MatchApplicationService service;

    @BeforeEach
    void setUp() {
        matchRepository = mock(MatchRepository.class);
        rankClient = mock(RankCalculatorClient.class);
        rosterClient = mock(RosterServiceClient.class);
        service = new MatchApplicationService(matchRepository, rankClient, rosterClient);
    }

    private SubmitMatchCommand validCommand() {
        return new SubmitMatchCommand(
                "r-101", "p-001", "Ascent",
                true, 5, 22, 12, 5, 310, false
        );
    }

    private RosterServiceClient.RosterResponse rosterWithStatus(String status) {
        return new RosterServiceClient.RosterResponse("r-101", "p-001", "Ascent", status, null, null);
    }

    @Test
    void submitMatch_happyPath_calculatesRatingArchivesAndPersists() {
        when(rosterClient.getRoster("r-101", "Bearer token"))
                .thenReturn(rosterWithStatus("LOCKED"));
        when(rankClient.calculateRating(any()))
                .thenReturn(new RankCalculatorClient.RankCalculationResponse(20, "MAINTAINED"));

        SubmitMatchResult result = service.submitMatch(validCommand(), "Bearer token");

        assertNotNull(result.matchId());
        assertEquals(20, result.deltaRR());
        assertEquals("MAINTAINED", result.tierStatus());

        verify(rosterClient).archiveRoster("r-101", "Bearer token");
        verify(matchRepository).save(any(Match.class));
        verify(rosterClient, never()).unarchiveRoster(any(), any());
    }

    @Test
    void submitMatch_whenRosterNotLocked_throwsDomainExceptionAndSkipsExternalCalls() {
        when(rosterClient.getRoster("r-101", "Bearer token"))
                .thenReturn(rosterWithStatus("DRAFT"));

        DomainException ex = assertThrows(DomainException.class,
                () -> service.submitMatch(validCommand(), "Bearer token"));

        assertEquals("ROSTER_NOT_LOCKED", ex.getCode());
        verifyNoInteractions(rankClient);
        verify(rosterClient, never()).archiveRoster(any(), any());
        verifyNoInteractions(matchRepository);
    }

    @Test
    void submitMatch_whenRosterNotFound_throwsRosterNotFoundException() {
        when(rosterClient.getRoster("r-101", "Bearer token"))
                .thenThrow(new HttpClientResponseException("Not found", HttpResponse.status(HttpStatus.NOT_FOUND)));

        DomainException ex = assertThrows(DomainException.class,
                () -> service.submitMatch(validCommand(), "Bearer token"));

        assertEquals("ROSTER_NOT_FOUND", ex.getCode());
        verifyNoInteractions(rankClient, matchRepository);
    }

    @Test
    void submitMatch_whenPersistenceFails_compensatesByUnarchivingRoster() {
        when(rosterClient.getRoster("r-101", "Bearer token"))
                .thenReturn(rosterWithStatus("LOCKED"));
        when(rankClient.calculateRating(any()))
                .thenReturn(new RankCalculatorClient.RankCalculationResponse(20, "MAINTAINED"));
        doThrow(new RuntimeException("DB connection lost"))
                .when(matchRepository).save(any(Match.class));

        DomainException ex = assertThrows(DomainException.class,
                () -> service.submitMatch(validCommand(), "Bearer token"));

        assertEquals("PERSISTENCE_ERROR", ex.getCode());
        verify(rosterClient).archiveRoster("r-101", "Bearer token");
        verify(rosterClient).unarchiveRoster("r-101", "Bearer token");
    }

    @Test
    void getMatchHistory_delegatesToRepository() {
        var expected = List.of(
                new MatchRepository.MatchHistoryRecord("m-1", "Ascent", "WIN", 20, "MAINTAINED")
        );
        when(matchRepository.findHistoryByPlayerId("p-001")).thenReturn(expected);

        List<MatchRepository.MatchHistoryRecord> actual = service.getMatchHistory("p-001");

        assertEquals(expected, actual);
        verify(matchRepository).findHistoryByPlayerId(eq("p-001"));
    }
}