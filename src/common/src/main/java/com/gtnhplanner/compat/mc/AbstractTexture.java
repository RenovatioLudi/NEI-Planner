package com.gtnhplanner.compat.mc;

/** A texture made in memory: {@link TextureManager} uploads what it hands to {@link TextureUtil}. */
public abstract class AbstractTexture {

    private static int next = 1;
    private final int id = next++;

    public int getGlTextureId() {
        return id;
    }

    public abstract void loadTexture(IResourceManager resources);
}
