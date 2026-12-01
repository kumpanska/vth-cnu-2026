package ua.cdu.edu.fotius.fspm.valorant.analytics.domain.repository;

import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.Match;

import java.util.List;

public interface MatchRepository {
    record MatchHistoryRecord(String matchId, String mapName, String result, int deltaRR, String tierStatus) {}

    void save(Match match);
    List<MatchHistoryRecord> findHistoryByPlayerId(String playerId);
}