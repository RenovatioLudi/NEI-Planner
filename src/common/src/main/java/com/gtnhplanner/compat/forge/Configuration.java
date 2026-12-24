package com.gtnhplanner.compat.forge;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Forge's config file, in its own format, for the few options the planner keeps in one. */
public final class Configuration {

    private final File file;
    private final Map<String, Map<String, Property>> categories = new LinkedHashMap<>();
    private final Map<String, String[]> read = new LinkedHashMap<>();
    private boolean changed;

    public static final class Property {

        private final boolean list;
        private final char type;
        private final String comment;
        private String[] values;

        private Property(final char type, final boolean list, final String comment, final String[] values) {
            this.type = type;
            this.list = list;
            this.comment = comment;
            this.values = values;
        }

        public String[] getStringList() {
            return values.clone();
        }
    }

    public Configuration(final File file) {
        this.file = file;
        if (!file.isFile()) return;
        try (BufferedReader in = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
            String category = "", line, listKey = null;
            final List<String> list = new ArrayList<>();
            while ((line = in.readLine()) != null) {
                final String s = line.trim();
                if (listKey != null) {
                    if (s.equals(">")) {
                        read.put(listKey, list.toArray(new String[0]));
                        listKey = null;
                    } else if (!s.isEmpty()) list.add(s);
                } else if (s.startsWith("#") || s.isEmpty() || s.equals("}")) continue;
                else if (s.endsWith("{")) category = s.substring(0, s.length() - 1)
                    .trim();
                else if (s.length() > 2 && s.charAt(1) == ':') {
                    final int eq = s.indexOf('='), angle = s.indexOf('<');
                    if (angle > 0 && (eq < 0 || angle < eq)) {
                        listKey = category + "/" + s.substring(2, angle)
                            .trim();
                        list.clear();
                    } else if (eq > 0) read.put(category + "/" + s.substring(2, eq), new String[] { s.substring(eq + 1) });
                }
            }
        } catch (final IOException ignored) {}
    }

    private Property property(final char type, final boolean list, final String category, final String key,
        final String[] fallback, final String comment) {
        String[] values = read.get(category + "/" + key);
        if (values == null) {
            values = fallback;
            changed = true;
        }
        final Property p = new Property(type, list, comment, values);
        categories.computeIfAbsent(category, c -> new LinkedHashMap<>())
            .put(key, p);
        return p;
    }

    public Property get(final String category, final String key, final String[] fallback, final String comment) {
        return property('S', true, category, key, fallback, comment);
    }

    public boolean getBoolean(final String key, final String category, final boolean fallback, final String comment) {
        final Property p = property('B', false, category, key, new String[] { String.valueOf(fallback) }, comment);
        return Boolean.parseBoolean(p.values[0].trim());
    }

    public int getInt(final String key, final String category, final int fallback, final int min, final int max,
        final String comment) {
        final Property p = property('I', false, category, key, new String[] { String.valueOf(fallback) }, comment);
        try {
            return com.gtnhplanner.compat.Maths.clamp(Integer.parseInt(p.values[0].trim()), min, max);
        } catch (final NumberFormatException e) {
            return fallback;
        }
    }

    public boolean hasChanged() {
        return changed;
    }

    public void save() {
        file.getParentFile()
            .mkdirs();
        try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8))) {
            out.println("# Configuration file");
            categories.forEach((category, properties) -> {
                out.println();
                out.println(category + " {");
                properties.forEach((key, p) -> {
                    out.println("    # " + p.comment);
                    if (!p.list) out.println("    " + p.type + ":" + key + "=" + p.values[0]);
                    else {
                        out.println("    " + p.type + ":" + key + " <");
                        for (final String v : p.values) out.println("        " + v);
                        out.println("     >");
                    }
                });
                out.println("}");
            });
        } catch (final IOException ignored) {}
    }
}
