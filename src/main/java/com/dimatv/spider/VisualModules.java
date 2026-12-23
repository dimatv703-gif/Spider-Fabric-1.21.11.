package com.dimatv.spider;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.player.Player;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.GizmoStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Client-side visual modules. All settings are persisted in config/banclient.json. */
public final class VisualModules {
    private static boolean animations, aspectRatio, jumpCircle, nameTags, particles, bedEsp, worldTweaks;
    private static boolean animationMainHand = true, animationOffHand = true;
    private static float ratio = 1.78f;
    private static int worldTime = 21, bedRadius = 8, tick;
    private static boolean nameHealth = true, nameDistance = true, nameBackground = true;
    private static boolean namePing, nameGamemode;
    private static float nameScale = 0.85f;
    private static int nameRange = 64, nameColor = 0xFFE7D7FF, nameInfoColor = 0xFF9FE8C0;
    private static int jumpParticle = 0, jumpCount = 40;
    private static float jumpRadius = 0.72f;
    private static int jumpColor = 0xFFB68CFF;
    private static int particleType = 0, particleDensity = 3;
    private static float particleRadius = 1.25f;
    private static int bedColor = 0xFFFF5B6E;
    private static boolean fogEnabled;
    private static float fogDensity = 0.35f;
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
    private static final List<BlockPos> BED_CACHE = new ArrayList<>();
    private static boolean wasGrounded;
    private static final Random RANDOM = new Random();

    private VisualModules() {}

