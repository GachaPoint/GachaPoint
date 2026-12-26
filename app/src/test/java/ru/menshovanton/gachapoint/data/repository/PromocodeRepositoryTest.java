package ru.menshovanton.gachapoint.data.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.models.PromoCode;

public class PromocodeRepositoryTest {

    @Test
    public void parseJson_parsesFiltersAndSanitizesCodes() {
        String json = "{"
                + "\"codes\":["
                + "{"
                + "\"id\":\"p1\","
                + "\"game_type\":0,"
                + "\"code\":\" genshingift \","
                + "\"rewards_description_ru\":\"60 Камней Истока\","
                + "\"rewards_description_en\":\"60 Primogems\","
                + "\"reward_types\":[\"PRIMOGEMS\"],"
                + "\"status\":\"ACTIVE\","
                + "\"expires_at\":null,"
                + "\"is_stream\":true,"
                + "\"is_active\":true"
                + "},"
                + "{"
                + "\"id\":\"p2\","
                + "\"game_type\":1,"
                + "\"code\":\"STARRAILGIFT\","
                + "\"rewards_description_en\":\"50 Stellar Jade\","
                + "\"is_active\":false"
                + "},"
                + "{"
                + "\"id\":\"p3\","
                + "\"game_type\":0,"
                + "\"code\":\"bad code!@#\""
                + "}"
                + "]"
                + "}";

        List<PromoCode> all = PromocodeRepository.parseJson(json, -1);
        assertEquals(2, all.size());
        assertEquals("GENSHINGIFT", all.get(0).getCode());
        assertEquals("60 Камней Истока", all.get(0).getRewardsDescription());
        assertTrue(all.get(0).isStream());
        assertTrue(all.get(0).isActive());
        assertNull(all.get(0).getExpiresAt());

        assertEquals("STARRAILGIFT", all.get(1).getCode());
        assertEquals("50 Stellar Jade", all.get(1).getRewardsDescription());
        assertFalse(all.get(1).isActive());

        List<PromoCode> hsrOnly = PromocodeRepository.parseJson(json, GameType.HSR.getCode());
        assertEquals(1, hsrOnly.size());
        assertEquals("p2", hsrOnly.get(0).getId());
    }

    @Test
    public void parseJson_handlesEmptyOrMissingCodesGracefully() {
        assertTrue(PromocodeRepository.parseJson(null, -1).isEmpty());
        assertTrue(PromocodeRepository.parseJson("   ", -1).isEmpty());
        assertTrue(PromocodeRepository.parseJson("{}", -1).isEmpty());
    }
}
