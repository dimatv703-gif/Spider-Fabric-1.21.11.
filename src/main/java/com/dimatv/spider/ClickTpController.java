/*
 * ClickTP controller for BanClient.
 * The state machine is adapted from LiquidBounce's GPL-3.0-or-later ClickTP
 * concept. This implementation adds bounded waits, packet-queue limits and
 * unconditional cleanup so a failed attempt cannot leave Blink/collision active.
 */
package com.dimatv.spider;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.GizmoStyle;

import java.util.ArrayDeque;
import java.util.Queue;

public final class ClickTpController {
    private static final int MAX_QUEUED_PACKETS = 512;
    private static final Queue<Packet<?>> PACKETS = new ArrayDeque<>();
    private static boolean queueing;
    private static boolean flushing;
    private static boolean requiresCollision;
    private static boolean requiresMovement;
    private static boolean swapMovement;
    private static int stage;
    private static int stageTicks;
    private static int jumpsDone;
    private static int cooldownTicks;
    private static BlockPos target;
    private static ClientPacketListener packetConnection;

    private static double range = 60.0;
    private static int cooldown = 20;
    private static int lagAfter = 40;
    private static int jumps = 3;
    private static int startDelay = 5;

    private ClickTpController() {}

    public static void loadSettings(JsonObject json) {
        range = clamp(number(json, "clickTpRange", 60), 10, 500);
        cooldown = (int) clamp(number(json, "clickTpCooldown", 20), 0, 120);
        lagAfter = (int) clamp(number(json, "clickTpLagAfter", 40), 0, 120);
        jumps = (int) clamp(number(json, "clickTpJumps", 3), 1, 10);
        startDelay = (int) clamp(number(json, "clickTpStartDelay", 5), 0, 20);
    }

    public static void saveSettings(JsonObject json) {
        json.addProperty("clickTpRange", range);
        json.addProperty("clickTpCooldown", cooldown);
        json.addProperty("clickTpLagAfter", lagAfter);
        json.addProperty("clickTpJumps", jumps);
        json.addProperty("clickTpStartDelay", startDelay);
    }

