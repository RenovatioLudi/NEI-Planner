package com.gtnhplanner.compat.mc;

import java.io.IOException;

public interface IResourceManager {

    default IResource getResource(final ResourceLocation location) throws IOException {
        final var found = net.minecraft.client.Minecraft.getInstance()
            .getResourceManager()
            .getResource(location.id());
        if (found.isEmpty()) throw new java.io.FileNotFoundException(location.toString());
        return found.get()::open;
    }
}
