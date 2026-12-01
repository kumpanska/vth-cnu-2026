package ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model;

import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.exception.DomainException;

import java.util.Objects;

public class Match {
    private final MatchId id;
    private final String rosterId;
    private final String mapName;
    private final MatchResult result;
    private final int roundMargin;
    private final PlayerMatchStats playerStats;
    private final RatingOutcome ratingOutcome;

    public Match(
            MatchId id,
            String rosterId,
            String mapName,
            MatchResult result,
            int roundMargin,
            PlayerMatchStats playerStats,
            RatingOutcome ratingOutcome
    ) {
        if (rosterId == null || rosterId.isBlank()) {
            throw new DomainException("INVALID_ROSTER_ID", "RosterId cannot be null or blank");
        }
        if (mapName == null || mapName.isBlank()) {
            throw new DomainException("INVALID_MAP_NAME", "Map name is required");
        }
        this.id = Objects.requireNonNull(id, "MatchId cannot be null");
        this.rosterId = rosterId.trim();
        this.mapName = mapName.trim();
        this.result = Objects.requireNonNull(result, "MatchResult cannot be null");
        this.roundMargin = roundMargin;
        this.playerStats = Objects.requireNonNull(playerStats, "PlayerMatchStats cannot be null");
        this.ratingOutcome = Objects.requireNonNull(ratingOutcome, "RatingOutcome cannot be null");
    }

    public static void ensureRosterReadyForSubmission(String rosterId, String status) {
        if ("ARCHIVED".equals(status)) {
            throw new DomainException(
                    "ROSTER_ALREADY_ARCHIVED",
                    "Match already submitted for roster " + rosterId
            );
        }
        if (!"LOCKED".equals(status)) {
            throw new DomainException(
                    "ROSTER_NOT_LOCKED",
                    "Roster must be LOCKED before match submission (current status: " + status + ")"
            );
        }
    }

    public MatchId getId() {
        return id;
    }

    public String getRosterId() {
        return rosterId;
    }

    public String getMapName() {
        return mapName;
    }

    public MatchResult getResult() {
        return result;
    }

    public int getRoundMargin() {
        return roundMargin;
    }

    public PlayerMatchStats getPlayerStats() {
        return playerStats;
    }

    public RatingOutcome getRatingOutcome() {
        return ratingOutcome;
    }
}