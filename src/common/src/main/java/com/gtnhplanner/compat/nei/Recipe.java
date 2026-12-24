package com.gtnhplanner.compat.nei;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

public final class Recipe {

    private Recipe() {}

    /**
     * What a saved card keeps of its recipe: the category, the recipe's registry name when it has one, and what it takes
     * and makes, so a recipe without a name is found again.
     */
    public static final class RecipeId {

        public final String category;
        public final String name;
        public final List<String> parts;

        public RecipeId(final String category, final String name, final List<String> parts) {
            this.category = category;
            this.name = name;
            this.parts = List.copyOf(parts);
        }

        public static RecipeId of(final IRecipeHandler handler, final int recipeIndex) {
            return com.gtnhplanner.compat.jei.JeiRecipes.id(handler, recipeIndex);
        }

        public static RecipeId of(final JsonObject json) {
            final List<String> parts = new ArrayList<>();
            if (json.has("parts")) for (final JsonElement e : json.getAsJsonArray("parts")) parts.add(e.getAsString());
            return new RecipeId(
                json.has("category") ? json.get("category")
                    .getAsString() : "",
                json.has("name") ? json.get("name")
                    .getAsString() : null,
                parts);
        }

        public JsonObject toJsonObject() {
            final JsonObject out = new JsonObject();
            out.addProperty("category", category);
            if (name != null) out.addProperty("name", name);
            final JsonArray array = new JsonArray();
            parts.forEach(array::add);
            out.add("parts", array);
            return out;
        }

        @Override
        public boolean equals(final Object o) {
            return o instanceof final RecipeId other && category.equals(other.category)
                && Objects.equals(name, other.name)
                && parts.equals(other.parts);
        }

        @Override
        public int hashCode() {
            return Objects.hash(category, name, parts);
        }

        @Override
        public String toString() {
            return category + "/" + (name != null ? name : parts);
        }
    }
}
