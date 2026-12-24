package com.gtnhplanner.compat.nei;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;

import javax.annotation.Nullable;

import com.gtnhplanner.GtnhPlanner;
import com.gtnhplanner.compat.Platform;

/**
 * NEI Rewrite's chat links: the server (with NEI Rewrite) keeps a payload under a short id, hands it to every player
 * with the mod and puts a line in chat whose click names the id. NEI 1.5.0 has calls for this; on 1.4.2 they are
 * read and sent by name, as GTNH Planner reached into NEI for the same thing.
 */
public final class NeiChat {

    private NeiChat() {}

    /** True when NEI Rewrite is here and the server takes its chat links. */
    public static boolean serverTakesLinks() {
        if (!Platform.isModLoaded("notenoughitems")) return false;
        try {
            return codechicken.nei.api.API.canSendChatLink();
        } catch (final LinkageError older) {
            // NEI 1.4.2: by name below.
        }
        try {
            final Class<?> link = Class.forName("codechicken.nei.net.LinkToServer");
            return (Boolean) platformCall(
                "serverHas",
                link.getField("TYPE")
                    .get(null));
        } catch (final ReflectiveOperationException | LinkageError e) {
            GtnhPlanner.LOG.warn("[compat] this NEI cannot pass links through chat", e);
            return false;
        }
    }

    /** Sends a payload to the server, which announces it in chat; false when this NEI can't. */
    public static boolean send(final String payload) {
        try {
            return codechicken.nei.api.API.sendChatLink(payload);
        } catch (final LinkageError older) {
            // NEI 1.4.2: by name below.
        }
        try {
            final Object packet = Class.forName("codechicken.nei.net.LinkToServer")
                .getConstructor(String.class)
                .newInstance(payload);
            platformCall("sendToServer", packet);
            return true;
        } catch (final ReflectiveOperationException | LinkageError e) {
            GtnhPlanner.LOG.warn("[compat] this NEI cannot pass links through chat", e);
            return false;
        }
    }

    /** The payload NEI kept for a chat line's id, or null. */
    @Nullable
    public static String cached(final String id) {
        if (!Platform.isModLoaded("notenoughitems")) return null;
        try {
            return codechicken.nei.api.API.chatLinkPayload(id)
                .orElse(null);
        } catch (final LinkageError older) {
            // NEI 1.4.2: by name below.
        }
        try {
            final Field field = Class.forName("codechicken.nei.client.ChatLinks")
                .getDeclaredField("CACHE");
            field.setAccessible(true);
            final Map<?, ?> cache = (Map<?, ?>) field.get(null);
            synchronized (cache) {
                return (String) cache.get(id);
            }
        } catch (final ReflectiveOperationException | LinkageError | ClassCastException e) {
            GtnhPlanner.LOG.warn("[compat] could not read NEI's chat links", e);
            return null;
        }
    }

    /** Calls a one-argument method of NEI's Platform interface. */
    private static Object platformCall(final String name, final Object argument) throws ReflectiveOperationException {
        final Method platform = Class.forName("codechicken.nei.NotEnoughItems")
            .getMethod("platform");
        for (final Method method : platform.getReturnType()
            .getMethods()) {
            if (method.getName()
                .equals(name) && method.getParameterCount() == 1) {
                return method.invoke(platform.invoke(null), argument);
            }
        }
        throw new NoSuchMethodException(name);
    }
}
