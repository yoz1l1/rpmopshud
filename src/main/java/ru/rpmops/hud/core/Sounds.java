package ru.rpmops.hud.core;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import ru.rpmops.hud.RpmOpsHudClient;
import ru.rpmops.hud.config.HudConfig;

public final class Sounds {
    private Sounds() {}

    private static boolean isRemovedSound(String soundId) {
        return "minecraft:entity.villager.yes".equals(soundId)
                || "minecraft:entity.allay.ambient_with_item".equals(soundId)
                || "minecraft:block.beacon.activate".equals(soundId);
    }

    private static String safeSoundId(String soundId, String fallback) {
        return soundId == null || isRemovedSound(soundId) ? fallback : soundId;
    }

    public static void preview(String soundId) {
        MinecraftClient mc = MinecraftClient.getInstance();
        soundId = safeSoundId(soundId, "minecraft:block.note_block.pling");
        Identifier id = Identifier.tryParse(soundId);
        SoundEvent event = id == null ? null : Registries.SOUND_EVENT.get(id);
        if (event == null) return;
        float volume = Math.max(0.0f, Math.min(1.0f, RpmOpsHudClient.config.soundVolume));
        mc.getSoundManager().play(PositionedSoundInstance.master(event, 1.0f, volume));
    }

    public static void playUiClick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || RpmOpsHudClient.config == null || !RpmOpsHudClient.config.menuClickSoundEnabled) return;
        Identifier id = Identifier.tryParse(safeSoundId(RpmOpsHudClient.config.menuClickSound, "minecraft:block.note_block.pling"));
        SoundEvent event = id == null ? null : Registries.SOUND_EVENT.get(id);
        if (event == null) event = Registries.SOUND_EVENT.get(new Identifier("minecraft", "block.note_block.pling"));
        if (event != null) {
            float volume = Math.max(0.0f, Math.min(1.0f, RpmOpsHudClient.config.soundVolume));
            mc.getSoundManager().play(PositionedSoundInstance.master(event, 0.9f, volume));
        }
    }

    public static void playCall() {
        HudConfig cfg = RpmOpsHudClient.config;
        if (!cfg.soundEnabled || cfg.dnd) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        Identifier id = Identifier.tryParse(safeSoundId(cfg.callSound, "minecraft:entity.experience_orb.pickup"));
        SoundEvent ev = id == null ? null : Registries.SOUND_EVENT.get(id);
        if (ev == null) ev = Registries.SOUND_EVENT.get(new Identifier("minecraft", "entity.experience_orb.pickup"));
        if (ev == null) return;
        mc.getSoundManager().play(PositionedSoundInstance.master(ev, 1.0f, cfg.soundVolume));
    }
}
