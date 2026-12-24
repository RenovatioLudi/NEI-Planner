package com.gtnhplanner.cloud.net;

import javax.annotation.Nullable;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

/** The shapes the source's live service speaks in; this port never connects to it. */
public final class LiveClient {

    private LiveClient() {}

    public record Person(String id, String username, String color, String client, String conn) {}

    public record Member(String id, String username) {}

    public record Presence(String doc, String who, String conn, @Nullable JsonObject cursor, JsonArray sel,
        @Nullable JsonObject view) {}
}
