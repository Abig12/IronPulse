package com.ironpulse.app.logic;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.ironpulse.app.model.Exercise;

import org.junit.Test;

import java.util.List;

public class LeaderboardTest {

    @Test
    public void withoutUserScoreBoardHasSevenSortedRivals() {
        List<Leaderboard.Entry> board = Leaderboard.build(Exercise.PUSH_UP, 0, "Alex Morgan");
        assertEquals(7, board.size());
        for (Leaderboard.Entry entry : board) {
            assertFalse(entry.isUser);
        }
        assertEquals(1, board.get(0).rank);
        assertEquals("Aarav Storm", board.get(0).name);
        assertEquals(62, board.get(0).reps);
        assertEquals("Steel Pusher", board.get(0).title);
        assertEquals(7, board.get(6).rank);
        assertSortedDescending(board);
    }

    @Test
    public void userScoreIsInsertedInTheRightPlaceWithTitle() {
        List<Leaderboard.Entry> board = Leaderboard.build(Exercise.PUSH_UP, 40, "Alex Morgan");
        assertEquals(8, board.size());
        assertEquals("Alex Morgan", board.get(2).name);
        assertEquals(40, board.get(2).reps);
        assertEquals(3, board.get(2).rank);
        assertTrue(board.get(2).isUser);
        assertEquals("Iron Apprentice", board.get(2).title);
        assertEquals("Leo Atlas", board.get(3).name);
        assertEquals(35, board.get(3).reps);
        assertSortedDescending(board);
        assertContiguousRanks(board);
    }

    @Test
    public void userWithHighestScoreTakesFirstPlace() {
        List<Leaderboard.Entry> board = Leaderboard.build(Exercise.PUSH_UP, 100, "Alex Morgan");
        assertEquals("Alex Morgan", board.get(0).name);
        assertEquals(1, board.get(0).rank);
        assertTrue(board.get(0).isUser);
        assertEquals("Floor Crusher", board.get(0).title);
        assertEquals("Aarav Storm", board.get(1).name);
        assertEquals(62, board.get(1).reps);
    }

    @Test
    public void tiePutsUserFirstAndKeepsEveryRank() {
        List<Leaderboard.Entry> board = Leaderboard.build(Exercise.PUSH_UP, 48, "Alex Morgan");
        assertEquals(8, board.size());
        assertEquals("Alex Morgan", board.get(1).name);
        assertTrue(board.get(1).isUser);
        assertEquals(2, board.get(1).rank);
        assertEquals("Maya Iron", board.get(2).name);
        assertEquals(3, board.get(2).rank);
        assertContiguousRanks(board);
        assertSortedDescending(board);
    }

    @Test
    public void allExercisesBuildADeviceBoardAndKeepRivalsStable() {
        for (Exercise exercise : Exercise.values()) {
            List<Leaderboard.Entry> rivalsOnly = Leaderboard.build(exercise, 0, "Alex");
            assertEquals(exercise + " should have seven benchmark rivals", 7, rivalsOnly.size());
            assertSortedDescending(rivalsOnly);
            assertContiguousRanks(rivalsOnly);

            List<Leaderboard.Entry> withUser = Leaderboard.build(exercise, 1, "  ");
            assertEquals(8, withUser.size());
            Leaderboard.Entry user = null;
            for (Leaderboard.Entry entry : withUser) {
                if (entry.isUser) {
                    user = entry;
                }
            }
            assertEquals("blank names display as You", "You", user.name);
            assertEquals("Rookie", user.title);
            assertSortedDescending(withUser);
            assertContiguousRanks(withUser);
        }
    }

    private static void assertSortedDescending(List<Leaderboard.Entry> board) {
        for (int i = 1; i < board.size(); i++) {
            assertTrue("reps must not increase down the board",
                    board.get(i - 1).reps >= board.get(i).reps);
        }
    }

    private static void assertContiguousRanks(List<Leaderboard.Entry> board) {
        for (int i = 0; i < board.size(); i++) {
            assertEquals(i + 1, board.get(i).rank);
        }
    }
}
