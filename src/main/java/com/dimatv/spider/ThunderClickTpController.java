/*
 * ThunderHack Recode ClickTP adaptation for BanClient.
 * Original concept: Pan4ur/ThunderHack-Recode (GPL-3.0).
 * Rewritten for Minecraft 1.21.11 Mojang mappings.
 */
package com.dimatv.spider;

import com.google.gson.JsonObject;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.GizmoStyle;

public final class ThunderClickTpController {
    private static float blockOffset = 1.0f;
    private static int spoofs = 0;
    private static boolean ground = false;
    private static int delay;

    private ThunderClickTpController() {}

    public static void loadSettings(JsonObject json) {
        blockOffset = (float) clamp(number(json, "thunderClickTpOffset", 1.0), -1.0, 1.0);
        spoofs = (int) clamp(number(json, "thunderClickTpSpoofs", 0), 0, 40);
        ground = json.has("thunderClickTpGround") && json.get("thunderClickTpGround").getAsBoolean();
    }

    public static void saveSettings(JsonObject json) {
        json.addProperty("thunderClickTpOffset", blockOffset);
        json.addProperty("thunderClickTpSpoofs", spoofs);
        json.addProperty("thunderClickTpGround", ground);
    }

    private static double number(JsonObject json, String key, double fallback) {
        return json.has(key) ? json.get(key).getAsDouble() : fallback;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    public static boolean isEnabled() { return SpiderClient.isThunderClickTpEnabled(); }
    public static float getBlockOffset() { return blockOffset; }
    public static int getSpoofs() { return spoofs; }
    public static boolean isGround() { return ground; }
    public static void changeBlockOffset(float amount) {
        blockOffset = (float) clamp(blockOffset + amount, -1.0, 1.0);
        SpiderClient.saveSettingsFromController();
    }
    public static void changeSpoofs(int amount) {
        spoofs = (int) clamp(spoofs + amount, 0, 40);
        SpiderClient.saveSettingsFromController();
    }
    public static void toggleGround() {
        ground = !ground;
        SpiderClient.saveSettingsFromController();
    }

    public static void tick() {
        if (delay > 0) delay--;
    }

    public static void renderTarget(LocalPlayer player) {
        if (!isEnabled() || player == null || player.level() == null) return;
        HitResult hit = player.pick(256.0, 1.0F, false);
        if (hit instanceof BlockHitResult blockHit) {
            BlockPos pos = blockHit.getBlockPos();
            try {
                Gizmos.cuboid(pos, GizmoStyle.stroke(0xFFB68CFF, 2.5f)).setAlwaysOnTop();
            } catch (IllegalStateException ignored) {
                // Native gizmo collector is not active in this tick phase.
            }
        }
    }

    public static void teleport(LocalPlayer player) {
        if (!SpiderClient.isThunderClickTpEnabled() || player == null || player.connection == null || delay > 0) return;
        HitResult hit = player.pick(256.0, 1.0F, false);
        if (!(hit instanceof BlockHitResult blockHit)) {
            player.displayClientMessage(net.minecraft.network.chat.Component.literal("Thunder ClickTP: блок не выбран."), true);
            return;
        }

        Vec3 destination = blockHit.getBlockPos().getCenter().add(0.0, blockOffset, 0.0);
        for (int i = 0; i < spoofs; i++) {
            player.connection.send(new ServerboundMovePlayerPacket.Pos(
                destination.x, destination.y, destination.z, ground, player.horizontalCollision
            ));
        }
        player.setPos(destination);
        delay = 5;
        player.displayClientMessage(net.minecraft.network.chat.Component.literal(
            "Thunder ClickTP: " + blockHit.getBlockPos().getX() + " "
                + blockHit.getBlockPos().getY() + " " + blockHit.getBlockPos().getZ()
        ), true);
    }
}
