package dopa;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.event.client.player.ClientPlayerBlockBreakEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class Dopamina implements ClientModInitializer {
    // Volume del suono casuale: da 0.0 a 1.0
    private static final float VOLUME = 1.0f;

    private final Random random = new Random();
    private final List<Popup> popups = new ArrayList<>();
    private int combo, comboTicks, soundTicks, shakeTicks;
    private long score;

    private static class Popup {
        String text; int x, color, age;
        Popup(String text, int x, int color) { this.text = text; this.x = x; this.color = color; }
    }

    @Override
    public void onInitializeClient() {
        ClientPlayerBlockBreakEvents.AFTER.register((level, player, pos, state) -> {
            combo++;
            comboTicks = 60;
            boolean crit = random.nextInt(8) == 0;
            boolean sasso = state.is(Blocks.STONE) || state.is(Blocks.COBBLESTONE) || state.is(Blocks.DEEPSLATE);
            int points = (10 + random.nextInt(90)) * (crit ? 5 : 1) * (sasso ? 3 : 1);
            score += points;
            String label = (sasso ? "SASSO! " : "") + "+" + points + (crit ? " CRITICO!" : "");
            popups.add(new Popup(label, random.nextInt(121) - 60, crit ? 0xFFFFDD00 : 0xFFFFFFFF));

            Minecraft client = Minecraft.getInstance();
            play(client, SoundEvents.EXPERIENCE_ORB_PICKUP, Math.min(2.0f, 0.6f + combo * 0.05f), 1.0f);
            burst(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12);

            if (combo % 10 == 0) {
                shakeTicks = 15;
                popups.add(new Popup("JACKPOT x" + combo, 0, 0xFFFF55FF));
                play(client, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
                burst(level, player.getX(), player.getY() + 1, player.getZ(), 150);
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.level == null) {
                combo = 0;
                soundTicks = 0;
                popups.clear();
                return;
            }
            if (client.isPaused()) return;
            if (comboTicks > 0 && --comboTicks == 0) combo = 0;
            if (shakeTicks > 0) shakeTicks--;
            popups.removeIf(p -> ++p.age > 30);
            if (++soundTicks >= 60) { // 3 secondi
                soundTicks = 0;
                List<SoundEvent> all = BuiltInRegistries.SOUND_EVENT.stream().toList();
                play(client, all.get(random.nextInt(all.size())), 1.0f, VOLUME);
            }
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("dopamina", "hud"), (graphics, delta) -> {
            Minecraft client = Minecraft.getInstance();
            int cx = graphics.guiWidth() / 2;
            int cy = graphics.guiHeight() / 2;
            int shake = shakeTicks > 0 ? random.nextInt(9) - 4 : 0;
            graphics.centeredText(client.font, "PUNTI " + score, cx + shake, 12 + shake, 0xFF55FF55);
            if (combo > 1) {
                graphics.centeredText(client.font, "COMBO x" + combo, cx + shake, 26 + shake, 0xFFFFAA00);
            }
            for (Popup p : popups) {
                graphics.centeredText(client.font, p.text, cx + p.x + shake, cy - 20 - p.age * 2, p.color);
            }
        });
    }

    private void play(Minecraft client, SoundEvent sound, float pitch, float volume) {
        client.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
    }

    private void burst(net.minecraft.client.multiplayer.ClientLevel level, double x, double y, double z, int n) {
        for (int i = 0; i < n; i++) {
            level.addParticle(ParticleTypes.TOTEM_OF_UNDYING, x, y, z,
                    random.nextGaussian() * 0.3, random.nextDouble() * 0.6, random.nextGaussian() * 0.3);
        }
    }
}
