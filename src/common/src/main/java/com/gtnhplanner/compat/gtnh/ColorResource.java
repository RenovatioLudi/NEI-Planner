package com.gtnhplanner.compat.gtnh;

/** GTNHLib's named colours, without the resource-pack override. */
public final class ColorResource {

    private final int argb;

    private ColorResource(final int argb) {
        this.argb = argb;
    }

    public int getColor() {
        return argb;
    }

    public static final class Factory {

        public Factory(final String modid) {}

        /** {@code hex} is {@code 0xAARRGGBB}. */
        public ColorResource argb(final String name, final String hex) {
            return new ColorResource(Long.decode(hex)
                .intValue());
        }

        /** {@code hex} is {@code 0xRRGGBB}; opaque. */
        public ColorResource rgb(final String name, final String hex) {
            return new ColorResource(
                0xFF000000 | Long.decode(hex)
                    .intValue());
        }
    }
}
