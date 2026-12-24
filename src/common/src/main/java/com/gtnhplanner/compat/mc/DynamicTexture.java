package com.gtnhplanner.compat.mc;

import java.awt.image.BufferedImage;

public final class DynamicTexture extends AbstractTexture {

    private final BufferedImage image;

    public DynamicTexture(final BufferedImage image) {
        this.image = image;
    }

    @Override
    public void loadTexture(final IResourceManager resources) {
        TextureUtil.uploadTextureImageAllocate(getGlTextureId(), image, false, false);
    }
}
