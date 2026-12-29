package io.github.pulsecps;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.UUID;

/** Resolve 2.8 profiles before creating an association for the launcher menu. */
final class PhlProfile {
    private static boolean saved(Path folder, UUID id){
        return Files.isRegularFile(folder.resolve(id+".key")) && Files.isRegularFile(folder.resolve(id+".json"));
    }

    static UUID resolve(Path folder, UUID launcher, String name, UUID world) throws IOException {
        Path link=folder.resolve(launcher+".profile");
        if(Files.isRegularFile(link)){
            // If the key was lost, load() creates a fresh key for the same ID.
            // Only a new invitation from the administrator will restore access.
            return UUID.fromString(Files.readString(link).strip());
        }
        UUID offline=UUID.nameUUIDFromBytes(("OfflinePlayer:"+name).getBytes(StandardCharsets.UTF_8));
        if(world!=null && saved(folder,world))return world;
        if(saved(folder,launcher))return launcher;
        if(saved(folder,offline))return offline;
        // A first visit to the title menu must not overwrite an existing server-specific identity.
        return world==null ? launcher : world;
    }
}
