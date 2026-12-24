package com.gtnhplanner.client;

import java.util.LinkedHashMap;
import java.util.Map;

import javax.annotation.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;

import com.gtnhplanner.GtnhPlanner;
import com.gtnhplanner.compat.nei.NeiChat;
import com.gtnhplanner.data.flowchart.Graph;
import com.gtnhplanner.data.flowchart.Plan;
import com.gtnhplanner.data.flowchart.Serializer;

/**
 * A whole plan shared in the game's chat, with no website: it rides on NEI Rewrite's chat link, which the server
 * passes from any player to everyone. The link's payload carries the plan beside a paper item; players with the
 * planner see its line turned into one that opens the plan, others see NEI's own bookmark line.
 */
public final class ChatShare {

    /** The client command a plan's chat line runs when clicked. */
    public static final String COMMAND_NAME = "gtnhplanner_import";

    private static final String LABEL_LINE = "#label ";
    private static final String DATA_LINE = "#gtnhplanner_data ";
    /** The most a payload may take: NEI's packet to the server holds no more. */
    private static final int MAX_PAYLOAD_CHARS = 30_000;
    private static final int MAX_NAME_CHARS = 64;
    private static final String BOOKMARK_COMMAND = "/nei_bookmark ";

    /** The plans in chat lines this session, by the key their line's click names; the newest 50. */
    private static final Map<String, Shared> SHARED = new LinkedHashMap<>(16, 0.75f, true) {

        @Override
        protected boolean removeEldestEntry(final Map.Entry<String, Shared> eldest) {
            return size() > 50;
        }
    };

    /** A plan in a chat line: its name, its code, and the plan its first click made (opened again on the next). */
    private static final class Shared {

        final String name;
        final String data;
        @Nullable
        Graph opened;

        Shared(final String name, final String data) {
            this.name = name;
            this.data = data;
        }
    }

    private ChatShare() {}

