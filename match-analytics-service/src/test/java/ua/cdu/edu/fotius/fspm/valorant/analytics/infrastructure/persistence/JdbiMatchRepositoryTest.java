package ua.cdu.edu.fotius.fspm.valorant.analytics.infrastructure.persistence;

import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.jdbi.v3.core.Jdbi;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.Match;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.MatchId;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.MatchResult;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.PlayerMatchStats;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.RatingOutcome;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.repository.MatchRepository;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@MicronautTest(transactional = false)
class JdbiMatchRepositoryTest {

    @Inject
    JdbiMatchRepository repository;

    @Inject
    Jdbi jdbi;

    @Test
    @DisplayName("GIVEN valid Match aggregate WHEN saved THEN persists to matches & match_players and returns in history")
    void saveAndFindHistoryByPlayerId_persistsAndReadsMatch() {
        String playerId = "p-" + UUID.randomUUID().toString().substring(0, 8);
        MatchId matchId = MatchId.generate();

        Match match = new Match(
                matchId,
                "r-101",
                "Haven",
                MatchResult.WIN,
                6,
                new PlayerMatchStats(playerId, 24, 11, 7, 325, false),
                new RatingOutcome(22, "PROMOTED")
        );

        repository.save(match);

        List<MatchRepository.MatchHistoryRecord> history = repository.findHistoryByPlayerId(playerId);

        assertEquals(1, history.size());
        MatchRepository.MatchHistoryRecord record = history.get(0);
        assertEquals(matchId.value(), record.matchId());
        assertEquals("Haven", record.mapName());
        assertEquals("WIN", record.result());
        assertEquals(22, record.deltaRR());
        assertEquals("PROMOTED", record.tierStatus());
    }

    @Test
    @DisplayName("GIVEN player with no matches WHEN history queried THEN returns empty list")
    void findHistoryByPlayerId_unknownPlayer_returnsEmptyList() {
        List<MatchRepository.MatchHistoryRecord> history =
                repository.findHistoryByPlayerId("p-" + UUID.randomUUID().toString().substring(0, 8));

        assertNotNull(history);
        assertTrue(history.isEmpty());
    }

    @Test
    @DisplayName("GIVEN second insert fails inside transaction WHEN save called THEN rolls back matches insert atomically")
    void save_whenSecondInsertFails_rollsBackTransaction() {
        String matchId = MatchId.generate().value();
        String tooLongPlayerId = "p-" + "x".repeat(100);

        Match brokenMatch = new Match(
                new MatchId(matchId),
                "r-101",
                "Split",
                MatchResult.LOSS,
                -4,
                new PlayerMatchStats(tooLongPlayerId, 10, 18, 2, 140, true),
                new RatingOutcome(-18, "DEMOTED")
        );

        assertThrows(Exception.class, () -> repository.save(brokenMatch));

        Integer matchesCount = jdbi.withHandle(handle ->
                handle.createQuery("SELECT COUNT(*) FROM matches WHERE id = :id")
                        .bind("id", matchId)
                        .mapTo(Integer.class)
                        .one()
        );
        assertEquals(0, matchesCount);
    }
}