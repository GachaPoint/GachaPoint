package ru.menshovanton.gachapoint.data.db;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

public class DatabaseImporterTest {

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    @Test
    public void isValidSqliteHeader_acceptsValidSqlite3HeaderAndRejectsOthers() throws Exception {
        File validDb = tempFolder.newFile("valid.db");
        try (FileOutputStream fos = new FileOutputStream(validDb)) {
            fos.write("SQLite format 3\000extra_bytes_here".getBytes(StandardCharsets.US_ASCII));
        }
        assertTrue(DatabaseImporter.isValidSqliteHeader(validDb));

        File tooShort = tempFolder.newFile("short.db");
        try (FileOutputStream fos = new FileOutputStream(tooShort)) {
            fos.write("SQLite".getBytes(StandardCharsets.US_ASCII));
        }
        assertFalse(DatabaseImporter.isValidSqliteHeader(tooShort));

        File invalidMagic = tempFolder.newFile("invalid.db");
        try (FileOutputStream fos = new FileOutputStream(invalidMagic)) {
            fos.write("Not a SQLite file at all!".getBytes(StandardCharsets.US_ASCII));
        }
        assertFalse(DatabaseImporter.isValidSqliteHeader(invalidMagic));

        File missing = new File(tempFolder.getRoot(), "does_not_exist.db");
        assertFalse(DatabaseImporter.isValidSqliteHeader(missing));
        assertFalse(DatabaseImporter.isValidSqliteHeader(null));
    }
}
