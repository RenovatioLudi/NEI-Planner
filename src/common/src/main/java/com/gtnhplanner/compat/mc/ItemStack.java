package com.gtnhplanner.compat.mc;

import java.util.Objects;

/**
 * 1.7.10's item stack over a modern one: the count lives here, as recipes count more than a modern stack holds, and the
 * "meta" is the modern stack's damage.
 */
public final class ItemStack {

    public int stackSize;
    private final Item item;
    /** The modern stack, count one: its components stand for 1.7.10's NBT. */
    /**
     * The modern stack, made when first asked for: from 26.1 the game has not bound item components yet while mods
     * start, and the planner builds some stacks then.
     */
    private net.minecraft.world.item.ItemStack vanilla;

    private ItemStack(final Item item, final int count, final net.minecraft.world.item.ItemStack vanilla) {
        this.item = item;
        this.stackSize = count;
        this.vanilla = vanilla;
    }

    public ItemStack(final Item item, final int count, final int meta) {
        this(item, count, (net.minecraft.world.item.ItemStack) null);
        if (meta != 0 && made().isDamageableItem()) made().setDamageValue(meta);
    }

    public ItemStack(final Item item) {
        this(item, 1, 0);
    }

    /** The stack a modern one is, or null for an empty one, as 1.7.10 had no empty stacks. */
    public static ItemStack of(final net.minecraft.world.item.ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        return new ItemStack(Item.of(stack.getItem()), stack.getCount(), stack.copyWithCount(1));
    }

    public static ItemStack of(final net.minecraft.world.item.ItemStack stack, final int count) {
        final ItemStack out = of(stack);
        if (out != null) out.stackSize = count;
        return out;
    }

    /** The fluid this stands for, when it is a fluid as NEI shows one. */
    private FluidStack fluid;

    /** A fluid as a stack, for the parts that pass items around: GregTech's display items did this. */
    public static ItemStack display(final FluidStack fluid) {
        final net.minecraft.world.item.Item bucket = FluidContainerRegistry.bucketOf(fluid.getFluid()
            .vanilla());
        final ItemStack out = new ItemStack(
            Item.of(bucket == net.minecraft.world.item.Items.AIR ? net.minecraft.world.item.Items.BUCKET : bucket));
        out.fluid = fluid.copy();
        return out;
    }

    public FluidStack fluid() {
        return fluid;
    }

    /** A modern copy, at least one of it. */
    private net.minecraft.world.item.ItemStack made() {
        if (vanilla == null) vanilla = new net.minecraft.world.item.ItemStack(item.vanilla());
        return vanilla;
    }

    public net.minecraft.world.item.ItemStack vanilla() {
        return made().copyWithCount(Math.max(1, stackSize));
    }

    public Item getItem() {
        return item;
    }

    public int getItemDamage() {
        return made().getDamageValue();
    }

    public String getDisplayName() {
        if (fluid != null) return fluid.getLocalizedName();
        return made().getHoverName()
            .getString();
    }

    /** Its tooltip as NEI drew it: the name first, then the notes, grey where a line has no colour of its own. */
    public java.util.List<String> tooltipLines() {
        // Another mod's ingredient has no game fluid, and the bucket that stands in has notes of its own.
        if (fluid != null && fluid.getFluid()
            .isIngredient()) return java.util.List.of(getDisplayName());
        final net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        final java.util.List<String> out = new java.util.ArrayList<>();
        //#if >=1.21.1
        for (final net.minecraft.network.chat.Component line : made().getTooltipLines(
            net.minecraft.world.item.Item.TooltipContext.of(mc.level),
            mc.player,
            net.minecraft.world.item.TooltipFlag.NORMAL)) out.add((out.isEmpty() ? "" : "\u00a77") + legacy(line, !out.isEmpty()));
        //#else
        for (final net.minecraft.network.chat.Component line : made()
            .getTooltipLines(mc.player, net.minecraft.world.item.TooltipFlag.NORMAL)) out.add((out.isEmpty() ? "" : "\u00a77") + legacy(line, !out.isEmpty()));
        //#endif
        return out;
    }

    /** 1.7.10's sixteen text colours, in the order of their codes 0 to f. */
    private static final int[] CODES = { 0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
        0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF };

