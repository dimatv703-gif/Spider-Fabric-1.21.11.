package com.dimatv.spider;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.GizmoStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Client-side visual modules. All settings are persisted in config/banclient.json. */
public final class VisualModules {
    private static boolean animations, aspectRatio, jumpCircle, nameTags, particles, storageEsp, worldTweaks;
    private static boolean animationMainHand = true, animationOffHand = true;
    private static float ratio = 1.78f;
    private static int worldTime = 21, storageRadius = 8, tick;
    private static boolean nameHealth = true, nameDistance = true, nameBackground = true;
    private static boolean namePing, nameGamemode;
    private static float nameScale = 0.85f;
    private static int nameRange = 64, nameColor = 0xFFE7D7FF, nameInfoColor = 0xFF9FE8C0;
    private static int jumpParticle = 0, jumpCount = 40;
    private static float jumpRadius = 0.72f;
    private static int jumpColor = 0xFFB68CFF;
    private static int particleType = 0, particleDensity = 3;
    private static float particleRadius = 1.25f;
    private static int storageColor = 0xFFFFB347;
    private static boolean storageChests = true, storageBarrels = true, storageShulkers = true, storageUtility = true;
    private static int worldWeather = 0; // 0=server, 1=clear, 2=rain, 3=thunder
    private static double worldGamma = 1.0;
    private static int worldTint = 0xFFB68CFF;
    private static float worldTintStrength = 0.35f;
    private static boolean worldTintEnabled;
    private static boolean gammaOverride;
    private static double oldGamma = -1;
    private static long oldDayTime = Long.MIN_VALUE;
    private static ClientLevel snapshotLevel;
    private static float oldRain = -1, oldThunder = -1;
    private static final List<BlockPos> STORAGE_CACHE = new ArrayList<>();
    private static boolean wasGrounded;
    private static final Random RANDOM = new Random();

    private VisualModules() {}

    public static void load(JsonObject j) {
        animations = bool(j,"visualAnimations",false); aspectRatio = bool(j,"visualAspectRatio",false);
        jumpCircle = bool(j,"visualJumpCircle",false); nameTags = bool(j,"visualNameTags",false);
        particles = bool(j,"visualParticles",false); storageEsp = bool(j,"visualStorageEsp",false);
        worldTweaks = bool(j,"visualWorldTweaks",false);
        animationMainHand = bool(j,"animationMainHand",true);
        animationOffHand = bool(j,"animationOffHand",true);
        ratio=(float)clamp(number(j,"visualRatio",1.78),.5,3);
        worldTime=(int)clamp(number(j,"visualWorldTime",21),0,23);
        storageRadius=(int)clamp(number(j,"visualStorageRadius",8),4,16);
        nameHealth=bool(j,"nameHealth",true); nameDistance=bool(j,"nameDistance",true);
        nameBackground=bool(j,"nameBackground",true);
        namePing=bool(j,"namePing",false); nameGamemode=bool(j,"nameGamemode",false);
        nameScale=(float)clamp(number(j,"nameScale",.85),.5,1.5);
        nameRange=(int)clamp(number(j,"nameRange",64),8,256);
        nameColor=(int)number(j,"nameColor",0xFFE7D7FF);
        nameInfoColor=(int)number(j,"nameInfoColor",0xFF9FE8C0);
        jumpParticle=(int)clamp(number(j,"jumpParticle",0),0,10);
        jumpCount=(int)clamp(number(j,"jumpCount",40),12,96);
        jumpRadius=(float)clamp(number(j,"jumpRadius",.72),.25,2.5);
        jumpColor=(int)number(j,"jumpColor",0xFFB68CFF);
        particleType=(int)clamp(number(j,"particleType",0),0,10);
        particleDensity=(int)clamp(number(j,"particleDensity",3),1,12);
        particleRadius=(float)clamp(number(j,"particleRadius",1.25),.25,4);
        storageColor=(int)number(j,"storageColor",0xFFFFB347);
        storageChests=bool(j,"storageChests",true);
        storageBarrels=bool(j,"storageBarrels",true);
        storageShulkers=bool(j,"storageShulkers",true);
        storageUtility=bool(j,"storageUtility",true);
        worldWeather=(int)clamp(number(j,"worldWeather",0),0,3);
        worldGamma=clamp(number(j,"worldGamma",1.0),.5,1.0);
        gammaOverride=bool(j,"gammaOverride",false);
        worldTint=(int)number(j,"worldTint",0xFFB68CFF);
        worldTintStrength=(float)clamp(number(j,"worldTintStrength",0.35),0,1);
        worldTintEnabled=bool(j,"worldTintEnabled",false);
    }

