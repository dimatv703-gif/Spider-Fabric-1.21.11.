package com.dimatv.spider;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * World-space ambient particles based on ThunderHack Reborn's Particles module.
 * Uses the original ThunderHack particle sprites instead of Minecraft particle glyphs.
 */
public final class ThunderParticles {
    private static final List<Particle> PARTICLES = new ArrayList<>();
    private static final List<Particle> FIREFLIES = new ArrayList<>();
    private static final Random RANDOM = new Random();
    private static final int[] PALETTE = {
            0xFFFFB8F2, 0xFFB68CFF, 0xFF8C9DFF, 0xFF74D9FF, 0xFFFFD1A8, 0xFF9FE8C0
    };
    private static final ResourceLocation SNOWFLAKE = texture("snowflake");
    private static final ResourceLocation STAR = texture("star");
    private static final ResourceLocation HEART = texture("heart");
    private static final ResourceLocation DOLLAR = texture("dollar");
    private static final ResourceLocation FIREFLY = texture("firefly");

    private ThunderParticles() {}

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath("banclient", "textures/particles/" + name + ".png");
    }

    public static void clear() {
        PARTICLES.clear();
        FIREFLIES.clear();
    }

    public static void tick(LocalPlayer player) {
        if (player == null || player.level() == null) {
            clear();
            return;
        }

        int density = Math.max(1, Math.min(12, VisualModules.particleDensity()));
        int target = Math.max(20, Math.min(800, density * 30));
        int fireflyTarget = Math.max(8, Math.min(80, density * 10));

        Iterator<Particle> particleIterator = PARTICLES.iterator();
        while (particleIterator.hasNext()) if (particleIterator.next().tick(player, false)) particleIterator.remove();
        Iterator<Particle> fireflyIterator = FIREFLIES.iterator();
        while (fireflyIterator.hasNext()) if (fireflyIterator.next().tick(player, true)) fireflyIterator.remove();

        while (PARTICLES.size() < target) {
            boolean drop = false; // ThunderHack's Fly physics is the default.
            PARTICLES.add(new Particle(
                    player.getX() + random(-48, 48),
                    player.getY() + random(2, 48),
                    player.getZ() + random(-48, 48),
                    drop ? 0 : random(-.4, .4),
                    drop ? random(-.2, -.05) : random(-.1, .1),
                    drop ? 0 : random(-.4, .4)));
        }
        while (FIREFLIES.size() < fireflyTarget) {
            FIREFLIES.add(new Particle(
                    player.getX() + random(-25, 25),
                    player.getY() + random(2, 15),
                    player.getZ() + random(-25, 25),
                    random(-.2, .2), random(-.1, .1), random(-.2, .2)));
        }
    }

    public static void render(GuiGraphics graphics) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        int screenWidth = mc.getWindow().getGuiScaledWidth();
        int screenHeight = mc.getWindow().getGuiScaledHeight();
        float sizeSetting = Math.max(.25f, Math.min(4f, VisualModules.particleRadius()));
        ResourceLocation sprite = switch (VisualModules.particleType()) {
            case 1 -> STAR;
            case 2 -> HEART;
            case 3 -> DOLLAR;
            case 4 -> FIREFLY;
            default -> SNOWFLAKE;
        };

        for (Particle p : PARTICLES) {
            Vec3 projected = mc.gameRenderer.projectPointToScreen(p.position());
            if (!isVisible(projected)) continue;
            float sx = (float) ((projected.x * .5 + .5) * screenWidth);
            float sy = (float) ((-projected.y * .5 + .5) * screenHeight);
            float life = clamp(p.age / (float) p.maxAge, 0f, 1f);
            float pulse = .88f + (float) Math.sin((p.maxAge - p.age) * .075) * .12f;
            int size = Math.max(3, Math.round((5.5f + sizeSetting * 2.4f) * pulse * (1f + (1f-life)*.35f)));
            int color = PALETTE[(p.age / 9) % PALETTE.length];
            int tint = ((int) (life * 255) << 24) | (color & 0x00FFFFFF);
            drawSprite(graphics, sprite, sx, sy, size, tint, 32);
        }

        // ThunderHack-style fireflies use their own soft-glow texture and drift independently.
        for (Particle p : FIREFLIES) {
            Vec3 projected = mc.gameRenderer.projectPointToScreen(p.position());
            if (!isVisible(projected)) continue;
            float sx = (float) ((projected.x * .5 + .5) * screenWidth);
            float sy = (float) ((-projected.y * .5 + .5) * screenHeight);
            float life = clamp(p.age / (float) p.maxAge, 0f, 1f);
            float flicker = .72f + .28f * (float) Math.sin((p.maxAge - p.age) * .16);
            int size = Math.max(8, Math.round((10f + sizeSetting * 5f) * flicker));
            int color = PALETTE[(p.age / 7) % PALETTE.length];
            int tint = ((int) (life * 245) << 24) | (color & 0x00FFFFFF);
            drawSprite(graphics, FIREFLY, sx, sy, size, tint, 256);
        }
    }

    private static boolean isVisible(Vec3 p) {
        return p != null && p.z > 0 && p.z < 1
                && Double.isFinite(p.x) && Double.isFinite(p.y);
    }

    private static void drawSprite(GuiGraphics graphics, ResourceLocation texture,
                                   float centerX, float centerY, int size, int tint, int textureSize) {
        int x = Math.round(centerX - size * .5f);
        int y = Math.round(centerY - size * .5f);
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y,
                0f, 0f, size, size, textureSize, textureSize, tint);
    }

    private static double random(double min, double max) {
        return min + RANDOM.nextDouble() * (max - min);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static final class Particle {
        private double x, y, z, vx, vy, vz;
        private int age, maxAge;

        private Particle(double x, double y, double z, double vx, double vy, double vz) {
            this.x = x; this.y = y; this.z = z;
            this.vx = vx; this.vy = vy; this.vz = vz;
            age = 100 + RANDOM.nextInt(201);
            maxAge = age;
        }

        private boolean tick(LocalPlayer player, boolean firefly) {
            if (player.distanceToSqr(x, y, z) > (firefly ? 100 : 4096)) age -= firefly ? 4 : 8;
            else if (firefly && !player.level().getBlockState(new net.minecraft.core.BlockPos(
                    (int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z))).isAir()) age -= 8;
            else age--;
            if (age < 0) return true;

            x += vx; y += vy; z += vz;
            vx *= firefly ? .99 : .9;
            vy *= firefly ? .99 : .9;
            vz *= firefly ? .99 : .9;
            vy -= .001;
            return false;
        }

        private Vec3 position() { return new Vec3(x, y, z); }
    }
}