    private static double number(JsonObject json, String key, double fallback) {
        return json.has(key) ? json.get(key).getAsDouble() : fallback;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    public static void setRange(double value) { range = clamp(value, 10, 500); SpiderClient.saveSettingsFromController(); }
    public static double getRange() { return range; }
    public static void changeRange(double delta) { setRange(range + delta); }
    public static void setCooldown(int value) { cooldown = (int) clamp(value, 0, 120); SpiderClient.saveSettingsFromController(); }
    public static int getCooldown() { return cooldown; }
    public static void changeCooldown(int delta) { setCooldown(cooldown + delta); }
    public static void setLagAfter(int value) { lagAfter = (int) clamp(value, 0, 120); SpiderClient.saveSettingsFromController(); }
    public static int getLagAfter() { return lagAfter; }
    public static void changeLagAfter(int delta) { setLagAfter(lagAfter + delta); }
    public static void setJumps(int value) { jumps = (int) clamp(value, 1, 10); SpiderClient.saveSettingsFromController(); }
    public static int getJumps() { return jumps; }
    public static void changeJumps(int delta) { setJumps(jumps + delta); }
    public static void setStartDelay(int value) { startDelay = (int) clamp(value, 0, 20); SpiderClient.saveSettingsFromController(); }
    public static int getStartDelay() { return startDelay; }
    public static void changeStartDelay(int delta) { setStartDelay(startDelay + delta); }

    public static boolean isRunning() { return stage != 0; }
    public static boolean requiresCollision() { return requiresCollision; }
    public static boolean requiresMovement() { return requiresMovement; }
    public static boolean shouldQueuePackets() { return queueing && !flushing; }

    /** Called by the ClientPacketListener mixin for every outgoing packet. */
    public static boolean queuePacket(Packet<?> packet) {
        if (!shouldQueuePackets()) return false;
        if (PACKETS.size() >= MAX_QUEUED_PACKETS) {
            abort(Minecraft.getInstance().player, true);
            return false;
        }
        PACKETS.add(packet);
        return true;
    }

    /** Highlights the currently selected support block while ClickTP is enabled. */
    public static void renderTarget(LocalPlayer player) {
        if (!SpiderClient.isClickTpEnabled() || player == null || player.level() == null) return;
        HitResult hit = player.pick(range, 1.0F, false);
        if (hit instanceof BlockHitResult blockHit) {
            BlockPos pos = blockHit.getBlockPos();
            try {
                Gizmos.cuboid(pos, GizmoStyle.stroke(0xFF61C7FF, 2.0f)).setAlwaysOnTop();
                Gizmos.cuboid(pos.above(), GizmoStyle.stroke(0x6661C7FF, 1.0f)).setAlwaysOnTop();
            } catch (IllegalStateException ignored) {
                // Gizmo collector may not be active during a world transition.
            }
        }
    }

    public static void start(LocalPlayer player) {
        if (!SpiderClient.isClickTpEnabled() || player == null || stage != 0 || cooldownTicks > 0) return;

        HitResult hit = player.pick(range, 1.0F, false);
        if (!(hit instanceof BlockHitResult blockHit)) {
            message(player, "ClickTP: блок не выбран.");
            return;
        }

        BlockPos support = blockHit.getBlockPos();
        if (player.level().getBlockState(support)
            .getCollisionShape(player.level(), support).isEmpty()) {
            message(player, "ClickTP: под целью нет опорного блока.");
            return;
        }

        BlockPos feet = support.above();
        BlockPos head = feet.above();
        if (!player.level().getBlockState(feet).getCollisionShape(player.level(), feet).isEmpty()
            || !player.level().getBlockState(head).getCollisionShape(player.level(), head).isEmpty()) {
            message(player, "ClickTP: над блоком недостаточно места.");
            return;
        }

        Vec3 destination = new Vec3(support.getX() + 0.5, support.getY() + 1.5, support.getZ() + 0.5);
        if (!player.level().noCollision(player, player.getBoundingBox().move(
            destination.x - player.getX(), destination.y - player.getY(), destination.z - player.getZ()))) {
            message(player, "ClickTP: место занято.");
            return;
        }

        target = support;
        packetConnection = player.connection;
        PACKETS.clear();
        queueing = true;
        flushing = false;
        requiresCollision = false;
        requiresMovement = false;
        swapMovement = false;
        jumpsDone = 0;
        stageTicks = 0;
        stage = 1;

        // Local position changes immediately; movement packets are buffered until the sequence ends.
        player.setPos(destination);
        player.setDeltaMovement(Vec3.ZERO);
        message(player, "ClickTP: начало — " + support.getX() + " " + support.getY() + " " + support.getZ());
    }

    public static void tick(LocalPlayer player) {
        if (cooldownTicks > 0) cooldownTicks--;
        if (stage == 0) return;
        if (player == null || player.connection == null || packetConnection != player.connection) {
            abort(player, true);
            return;
        }

        stageTicks++;
        switch (stage) {
            case 1 -> {
                if (stageTicks >= startDelay) {
                    stage = 2;
                    stageTicks = 0;
                }
            }
            case 2 -> {
                if (player.onGround()) {
                    // Enable the temporary block-shape override immediately before each jump.
                    requiresCollision = true;
                    player.jumpFromGround();
                    jumpsDone++;
                    stage = 3;
                    stageTicks = 0;
                } else if (stageTicks > 12) {
                    fail(player, "не удалось получить опору для прыжка");
                }
            }
            case 3 -> {
                if (stageTicks >= 1 && player.onGround()) {
                    requiresCollision = false;
                    if (jumpsDone < jumps) {
                        stage = 2;
                        stageTicks = 0;
                    } else {
                        requiresMovement = true;
                        stage = 4;
                        stageTicks = 0;
                    }
                } else if (stageTicks > 30) {
                    fail(player, "истекло ожидание приземления");
                }
            }
            case 4 -> {
                // Alternating lateral input, matching ClickTP's final movement phase.
                double yaw = Math.toRadians(player.getYRot());
                double side = swapMovement ? -0.075 : 0.075;
                Vec3 velocity = player.getDeltaMovement();
                player.setDeltaMovement(Math.cos(yaw) * side, velocity.y,
                    Math.sin(yaw) * side);
                swapMovement = !swapMovement;
                if (stageTicks >= lagAfter) finish(player);
            }
            default -> abort(player, true);
        }
    }

    private static void finish(LocalPlayer player) {
        requiresCollision = false;
        requiresMovement = false;
        stage = 0;
        stageTicks = 0;
        flushPackets();
        cooldownTicks = cooldown;
        if (target != null) message(player, "ClickTP: последовательность завершена.");
        target = null;
        packetConnection = null;
    }

    private static void fail(LocalPlayer player, String reason) {
        message(player, "ClickTP: остановлено — " + reason + ".");
        abort(player, true);
        cooldownTicks = cooldown;
    }

    public static void abort(LocalPlayer player, boolean flush) {
        requiresCollision = false;
        requiresMovement = false;
        stage = 0;
        stageTicks = 0;
        jumpsDone = 0;
        target = null;
        if (flush) flushPackets();
        else PACKETS.clear();
        queueing = false;
        packetConnection = null;
    }

    private static void flushPackets() {
        ClientPacketListener connection = packetConnection;
        queueing = false;
        if (connection == null || PACKETS.isEmpty()) {
            PACKETS.clear();
            return;
        }
        flushing = true;
        try {
            Packet<?> packet;
            while ((packet = PACKETS.poll()) != null) connection.send(packet);
        } catch (Throwable error) {
            PACKETS.clear();
            System.err.println("[BanClient] ClickTP packet flush failed: " + error.getMessage());
        } finally {
            flushing = false;
        }
    }

    private static void message(LocalPlayer player, String text) {
        if (player != null) player.displayClientMessage(Component.literal(text), true);
    }
}