    public static void save(JsonObject j) {
        j.addProperty("visualAnimations",animations); j.addProperty("visualAspectRatio",aspectRatio);
        j.addProperty("visualJumpCircle",jumpCircle); j.addProperty("visualNameTags",nameTags);
        j.addProperty("visualParticles",particles); j.addProperty("visualStorageEsp",storageEsp);
        j.addProperty("visualWorldTweaks",worldTweaks); j.addProperty("visualRatio",ratio);
        j.addProperty("animationMainHand",animationMainHand);
        j.addProperty("animationOffHand",animationOffHand);
        j.addProperty("visualWorldTime",worldTime); j.addProperty("visualStorageRadius",storageRadius);
        j.addProperty("nameHealth",nameHealth); j.addProperty("nameDistance",nameDistance);
        j.addProperty("nameBackground",nameBackground); j.addProperty("namePing",namePing);
        j.addProperty("nameGamemode",nameGamemode); j.addProperty("nameScale",nameScale);
        j.addProperty("nameRange",nameRange); j.addProperty("nameColor",nameColor);
        j.addProperty("nameInfoColor",nameInfoColor); j.addProperty("jumpParticle",jumpParticle);
        j.addProperty("jumpCount",jumpCount); j.addProperty("jumpRadius",jumpRadius); j.addProperty("jumpColor",jumpColor);
        j.addProperty("particleType",particleType); j.addProperty("particleDensity",particleDensity);
        j.addProperty("particleRadius",particleRadius); j.addProperty("storageColor",storageColor);
        j.addProperty("storageChests",storageChests); j.addProperty("storageBarrels",storageBarrels);
        j.addProperty("storageShulkers",storageShulkers); j.addProperty("storageUtility",storageUtility);
        j.addProperty("worldWeather",worldWeather); j.addProperty("worldGamma",worldGamma);
        j.addProperty("gammaOverride",gammaOverride);
        j.addProperty("worldTint",worldTint);
        j.addProperty("worldTintStrength",worldTintStrength);
        j.addProperty("worldTintEnabled",worldTintEnabled);
    }

    private static boolean bool(JsonObject j,String k,boolean d){return j.has(k)?j.get(k).getAsBoolean():d;}
    private static double number(JsonObject j,String k,double d){return j.has(k)?j.get(k).getAsDouble():d;}
    private static double clamp(double v,double a,double b){return Math.max(a,Math.min(b,v));}
    private static int clampInt(int v,int a,int b){return Math.max(a,Math.min(b,v));}
    private static void changed(){SpiderClient.saveSettingsFromController();}

    public static boolean animations(){return animations;} public static boolean aspectRatio(){return aspectRatio;}
    public static boolean animationMainHand(){return animationMainHand;}
    public static boolean animationOffHand(){return animationOffHand;}
    public static void toggleAnimationMainHand(){animationMainHand=!animationMainHand;changed();}
    public static void toggleAnimationOffHand(){animationOffHand=!animationOffHand;changed();}
    public static boolean jumpCircle(){return jumpCircle;} public static boolean nameTags(){return nameTags;}
    public static boolean particles(){return particles;} public static boolean storageEsp(){return storageEsp;}
    public static boolean worldTweaks(){return worldTweaks;} public static float ratio(){return ratio;}
    public static int worldTime(){return worldTime;} public static int storageRadius(){return storageRadius;}
    public static boolean nameHealth(){return nameHealth;} public static boolean nameDistance(){return nameDistance;}
    public static boolean nameBackground(){return nameBackground;}
    public static boolean namePing(){return namePing;} public static boolean nameGamemode(){return nameGamemode;}
    public static float nameScale(){return nameScale;}
    public static int nameRange(){return nameRange;} public static int nameColor(){return nameColor;}
    public static int nameInfoColor(){return nameInfoColor;} public static int jumpCount(){return jumpCount;}
    public static float jumpRadius(){return jumpRadius;} public static int jumpParticle(){return jumpParticle;} public static int jumpColor(){return jumpColor;}
    public static int particleType(){return particleType;} public static int particleDensity(){return particleDensity;}
    public static float particleRadius(){return particleRadius;} public static int storageColor(){return storageColor;}
    public static boolean storageChests(){return storageChests;} public static boolean storageBarrels(){return storageBarrels;}
    public static boolean storageShulkers(){return storageShulkers;} public static boolean storageUtility(){return storageUtility;}
    public static void toggleStorageChests(){storageChests=!storageChests;STORAGE_CACHE.clear();changed();}
    public static void toggleStorageBarrels(){storageBarrels=!storageBarrels;STORAGE_CACHE.clear();changed();}
    public static void toggleStorageShulkers(){storageShulkers=!storageShulkers;STORAGE_CACHE.clear();changed();}
    public static void toggleStorageUtility(){storageUtility=!storageUtility;STORAGE_CACHE.clear();changed();}
    public static int worldWeather(){return worldWeather;} public static double worldGamma(){return worldGamma;}
    public static boolean gammaOverride(){return gammaOverride;}
    public static int worldTint(){return worldTint;}
    public static float worldTintStrength(){return worldTintStrength;}
    public static boolean worldTintEnabled(){return worldTintEnabled;}

