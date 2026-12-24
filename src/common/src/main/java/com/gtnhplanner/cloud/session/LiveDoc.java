package com.gtnhplanner.cloud.session;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import javax.annotation.Nullable;

import com.google.gson.JsonObject;
import com.gtnhplanner.cloud.net.LiveClient;

/** A plan shared live; this port has none (see {@link CloudSession}). */
public final class LiveDoc {

    private LiveDoc() {}

    public String planId(final String kind, final UUID id) {
        return id.toString();
    }

    public boolean known() {
        return true;
    }

    public boolean creating() {
        return false;
    }

    public boolean canUndo() {
        return false;
    }

    public boolean canRedo() {
        return false;
    }

    public boolean inRoom() {
        return false;
    }

    public List<LiveClient.Person> present() {
        return List.of();
    }

    public void addPresenceListener(final Consumer<LiveClient.Presence> listener) {}

    public void removePresenceListener(final Consumer<LiveClient.Presence> listener) {}

    public void addPeopleListener(final Runnable listener) {}

    public void removePeopleListener(final Runnable listener) {}

    public void sendPresence(@Nullable final int[] cursor, final List<String> selection,
        @Nullable final JsonObject view) {}

    @Nullable
    public static int[] onBoard(final JsonObject point) {
        return null;
    }

    @Nullable
    public static JsonObject at(final int x, final int y) {
        return null;
    }

    @Nullable
    public LiveClient.Member owner() {
        return null;
    }

    public List<LiveClient.Member> members() {
        return List.of();
    }
}
