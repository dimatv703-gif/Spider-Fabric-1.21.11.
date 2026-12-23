package com.dimatv.spider;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;
import java.nio.file.Files;
import java.nio.file.Path;

/** Spider client. Movement logic adapted from LiquidBounce (GPL-3.0-or-later). */
public final class SpiderClient implements ClientModInitializer {
    public enum Mode {
        VANILLA("Vanilla"), POLAR("Polar-29.03.2025"), VULCAN("Vulcan-2.8.8");
        private final String displayName;
        Mode(String name) { displayName = name; }
        public String displayName() { return displayName; }
        public Mode next() { return values()[(ordinal() + 1) % values().length]; }
    }

    public enum FlyMode {
        VANILLA("Vanilla"), CREATIVE("Creative"), JETPACK("Jetpack"),
        VULCAN_277("Vulcan-2.7.7"), SPARTAN_524("Spartan-524");
        private final String label;
        FlyMode(String label) { this.label = label; }
        public String label() { return label; }
        public FlyMode next() { return values()[(ordinal() + 1) % values().length]; }
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("spider.json");
    private static boolean loadingConfig;
    private static boolean spiderEnabled, flyEnabled, airWalkEnabled, clickTpEnabled;
    private static int clickTpStage, clickTpTicks;
    private static FlyMode flyMode = FlyMode.VANILLA;
    private static int flyTicks;
    private static boolean savedMayfly, savedFlying, abilitySnapshot;
    private static KeyMapping clickTpKey;
    private static Mode mode = Mode.VANILLA;
    private static float motion = 0.3f, jumpHeight = 0.55f;
    private static double flySpeed = 0.42, verticalSpeed = 0.42;
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("spider", "general"));
    private static KeyMapping menuKey, spiderKey, flyKey, airWalkKey;
    private static int vulcanTicks, vulcanStage;
    private static boolean requiresStop;