    public static void toggle(String id){switch(id){
        case "animations"->animations=!animations; case "aspect"->aspectRatio=!aspectRatio;
        case "jump"->jumpCircle=!jumpCircle; case "nametags"->nameTags=!nameTags;
        case "particles"->particles=!particles; case "storage"->storageEsp=!storageEsp;
        case "world"->worldTweaks=!worldTweaks;}
        boolean enabled = switch(id) {
            case "animations" -> animations; case "aspect" -> aspectRatio; case "jump" -> jumpCircle;
            case "nametags" -> nameTags; case "particles" -> particles; case "storage" -> storageEsp;
            case "world" -> worldTweaks; default -> false;
        };
        HudManager.notify(id + (enabled ? " enabled" : " disabled"));
        changed();
    }

    public static void changeRatio(float d){ratio=(float)clamp(ratio+d,.5,3);changed();}
    public static void changeWorldTime(int d){worldTime=clampInt(worldTime+d,0,23);changed();}
    public static void changeStorageRadius(int d){storageRadius=clampInt(storageRadius+d,4,16);STORAGE_CACHE.clear();changed();}
    public static void toggleNameHealth(){nameHealth=!nameHealth;changed();}
    public static void toggleNameDistance(){nameDistance=!nameDistance;changed();}
    public static void toggleNameBackground(){nameBackground=!nameBackground;changed();}
    public static void toggleNamePing(){namePing=!namePing;changed();}
    public static void toggleNameGamemode(){nameGamemode=!nameGamemode;changed();}
    public static void changeNameScale(float d){nameScale=(float)clamp(nameScale+d,.5,1.5);changed();}
    public static void changeNameRange(int d){nameRange=clampInt(nameRange+d,8,256);changed();}
    public static void cycleNameColor(){nameColor=nextColor(nameColor);changed();} public static void setNameColor(int c){nameColor=c;changed();}
    public static void cycleInfoColor(){nameInfoColor=nextColor(nameInfoColor);changed();} public static void setInfoColor(int c){nameInfoColor=c;changed();}
    public static void changeJumpCount(int d){jumpCount=clampInt(jumpCount+d,12,96);changed();}
    public static void changeJumpRadius(float d){jumpRadius=(float)clamp(jumpRadius+d,.25,2.5);changed();}
    public static void cycleJumpParticle(){jumpParticle=(jumpParticle+1)%11;changed();}
    public static void cycleJumpColor(){jumpColor=nextColor(jumpColor);changed();} public static void setJumpColor(int c){jumpColor=c;changed();}
    public static void changeParticleDensity(int d){particleDensity=clampInt(particleDensity+d,1,12);changed();}
    public static void changeParticleRadius(float d){particleRadius=(float)clamp(particleRadius+d,.25,4);changed();}
    public static void cycleParticleType(){particleType=(particleType+1)%11;changed();}
    public static void cycleStorageColor(){storageColor=nextColor(storageColor);changed();} public static void setStorageColor(int c){storageColor=c;changed();}
    public static void cycleWorldWeather(){worldWeather=(worldWeather+1)%4;changed();}
    public static void changeWorldGamma(double d){worldGamma=clamp(worldGamma+d,.5,1.0);changed();}
    public static void toggleGammaOverride(){gammaOverride=!gammaOverride;changed();}
    public static void toggleWorldTint(){worldTintEnabled=!worldTintEnabled;changed();}
    public static void cycleWorldTint(){worldTint=nextColor(worldTint);changed();} public static void setWorldTint(int c){worldTint=c;changed();}
    public static void changeWorldTintStrength(float d){worldTintStrength=(float)clamp(worldTintStrength+d,0,1);changed();}
    private static int nextColor(int c){int[] colors={0xFFFF5B6E,0xFFFFB347,0xFFFFFF66,0xFF62E6A7,0xFF61C7FF,0xFFB68CFF,0xFFFFFFFF};for(int i=0;i<colors.length;i++)if(colors[i]==c)return colors[(i+1)%colors.length];return colors[0];}

