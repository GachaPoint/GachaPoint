package ru.menshovanton.gachapoint.data.repository;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

public class DatabaseRepositoryChunkTest {

    @Test
    public void chunkIds_splitsOver500IntoChunksOfAtMost500() {
        List<Integer> ids = new ArrayList<>(1205);
        for (int i = 1; i <= 1205; i++) {
            ids.add(i);
        }

        List<List<Integer>> chunks = DatabaseRepository.chunkIds(ids);

        assertEquals(3, chunks.size());
        assertEquals(500, chunks.get(0).size());
        assertEquals(500, chunks.get(1).size());
        assertEquals(205, chunks.get(2).size());
        assertEquals(Integer.valueOf(1), chunks.get(0).get(0));
        assertEquals(Integer.valueOf(501), chunks.get(1).get(0));
        assertEquals(Integer.valueOf(1205), chunks.get(2).get(204));
    }
}
