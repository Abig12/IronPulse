package com.ironpulse.app.logic;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.ironpulse.app.model.Exercise;

import org.junit.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ProgressRulesTest {

    @Test
    public void earlyMilestonesAreLogicalAndDense() {
        int[] expected = {5, 10, 15, 20, 25, 30, 40, 50, 60, 75, 100, 125, 150, 175, 200,
                250, 300, 350, 400, 1000, 1250};
        for (int value : expected) {
            assertTrue("expected milestone " + value, ProgressRules.isRepMilestone(value));
        }
        int[] notMilestones = {-5, 0, 1, 4, 6, 9, 11, 14, 16, 24, 26, 35, 45, 55, 70, 80, 99,
                101, 201, 225, 249, 251, 299, 301, 375};
        for (int value : notMilestones) {
            assertFalse("did not expect milestone " + value, ProgressRules.isRepMilestone(value));
        }
    }

    @Test
    public void nextMilestoneAlwaysMovesForward() {
        assertEquals(5, ProgressRules.nextRepMilestone(0));
        assertEquals(5, ProgressRules.nextRepMilestone(4));
        assertEquals(10, ProgressRules.nextRepMilestone(5));
        assertEquals(15, ProgressRules.nextRepMilestone(10));
        assertEquals(40, ProgressRules.nextRepMilestone(30));
        assertEquals(50, ProgressRules.nextRepMilestone(40));
        assertEquals(200, ProgressRules.nextRepMilestone(175));
        assertEquals(250, ProgressRules.nextRepMilestone(200));
        assertEquals(250, ProgressRules.nextRepMilestone(201));
        assertEquals(300, ProgressRules.nextRepMilestone(250));
        assertEquals(550, ProgressRules.nextRepMilestone(525));
    }

    @Test
    public void phrasesExistForAllMilestones() {
        assertEquals("You crushed it!", ProgressRules.phraseFor(10));
        assertEquals("You're on fire!", ProgressRules.phraseFor(20));
        assertEquals("Fifty! That's legendary!", ProgressRules.phraseFor(50));
        assertEquals("One hundred! Absolute machine!", ProgressRules.phraseFor(100));
        for (int reps = 5; reps <= 2000; reps += 5) {
            if (ProgressRules.isRepMilestone(reps)) {
                String phrase = ProgressRules.phraseFor(reps);
                assertNotNull(phrase);
                assertFalse(phrase.trim().isEmpty());
            }
        }
    }

    @Test
    public void everyExerciseHasItsOwnAscendingLadder() {
        for (Exercise exercise : Exercise.values()) {
            List<ProgressRules.TitleTier> tiers = ProgressRules.tiers(exercise);
            assertTrue(exercise + " needs at least 8 tiers", tiers.size() >= 8);
            int previous = 0;
            Set<String> names = new HashSet<>();
            for (ProgressRules.TitleTier tier : tiers) {
                assertTrue(exercise + " thresholds must increase", tier.reps > previous);
                assertFalse(tier.title.trim().isEmpty());
                assertTrue("duplicate title " + tier.title, names.add(tier.title));
                previous = tier.reps;
            }
        }
    }

    @Test
    public void pushUpTitlesUnlockAtExactLifetimeBoundaries() {
        assertEquals("Rookie", ProgressRules.currentTitle(Exercise.PUSH_UP, 0));
        assertEquals("Rookie", ProgressRules.currentTitle(Exercise.PUSH_UP, 9));
        assertEquals("Floor Rookie", ProgressRules.currentTitle(Exercise.PUSH_UP, 10));
        assertEquals("Floor Rookie", ProgressRules.currentTitle(Exercise.PUSH_UP, 24));
        assertEquals("Iron Apprentice", ProgressRules.currentTitle(Exercise.PUSH_UP, 25));
        assertEquals("Steel Pusher", ProgressRules.currentTitle(Exercise.PUSH_UP, 50));
        assertEquals("Floor Crusher", ProgressRules.currentTitle(Exercise.PUSH_UP, 100));
        assertEquals("Gorilla Press", ProgressRules.currentTitle(Exercise.PUSH_UP, 250));
        assertEquals("Atlas Unchained", ProgressRules.currentTitle(Exercise.PUSH_UP, 1000));
        assertEquals("Legend of the Iron Floor", ProgressRules.currentTitle(Exercise.PUSH_UP, 2500));
        assertEquals("Legend of the Iron Floor", ProgressRules.currentTitle(Exercise.PUSH_UP, 99999));
    }

    @Test
    public void ladderIsDifferentForEachExercise() {
        assertEquals("Bar Gripper", ProgressRules.currentTitle(Exercise.PULL_UP, 5));
        assertEquals("Dip Initiate", ProgressRules.currentTitle(Exercise.DIPS, 10));
        assertEquals("Core Cadet", ProgressRules.currentTitle(Exercise.SIT_UP, 15));
        assertEquals("Squat Scout", ProgressRules.currentTitle(Exercise.SQUAT, 15));
        assertEquals("Legend of the Heights", ProgressRules.currentTitle(Exercise.PULL_UP, 5000));
        assertEquals("Legend of the Dip", ProgressRules.currentTitle(Exercise.DIPS, 5000));
        assertEquals("Legend of the Core", ProgressRules.currentTitle(Exercise.SIT_UP, 5000));
        assertEquals("Legend of the Squat", ProgressRules.currentTitle(Exercise.SQUAT, 5000));
    }

    @Test
    public void nextTierSkipsUnlockedLevels() {
        assertEquals(10, ProgressRules.nextTier(Exercise.PUSH_UP, 0).reps);
        assertEquals(10, ProgressRules.nextTier(Exercise.PUSH_UP, 9).reps);
        assertEquals(25, ProgressRules.nextTier(Exercise.PUSH_UP, 10).reps);
        assertEquals(250, ProgressRules.nextTier(Exercise.PUSH_UP, 249).reps);
        assertEquals(2500, ProgressRules.nextTier(Exercise.PUSH_UP, 2499).reps);
        assertNull(ProgressRules.nextTier(Exercise.PUSH_UP, 2500));
    }

    @Test
    public void unlockedBetweenReturnsOnlyNewlyCrossedTiers() {
        List<ProgressRules.TitleTier> first = ProgressRules.unlockedBetween(Exercise.PUSH_UP, 0, 30);
        assertEquals(2, first.size());
        assertEquals("Floor Rookie", first.get(0).title);
        assertEquals("Iron Apprentice", first.get(1).title);

        List<ProgressRules.TitleTier> mid = ProgressRules.unlockedBetween(Exercise.PUSH_UP, 10, 30);
        assertEquals(1, mid.size());
        assertEquals(25, mid.get(0).reps);

        assertTrue(ProgressRules.unlockedBetween(Exercise.PUSH_UP, 25, 25).isEmpty());
        assertTrue(ProgressRules.unlockedBetween(Exercise.PUSH_UP, 30, 9).isEmpty());

        List<ProgressRules.TitleTier> all = ProgressRules.unlockedBetween(Exercise.SQUAT, 0, 5000);
        assertEquals(ProgressRules.tiers(Exercise.SQUAT).size(), all.size());
        List<String> names = new ArrayList<>();
        for (ProgressRules.TitleTier tier : all) {
            names.add(tier.title);
        }
        assertTrue(names.contains("Colossus of Legs"));
        assertTrue(names.contains("Legend of the Squat"));
    }
}
