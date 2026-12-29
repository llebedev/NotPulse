package io.github.pulsecps;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

class PhlProfileTest {
    @TempDir Path folder;
    UUID launcher=UUID.randomUUID(), server=UUID.randomUUID();
    UUID resolve(UUID world) throws Exception {return PhlProfile.resolve(folder,launcher,"Player",world);}
    void legacy(UUID id) throws Exception {
        Files.createFile(folder.resolve(id+".key"));
        Files.writeString(folder.resolve(id+".json"),"{\"join\":true}");
    }
    @Test void oldOfflineJudgeBeforeJoining() throws Exception {
        var old=UUID.nameUUIDFromBytes("OfflinePlayer:Player".getBytes(StandardCharsets.UTF_8));
        legacy(old);
        Files.createFile(folder.resolve(launcher+".key"));
        assertEquals(old,resolve(null));
        assertEquals(old,resolve(old));
    }
    @Test void titleAndCustomServer() throws Exception {
        legacy(server);
        assertEquals(launcher,resolve(null));
        assertFalse(Files.exists(folder.resolve(launcher+".profile")));
        assertEquals(server,resolve(server));
        Files.writeString(folder.resolve(launcher+".profile"),server.toString());
        assertEquals(server,resolve(null));
        assertEquals(server,resolve(launcher));
        Files.delete(folder.resolve(server+".key"));
        assertEquals(server,resolve(null));
    }
    @Test void newRegistrationFromTitle() throws Exception {
        legacy(launcher);
        assertEquals(launcher,resolve(server));
    }
}
