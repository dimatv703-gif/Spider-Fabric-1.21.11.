package com.dimatv.spider;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.player.Player;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.GizmoStyle;
import java.util.ArrayList;
import java.util.List;

import java.util.Random;

/**
 * Client-side visual modules inspired by ThunderHack Recode.
 * Each toggle and setting is persisted in banclient.json.
 */
public final class VisualModules {
    private static boolean animations, aspectRatio, jumpCircle, nameTags, particles, storageEsp, worldTweaks;
    private static float ratio = 1.78f;
    private static int worldTime = 21;
    private static int tick;
    private static int storageRadius = 8;
    private static final List<BlockPos> STORAGE_CACHE = new ArrayList<>();
    private static boolean wasGrounded;
    private static final Random RANDOM = new Random();

    private VisualModules() {}

    public static void load(JsonObject j) {
        animations = bool(j, "visualAnimations", false);
        aspectRatio = bool(j, "visualAspectRatio", false);
        jumpCircle = bool(j, "visualJumpCircle", false);
        nameTags = bool(j, "visualNameTags", false);
        particles = bool(j, "visualParticles", false);
        storageEsp = bool(j, "visualStorageEsp", false);
        worldTweaks = bool(j, "visualWorldTweaks", false);
        ratio = (float) clamp(number(j, "visualRatio", 1.78), 0.5, 3.0);
        worldTime = (int) clamp(number(j, "visualWorldTime", 21), 0, 23);
        storageRadius = (int) clamp(number(j, "visualStorageRadius", 8), 4, 16);
    }

    public static void save(JsonObject j) {
        j.addProperty("visualAnimations", animations);
        j.addProperty("visualAspectRatio", aspectRatio);
        j.addProperty("visualJumpCircle", jumpCircle);
        j.addProperty("visualNameTags", nameTags);
        j.addProperty("visualParticles", particles);
        j.addProperty("visualStorageEsp", storageEsp);
        j.addProperty("visualWorldTweaks", worldTweaks);
        j.addProperty("visualRatio", ratio);
        j.addProperty("visualWorldTime", worldTime);
        j.addProperty("visualStorageRadius", storageRadius);
    }

    private static boolean bool(JsonObject j, String key, boolean fallback) {
        return j.has(key) ? j.get(key).getAsBoolean() : fallback;
    }
    private static double number(JsonObject j, String key, double fallback) {
        return j.has(key) ? j.get(key).getAsDouble() : fallback;
    }
    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    public static boolean animations() { return animations; }
    public static boolean aspectRatio() { return aspectRatio; }
    public static boolean jumpCircle() { return jumpCircle; }
    public static boolean nameTags() { return nameTags; }
    public static boolean particles() { return particles; }
    public static boolean storageEsp() { return storageEsp; }
    public static boolean worldTweaks() { return worldTweaks; }
    public static float ratio() { return ratio; }
    public static int worldTime() { return worldTime; }
    public static int storageRadius() { return storageRadius; }

    public static void toggle(String id) {
        switch (id) {
            case "animations" -> animations = !animations;
            case "aspect" -> aspectRatio = !aspectRatio;
            case "jump" -> jumpCircle = !jumpCircle;
            case "nametags" -> nameTags = !nameTags;
            case "particles" -> particles = !particles;
            case "storage" -> storageEsp = !storageEsp;
            case "world" -> worldTweaks = !worldTweaks;
        }
        SpiderClient.saveSettingsFromController();
    }

    public static void changeRatio(float delta) {
        ratio = (float) clamp(ratio + delta, 0.5, 3.0);
        SpiderClient.saveSettingsFromController();
    }
    public static void changeWorldTime(int delta) {
        worldTime = (int) clamp(worldTime + delta, 0, 23);
        SpiderClient.saveSettingsFromController();
    }
    public static void changeStorageRadius(int delta) {
        storageRadius = (int) clamp(storageRadius + delta, 4, 16);
        STORAGE_CACHE.clear();
        SpiderClient.saveSettingsFromController();
    }

    public static void tick(LocalPlayer player) {
        if (player == null || player.level() == null) {
            wasGrounded = false;
            STORAGE_CACHE.clear();
            return;
        }
        ClientLevel level = (ClientLevel) player.level();
        tick++;

        if (worldTweaks) {
            level.setTimeFromServer(level.getGameTime(), worldTime * 1000L, false);
        }

        if (jumpCircle) {
            boolean grounded = player.onGround();
            if (wasGrounded && !grounded) {
                double y = Math.floor(player.getY()) + 0.035;
                for (int i = 0; i < 24; i++) {
                    double angle = Math.PI * 2.0 * i / 24.0;
                    double dx = Math.cos(angle), dz = Math.sin(angle);
                    level.addParticle(ParticleTypes.END_ROD,
                        player.getX() + dx * 0.45, y, player.getZ() + dz * 0.45,
                        dx * 0.035, 0.012, dz * 0.035);
                }
            }
            wasGrounded = grounded;
        } else {
            wasGrounded = player.onGround();
        }

        if (particles && tick % 3 == 0) {
            double x = player.getX() + (RANDOM.nextDouble() - 0.5) * 2.4;
            double y = player.getY() + 0.25 + RANDOM.nextDouble() * 1.8;
            double z = player.getZ() + (RANDOM.nextDouble() - 0.5) * 2.4;
            level.addParticle(ParticleTypes.END_ROD, x, y, z, 0.0, 0.012, 0.0);
        }

        // Rebuild a small nearby cache periodically; render native 1.21.11 gizmos.
        if (storageEsp && tick % 10 == 0) {
            STORAGE_CACHE.clear();
            BlockPos origin = player.blockPosition();
            for (int x = -storageRadius; x <= storageRadius; x++) {
                for (int y = -4; y <= 4; y++) {
                    for (int z = -storageRadius; z <= storageRadius; z++) {
                        BlockPos pos = origin.offset(x, y, z);
                        if (isStorage(level.getBlockEntity(pos))) STORAGE_CACHE.add(pos.immutable());
                    }
                }
            }
        } else if (!storageEsp && !STORAGE_CACHE.isEmpty()) {
            STORAGE_CACHE.clear();
        }

        try {
            if (storageEsp) {
                for (BlockPos pos : STORAGE_CACHE) {
                    Gizmos.cuboid(pos, GizmoStyle.stroke(0xFFFFB347, 2.0f)).setAlwaysOnTop();
                    Gizmos.billboardTextOverBlock("STORAGE", pos, 0, 0xFFFFD18A, 0.75f);
                }
            }
            if (nameTags) {
                for (Player target : level.players()) {
                    if (target == player || !target.isAlive()) continue;
                    String label = target.getName().getString();
                    String stats = String.format(java.util.Locale.ROOT, "%.1f HP  |  %.0fm",
                        target.getHealth(), player.distanceTo(target));
                    Gizmos.billboardTextOverMob(target, 0, label, 0xFFE7D7FF, 0.85f);
                    Gizmos.billboardTextOverMob(target, 1, stats, 0xFF9FE8C0, 0.65f);
                }
            }
        } catch (IllegalStateException ignored) {
            // The native collector may be unavailable in some tick phases; retry next tick.
        }

    }

    private static boolean isStorage(BlockEntity be) {
        return be instanceof ChestBlockEntity
            || be instanceof TrappedChestBlockEntity
            || be instanceof BarrelBlockEntity
            || be instanceof ShulkerBoxBlockEntity
            || be instanceof EnderChestBlockEntity
            || be instanceof HopperBlockEntity
            || be instanceof DispenserBlockEntity
            || be instanceof AbstractFurnaceBlockEntity;
    }
}
