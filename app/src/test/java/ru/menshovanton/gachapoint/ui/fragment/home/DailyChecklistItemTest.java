package ru.menshovanton.gachapoint.ui.fragment.home;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.Test;

public class DailyChecklistItemTest {

    @Test
    public void gsonRoundTrip_usesExplicitSerializedNames() {
        Gson gson = new Gson();
        HomeViewModel.DailyChecklistItem item =
                new HomeViewModel.DailyChecklistItem("item-1", "Spend resin", true);

        String json = gson.toJson(item);
        JsonObject obj = JsonParser.parseString(json).getAsJsonObject();

        assertTrue(obj.has("id"));
        assertTrue(obj.has("title"));
        assertTrue(obj.has("checked"));
        assertEquals("item-1", obj.get("id").getAsString());
        assertEquals("Spend resin", obj.get("title").getAsString());
        assertTrue(obj.get("checked").getAsBoolean());

        HomeViewModel.DailyChecklistItem restored =
                gson.fromJson(json, HomeViewModel.DailyChecklistItem.class);
        assertEquals("item-1", restored.id);
        assertEquals("Spend resin", restored.title);
        assertTrue(restored.checked);
    }
}
