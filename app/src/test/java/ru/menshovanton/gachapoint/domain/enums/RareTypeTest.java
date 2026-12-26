package ru.menshovanton.gachapoint.domain.enums;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class RareTypeTest {

    @Test
    public void from_recognizesLegacyStarAndRankStrings() {
        assertEquals(RareType.LEGENDARY, RareType.from("5★"));
        assertEquals(RareType.LEGENDARY, RareType.from("5"));
        assertEquals(RareType.LEGENDARY, RareType.from("S"));
        assertEquals(RareType.LEGENDARY, RareType.from("s"));
        assertEquals(RareType.LEGENDARY, RareType.from("С"));
        assertEquals(RareType.LEGENDARY, RareType.from("LEGENDARY"));
        assertEquals(RareType.LEGENDARY, RareType.from("S-Rank"));
        assertEquals(RareType.LEGENDARY, RareType.from("S-ранг"));

        assertEquals(RareType.EPIC, RareType.from("4★"));
        assertEquals(RareType.EPIC, RareType.from("4"));
        assertEquals(RareType.EPIC, RareType.from("A"));
        assertEquals(RareType.EPIC, RareType.from("a"));
        assertEquals(RareType.EPIC, RareType.from("А"));
        assertEquals(RareType.EPIC, RareType.from("EPIC"));
        assertEquals(RareType.EPIC, RareType.from("A-Rank"));
        assertEquals(RareType.EPIC, RareType.from("A-ранг"));

        assertEquals(RareType.COMMON, RareType.from("3★"));
        assertEquals(RareType.COMMON, RareType.from("3"));
        assertEquals(RareType.COMMON, RareType.from("B"));
    }

    @Test
    public void from_nullEmptyAndUnknownStrings_fallbackToCommon() {
        assertEquals(RareType.COMMON, RareType.from(null));
        assertEquals(RareType.COMMON, RareType.from(""));
        assertEquals(RareType.COMMON, RareType.from("   "));
        assertEquals(RareType.COMMON, RareType.from("unknown"));
        assertEquals(RareType.COMMON, RareType.from("common"));
        assertEquals(RareType.COMMON, RareType.from("2"));
        assertEquals(RareType.COMMON, RareType.from("C", GameType.ZZZ));
    }
}
