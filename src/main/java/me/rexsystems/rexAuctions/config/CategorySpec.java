package me.rexsystems.rexAuctions.config;

import org.bukkit.Material;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * A browse filter. Each entry in {@code items} is a material name, a glob such as
 * {@code *_SWORD}, or one of the tokens {@code @all}, {@code @blocks}, {@code @edible}.
 */
public final class CategorySpec {

    private final String id;
    private final String name;
    private final String material;
    private final boolean all;
    private final boolean blocks;
    private final boolean edible;
    private final List<Pattern> patterns;

    public CategorySpec(String id, String name, String material, List<String> items) {
        this.id = id;
        this.name = name;
        this.material = material;
        boolean matchAll = items == null || items.isEmpty();
        boolean matchBlocks = false;
        boolean matchEdible = false;
        java.util.ArrayList<Pattern> compiled = new java.util.ArrayList<>();
        if (items != null) {
            for (String raw : items) {
                if (raw == null || raw.isBlank()) {
                    continue;
                }
                String entry = raw.trim().toUpperCase(Locale.ROOT);
                switch (entry) {
                    case "@ALL" -> matchAll = true;
                    case "@BLOCKS" -> matchBlocks = true;
                    case "@EDIBLE" -> matchEdible = true;
                    default -> compiled.add(glob(entry));
                }
            }
        }
        this.all = matchAll;
        this.blocks = matchBlocks;
        this.edible = matchEdible;
        this.patterns = List.copyOf(compiled);
    }

    private static Pattern glob(String entry) {
        StringBuilder regex = new StringBuilder();
        for (char c : entry.toCharArray()) {
            if (c == '*') {
                regex.append(".*");
            } else {
                regex.append(Pattern.quote(String.valueOf(c)));
            }
        }
        return Pattern.compile(regex.toString());
    }

    public boolean matches(Material type) {
        if (all) {
            return true;
        }
        if (type == null) {
            return false;
        }
        if (blocks && type.isBlock()) {
            return true;
        }
        if (edible && type.isEdible()) {
            return true;
        }
        String name = type.name();
        for (Pattern pattern : patterns) {
            if (pattern.matcher(name).matches()) {
                return true;
            }
        }
        return false;
    }

    public String id() {
        return id;
    }

    public String name() {
        return name;
    }

    public String material() {
        return material;
    }
}