    public static void tick(LocalPlayer player){
        Minecraft mc=Minecraft.getInstance();
        if(player==null||player.level()==null){
            wasGrounded=false;
            STORAGE_CACHE.clear();
            restoreGamma(mc);
            oldRain=-1; oldThunder=-1; oldDayTime=Long.MIN_VALUE; snapshotLevel=null;
            return;
        }
        ClientLevel level=(ClientLevel)player.level();
        if (snapshotLevel != level) {
            // A dimension/world change invalidates snapshots and cached block positions.
            oldRain=-1; oldThunder=-1; oldDayTime=Long.MIN_VALUE;
            STORAGE_CACHE.clear();
            wasGrounded = false;
            snapshotLevel=level;
        }
        tick++;
        if(worldTweaks){
            if (oldDayTime == Long.MIN_VALUE) oldDayTime = level.getDayTime();
            long targetDayTime = Math.floorMod(worldTime - 6, 24) * 1000L;
            level.setTimeFromServer(level.getGameTime(),targetDayTime,false);
            if(worldWeather!=0){
                if(oldRain<0){oldRain=level.getRainLevel(1.0f);oldThunder=level.getThunderLevel(1.0f);}
                boolean rain=worldWeather>=2, thunder=worldWeather==3;
                level.setRainLevel(rain?1.0f:0.0f);
                level.setThunderLevel(thunder?1.0f:0.0f);
            } else restoreWeather(level);
            if(gammaOverride){
                if(oldGamma<0)oldGamma=mc.options.gamma().get();
                mc.options.gamma().set(worldGamma);
            } else restoreGamma(mc);
        } else {
            restoreGamma(mc);
            restoreWeather(level);
            restoreTime(level);
        }

        boolean grounded=player.onGround();
        if(jumpCircle&&wasGrounded&&!grounded&&player.getDeltaMovement().y>0.02){
            double baseY = player.getY() + .055;
            DustParticleOptions ring = new DustParticleOptions(jumpColor & 0xFFFFFF, 1.15f);
            int points = Math.max(24, jumpCount);
            for(int i=0;i<points;i++){
                double a=Math.PI*2*i/points, dx=Math.cos(a), dz=Math.sin(a);
                double x=player.getX()+dx*jumpRadius, z=player.getZ()+dz*jumpRadius;
                level.addParticle(ring,x,baseY,z,dx*.018,.012,dz*.018);
                if ((i & 1) == 0) {
                    double outer = jumpRadius * 1.32;
                    level.addParticle(ring,player.getX()+dx*outer,baseY+.008,player.getZ()+dz*outer,
                            dx*.026,.008,dz*.026);
                }
            }
            ParticleOptions burst = particle(jumpParticle);
            for(int i=0;i<Math.max(8,points/3);i++){
                double a=Math.PI*2*i/Math.max(8,points/3), dx=Math.cos(a), dz=Math.sin(a);
                level.addParticle(burst,player.getX()+dx*.22,baseY+.025,player.getZ()+dz*.22,
                        dx*.035,.045,dz*.035);
            }
        }
        wasGrounded=grounded;
        if(particles&&tick%2==0){
            ParticleOptions p=particle(particleType);
            double phase = tick * .19;
            for(int i=0;i<particleDensity;i++){
                double a=phase + Math.PI*2*i/Math.max(1,particleDensity) + RANDOM.nextDouble()*.35;
                double r=.35+RANDOM.nextDouble()*particleRadius;
                double x=player.getX()+Math.cos(a)*r, z=player.getZ()+Math.sin(a)*r;
                double y=player.getY()+.18+RANDOM.nextDouble()*1.55;
                double vx=Math.cos(a)*(.012+RANDOM.nextDouble()*.012);
                double vz=Math.sin(a)*(.012+RANDOM.nextDouble()*.012);
                level.addParticle(p,x,y,z,vx,.018+RANDOM.nextDouble()*.018,vz);
            }
        }
        if(storageEsp&&tick%10==0){
            STORAGE_CACHE.clear();BlockPos origin=player.blockPosition();
            for(int x=-storageRadius;x<=storageRadius;x++)for(int y=-4;y<=4;y++)for(int z=-storageRadius;z<=storageRadius;z++){
                BlockPos pos=origin.offset(x,y,z);if(isStorage(level.getBlockEntity(pos)))STORAGE_CACHE.add(pos.immutable());
            }
        }else if(!storageEsp&&!STORAGE_CACHE.isEmpty())STORAGE_CACHE.clear();
    }