    /** A line as 1.7.10 spelled one, its styles written as section-sign codes. */
    private static String legacy(final net.minecraft.network.chat.Component line, final boolean grey) {
        final StringBuilder out = new StringBuilder();
        final net.minecraft.network.chat.FormattedText.StyledContentConsumer<Object> write = (style, text) -> {
            out.append("\u00a7r");
            if (style.getColor() != null) out.append('\u00a7')
                .append(Character.forDigit(nearest(style.getColor()
                    .getValue()), 16));
            else if (grey) out.append("\u00a77");
            if (style.isBold()) out.append("\u00a7l");
            if (style.isItalic()) out.append("\u00a7o");
            if (style.isUnderlined()) out.append("\u00a7n");
            if (style.isStrikethrough()) out.append("\u00a7m");
            out.append(text);
            return java.util.Optional.empty();
        };
        //#if >=26.4
        line.visitUnbounded(write, net.minecraft.network.chat.Style.EMPTY);
        //#else
        line.visit(write, net.minecraft.network.chat.Style.EMPTY);
        //#endif
        return out.toString();
    }

    private static int nearest(final int rgb) {
        int best = 0;
        long near = Long.MAX_VALUE;
        for (int i = 0; i < CODES.length; i++) {
            final long r = (rgb >> 16 & 0xFF) - (CODES[i] >> 16 & 0xFF), g = (rgb >> 8 & 0xFF) - (CODES[i] >> 8 & 0xFF),
                b = (rgb & 0xFF) - (CODES[i] & 0xFF), far = r * r + g * g + b * b;
            if (far < near) {
                near = far;
                best = i;
            }
        }
        return best;
    }

    public ItemStack copy() {
        final ItemStack out = new ItemStack(item, stackSize, made().copy());
        out.fluid = fluid == null ? null : fluid.copy();
        return out;
    }

    public boolean isItemEqual(final ItemStack other) {
        return other != null && item == other.item && getItemDamage() == other.getItemDamage()
            && variant().equals(other.variant());
    }

    /**
     * The meta a key ends in: the damage, and its {@link #variant()} where it has one, which was a damage value in
     * 1.7.10.
     */
    public String meta() {
        final String variant = variant();
        return variant.isEmpty() ? String.valueOf(getItemDamage()) : getItemDamage() + "~" + variant;
    }

    /**
     * Makes a plain stack the one a key's {@link #meta()} names: a potion, a brew or a filled cell. A potion's custom
     * effects cannot be read back.
     */
    public void setVariant(final String variant) {
        final int custom = variant.indexOf('~');
        final String id = (custom < 0 ? variant : variant.substring(0, custom)).replace('|', ':');
        if (id.isEmpty()) return;
        final net.minecraft.world.item.ItemStack other = ModVariants.set(made(), id);
        if (other != null) {
            vanilla = other;
            return;
        }
        //#if >=1.21.1
        for (final var potion : net.minecraft.core.registries.BuiltInRegistries.POTION)
            if (id.equals(String.valueOf(net.minecraft.core.registries.BuiltInRegistries.POTION.getKey(potion)))) made()
                .set(
                    net.minecraft.core.component.DataComponents.POTION_CONTENTS,
                    new net.minecraft.world.item.alchemy.PotionContents(
                        net.minecraft.core.registries.BuiltInRegistries.POTION.wrapAsHolder(potion)));
        //#else
        made().getOrCreateTag()
            .putString("Potion", id);
        //#endif
    }

    /**
     * Which potion, brew or filled cell this is, with no colons so that a key can end in it; empty for anything that is
     * none of them.
     */
    public String variant() {
        if (fluid != null) return "";
        final String other = ModVariants.of(made());
        if (other != null) return other.replace(':', '|');
        String kind = "", effects = "";
        //#if >=1.21.1
        final var potion = made().get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
        if (potion == null) return "";
        if (potion.potion()
            .isPresent())
            kind = String.valueOf(
                net.minecraft.core.registries.BuiltInRegistries.POTION.getKey(
                    potion.potion()
                        .get()
                        .value()));
        if (!potion.customEffects()
            .isEmpty()) effects = potion.customEffects()
                .toString();
        //#else
        final var tag = made().getTag();
        if (tag == null) return "";
        kind = tag.getString("Potion");
        final var custom = tag.get("CustomPotionEffects");
        if (custom != null) effects = custom.toString();
        //#endif
        if (!effects.isEmpty()) kind += "~" + Integer.toHexString(effects.hashCode());
        return kind.replace(':', '|');
    }

    public static boolean areItemStackTagsEqual(final ItemStack a, final ItemStack b) {
        if (a == null || b == null) return a == b;
        //#if >=1.21.1
        return Objects.equals(a.made().getComponentsPatch(), b.made().getComponentsPatch());
        //#else
        return Objects.equals(a.made().getTag(), b.made().getTag());
        //#endif
    }

    public static boolean areItemStacksEqual(final ItemStack a, final ItemStack b) {
        if (a == null || b == null) return a == b;
        return a.stackSize == b.stackSize && a.isItemEqual(b) && areItemStackTagsEqual(a, b);
    }

    @Override
    public String toString() {
        return stackSize + "x" + Item.itemRegistry.getNameForObject(item);
    }
}
