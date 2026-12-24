package com.gtnhplanner.fabric.mixin;

//#if <=1.21.1
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.Map;
import java.util.Set;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//#endif
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Up to 1.21.1 vanilla gives each key to one mapping only. This mod's mappings never enter that table, so whoever else
 * wants the key keeps it, and this mod tells its own mappings itself. It never moves another mapping's entry and never
 * asks who was told before it, so several mods doing this can share a key in any load order.
 * From 26.1 on every mapping of a key is told, and this mixin does nothing.
 */
@Mixin(KeyMapping.class)
public abstract class KeyMappingMixin {
    //#if <=1.21.1

    /** This mod's keys that act through consumeClick or isDown. List only this mod's own names. */
    @Unique
    private static final Set<String> gtnhplanner$PLAY = Set.of("key.neiflowchart.open",
            "key.gtnhplanner.minimap", "key.gtnhplanner.minimapZoomIn", "key.gtnhplanner.minimapZoomOut",
            "key.gtnhplanner.minimapUp", "key.gtnhplanner.minimapDown", "key.gtnhplanner.minimapLeft",
            "key.gtnhplanner.minimapRight", "key.gtnhplanner.minimapRecentre", "key.gtnhplanner.ar",
            "key.gtnhplanner.link", "key.gtnhplanner.pinList", "key.gtnhplanner.taskShow");

    /** This mod's keys that are only matched against a screen's key event or read from the keyboard. */
    @Unique
    private static final Set<String> gtnhplanner$SCREEN = Set.of("key.gtnhplanner.rotate", "key.gtnhplanner.pickUp",
            "key.gtnhplanner.remove", "key.gtnhplanner.focus", "key.gtnhplanner.labels");

    @Shadow @Final private static Map<String, KeyMapping> ALL;
    @Shadow @Final private static Map<InputConstants.Key, KeyMapping> MAP;
    @Shadow private InputConstants.Key key;
    @Shadow private int clickCount;

    @WrapOperation(method = "<init>(Ljava/lang/String;Lcom/mojang/blaze3d/platform/InputConstants$Type;ILjava/lang/String;)V",
            at = @At(value = "INVOKE", target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"),
            require = 0)
    private Object gtnhplanner$add(Map<Object, Object> map, Object at, Object value, Operation<Object> put) {
        return gtnhplanner$file(map, at, value, put);
    }

    @WrapOperation(method = "resetMapping",
            at = @At(value = "INVOKE", target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"),
            require = 0)
    private static Object gtnhplanner$readd(Map<Object, Object> map, Object at, Object value, Operation<Object> put) {
        return gtnhplanner$file(map, at, value, put);
    }

    /** The constructor also files the mapping under its name, which must still happen. */
    @Unique
    private static Object gtnhplanner$file(Map<Object, Object> map, Object at, Object value, Operation<Object> put) {
        if (at instanceof InputConstants.Key && value instanceof KeyMapping mapping
                && (gtnhplanner$PLAY.contains(mapping.getName()) || gtnhplanner$SCREEN.contains(mapping.getName()))) {
            return null;
        }
        return put.call(map, at, value);
    }

    // At TAIL, so a mod that cancels click or set and tells every mapping itself (Visual Keyboard) is not doubled.
    @Inject(method = "click", at = @At("TAIL"))
    private static void gtnhplanner$click(InputConstants.Key pressed, CallbackInfo ci) {
        for (String name : gtnhplanner$PLAY) {
            KeyMapping ours = ALL.get(name);
            if (ours == null || MAP.get(pressed) == ours) continue;
            KeyMappingMixin mine = (KeyMappingMixin) (Object) ours;
            if (mine.key.equals(pressed)) mine.clickCount++;
        }
    }

    @Inject(method = "set", at = @At("TAIL"))
    private static void gtnhplanner$set(InputConstants.Key changed, boolean down, CallbackInfo ci) {
        for (String name : gtnhplanner$PLAY) {
            KeyMapping ours = ALL.get(name);
            if (ours == null || MAP.get(changed) == ours) continue;
            if (((KeyMappingMixin) (Object) ours).key.equals(changed)) ours.setDown(down);
        }
    }
    //#endif
}
