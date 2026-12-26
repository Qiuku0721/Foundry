package cn.epicmc.foundry.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseManagerTest {
    @Test
    void savesLatestSnapshotAndDeletesAcrossRestarts(@TempDir Path dir) throws Exception {
        var file = dir.resolve("blocks.db");
        var log = Logger.getAnonymousLogger();
        var pos = new DatabaseManager.Position(UUID.randomUUID(), -17, 45, -1);
        var id = UUID.randomUUID();
        var row = new DatabaseManager.Row(pos, id, "test:block", "ACTIVE");
        try (var db = new DatabaseManager(file, log)) {
            db.put(new DatabaseManager.Row(pos, id, "test:block", "IDLE"));
            db.flush();
            db.put(row);
        }
        try (var db = new DatabaseManager(file, log)) {
            assertEquals(java.util.List.of(row), db.rows(pos.world(), -2, -1));
            assertTrue(db.rows(pos.world(), -1, -1).isEmpty());
            db.delete(pos);
        }
        try (var db = new DatabaseManager(file, log)) {
            assertTrue(db.chunks().isEmpty());
        }
    }

    @Test
    void concurrentRegionsDoNotLoseWrites(@TempDir Path dir) throws Exception {
        var world = UUID.randomUUID();
        var file = dir.resolve("blocks.db");
        var log = Logger.getAnonymousLogger();
        try (var db = new DatabaseManager(file, log)) {
            IntStream.range(0, 128).parallel().forEach(x -> db.put(new DatabaseManager.Row(
                new DatabaseManager.Position(world, x, 64, 0), UUID.randomUUID(), "test:block", "IDLE")));
        }
        try (var db = new DatabaseManager(file, log)) {
            assertEquals(8, db.chunks().size());
            for (int x = 0; x < 8; x++) assertEquals(16, db.rows(world, x, 0).size());
        }
    }

    @Test
    void upgradesOriginalBlockRowsWithoutLosingIdentity(@TempDir Path dir) throws Exception {
        var file = dir.resolve("original.db");
        UUID world = UUID.randomUUID(), id = UUID.randomUUID();
        try (var connection = java.sql.DriverManager.getConnection("jdbc:sqlite:" + file);
             var sql = connection.createStatement()) {
            sql.execute("CREATE TABLE blocks_v1(world TEXT,x INTEGER,y INTEGER,z INTEGER,id TEXT,"
                + "definition TEXT,state TEXT,PRIMARY KEY(world,x,y,z))");
            sql.execute("INSERT INTO blocks_v1 VALUES('" + world + "',0,60,0,'" + id + "','test:block','IDLE')");
        }
        try (var db = new DatabaseManager(file, Logger.getAnonymousLogger())) {
            var row = db.rows(world, 0, 0).getFirst();
            assertEquals(id, row.id());
            assertEquals("", row.payload());
        }
    }
}
