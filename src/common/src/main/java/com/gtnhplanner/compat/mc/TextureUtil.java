package com.gtnhplanner.compat.mc;

import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

public final class TextureUtil {

    static final Map<Integer, BufferedImage> UPLOADS = new HashMap<>();

    private TextureUtil() {}

    public static void uploadTextureImageAllocate(final int id, final BufferedImage image, final boolean blur,
        final boolean clamp) {
        UPLOADS.put(id, image);
    }
}