    /**
     * Sends {@code graph} to the chat as a link everyone on the server can open.
     *
     * @return null once sent, or what stopped it, as a notice to show
     */
    @Nullable
    public static String send(final Graph graph) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return "Join a world to share a plan in chat";
        if (!NeiChat.serverTakesLinks()) return "This server can't pass plans through chat";
        final String payload = LABEL_LINE + nameOf(graph)
            + '\n'
            + DATA_LINE
            + Serializer.encodeShared(graph)
            + "\nminecraft:paper 1 0 - 1 -\n";
        if (payload.length() > MAX_PAYLOAD_CHARS) return "This plan is too big for chat: copy its code instead";
        return NeiChat.send(payload) ? null : "This NEI can't pass plans through chat";
    }

    /** A chat line as it shows: one carrying a plan becomes one that opens it, any other stays itself. */
    public static Component received(final Component message) {
        final String id = bookmarkId(message);
        if (id == null) return message;
        final String payload = NeiChat.cached(id);
        if (payload == null) return message;
        String name = "Shared plan";
        String data = null;
        for (final String line : payload.split("\n")) {
            if (line.startsWith(LABEL_LINE)) name = line.substring(LABEL_LINE.length())
                .trim();
            else if (line.startsWith(DATA_LINE)) data = line.substring(DATA_LINE.length())
                .trim();
        }
        if (data == null) return message;
        SHARED.put(id, new Shared(name, data));
        final String full = message.getString();
        final int end = full.indexOf("> ");
        final String sender = full.startsWith("<") && end > 0 ? full.substring(1, end) : "Someone";
        return line(sender, name, id);
    }

    /** The line players with the planner see: who shared which plan, the name a link that opens it. */
    private static Component line(final String sender, final String name, final String key) {
        final Component hover = Component.literal("Click to open it in your planner");
        final String command = "/" + COMMAND_NAME + " " + key;
        final Component link = Component.literal("[" + name + "]")
            .withStyle(
                style -> style.withColor(ChatFormatting.AQUA)
                    //#if <=1.21.1
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hover)));
                    //#else
                    .withClickEvent(new ClickEvent.RunCommand(command))
                    .withHoverEvent(new HoverEvent.ShowText(hover)));
                    //#endif
        return Component.literal(sender + " shared the plan ")
            .withStyle(ChatFormatting.GRAY)
            .append(link);
    }

    /** The id NEI's bookmark link in {@code message} names, or null. */
    @Nullable
    private static String bookmarkId(final Component message) {
        final ClickEvent click = message.getStyle()
            .getClickEvent();
        //#if <=1.21.1
        if (click != null && click.getAction() == ClickEvent.Action.RUN_COMMAND
            && click.getValue()
                .startsWith(BOOKMARK_COMMAND)) {
            return click.getValue()
                .substring(BOOKMARK_COMMAND.length())
                .trim();
        }
        //#else
        if (click instanceof final ClickEvent.RunCommand run && run.command()
            .startsWith(BOOKMARK_COMMAND)) {
            return run.command()
                .substring(BOOKMARK_COMMAND.length())
                .trim();
        }
        //#endif
        for (final Component sibling : message.getSiblings()) {
            final String id = bookmarkId(sibling);
            if (id != null) return id;
        }
        return null;
    }

    /** The command each loader registers on the client. */
    public static <S> LiteralArgumentBuilder<S> command() {
        return LiteralArgumentBuilder.<S>literal(COMMAND_NAME)
            .then(
                RequiredArgumentBuilder.<S, String>argument("key", StringArgumentType.word())
                    .executes(context -> {
                        final String problem = open(StringArgumentType.getString(context, "key"));
                        final net.minecraft.client.player.LocalPlayer player = Minecraft.getInstance().player;
                        if (problem != null && player != null) {
                            player.sendSystemMessage(
                                Component.literal(problem)
                                    .withStyle(ChatFormatting.RED));
                        }
                        return 1;
                    }));
    }

    /**
     * Adds the plan a chat line's click names as a new plan and opens the planner on it.
     *
     * @return null once it is on its way, or what went wrong, for the chat
     */
    @Nullable
    private static String open(final String key) {
        final Shared shared = SHARED.get(key);
        if (shared == null) return "That plan is gone: ask for it again";
        if (com.gtnhplanner.compat.jei.JeiAccess.runtime() == null) {
            return "Recipes are still loading. Try again in a moment.";
        }
        final Plan plans = Plan.getInstance();
        final int already = indexOf(plans, shared.opened);
        if (already >= 0) {
            plans.setActiveIndex(already);
            GtnhPlanner.openSoon();
            return null;
        }
        final Graph graph;
        try {
            graph = Serializer.decode(shared.data);
        } catch (final RuntimeException e) {
            GtnhPlanner.LOG.warn("Could not read a plan shared in chat", e);
            return "That plan could not be read";
        }
        if (graph.getName() == null || graph.getName()
            .isBlank()) graph.setName(shared.name);
        com.gtnhplanner.importer.game.FactoryFlowImport.addAsSlot(graph);
        shared.opened = graph;
        GtnhPlanner.openSoon();
        return null;
    }

    private static int indexOf(final Plan plans, @Nullable final Graph graph) {
        if (graph == null) return -1;
        for (int i = 0; i < plans.getGraphs()
            .size(); i++)
            if (plans.getGraphs()
                .get(i) == graph) return i;
        return -1;
    }

    /** The plan's name for the link: one line, no colour codes. */
    private static String nameOf(final Graph graph) {
        final String name = graph.getName() == null ? ""
            : ChatFormatting.stripFormatting(graph.getName())
                .replace('\n', ' ')
                .trim();
        if (name.isEmpty()) return "Shared plan";
        return name.length() > MAX_NAME_CHARS ? name.substring(0, MAX_NAME_CHARS) : name;
    }
}