    /** Called from Fabric's AFTER_ENTITIES render phase, not from the client tick. */
    public static void render(){
        Minecraft mc=Minecraft.getInstance();LocalPlayer player=mc.player;
        if(player==null||mc.level==null)return;
        if(storageEsp)for(BlockPos pos:STORAGE_CACHE){
            Gizmos.cuboid(pos,GizmoStyle.stroke(storageColor,2.0f)).setAlwaysOnTop();
            Gizmos.billboardTextOverBlock(storageLabel(mc.level.getBlockEntity(pos)),pos,0,storageColor,.75f);
        }
        if(nameTags){
            for(Player target:mc.level.players()){
                if(target==player||!target.isAlive()||player.distanceTo(target)>nameRange)continue;
                int line=0;
                Gizmos.billboardTextOverMob(target,line++,target.getName().getString(),nameColor,nameScale);
                if(nameHealth||nameDistance||namePing||nameGamemode){
                    StringBuilder info=new StringBuilder();
                    if(nameHealth)info.append(String.format(java.util.Locale.ROOT,"%.1f HP",target.getHealth()));
                    if(nameHealth&&nameDistance)info.append("  |  ");
                    if(nameDistance)info.append(String.format(java.util.Locale.ROOT,"%.0fm",player.distanceTo(target)));
                    net.minecraft.client.multiplayer.PlayerInfo playerInfo =
                        mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(target.getUUID());
                    if(namePing && playerInfo != null) {
                        if(info.length()>0) info.append("  |  ");
                        info.append(playerInfo.getLatency()).append("ms");
                    }
                    if(nameGamemode && playerInfo != null && playerInfo.getGameMode() != null) {
                        if(info.length()>0) info.append("  |  ");
                        info.append(playerInfo.getGameMode().getName());
                    }
                    Gizmos.billboardTextOverMob(target,line,info.toString(),nameInfoColor,nameScale*.78f);
                }
            }
        }
    }

    private static void restoreWeather(ClientLevel level){
        if(oldRain>=0){
            level.setRainLevel(oldRain);
            level.setThunderLevel(oldThunder);
            oldRain=-1; oldThunder=-1;
        }
    }
    private static void restoreTime(ClientLevel level) {
        if (oldDayTime != Long.MIN_VALUE) {
            level.setTimeFromServer(level.getGameTime(), oldDayTime, false);
            oldDayTime = Long.MIN_VALUE;
        }
    }
    private static String storageLabel(BlockEntity entity) {
        if (entity instanceof TrappedChestBlockEntity) return "TRAPPED CHEST";
        if (entity instanceof ChestBlockEntity) return "CHEST";
        if (entity instanceof BarrelBlockEntity) return "BARREL";
        if (entity instanceof ShulkerBoxBlockEntity) return "SHULKER";
        if (entity instanceof EnderChestBlockEntity) return "ENDER CHEST";
        if (entity instanceof HopperBlockEntity) return "HOPPER";
        if (entity instanceof DispenserBlockEntity) return "DISPENSER";
        if (entity instanceof AbstractFurnaceBlockEntity) return "FURNACE";
        return "STORAGE";
    }
    private static void restoreGamma(Minecraft mc){
        if(oldGamma>=0){mc.options.gamma().set(oldGamma);oldGamma=-1;}
    }
    private static ParticleOptions particle(int id){return switch(id){
        case 1->ParticleTypes.FLAME;
        case 2->ParticleTypes.SOUL;
        case 3->ParticleTypes.PORTAL;
        case 4->ParticleTypes.HEART;
        case 5->ParticleTypes.ENCHANT;
        case 6->ParticleTypes.CRIT;
        case 7->ParticleTypes.CLOUD;
        case 8->ParticleTypes.TOTEM_OF_UNDYING;
        case 9->ParticleTypes.WITCH;
        case 10->ParticleTypes.HAPPY_VILLAGER;
        default->ParticleTypes.END_ROD;
    };}
    private static boolean isStorage(BlockEntity be) {
        if (be == null) return false;
        if (storageChests && (be instanceof ChestBlockEntity || be instanceof TrappedChestBlockEntity || be instanceof EnderChestBlockEntity)) return true;
        if (storageBarrels && be instanceof BarrelBlockEntity) return true;
        if (storageShulkers && be instanceof ShulkerBoxBlockEntity) return true;
        return storageUtility && (be instanceof HopperBlockEntity || be instanceof DispenserBlockEntity || be instanceof AbstractFurnaceBlockEntity);
    }
}
