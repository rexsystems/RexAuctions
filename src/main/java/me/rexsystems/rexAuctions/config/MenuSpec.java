package me.rexsystems.rexAuctions.config;

import java.util.List;
import java.util.Map;

public record MenuSpec(
        String title,
        int size,
        int[] itemSlots,
        String filler,
        Map<String, ButtonSpec> buttons,
        Map<String, List<String>> lore
) {

    public List<String> lore(String key) {
        List<String> lines = lore.get(key);
        return lines == null ? List.of() : lines;
    }

    public ButtonSpec buttonAt(int slot) {
        for (ButtonSpec button : buttons.values()) {
            if (button.slot() == slot) {
                return button;
            }
        }
        return null;
    }
}
