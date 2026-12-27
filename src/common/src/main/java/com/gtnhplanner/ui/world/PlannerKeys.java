package com.gtnhplanner.ui.world;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.client.KeyMapping;

import com.mojang.blaze3d.platform.InputConstants;

import com.gtnhplanner.compat.mc.Minecraft;
import com.gtnhplanner.ui.PlannerSettings;
import com.gtnhplanner.ui.sound.Sfx;

/**
 * The planner's keys while playing, in Minecraft's Controls under GTNH Planner: the minimap (show, zoom, pan,
 * re-centre), the pin list, the plan over the world, placing a card on the block looked at, task locations, and the keys
 * held with sneak to adjust a placed machine. The sneak keys are read by their code, so they take no key from anything
 * else; on Fabric 1.20.1 and 1.21.1 that is the work of fabric/mixin/KeyMappingMixin.
 */
public final class PlannerKeys {

    private PlannerKeys() {}

    /** A key as the settings name it: its binding's, once bound, else its default. */
    public static final class Key {

        private final String fallback;
        private final int code;
        private final String id;
        @Nullable
        private KeyMapping mapping;
        /** Whether it was down at the last tick, and whether it went down since the one before. */
        private boolean was, edge;

        private Key(final String id, final int code, final String fallback) {
            this.id = id;
            this.code = code;
            this.fallback = fallback;
        }

        /** The key as people say it ("N", "]", "Up"); "(none)" when it is set to none. */
        public String name() {
            if (mapping == null) return fallback;
            return mapping.isUnbound() ? "(none)" : keyLabel(mapping);
        }

        private boolean pressed() {
            return mapping != null && mapping.consumeClick();
        }

        private boolean down() {
            return mapping != null && mapping.isDown();
        }

        /** Its key as bound, or null when it has none. */
        @Nullable
        private InputConstants.Key bound() {
            return mapping == null || mapping.isUnbound() ? null : InputConstants.getKey(keyName(mapping));
        }

        /** Reads the key itself, whatever the game's key table says. */
        private void poll() {
            final InputConstants.Key k = bound();
            final boolean down;
            if (k == null) {
                down = false;
            } else if (k.getType() == InputConstants.Type.MOUSE) {
                //#if >=26.4
                down = down();
                //#else
                down = Minecraft.getMinecraft()
                    .isMouseDown(k.getValue()) && modifierHeld(mapping);
                //#endif
            //#if <=26.2
            } else if (k.getType() == InputConstants.Type.SCANCODE) {
                down = down();
            //#endif
            } else {
                down = Minecraft.getMinecraft()
                    .isKeyDown(k.getValue()) && modifierHeld(mapping);
            }
            edge = down && !was;
            was = down;
        }

        /** Whether it went down since the last tick. */
        boolean went() {
            return edge;
        }
    }

    public static final Key MINIMAP = key("minimap", InputConstants.KEY_N, "N"),
        ZOOM_IN = key("minimapZoomIn", InputConstants.KEY_RBRACKET, "]"),
        ZOOM_OUT = key("minimapZoomOut", InputConstants.KEY_LBRACKET, "["),
        PIN_LIST = key("pinList", -1, "(none)"), AR = key("ar", InputConstants.KEY_Y, "Y"),
        // 1.7.10 used L, which opens Advancements now.
        LINK = key("link", InputConstants.KEY_K, "K"), TASK_SHOW = key("taskShow", -1, "(none)"),
        ROTATE = key("rotate", InputConstants.KEY_R, "R"), PICK_UP = key("pickUp", InputConstants.KEY_G, "G"),
        REMOVE = key("remove", InputConstants.KEY_DELETE, "Del"), FOCUS = key("focus", InputConstants.KEY_U, "U"),
        LABELS = key("labels", InputConstants.KEY_I, "I");
    private static final Key PAN_UP = key("minimapUp", InputConstants.KEY_UP, "Up"),
        PAN_DOWN = key("minimapDown", InputConstants.KEY_DOWN, "Down"),
        PAN_LEFT = key("minimapLeft", InputConstants.KEY_LEFT, "Left"),
        PAN_RIGHT = key("minimapRight", InputConstants.KEY_RIGHT, "Right"),
        RECENTRE = key("minimapRecentre", -1, "(none)");
    /** The keys read by their code. */
    private static final Key[] BY_CODE = { ROTATE, PICK_UP, REMOVE, FOCUS, LABELS };

