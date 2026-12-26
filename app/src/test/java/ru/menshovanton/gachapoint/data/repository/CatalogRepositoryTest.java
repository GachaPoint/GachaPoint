package ru.menshovanton.gachapoint.data.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.models.CatalogItem;

public class CatalogRepositoryTest {

    @Test
    public void parseJson_populatesCatalogAndAliasLookupIndex() {
        String json = "{"
                + "\"games\":["
                + "{"
                + "\"game_type\":0,"
                + "\"items\":["
                + "{"
                + "\"name_ru\":\"Дилюк\","
                + "\"name_en\":\"Diluc\","
                + "\"rarity\":\"5★\","
                + "\"type\":\"CHARACTER\","
                + "\"is_standard\":true,"
                + "\"aliases\":[\"diluc_ragvindr\"]"
                + "},"
                + "{"
                + "\"name_ru\":\"\","
                + "\"name_en\":\"\""
                + "}"
                + "]"
                + "},"
                + "{"
                + "\"game_type\":2,"
                + "\"items\":["
                + "{"
                + "\"name_ru\":\"Эллен\","
                + "\"name_en\":\"Ellen\","
                + "\"rarity\":\"S\","
                + "\"type\":\"CHARACTER\","
                + "\"is_standard\":false"
                + "}"
                + "]"
                + "}"
                + "]"
                + "}";

        Map<Integer, List<CatalogItem>> catalogTarget = new HashMap<>();
        Map<Integer, Map<String, CatalogItem>> lookupTarget = new HashMap<>();
        CatalogRepository.parseJson(json, catalogTarget, lookupTarget);

        List<CatalogItem> genshinItems = catalogTarget.get(GameType.GENSHIN.getCode());
        assertNotNull(genshinItems);
        assertEquals(1, genshinItems.size());
        assertTrue(genshinItems.get(0).isStandard());
        assertTrue(genshinItems.get(0).isFiveStar());

        Map<String, CatalogItem> genshinLookup = lookupTarget.get(GameType.GENSHIN.getCode());
        assertNotNull(genshinLookup);
        assertNotNull(genshinLookup.get(CatalogRepository.cleanKey("Дилюк")));
        assertNotNull(genshinLookup.get(CatalogRepository.cleanKey("Diluc")));
        assertNotNull(genshinLookup.get(CatalogRepository.cleanKey("diluc_ragvindr")));

        List<CatalogItem> zzzItems = catalogTarget.get(GameType.ZZZ.getCode());
        assertNotNull(zzzItems);
        assertEquals(1, zzzItems.size());
        assertFalse(zzzItems.get(0).isStandard());
    }

    @Test
    public void parseJson_andCleanKey_handleEmptyAndSpecialChars() {
        Map<Integer, List<CatalogItem>> catalogTarget = new HashMap<>();
        Map<Integer, Map<String, CatalogItem>> lookupTarget = new HashMap<>();
        CatalogRepository.parseJson("{}", catalogTarget, lookupTarget);
        assertTrue(catalogTarget.isEmpty());
        assertTrue(lookupTarget.isEmpty());

        assertEquals("ежик123", CatalogRepository.cleanKey("Ёжик-123!"));
        assertEquals("", CatalogRepository.cleanKey(null));
        assertEquals("", CatalogRepository.cleanKey(""));
    }
}
