package me.rexsystems.rexAuctions.util;

import me.rexsystems.rexAuctions.config.Settings;
import me.rexsystems.rexAuctions.config.SoundSpec;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.bukkit.entity.Player;

public final class Sounds {

    private Sounds() {
    }

    public static void play(Player player, Settings settings, String key) {
        if (player == null || settings == null) {
            return;
        }
        SoundSpec spec = settings.sounds().get(key);
        if (spec == null || !spec.enabled() || spec.sound() == null || spec.sound().isBlank()) {
            return;
        }
        try {
            player.playSound(Sound.sound(Key.key(spec.sound().trim().toLowerCase(java.util.Locale.ROOT)),
                    Sound.Source.MASTER, spec.volume(), spec.pitch()));
        } catch (RuntimeException ignored) {
            // A typo in a sound key should not break a purchase.
        }
    }
}
