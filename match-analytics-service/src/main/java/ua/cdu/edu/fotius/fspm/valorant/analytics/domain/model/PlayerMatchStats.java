package ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model;

import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.exception.DomainException;

public record PlayerMatchStats(
        String playerId,
        int kills,
        int deaths,
        int assists,
        int combatScore,
        boolean isAfk
) {
    public PlayerMatchStats {
        if (playerId == null || playerId.isBlank()) {
            throw new DomainException("INVALID_PLAYER_ID", "PlayerId cannot be null or blank");
        }
        if (kills < 0 || deaths < 0 || assists < 0) {
            throw new DomainException("INVALID_KDA", "Kills, deaths, and assists cannot be negative");
        }
        if (combatScore < 0) {
            throw new DomainException("INVALID_COMBAT_SCORE", "Combat score cannot be negative");
        }
        playerId = playerId.trim();
    }
}