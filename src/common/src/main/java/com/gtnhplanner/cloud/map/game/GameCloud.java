package com.gtnhplanner.cloud.map.game;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;

import com.gtnhplanner.GtnhPlanner;
import com.gtnhplanner.api.PlanAPI;

import com.gtnhplanner.compat.nei.NEIClientConfig;

/** The one part of the source's cloud mapping that local plans use: the world's key. */
public final class GameCloud {

    private GameCloud() {}

    /**
     * The world placed machines are kept under: a server by its address (NEI's name for it), so everyone playing there
     * shares them; a single-player world by an id made for it the first time, kept beside its plans. Empty outside a
     * world. Hashed: a plan shared with others never names anyone's server or save.
     */
    public static String worldKey() {
        final String path = NEIClientConfig.getWorldPath();
        if (path == null || path.isEmpty()) return "";
        if (path.startsWith("remote/")) return "server:" + hash(path);
        final File f = new File(
            PlanAPI.getSaveFile()
                .getParentFile(),
            "world-id.txt");
        try {
            if (f.isFile()) {
                final String id = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8).trim();
                if (!id.isEmpty()) return "world:" + id;
            }
            final String id = UUID.randomUUID()
                .toString();
            f.getParentFile()
                .mkdirs();
            Files.write(f.toPath(), id.getBytes(StandardCharsets.UTF_8));
            return "world:" + id;
        } catch (final IOException e) {
            GtnhPlanner.LOG.warn("Could not keep this world's id; its placements go under its name", e);
            return "world:" + hash(path);
        }
    }

    private static String hash(final String addressOrWorld) {
        try {
            return HexFormat.of()
                .formatHex(
                    MessageDigest.getInstance("SHA-256")
                        .digest(addressOrWorld.getBytes(StandardCharsets.UTF_8)))
                .substring(0, 16);
        } catch (final NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