    private static Key key(final String id, final int code, final String fallback) {
        return new Key(id, code, fallback);
    }

    /** The keys that do something here, to register: the loader adds them to Controls. */
    //#if <=1.21.1
    public static List<KeyMapping> create(final String category) {
    //#else
    public static List<KeyMapping> create(final KeyMapping.Category category) {
    //#endif
        final Key[] keys = { MINIMAP, ZOOM_IN, ZOOM_OUT, PAN_UP, PAN_DOWN, PAN_LEFT, PAN_RIGHT, RECENTRE, AR, LINK,
            PIN_LIST, TASK_SHOW, ROTATE, PICK_UP, REMOVE, FOCUS, LABELS };
        final List<KeyMapping> out = new java.util.ArrayList<>();
        for (final Key k : keys) {
            //#if <=26.2
            final InputConstants.Type type = InputConstants.Type.KEYSYM;
            //#else
            final InputConstants.Type type = InputConstants.Type.KEYBOARD;
            //#endif
            k.mapping = new KeyMapping("key.neiplanner." + k.id, type,
                k.code < 0 ? InputConstants.UNKNOWN.getValue() : k.code, category);
            out.add(k.mapping);
        }
        return out;
    }

    public static String label(final Key key) {
        return key.name();
    }

    public static String held(final Key key) {
        return sneakName() + "+" + label(key);
    }

    /** The sneak key as people say it: Shift, Ctrl or Alt, else the game's name for it. */
    static String sneakName() {
        return keyLabel(net.minecraft.client.Minecraft.getInstance().options.keyShift);
    }

    /** The bound key's name alone: newer NeoForge saves a modifier after it, as in "key.mouse.middle:CONTROL". */
    private static String keyName(final KeyMapping mapping) {
        final String saved = mapping.saveString();
        final int colon = saved.indexOf(':');
        return colon < 0 ? saved : saved.substring(0, colon);
    }

    /** The Ctrl, Shift or Alt that Forge and NeoForge bind along with a key, or null: Fabric has none. */
    @Nullable
    private static Enum<?> modifier(final KeyMapping mapping) {
        try {
            final Enum<?> modifier = (Enum<?>) mapping.getClass()
                .getMethod("getKeyModifier")
                .invoke(mapping);
            return "NONE".equals(modifier.name()) ? null : modifier;
        } catch (final ReflectiveOperationException e) {
            return null;
        }
    }

    /** Whether the key's modifier is down, as the loader itself asks it; true for a key without one. */
    private static boolean modifierHeld(final KeyMapping mapping) {
        final Enum<?> modifier = modifier(mapping);
        if (modifier == null) return true;
        for (final java.lang.reflect.Method method : modifier.getDeclaringClass()
            .getMethods()) {
            if (!"isActive".equals(method.getName()) || method.getParameterCount() != 1) continue;
            try {
                return (Boolean) method.invoke(modifier, (Object) null);
            } catch (final ReflectiveOperationException e) {
                return false;
            }
        }
        return false;
    }

    /**
     * A key's name as people say it: punctuation as itself, Ctrl, Shift and Alt, else the game's. With a modifier the
     * game's name is used, which says both.
     */
    private static String keyLabel(final KeyMapping mapping) {
        if (modifier(mapping) != null) return mapping.getTranslatedKeyMessage()
            .getString();
        final String bound = keyName(mapping);
        if (bound.endsWith("left.bracket")) return "[";
        if (bound.endsWith("right.bracket")) return "]";
        if (bound.endsWith(".minus")) return "-";
        if (bound.endsWith(".equal")) return "=";
        if (bound.endsWith(".comma")) return ",";
        if (bound.endsWith(".period")) return ".";
        if (bound.endsWith(".slash")) return "/";
        if (bound.endsWith("shift")) return "Shift";
        if (bound.endsWith("control")) return "Ctrl";
        if (bound.endsWith("alt")) return "Alt";
        if (bound.endsWith("keyboard.delete")) return "Del";
        if (bound.endsWith("keyboard.up")) return "Up";
        if (bound.endsWith("keyboard.down")) return "Down";
        if (bound.endsWith("keyboard.left")) return "Left";
        if (bound.endsWith("keyboard.right")) return "Right";
        return mapping.getTranslatedKeyMessage()
            .getString();
    }

    /**
     * Once a tick, while playing: show or hide, zoom a step, re-centre, the pin list, the plan over the world, linking
     * and task locations; panning goes on while the keys are held, at a steady speed on screen whatever the zoom.
     */
    public static void tick() {
        for (final Key k : BY_CODE) k.poll();
        if (Minecraft.screen() != null || net.minecraft.client.Minecraft.getInstance().level == null) return;
        while (MINIMAP.pressed()) {
            PlannerSettings.setMinimap(!PlannerSettings.minimap());
            (PlannerSettings.minimap() ? Sfx.TOGGLE_ON : Sfx.TOGGLE_OFF).play();
        }
        // The plan over the world on and off, with sneak held or not (Shift + Y in the keys strip).
        while (AR.pressed()) {
            PlannerSettings.setArLens(!PlannerSettings.arLens());
            (PlannerSettings.arLens() ? Sfx.TOGGLE_ON : Sfx.TOGGLE_OFF).play();
            WorldView.say(PlannerSettings.arLens() ? "Plan over the world: on" : "Plan over the world: off");
        }
        while (LINK.pressed()) LinkTarget.beginForCrosshair();
        while (PIN_LIST.pressed()) {
            PlannerSettings.setPinList(!PlannerSettings.pinList());
            (PlannerSettings.pinList() ? Sfx.TOGGLE_ON : Sfx.TOGGLE_OFF).play();
        }
        while (TASK_SHOW.pressed()) {
            PlannerSettings.setTaskShow((PlannerSettings.taskShow() + 1) % PlannerSettings.TASK_SHOW_NAMES.length);
            Sfx.TOGGLE_ON.play();
            WorldView.say("Task locations: " + PlannerSettings.TASK_SHOW_NAMES[PlannerSettings.taskShow()]);
        }
        // Placing a machine takes [ and ] for its size.
        if (LinkPicker.active()) {
            while (ZOOM_OUT.pressed()) LinkPicker.resize(-1);
            while (ZOOM_IN.pressed()) LinkPicker.resize(1);
        }
        if (!PlannerSettings.minimap()) {
            while (ZOOM_IN.pressed() || ZOOM_OUT.pressed()) {}
            return;
        }
        // While placing, the map is not zoomed or re-centred, but the arrows still move it.
        if (LinkPicker.active()) while (ZOOM_IN.pressed() || ZOOM_OUT.pressed()) {}
        else {
            while (ZOOM_IN.pressed()) PlannerSettings.setMinimapZoomIndex(PlannerSettings.minimapZoomIndex() + 1);
            while (ZOOM_OUT.pressed()) PlannerSettings.setMinimapZoomIndex(PlannerSettings.minimapZoomIndex() - 1);
            while (RECENTRE.pressed()) Minimap.INSTANCE.recentre();
        }
        final int dx = (PAN_RIGHT.down() ? 1 : 0) - (PAN_LEFT.down() ? 1 : 0);
        final int dy = (PAN_DOWN.down() ? 1 : 0) - (PAN_UP.down() ? 1 : 0);
        if (dx != 0 || dy != 0) Minimap.INSTANCE.pan(dx, dy);
    }
}
