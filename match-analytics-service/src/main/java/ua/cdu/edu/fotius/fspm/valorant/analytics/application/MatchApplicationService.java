package ua.cdu.edu.fotius.fspm.valorant.analytics.application;

import io.micronaut.http.client.exceptions.HttpClientResponseException;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.exception.DomainException;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.Match;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.MatchId;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.MatchResult;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.PlayerMatchStats;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.RatingOutcome;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.repository.MatchRepository;
import ua.cdu.edu.fotius.fspm.valorant.analytics.infrastructure.client.RankCalculatorClient;
import ua.cdu.edu.fotius.fspm.valorant.analytics.infrastructure.client.RosterServiceClient;

import java.util.List;

@Singleton
public class MatchApplicationService {

    private static final Logger log = LoggerFactory.getLogger(MatchApplicationService.class);

    private final MatchRepository matchRepository;
    private final RankCalculatorClient rankClient;
    private final RosterServiceClient rosterClient;

    @Inject
    public MatchApplicationService(
            MatchRepository matchRepository,
            RankCalculatorClient rankClient,
            RosterServiceClient rosterClient
    ) {
        this.matchRepository = matchRepository;
        this.rankClient = rankClient;
        this.rosterClient = rosterClient;
    }

    public record SubmitMatchCommand(
            String rosterId,
            String playerId,
            String mapName,
            boolean isWin,
            int roundMargin,
            int kills,
            int deaths,
            int assists,
            int combatScore,
            boolean isAfk
    ) {}

    public record SubmitMatchResult(String matchId, int deltaRR, String tierStatus) {}

    public SubmitMatchResult submitMatch(SubmitMatchCommand command, String authToken) {
        PlayerMatchStats stats = new PlayerMatchStats(
                command.playerId(),
                command.kills(),
                command.deaths(),
                command.assists(),
                command.combatScore(),
                command.isAfk()
        );

        // 1. Verify roster state (fail-fast)
        RosterServiceClient.RosterResponse roster = fetchRoster(command.rosterId(), authToken);
        Match.ensureRosterReadyForSubmission(command.rosterId(), roster.status());

        // 2. Calculate rating delta
        var rankRes = rankClient.calculateRating(new RankCalculatorClient.RankCalculationRequest(
                command.isWin(),
                command.roundMargin(),
                stats.kills(),
                stats.deaths(),
                stats.assists(),
                stats.combatScore(),
                stats.isAfk()
        ));
        RatingOutcome ratingOutcome = new RatingOutcome(rankRes.deltaRR(), rankRes.tierStatus());
        log.info("Rank calculated for roster {}: deltaRR={}, tierStatus={}",
                command.rosterId(), ratingOutcome.deltaRR(), ratingOutcome.tierStatus());

        // 3. Construct domain aggregate
        Match match = new Match(
                MatchId.generate(),
                command.rosterId(),
                command.mapName(),
                MatchResult.fromWinFlag(command.isWin()),
                command.roundMargin(),
                stats,
                ratingOutcome
        );

        // 4. Archive roster before persisting match
        archiveRoster(command.rosterId(), authToken);

        // 5. Persist match with compensation on failure
        try {
            matchRepository.save(match);
        } catch (Exception e) {
            compensateUnarchive(command.rosterId(), authToken);
            throw new DomainException("PERSISTENCE_ERROR", "Failed to persist match: " + e.getMessage());
        }

        log.info("Match recorded: matchId={}", match.getId().value());
        return new SubmitMatchResult(
                match.getId().value(),
                ratingOutcome.deltaRR(),
                ratingOutcome.tierStatus()
        );
    }

    public List<MatchRepository.MatchHistoryRecord> getMatchHistory(String playerId) {
        return matchRepository.findHistoryByPlayerId(playerId);
    }

    private RosterServiceClient.RosterResponse fetchRoster(String rosterId, String authToken) {
        try {
            return rosterClient.getRoster(rosterId, authToken);
        } catch (HttpClientResponseException e) {
            if (e.getStatus().getCode() == 404) {
                throw new DomainException("ROSTER_NOT_FOUND", "Roster not found for roster " + rosterId);
            }
            throw new DomainException(
                    "ROSTER_VERIFICATION_FAILED",
                    "Could not verify roster status for roster " + rosterId + ": " + e.getMessage()
            );
        } catch (Exception e) {
            throw new DomainException(
                    "ROSTER_VERIFICATION_FAILED",
                    "Could not verify roster status for roster " + rosterId + ": " + e.getMessage()
            );
        }
    }

    private void archiveRoster(String rosterId, String authToken) {
        try {
            rosterClient.archiveRoster(rosterId, authToken);
            log.info("Roster {} archived", rosterId);
        } catch (HttpClientResponseException e) {
            if (e.getStatus().getCode() == 409) {
                log.warn("Roster {} already archived (409), client inconsistent", rosterId);
                throw new DomainException(
                        "ROSTER_ALREADY_ARCHIVED",
                        "Match already submitted for roster " + rosterId
                );
            }
            log.warn("Failed to archive roster {}: {}", rosterId, e.getMessage());
            throw new DomainException(
                    "ROSTER_ARCHIVE_FAILED",
                    "Failed to archive roster " + rosterId + ": " + e.getMessage()
            );
        } catch (Exception e) {
            log.warn("Failed to archive roster {}: {}", rosterId, e.getMessage());
            throw new DomainException(
                    "ROSTER_ARCHIVE_FAILED",
                    "Failed to archive roster " + rosterId + ": " + e.getMessage()
            );
        }
    }

    private void compensateUnarchive(String rosterId, String authToken) {
        try {
            rosterClient.unarchiveRoster(rosterId, authToken);
            log.info("Compensated: roster {} unarchived", rosterId);
        } catch (Exception ignored) {
            log.warn("Compensation failed for roster {}: {}", rosterId, ignored.getMessage());
        }
    }
}