    public static void load(JsonObject j) {
        animations = bool(j,"visualAnimations",false); aspectRatio = bool(j,"visualAspectRatio",false);
        jumpCircle = bool(j,"visualJumpCircle",false); nameTags = bool(j,"visualNameTags",false);
        particles = bool(j,"visualParticles",false); bedEsp = bool(j,"visualBedEsp",false);
        worldTweaks = bool(j,"visualWorldTweaks",false);
        animationMainHand = bool(j,"animationMainHand",true);
        animationOffHand = bool(j,"animationOffHand",true);
        ratio=(float)clamp(number(j,"visualRatio",1.78),.5,3);
        worldTime=(int)clamp(number(j,"visualWorldTime",21),0,23);
        bedRadius=(int)clamp(number(j,"visualBedRadius",8),4,16);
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
        bedColor=(int)number(j,"bedColor",0xFFFF5B6E);
        fogEnabled=bool(j,"fogEnabled",false);
        fogDensity=(float)clamp(number(j,"fogDensity",0.35),0.05,0.9);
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
        j.addProperty("visualParticles",particles); j.addProperty("visualBedEsp",bedEsp);
        j.addProperty("visualWorldTweaks",worldTweaks); j.addProperty("visualRatio",ratio);
        j.addProperty("animationMainHand",animationMainHand);
        j.addProperty("animationOffHand",animationOffHand);
        j.addProperty("visualWorldTime",worldTime); j.addProperty("visualBedRadius",bedRadius);
        j.addProperty("nameHealth",nameHealth); j.addProperty("nameDistance",nameDistance);
        j.addProperty("nameBackground",nameBackground); j.addProperty("namePing",namePing);
        j.addProperty("nameGamemode",nameGamemode); j.addProperty("nameScale",nameScale);
        j.addProperty("nameRange",nameRange); j.addProperty("nameColor",nameColor);
        j.addProperty("nameInfoColor",nameInfoColor); j.addProperty("jumpParticle",jumpParticle);
        j.addProperty("jumpCount",jumpCount); j.addProperty("jumpRadius",jumpRadius); j.addProperty("jumpColor",jumpColor);
        j.addProperty("particleType",particleType); j.addProperty("particleDensity",particleDensity);
        j.addProperty("particleRadius",particleRadius); j.addProperty("bedColor",bedColor);
        j.addProperty("fogEnabled",fogEnabled); j.addProperty("fogDensity",fogDensity);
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
    public static boolean particles(){return particles;} public static boolean bedEsp(){return bedEsp;}
    public static boolean worldTweaks(){return worldTweaks;} public static float ratio(){return ratio;}
    public static int worldTime(){return worldTime;} public static int bedRadius(){return bedRadius;}
    public static boolean nameHealth(){return nameHealth;} public static boolean nameDistance(){return nameDistance;}
    public static boolean nameBackground(){return nameBackground;}
    public static boolean namePing(){return namePing;} public static boolean nameGamemode(){return nameGamemode;}
    public static float nameScale(){return nameScale;}
    public static int nameRange(){return nameRange;} public static int nameColor(){return nameColor;}
    public static int nameInfoColor(){return nameInfoColor;} public static int jumpCount(){return jumpCount;}
    public static float jumpRadius(){return jumpRadius;} public static int jumpParticle(){return jumpParticle;} public static int jumpColor(){return jumpColor;}
    public static int particleType(){return particleType;} public static int particleDensity(){return particleDensity;}
    public static float particleRadius(){return particleRadius;} public static int bedColor(){return bedColor;}
    public static boolean fogEnabled(){return fogEnabled;} public static float fogDensity(){return fogDensity;}
    public static int worldWeather(){return worldWeather;} public static double worldGamma(){return worldGamma;}
    public static boolean gammaOverride(){return gammaOverride;}
    public static int worldTint(){return worldTint;}
    public static float worldTintStrength(){return worldTintStrength;}
    public static boolean worldTintEnabled(){return worldTintEnabled;}

    public static void toggle(String id){switch(id){
        case "animations"->animations=!animations; case "aspect"->aspectRatio=!aspectRatio;
        case "jump"->jumpCircle=!jumpCircle; case "nametags"->nameTags=!nameTags;
        case "particles"->particles=!particles; case "bedesp"->bedEsp=!bedEsp;
        case "world"->worldTweaks=!worldTweaks;}
        boolean enabled = switch(id) {
            case "animations" -> animations; case "aspect" -> aspectRatio; case "jump" -> jumpCircle;
            case "nametags" -> nameTags; case "particles" -> particles; case "bedesp" -> bedEsp;
            case "world" -> worldTweaks; default -> false;
        };
        HudManager.notify(id + (enabled ? " enabled" : " disabled"));
        changed();
    }

    public static void changeRatio(float d){ratio=(float)clamp(ratio+d,.5,3);changed();}
    public static void changeWorldTime(int d){worldTime=clampInt(worldTime+d,0,23);changed();}
    public static void changeBedRadius(int d){bedRadius=clampInt(bedRadius+d,4,16);BED_CACHE.clear();changed();}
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
    public static void cycleBedColor(){bedColor=nextColor(bedColor);changed();} public static void setBedColor(int c){bedColor=c;changed();}
    public static void cycleWorldWeather(){worldWeather=(worldWeather+1)%4;changed();}
    public static void changeWorldGamma(double d){worldGamma=clamp(worldGamma+d,.5,1.0);changed();}
    public static void toggleGammaOverride(){gammaOverride=!gammaOverride;changed();}
    public static void toggleWorldTint(){worldTintEnabled=!worldTintEnabled;changed();}
    public static void toggleFog(){fogEnabled=!fogEnabled;changed();}
    public static void changeFogDensity(float d){fogDensity=(float)clamp(fogDensity+d,.05,.9);changed();}
    public static void cycleWorldTint(){worldTint=nextColor(worldTint);changed();} public static void setWorldTint(int c){worldTint=c;changed();}
    public static void changeWorldTintStrength(float d){worldTintStrength=(float)clamp(worldTintStrength+d,0,1);changed();}
    private static int nextColor(int c){int[] colors={0xFFFF5B6E,0xFFFFB347,0xFFFFFF66,0xFF62E6A7,0xFF61C7FF,0xFFB68CFF,0xFFFFFFFF};for(int i=0;i<colors.length;i++)if(colors[i]==c)return colors[(i+1)%colors.length];return colors[0];}

    public static void tick(LocalPlayer player){
        Minecraft mc=Minecraft.getInstance();
        if(player==null||player.level()==null){
            wasGrounded=false;
            BED_CACHE.clear();
            restoreGamma(mc);
            oldRain=-1; oldThunder=-1; oldDayTime=Long.MIN_VALUE; snapshotLevel=null;
            return;
        }
        ClientLevel level=(ClientLevel)player.level();
        if (snapshotLevel != level) {
            // A dimension/world change invalidates snapshots and cached block positions.
            oldRain=-1; oldThunder=-1; oldDayTime=Long.MIN_VALUE;
            BED_CACHE.clear();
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
            Vec3 ringCenter = new Vec3(player.getX(), baseY, player.getZ());
            Gizmos.circle(ringCenter, jumpRadius, GizmoStyle.stroke(jumpColor, 2.4f)).persistForMillis(900).fadeOut().setAlwaysOnTop();
            Gizmos.circle(ringCenter, jumpRadius * 1.28f, GizmoStyle.stroke(jumpColor, 1.2f)).persistForMillis(700).fadeOut().setAlwaysOnTop();
            DustParticleOptions ring = new DustParticleOptions(jumpColor & 0xFFFFFF, 1.15f);
            int points = Math.max(24, jumpCount);
            for(int i=0;i<points;i++){
                double a=Math.PI*2*i/points, dx=Math.cos(a), dz=Math.sin(a);
                double x=player.getX()+dx*jumpRadius, z=player.getZ()+dz*jumpRadius;
                level.addAlwaysVisibleParticle(ring,x,baseY,z,dx*.018,.012,dz*.018);
                if ((i & 1) == 0) {
                    double outer = jumpRadius * 1.32;
                    level.addAlwaysVisibleParticle(ring,player.getX()+dx*outer,baseY+.008,player.getZ()+dz*outer,
                            dx*.026,.008,dz*.026);
                }
            }
            ParticleOptions burst = particle(jumpParticle);
            for(int i=0;i<Math.max(8,points/3);i++){
                double a=Math.PI*2*i/Math.max(8,points/3), dx=Math.cos(a), dz=Math.sin(a);
                level.addAlwaysVisibleParticle(burst,player.getX()+dx*.22,baseY+.025,player.getZ()+dz*.22,
                        dx*.035,.045,dz*.035);
            }
        }
        wasGrounded=grounded;
        // ThunderHack-like world particles: persistent drifting sprites are placed in the
        // visible sky cone in front of the camera, not randomly around/behind the player.
        if (particles && tick % 1 == 0 && level.canSeeSky(player.blockPosition())) {
            ParticleOptions p = particle(particleType);
            Vec3 eye = player.getEyePosition();
            Vec3 forward = player.getViewVector(1.0F).normalize();
            Vec3 worldUp = new Vec3(0.0, 1.0, 0.0);
            Vec3 right = forward.cross(worldUp);
            if (right.lengthSqr() < 1.0E-5) right = new Vec3(1.0, 0.0, 0.0);
            right = right.normalize();
            Vec3 up = right.cross(forward).normalize();
            int amount = Math.max(2, particleDensity + 1);
            for (int i = 0; i < amount; i++) {
                double distance = 10.0 + RANDOM.nextDouble() * 12.0 * particleRadius;
                double side = (RANDOM.nextDouble() - 0.5) * 0.82;
                double vertical = 0.10 + RANDOM.nextDouble() * 0.48;
                Vec3 direction = forward.add(worldUp.scale(vertical)).add(right.scale(side)).normalize();
                Vec3 pos = eye.add(direction.scale(distance));
                double drift = 0.008 + RANDOM.nextDouble() * 0.012;
                double vx = (RANDOM.nextDouble() - 0.5) * drift;
                double vy = 0.002 + RANDOM.nextDouble() * drift;
                double vz = (RANDOM.nextDouble() - 0.5) * drift;
                level.addAlwaysVisibleParticle(p, pos.x, pos.y, pos.z, vx, vy, vz);
            }
        }
        if (bedEsp && tick % 10 == 0) {
            BED_CACHE.clear();
            BlockPos origin = player.blockPosition();
            for (int x = -bedRadius; x <= bedRadius; x++) {
                for (int y = -6; y <= 6; y++) {
                    for (int z = -bedRadius; z <= bedRadius; z++) {
                        BlockPos pos = origin.offset(x, y, z);
                        var state = level.getBlockState(pos);
                        if (state.is(BlockTags.BEDS) && state.getValue(BedBlock.PART) == BedPart.FOOT) BED_CACHE.add(pos.immutable());
                    }
                }
            }
        } else if (!bedEsp && !BED_CACHE.isEmpty()) BED_CACHE.clear();
    }

    /** Called from Fabric's AFTER_ENTITIES render phase, not from the client tick. */
    public static void render(){
        Minecraft mc=Minecraft.getInstance();LocalPlayer player=mc.player;
        if(player==null||mc.level==null)return;
        if (bedEsp) for (BlockPos foot : BED_CACHE) {
            var state = mc.level.getBlockState(foot);
            if (!state.is(BlockTags.BEDS)) continue;
            Direction facing = state.getValue(BedBlock.FACING);
            BlockPos head = foot.relative(facing);
            Gizmos.cuboid(foot, GizmoStyle.stroke(bedColor, 2.0f)).setAlwaysOnTop();
            Gizmos.cuboid(head, GizmoStyle.stroke(bedColor, 2.0f)).setAlwaysOnTop();
            Gizmos.billboardTextOverBlock("BED", foot, 0, bedColor, .8f);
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
    private static void restoreGamma(Minecraft mc){
        if(oldGamma>=0){mc.options.gamma().set(oldGamma);oldGamma=-1;}
    }
    private static ParticleOptions particle(int id){return switch(id){
        case 1->ParticleTypes.ENCHANT;
        case 2->ParticleTypes.SOUL;
        case 3->ParticleTypes.PORTAL;
        case 4->ParticleTypes.END_ROD;
        case 5->ParticleTypes.WITCH;
        case 6->ParticleTypes.CRIT;
        case 7->ParticleTypes.CLOUD;
        case 8->ParticleTypes.TOTEM_OF_UNDYING;
        case 9->ParticleTypes.HAPPY_VILLAGER;
        case 10->ParticleTypes.HEART;
        default->ParticleTypes.END_ROD;
    };}
}
