package ru.menshovanton.gachapoint.data.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.models.BannerScheduleItem;
import ru.menshovanton.gachapoint.domain.models.CatalogItem;
import ru.menshovanton.gachapoint.domain.models.CharacterRerunInfo;

public class BannerScheduleRepositoryTest {

    @Test
    public void calculateCharacterRerunHistory_ignoresFutureBanners() {
        LocalDate today = LocalDate.of(2026, 12, 12);

        List<BannerScheduleItem> banners = Arrays.asList(
                new BannerScheduleItem(
                        "past_1",
                        GameType.GENSHIN.getId(),
                        "6.0",
                        1,
                        "2026-09-01",
                        "2026-09-22",
                        "PAST",
                        Collections.singletonList("PastAndFuture"),
                        Collections.emptyList()
                ),
                new BannerScheduleItem(
                        "current_1",
                        GameType.GENSHIN.getId(),
                        "6.3",
                        1,
                        "2026-12-01",
                        "2026-12-22",
                        "CURRENT",
                        Collections.singletonList("CurrentHero"),
                        Collections.emptyList()
                ),
                new BannerScheduleItem(
                        "future_1",
                        GameType.GENSHIN.getId(),
                        "6.4",
                        1,
                        "2027-01-01",
                        "2027-01-21",
                        "ANNOUNCED",
                        Arrays.asList("PastAndFuture", "FutureOnlyHero"),
                        Collections.emptyList()
                )
        );

        List<CatalogItem> catalog = Arrays.asList(
                new CatalogItem("PastAndFuture", "5★", "CHARACTER", false),
                new CatalogItem("CurrentHero", "5★", "CHARACTER", false),
                new CatalogItem("FutureOnlyHero", "5★", "CHARACTER", false)
        );

        List<CharacterRerunInfo> history = BannerScheduleRepository.calculateCharacterRerunHistory(
                GameType.GENSHIN,
                banners,
                catalog,
                today
        );

        assertEquals(3, history.size());

        CharacterRerunInfo futureOnly = findByName(history, "FutureOnlyHero");
        assertEquals(999, futureOnly.getDaysSinceLastRerun());
        assertNull(futureOnly.getLastVersion());

        CharacterRerunInfo pastAndFuture = findByName(history, "PastAndFuture");
        assertEquals(81, pastAndFuture.getDaysSinceLastRerun());
        assertEquals("6.0", pastAndFuture.getLastVersion());

        CharacterRerunInfo current = findByName(history, "CurrentHero");
        assertEquals(-10, current.getDaysSinceLastRerun());
        assertEquals("6.3", current.getLastVersion());
    }

    @Test
    public void calculateCharacterRerunHistory_fallbackIgnoresFutureBanners() {
        LocalDate today = LocalDate.of(2026, 12, 12);

        List<BannerScheduleItem> banners = Arrays.asList(
                new BannerScheduleItem(
                        "past_1",
                        GameType.HSR.getId(),
                        "4.0",
                        1,
                        "2026-10-01",
                        "2026-10-22",
                        "PAST",
                        Collections.singletonList("PastHero"),
                        Collections.emptyList()
                ),
                new BannerScheduleItem(
                        "future_1",
                        GameType.HSR.getId(),
                        "4.2",
                        1,
                        "2026-12-25",
                        "2027-01-15",
                        "ANNOUNCED",
                        Collections.singletonList("FutureHero"),
                        Collections.emptyList()
                )
        );

        List<CharacterRerunInfo> history = BannerScheduleRepository.calculateCharacterRerunHistory(
                GameType.HSR,
                banners,
                Collections.emptyList(),
                today
        );

        assertEquals(1, history.size());
        assertEquals("PastHero", history.get(0).getCharacterNameEn());
        assertEquals(51, history.get(0).getDaysSinceLastRerun());
    }

    private static CharacterRerunInfo findByName(List<CharacterRerunInfo> list, String name) {
        for (CharacterRerunInfo item : list) {
            if (name.equals(item.getCharacterNameEn())) {
                return item;
            }
        }
        throw new AssertionError("Missing character in history: " + name);
    }
}
