package ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model;

import org.junit.jupiter.api.Test;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.exception.DomainException;

import static org.junit.jupiter.api.Assertions.*;

class MatchTest {

    private PlayerMatchStats sampleStats() {
        return new PlayerMatchStats("p-001", 22, 12, 5, 310, false);
    }

    private RatingOutcome sampleOutcome() {
        return new RatingOutcome(20, "MAINTAINED");
    }

    @Test
    void constructor_validArguments_createsMatchAndTrimsStrings() {
        MatchId id = MatchId.generate();
        Match match = new Match(
                id,
                "  r-101  ",
                "  Ascent  ",
                MatchResult.WIN,
                5,
                sampleStats(),
                sampleOutcome()
        );

        assertEquals(id, match.getId());
        assertEquals("r-101", match.getRosterId());
        assertEquals("Ascent", match.getMapName());
        assertEquals(MatchResult.WIN, match.getResult());
        assertEquals(5, match.getRoundMargin());
        assertEquals("p-001", match.getPlayerStats().playerId());
        assertEquals(20, match.getRatingOutcome().deltaRR());
    }

    @Test
    void constructor_blankOrNullRosterId_throwsInvalidRosterId() {
        DomainException nullEx = assertThrows(DomainException.class, () -> new Match(
                MatchId.generate(), null, "Ascent",
                MatchResult.WIN, 5, sampleStats(), sampleOutcome()
        ));
        assertEquals("INVALID_ROSTER_ID", nullEx.getCode());

        DomainException blankEx = assertThrows(DomainException.class, () -> new Match(
                MatchId.generate(), "   ", "Ascent",
                MatchResult.WIN, 5, sampleStats(), sampleOutcome()
        ));
        assertEquals("INVALID_ROSTER_ID", blankEx.getCode());
    }

    @Test
    void constructor_blankOrNullMapName_throwsInvalidMapName() {
        DomainException nullEx = assertThrows(DomainException.class, () -> new Match(
                MatchId.generate(), "r-101", null,
                MatchResult.WIN, 5, sampleStats(), sampleOutcome()
        ));
        assertEquals("INVALID_MAP_NAME", nullEx.getCode());

        DomainException blankEx = assertThrows(DomainException.class, () -> new Match(
                MatchId.generate(), "r-101", "  ",
                MatchResult.WIN, 5, sampleStats(), sampleOutcome()
        ));
        assertEquals("INVALID_MAP_NAME", blankEx.getCode());
    }

    @Test
    void ensureRosterReadyForSubmission_lockedStatus_succeeds() {
        assertDoesNotThrow(() -> Match.ensureRosterReadyForSubmission("r-101", "LOCKED"));
    }

    @Test
    void ensureRosterReadyForSubmission_archivedStatus_throwsRosterAlreadyArchived() {
        DomainException ex = assertThrows(DomainException.class,
                () -> Match.ensureRosterReadyForSubmission("r-101", "ARCHIVED"));

        assertEquals("ROSTER_ALREADY_ARCHIVED", ex.getCode());
    }

    @Test
    void ensureRosterReadyForSubmission_draftOrOtherStatus_throwsRosterNotLocked() {
        DomainException draftEx = assertThrows(DomainException.class,
                () -> Match.ensureRosterReadyForSubmission("r-101", "DRAFT"));
        assertEquals("ROSTER_NOT_LOCKED", draftEx.getCode());

        DomainException nullEx = assertThrows(DomainException.class,
                () -> Match.ensureRosterReadyForSubmission("r-101", null));
        assertEquals("ROSTER_NOT_LOCKED", nullEx.getCode());
    }
}