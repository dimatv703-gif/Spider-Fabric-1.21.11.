package com.dimatv.spider;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

public final class SpiderClient implements ClientModInitializer {
    private static boolean enabled = false;
    private static boolean menuWasDown = false;
    private static boolean toggleWasDown = false;
    private static float climbSpeed = 0.26f;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.getWindow() == null) return;

            long window = client.getWindow().getWindow();
            boolean menuDown = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_B) == GLFW.GLFW_PRESS;
            boolean toggleDown = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_G) == GLFW.GLFW_PRESS;

            if (menuDown && !menuWasDown && client.screen == null) {
                client.setScreen(new SpiderScreen());
            }
            if (toggleDown && !toggleWasDown && client.screen == null) {
                enabled = !enabled;
            }

            menuWasDown = menuDown;
            toggleWasDown = toggleDown;

            if (!enabled || client.player == null || client.level == null || client.screen != null) return;
            climb(client.player);
        });
    }

    private static void climb(LocalPlayer player) {
        if (!player.horizontalCollision || player.isFallFlying() || player.isPassenger()) return;

        Vec3 movement = player.getDeltaMovement();
        double horizontal = Math.abs(player.xxa) + Math.abs(player.zza);
        if (horizontal < 0.01 && !player.input.keyPresses.forward()) return;

        double nextY = Math.max(movement.y, climbSpeed);
        player.setDeltaMovement(movement.x, nextY, movement.z);
        player.fallDistance = 0;
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public static void setEnabled(boolean value) {
        enabled = value;
    }

    public static float getClimbSpeed() {
        return climbSpeed;
    }

    public static void changeSpeed(float amount) {
        climbSpeed = Math.max(0.10f, Math.min(0.42f, climbSpeed + amount));
    }
}
