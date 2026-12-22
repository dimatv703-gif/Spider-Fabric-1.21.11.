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

/** Spider client. Movement logic adapted from LiquidBounce (GPL-3.0-or-later). */
public final class SpiderClient implements ClientModInitializer {
    public enum Mode {
        VANILLA("Vanilla"), POLAR("Polar-29.03.2025"), VULCAN("Vulcan-2.8.8");
        private final String displayName;
        Mode(String name) { displayName = name; }
        public String displayName() { return displayName; }
        public Mode next() { return values()[(ordinal() + 1) % values().length]; }
    }

    private static boolean spiderEnabled;
    private static boolean flyEnabled;
    private static boolean airWalkEnabled;
    private static Mode mode = Mode.VANILLA;
    private static float motion = 0.3f;
    private static float jumpHeight = 0.55f;
    private static double flySpeed = 0.42;
    private static double verticalSpeed = 0.42;
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("spider", "general"));
    private static KeyMapping menuKey, spiderKey, flyKey, airWalkKey;
    private static int vulcanTicks, vulcanStage;
    private static boolean requiresStop;

    @Override
    public void onInitializeClient() {
        menuKey = register("key.spider.menu", GLFW.GLFW_KEY_B);
        spiderKey = register("key.spider.toggle", GLFW.GLFW_KEY_G);
        flyKey = register("key.spider.fly", GLFW.GLFW_KEY_UNKNOWN);
        airWalkKey = register("key.spider.airwalk", GLFW.GLFW_KEY_UNKNOWN);

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(
            ClientCommandManager.literal("spider").executes(context -> {
                Minecraft.getInstance().setScreen(new SpiderScreen()); return 1;
            }).then(ClientCommandManager.literal("toggle").executes(context -> {
                spiderEnabled = !spiderEnabled; return 1;
            }))
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.consumeClick()) if (client.screen == null) client.setScreen(new SpiderScreen());
            while (spiderKey.consumeClick()) spiderEnabled = !spiderEnabled;
            while (flyKey.consumeClick()) flyEnabled = !flyEnabled;
            while (airWalkKey.consumeClick()) airWalkEnabled = !airWalkEnabled;

            LocalPlayer player = client.player;
            if (player == null || client.level == null || client.screen != null) return;
            if (spiderEnabled) {
                switch (mode) {
                    case VANILLA -> vanilla(player);
                    case POLAR -> polar(player);
                    case VULCAN -> vulcan(player);
                }
            } else {
                vulcanStage = 0; vulcanTicks = 0; requiresStop = false;
            }
            if (flyEnabled) fly(player);
            if (airWalkEnabled && !player.isFallFlying() && !player.getAbilities().flying) {
                Vec3 v = player.getDeltaMovement();
                if (player.input.keyPresses.jump()) player.setDeltaMovement(v.x, Math.max(0, v.y), v.z);
                else if (player.input.keyPresses.shift()) player.setDeltaMovement(v.x, Math.min(0, v.y), v.z);
                else if (v.y < 0) player.setDeltaMovement(v.x, 0, v.z);
            }
        });
    }

    private static KeyMapping register(String translation, int key) {
        return KeyBindingHelper.registerKeyBinding(new KeyMapping(translation, InputConstants.Type.KEYSYM, key, CATEGORY));
    }

    private static void vanilla(LocalPlayer p) {
        if (p.horizontalCollision) { Vec3 v=p.getDeltaMovement(); p.setDeltaMovement(v.x,motion,v.z); }
    }
    private static void polar(LocalPlayer p) {
        if (p.horizontalCollision && p.input.keyPresses.jump()) { Vec3 v=p.getDeltaMovement(); p.setDeltaMovement(v.x,jumpHeight,v.z); }
    }
    private static void vulcan(LocalPlayer p) {
        if (p.horizontalCollision && !p.onClimbable() && vulcanStage == 0) {
            requiresStop=true; vulcanStage=1; vulcanTicks=2;
        } else if (!p.horizontalCollision && requiresStop && vulcanStage == 0) {
            Vec3 v=p.getDeltaMovement(); p.setDeltaMovement(v.x,0,v.z); requiresStop=false;
        }
        if (vulcanStage == 0 || --vulcanTicks > 0) return;
        if (vulcanStage == 1) {
            p.setDeltaMovement(0,9.6599696,0); vulcanStage=2; vulcanTicks=2;
        } else {
            p.setDeltaMovement(0,0.0001,0); vulcanStage=0;
        }
    }

    /** Generic input-driven flight; not an anti-cheat bypass. */
    private static void fly(LocalPlayer p) {
        var keys=p.input.keyPresses;
        double forward=(keys.forward()?1:0)-(keys.backward()?1:0);
        double strafe=(keys.left()?1:0)-(keys.right()?1:0);
        double length=Math.sqrt(forward*forward+strafe*strafe);
        if (length>1) { forward/=length; strafe/=length; }
        double yaw=Math.toRadians(p.getYRot());
        double x=(strafe*Math.cos(yaw)-forward*Math.sin(yaw))*flySpeed;
        double z=(forward*Math.cos(yaw)+strafe*Math.sin(yaw))*flySpeed;
        double y=keys.jump()?verticalSpeed:keys.shift()?-verticalSpeed:0;
        p.setDeltaMovement(x,y,z);
        p.fallDistance=0;
    }

    public static boolean isEnabled(){return spiderEnabled;}
    public static void setEnabled(boolean v){spiderEnabled=v;}
    public static Mode getMode(){return mode;}
    public static void cycleMode(){mode=mode.next();}
    public static float getMotion(){return motion;}
    public static void changeMotion(float a){motion=Math.max(.05f,Math.min(.8f,motion+a));}
    public static float getJumpHeight(){return jumpHeight;}
    public static void changeJumpHeight(float a){jumpHeight=Math.max(.42f,Math.min(.6f,jumpHeight+a));}
    public static Component modeText(){return Component.literal("Режим: "+mode.displayName());}
    public static boolean isFlyEnabled(){return flyEnabled;}
    public static void setFlyEnabled(boolean v){flyEnabled=v;}
    public static boolean isAirWalkEnabled(){return airWalkEnabled;}
    public static void setAirWalkEnabled(boolean v){airWalkEnabled=v;}
    public static double getFlySpeed(){return flySpeed;}
    public static void changeFlySpeed(double a){flySpeed=Math.max(.1,Math.min(2.0,flySpeed+a));}
    public static double getVerticalSpeed(){return verticalSpeed;}
    public static void changeVerticalSpeed(double a){verticalSpeed=Math.max(.1,Math.min(2.0,verticalSpeed+a));}
}
