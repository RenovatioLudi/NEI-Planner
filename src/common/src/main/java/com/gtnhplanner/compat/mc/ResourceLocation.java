package com.gtnhplanner.compat.mc;

//#if >=26.1.2
import net.minecraft.resources.Identifier;
//#endif

/** 1.7.10's resource location: a domain and a path. */
public final class ResourceLocation {

    //#if >=26.1.2
    private final Identifier id;
    //#else
    private final net.minecraft.resources.ResourceLocation id;
    //#endif

    public ResourceLocation(final String domain, final String path) {
        //#if >=26.1.2
        id = Identifier.fromNamespaceAndPath(domain, path);
        //#elif >=1.21.1
        id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(domain, path);
        //#else
        id = new net.minecraft.resources.ResourceLocation(domain, path);
        //#endif
    }

    public ResourceLocation(final String location) {
        this(
            location.indexOf(':') < 0 ? "minecraft" : location.substring(0, location.indexOf(':')),
            location.substring(location.indexOf(':') + 1));
    }

    //#if >=26.1.2
    public Identifier id() {
    //#else
    public net.minecraft.resources.ResourceLocation id() {
    //#endif
        return id;
    }

    public String getResourcePath() {
        return id.getPath();
    }

    public String getResourceDomain() {
        return id.getNamespace();
    }

    @Override
    public boolean equals(final Object o) {
        return o instanceof final ResourceLocation other && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return id.toString();
    }
}
