package ru.menshovanton.gachapoint.ui.fragment.journal;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import ru.menshovanton.gachapoint.domain.enums.BannerType;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.enums.PityStatus;
import ru.menshovanton.gachapoint.domain.models.CatalogItem;
import ru.menshovanton.gachapoint.domain.models.Pull;

public class JournalItemTypeTest {

    @Test
    public void resolveItemTypeForPull_skipsCatalogForCommonAndCachesResults() {
        AtomicInteger lookupCount = new AtomicInteger(0);
        JournalViewModel.CatalogItemLookup lookup = (gameType, name) -> {
            lookupCount.incrementAndGet();
            if ("Furina".equals(name)) {
                return new CatalogItem("Furina", "5★", "CHARACTER", false);
            }
            return null;
        };

        Map<String, String> cache = new HashMap<>();
        Pull commonPull = new Pull(1, "3★", "Debate Club", "2026-05-01",
                BannerType.EVENT.getDbKey(), false, PityStatus.NONE, 1L, null, null, null);

        assertEquals("WEAPON", JournalViewModel.resolveItemTypeForPull(
                commonPull, GameType.GENSHIN, null, lookup, cache));
        assertEquals(0, lookupCount.get());

        Pull fiveStarPull = new Pull(2, "5★", "Furina", "2026-05-02",
                BannerType.EVENT.getDbKey(), true, PityStatus.WIN_50_50, 2L, null, null, null);

        assertEquals("CHARACTER", JournalViewModel.resolveItemTypeForPull(
                fiveStarPull, GameType.GENSHIN, null, lookup, cache));
        assertEquals("CHARACTER", JournalViewModel.resolveItemTypeForPull(
                fiveStarPull, GameType.GENSHIN, null, lookup, cache));
        assertEquals(1, lookupCount.get());
    }
}
