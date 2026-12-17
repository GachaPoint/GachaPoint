package ru.menshovanton.gachapoint.data.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;

public class JsonDataLoaderTest {

    @Test
    public void isValidCachedJson_rejectsMalformedJsonEvenWithExpectedKeys() {
        String broken = "{\"codes\": [broken}";
        assertFalse(JsonDataLoader.isValidCachedJson(broken, "promocodes_cache.json"));

        String trailingGarbage = "{\"codes\": []} trailing";
        assertFalse(JsonDataLoader.isValidCachedJson(trailingGarbage, "promocodes_cache.json"));

        String valid = "{\"codes\": []}";
        assertTrue(JsonDataLoader.isValidCachedJson(valid, "promocodes_cache.json"));
    }

    @Test
    public void readStream_closesStreamAndEnforcesMaxResponseBytes() throws Exception {
        AtomicBoolean closed = new AtomicBoolean(false);
        byte[] smallBytes = "{\"ok\":true}".getBytes(StandardCharsets.UTF_8);
        InputStream smallStream = new ByteArrayInputStream(smallBytes) {
            @Override
            public void close() throws IOException {
                closed.set(true);
                super.close();
            }
        };

        String result = JsonDataLoader.readStream(smallStream);
        assertEquals("{\"ok\":true}", result);
        assertTrue(closed.get());

        AtomicBoolean oversizedClosed = new AtomicBoolean(false);
        byte[] oversized = new byte[JsonDataLoader.MAX_RESPONSE_BYTES + 1];
        InputStream oversizedStream = new ByteArrayInputStream(oversized) {
            @Override
            public void close() throws IOException {
                oversizedClosed.set(true);
                super.close();
            }
        };

        try {
            JsonDataLoader.readStream(oversizedStream);
            fail("Expected IOException when response exceeds MAX_RESPONSE_BYTES");
        } catch (IOException expected) {
            assertTrue(oversizedClosed.get());
        }
    }
}
