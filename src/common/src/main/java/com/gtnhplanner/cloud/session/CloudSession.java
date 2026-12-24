package com.gtnhplanner.cloud.session;

import javax.annotation.Nullable;

import com.gtnhplanner.data.flowchart.Graph;
import com.gtnhplanner.data.flowchart.Plan;

/** The source's account plans and live editing are not part of this port: there is never a session. */
public final class CloudSession {

    public enum Status {
        LIVE, CONNECTING, OFFLINE
    }

    private CloudSession() {}

    @Nullable
    public static CloudSession current() {
        return null;
    }

    @Nullable
    public LiveDoc doc(@Nullable final Graph graph) {
        return null;
    }

    public void save(final Plan plan) {}

    public void deleting(final Graph graph) {}

    public boolean shared(final Graph graph) {
        return false;
    }

    public boolean undo(final Graph graph) {
        return false;
    }

    public boolean redo(final Graph graph) {
        return false;
    }

    @Nullable
    public String accountId() {
        return null;
    }

    public void refreshList() {}

    public Status status() {
        return Status.OFFLINE;
    }

    public boolean editsWaiting() {
        return false;
    }
}
