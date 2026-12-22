package com.dimatv.spider;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;

/**
 * Standalone Java port of the LiquidBounce Spider mode logic.
 * The original project is GPL-3.0; this project is distributed under GPL-3.0 too.
 */
public final class SpiderClient implements ClientModInitializer {
    public enum Mode {
        VANILLA("Vanilla"),
        POLAR("Polar-29.03.2025"),
        VULCAN("Vulcan-2.8.8");

        private final String displayName;
        Mode(String displayName) { this.displayName = displayName; }
        public String displayName() { return displayName; }
        public Mode next() { return values()[(ordinal() + 1) % values().length]; }
    }

    private static boolean enabled;
    private static Mode mode = Mode.VANILLA;
    private static float motion = 0.3f;
    private static float jumpHeight = 0.55f;
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("spider", "general"));
    private static KeyMapping menuKey;
    private static KeyMapping toggleKey;
    private static KeyMapping cycleModeKey;

    // Vulcan-2.8.8's two waitTicks(2) phases, ported as a client-tick state machine.
    private static int vulcanTicks;
    private static int vulcanStage;
    private static boolean requiresStop;

    @Override
    public void onInitializeClient() {
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.spider.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, CATEGORY));
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.spider.toggle", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, CATEGORY));
        cycleModeKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.spider.cycle_mode", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, CATEGORY));

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(
                ClientCommandManager.literal("spider").executes(context -> {
                    Minecraft.getInstance().setScreen(new SpiderScreen());
                    return 1;
                }).then(ClientCommandManager.literal("toggle").executes(context -> {
                    enabled = !enabled;
                    return 1;
                }))
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.consumeClick()) {
                if (client.screen == null) client.setScreen(new SpiderScreen());
            }
            while (toggleKey.consumeClick()) enabled = !enabled;
            while (cycleModeKey.consumeClick()) mode = mode.next();

            if (!enabled || client.player == null || client.level == null || client.screen != null) {
                return;
            }

            LocalPlayer player = client.player;
            switch (mode) {
                case VANILLA -> vanilla(player);
                case POLAR -> polar(player);
                case VULCAN -> vulcan(player);
            }
        });
    }

    // LiquidBounce SpiderVanilla: if (horizontalCollision) deltaMovement.y = motion.
    private static void vanilla(LocalPlayer player) {
        if (player.horizontalCollision) {
            Vec3 v = player.getDeltaMovement();
            player.setDeltaMovement(v.x, motion, v.z);
        }
    }

    // Polar mode: preserve the source JumpHeight setting and collision-triggered jump.
    // Collision-box shrinking from LiquidBounce's BlockShapeEvent is handled separately
    // because Fabric does not expose an equivalent event; see README for this limitation.
    private static void polar(LocalPlayer player) {
        if (player.horizontalCollision && player.input.keyPresses.jump()) {
            Vec3 v = player.getDeltaMovement();
            player.setDeltaMovement(v.x, jumpHeight, v.z);
        }
    }

    // LiquidBounce SpiderVulcan288: wait 2 ticks, apply boost, wait 2 ticks, stop.
    private static void vulcan(LocalPlayer player) {
        if (player.horizontalCollision) {
            if (!player.onClimbable()) {
                if (vulcanStage == 0) {
                    requiresStop = true;
                    vulcanStage = 1;
                    vulcanTicks = 2;
                }
            }
        } else if (requiresStop && vulcanStage == 0) {
            Vec3 v = player.getDeltaMovement();
            player.setDeltaMovement(v.x, 0.0, v.z);
            requiresStop = false;
        }

        if (vulcanStage == 0) return;
        if (--vulcanTicks > 0) return;

        if (vulcanStage == 1) {
            player.setDeltaMovement(0.0, 9.6599696, 0.0);
            vulcanStage = 2;
            vulcanTicks = 2;
        } else {
            player.setDeltaMovement(0.0, 0.0001, 0.0);
            vulcanStage = 0;
        }
    }

    public static boolean isEnabled() { return enabled; }
    public static void setEnabled(boolean value) { enabled = value; }
    public static Mode getMode() { return mode; }
    public static void cycleMode() { mode = mode.next(); }

    public static float getMotion() { return motion; }
    public static void changeMotion(float amount) {
        motion = Math.max(0.05f, Math.min(0.8f, motion + amount));
    }

    public static float getJumpHeight() { return jumpHeight; }
    public static void changeJumpHeight(float amount) {
        jumpHeight = Math.max(0.42f, Math.min(0.6f, jumpHeight + amount));
    }

    public static Component modeText() {
        return Component.literal("Режим: " + mode.displayName());
    }
}