    @Override
    public void onInitializeClient() {
        loadConfig();
        menuKey = register("key.spider.menu", GLFW.GLFW_KEY_B);
        spiderKey = register("key.spider.toggle", GLFW.GLFW_KEY_G);
        flyKey = register("key.spider.fly", GLFW.GLFW_KEY_F);
        airWalkKey = register("key.spider.airwalk", GLFW.GLFW_KEY_H);
        clickTpKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.spider.clicktp", InputConstants.Type.MOUSE, GLFW.GLFW_MOUSE_BUTTON_MIDDLE, CATEGORY));
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> saveConfig());

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(
            ClientCommandManager.literal("spider").executes(context -> {
                Minecraft.getInstance().setScreen(new SpiderScreen()); return 1;
            }).then(ClientCommandManager.literal("toggle").executes(context -> {
                setEnabled(!spiderEnabled); return 1;
            }))
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.consumeClick()) if (client.screen == null) client.setScreen(new SpiderScreen());
            while (spiderKey.consumeClick()) setEnabled(!spiderEnabled);
            while (flyKey.consumeClick()) setFlyEnabled(!flyEnabled);
            while (airWalkKey.consumeClick()) setAirWalkEnabled(!airWalkEnabled);
            while (clickTpKey.consumeClick()) { if (clickTpEnabled && client.player != null && clickTpStage == 0) startClickTp(client.player); }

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
            if (flyEnabled) {
                if (!abilitySnapshot) {
                    savedMayfly = player.getAbilities().mayfly;
                    savedFlying = player.getAbilities().flying;
                    abilitySnapshot = true;
                }
                fly(player);
            } else if (abilitySnapshot) {
                player.getAbilities().mayfly = savedMayfly;
                player.getAbilities().flying = savedFlying;
                abilitySnapshot = false;
                flyTicks = 0;
            }
            tickClickTp(player);
            if (airWalkEnabled && !player.isFallFlying() && !player.getAbilities().flying) {
                Vec3 v = player.getDeltaMovement();
                if (player.input.keyPresses.jump()) player.setDeltaMovement(v.x, Math.max(0, v.y), v.z);
                else if (player.input.keyPresses.shift()) player.setDeltaMovement(v.x, Math.min(0, v.y), v.z);
                else if (v.y < 0) player.setDeltaMovement(v.x, 0, v.z);
            }
        });
    }

    private static void loadConfig() {
        loadingConfig = true;
        try {
            if (Files.exists(CONFIG)) {
                JsonObject j = GSON.fromJson(Files.readString(CONFIG), JsonObject.class);
                if (j != null) {
                    spiderEnabled = bool(j, "spiderEnabled", false);
                    flyEnabled = bool(j, "flyEnabled", false);
                    airWalkEnabled = bool(j, "airWalkEnabled", false);
                    clickTpEnabled = bool(j, "clickTpEnabled", false);
                    mode = enumValue(Mode.class, str(j, "spiderMode", "VANILLA"), Mode.VANILLA);
                    flyMode = enumValue(FlyMode.class, str(j, "flyMode", "VANILLA"), FlyMode.VANILLA);
                    motion = (float) clamp(number(j, "motion", 0.3), .05, .8);
                    jumpHeight = (float) clamp(number(j, "jumpHeight", 0.55), .42, .6);
                    flySpeed = clamp(number(j, "flySpeed", 0.42), .1, 2.0);
                    verticalSpeed = clamp(number(j, "verticalSpeed", 0.42), .1, 2.0);
                }
            }
        } catch (Exception e) {
            System.err.println("[Spider] Could not load config: " + e.getMessage());
        } finally {
            loadingConfig = false;
        }
    }

    private static boolean bool(JsonObject j, String k, boolean d) { return j.has(k) ? j.get(k).getAsBoolean() : d; }
    private static String str(JsonObject j, String k, String d) { return j.has(k) ? j.get(k).getAsString() : d; }
    private static double number(JsonObject j, String k, double d) { return j.has(k) ? j.get(k).getAsDouble() : d; }
    private static <T extends Enum<T>> T enumValue(Class<T> type, String value, T fallback) {
        try { return Enum.valueOf(type, value); } catch (Exception ignored) { return fallback; }
    }
    private static float clamp(float v, float min, float max) { return Math.max(min, Math.min(max, v)); }
    private static double clamp(double v, double min, double max) { return Math.max(min, Math.min(max, v)); }

    private static void saveConfig() {
        if (loadingConfig) return;
        try {
            JsonObject j = new JsonObject();
            j.addProperty("spiderEnabled", spiderEnabled);
            j.addProperty("flyEnabled", flyEnabled);
            j.addProperty("airWalkEnabled", airWalkEnabled);
            j.addProperty("clickTpEnabled", clickTpEnabled);
            j.addProperty("spiderMode", mode.name());
            j.addProperty("flyMode", flyMode.name());
            j.addProperty("motion", motion);
            j.addProperty("jumpHeight", jumpHeight);
            j.addProperty("flySpeed", flySpeed);
            j.addProperty("verticalSpeed", verticalSpeed);
            Files.createDirectories(CONFIG.getParent());
            Files.writeString(CONFIG, GSON.toJson(j));
        } catch (Exception e) {
            System.err.println("[Spider] Could not save config: " + e.getMessage());
        }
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

    /** Experimental ClickTP. This is not a full Blink/FakeLag implementation. */
    private static void startClickTp(LocalPlayer p) {
        HitResult hit = p.pick(60.0, 1.0f, false);
        if (!(hit instanceof BlockHitResult blockHit)) return;
        BlockPos bp = blockHit.getBlockPos();
        if (p.level().getBlockState(bp).getCollisionShape(p.level(), bp).isEmpty()) return;
        BlockPos feet = bp.above(), head = feet.above();
        if (!p.level().getBlockState(feet).getCollisionShape(p.level(), feet).isEmpty()
            || !p.level().getBlockState(head).getCollisionShape(p.level(), head).isEmpty()) return;
        double x = bp.getX() + 0.5, y = bp.getY() + 1.0, z = bp.getZ() + 0.5;
        p.setPos(x, y, z);
        p.connection.send(new ServerboundMovePlayerPacket.Pos(x, y, z, true, false));
        clickTpStage = 1; clickTpTicks = 0;
    }

    private static void tickClickTp(LocalPlayer p) {
        if (clickTpStage == 0) return;
        clickTpTicks++;
        if (clickTpStage == 1 && clickTpTicks >= 2) {
            p.setDeltaMovement(p.getDeltaMovement().x, 0.42, p.getDeltaMovement().z);
            p.connection.send(new ServerboundMovePlayerPacket.Pos(p.getX(), p.getY(), p.getZ(), true, false));
            clickTpStage = 2; clickTpTicks = 0;
        } else if (clickTpStage == 2 && (p.getDeltaMovement().y < -0.2 || clickTpTicks >= 20)) {
            p.setDeltaMovement(p.getDeltaMovement().x, 0.42, p.getDeltaMovement().z);
            p.connection.send(new ServerboundMovePlayerPacket.Pos(p.getX(), p.getY(), p.getZ(), true, false));
            clickTpStage = 3; clickTpTicks = 0;
        } else if (clickTpStage == 3 && (p.onGround() || clickTpTicks >= 40)) {
            clickTpStage = 0;
        }
    }

    private static void fly(LocalPlayer p) {
        var keys = p.input.keyPresses;
        double forward = (keys.forward() ? 1 : 0) - (keys.backward() ? 1 : 0);
        double strafe = (keys.left() ? 1 : 0) - (keys.right() ? 1 : 0);
        double length = Math.sqrt(forward * forward + strafe * strafe);
        if (length > 1) { forward /= length; strafe /= length; }
        double yaw = Math.toRadians(p.getYRot());
        double x = (strafe * Math.cos(yaw) - forward * Math.sin(yaw)) * flySpeed;
        double z = (forward * Math.cos(yaw) + strafe * Math.sin(yaw)) * flySpeed;
        switch (flyMode) {
            case VANILLA -> {
                p.setDeltaMovement(x, keys.jump() ? verticalSpeed : keys.shift() ? -verticalSpeed : 0.0, z);
                if (++flyTicks % 40 == 0 && !p.onGround()) p.setDeltaMovement(x, -0.04, z);
            }
            case CREATIVE -> {
                p.getAbilities().mayfly = true;
                p.getAbilities().flying = true;
                p.getAbilities().setFlyingSpeed((float) Math.min(0.5, flySpeed * 0.1));
                p.setDeltaMovement(x, 0.0, z);
            }
            case JETPACK -> {
                double y = p.getDeltaMovement().y;
                if (keys.jump()) y = Math.min(verticalSpeed, y + 0.12);
                else if (keys.shift()) y = -verticalSpeed;
                p.setDeltaMovement(x, y, z);
            }
            case VULCAN_277 -> {
                if (p.fallDistance > 0.1f) {
                    double y = (p.tickCount % 2 == 0) ? -0.155 : -0.1;
                    p.setDeltaMovement(x, y, z);
                } else p.setDeltaMovement(x, p.getDeltaMovement().y, z);
            }
            case SPARTAN_524 -> p.setDeltaMovement(-Math.sin(yaw) * 0.28, 0.0, Math.cos(yaw) * 0.28);
        }
        p.fallDistance = 0;
    }

    public static boolean isClickTpEnabled(){return clickTpEnabled;}
    public static void setClickTpEnabled(boolean v){clickTpEnabled=v; if(!v) clickTpStage=0; saveConfig();}
    public static boolean isEnabled(){return spiderEnabled;}
    public static void setEnabled(boolean v){spiderEnabled=v; saveConfig();}
    public static Mode getMode(){return mode;}
    public static void cycleMode(){mode=mode.next(); saveConfig();}
    public static float getMotion(){return motion;}
    public static void changeMotion(float a){motion=clamp(motion+a,.05f,.8f); saveConfig();}
    public static float getJumpHeight(){return jumpHeight;}
    public static void changeJumpHeight(float a){jumpHeight=clamp(jumpHeight+a,.42f,.6f); saveConfig();}
    public static boolean isFlyEnabled(){return flyEnabled;}
    public static void setFlyEnabled(boolean v){flyEnabled=v; if(!v) flyTicks=0; saveConfig();}
    public static FlyMode getFlyMode(){return flyMode;}
    public static void cycleFlyMode(){flyMode=flyMode.next(); saveConfig();}
    public static boolean isAirWalkEnabled(){return airWalkEnabled;}
    public static void setAirWalkEnabled(boolean v){airWalkEnabled=v; saveConfig();}
    public static double getFlySpeed(){return flySpeed;}
    public static void changeFlySpeed(double a){flySpeed=clamp(flySpeed+a,.1,2.0); saveConfig();}
    public static double getVerticalSpeed(){return verticalSpeed;}
    public static void changeVerticalSpeed(double a){verticalSpeed=clamp(verticalSpeed+a,.1,2.0); saveConfig();}
}