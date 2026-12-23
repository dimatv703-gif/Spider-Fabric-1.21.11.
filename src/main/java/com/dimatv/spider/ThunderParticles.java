package com.dimatv.spider;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** Persistent projected ambient particles ported from ThunderHack Reborn behavior. */
public final class ThunderParticles {
    private static final List<Particle> PARTICLES = new ArrayList<>();
    private static final Random RANDOM = new Random();
    private static final int[] PALETTE = {0xFFB68CFF,0xFF8C9DFF,0xFF74D9FF,0xFFE7B7FF,0xFF9FE8C0};
    private ThunderParticles() {}

    public static void clear() { PARTICLES.clear(); }

    public static void tick(LocalPlayer player) {
        if (player == null || player.level() == null) { clear(); return; }
        int target = Math.max(12, Math.min(168, VisualModules.particleDensity() * 14));
        Iterator<Particle> it = PARTICLES.iterator();
        while (it.hasNext()) if (it.next().tick(player)) it.remove();
        while (PARTICLES.size() < target) {
            PARTICLES.add(new Particle(
                player.getX()+random(-42,42), player.getY()+random(2,38), player.getZ()+random(-42,42),
                random(-.18,.18), random(-.10,.10), random(-.18,.18)));
        }
    }

    public static void render(GuiGraphics graphics) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || PARTICLES.isEmpty()) return;
        int sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight();
        float scale = Math.max(.55f, Math.min(2f, VisualModules.particleRadius()));
        for (Particle p : PARTICLES) {
            Vec3 projected = mc.gameRenderer.projectPointToScreen(p.position());
            if (projected == null || projected.z <= 0 || projected.z >= 1) continue;
            float sx = (float)((projected.x * .5 + .5) * sw);
            float sy = (float)((-projected.y * .5 + .5) * sh);
            if (sx < -24 || sy < -24 || sx > sw+24 || sy > sh+24) continue;
            float life = Math.max(0, Math.min(1, p.age/(float)p.maxAge));
            int rgb = PALETTE[(p.age/13)%PALETTE.length] & 0x00FFFFFF;
            int color = (Math.max(0,Math.min(220,(int)(life*220))) << 24) | rgb;
            int glow = ((Math.max(0,Math.min(44,(int)(life*44))) << 24) | rgb);
            int x = Math.round(sx), y = Math.round(sy);
            int r = Math.max(3, Math.round((3.5f+scale*2.3f)*(.8f+life*.35f)));
            drawSprite(graphics, mc, x, y, r, color, glow, VisualModules.particleType());
        }
    }

    private static void drawSprite(GuiGraphics g, Minecraft mc, int x, int y, int r, int color, int glow, int type) {
        switch(type) {
            case 1 -> drawStar(g,x,y,r,color,glow);
            case 2 -> drawHeart(g,x,y,r,color,glow);
            case 3 -> BanGuiRender.drawString(g,mc.font,"$",x-r/2,y-r/2,color,false);
            case 4 -> drawBloom(g,x,y,r,color,glow);
            default -> drawSnowflake(g,x,y,r,color,glow);
        }
    }

    private static void drawSnowflake(GuiGraphics g,int x,int y,int r,int color,int glow) {
        BanGuiRender.roundedRect(g,x-r-2,y-r-2,r*2+4,r*2+4,r+2,glow);
        for(int arm=0;arm<6;arm++) {
            double a=Math.PI*arm/3.0;
            int ex=x+(int)Math.round(Math.cos(a)*r), ey=y+(int)Math.round(Math.sin(a)*r);
            line(g,x,y,ex,ey,color);
            int bx=x+(int)Math.round(Math.cos(a)*r*.68), by=y+(int)Math.round(Math.sin(a)*r*.68);
            for(int side:new int[]{-1,1}) {
                double b=a+side*Math.PI/3.0;
                line(g,bx,by,bx+(int)Math.round(Math.cos(b)*r*.34),by+(int)Math.round(Math.sin(b)*r*.34),color);
            }
        }
    }

    private static void drawStar(GuiGraphics g,int x,int y,int r,int color,int glow) {
        BanGuiRender.roundedRect(g,x-r-2,y-r-2,r*2+4,r*2+4,r+2,glow);
        for(int row=-r;row<=r;row++) {
            int span=Math.max(1,(int)Math.round((r-Math.abs(row))*.42));
            g.fill(x-span,y+row,x+span+1,y+row+1,color);
        }
        line(g,x-r,y,x+r,y,color); line(g,x,y-r,x,y+r,color);
    }

    private static void drawHeart(GuiGraphics g,int x,int y,int r,int color,int glow) {
        BanGuiRender.roundedRect(g,x-r-1,y-r-1,r*2+2,r*2+2,r+1,glow);
        int unit=Math.max(1,r/3);
        int[][] spans={{-3,3},{-4,4},{-4,4},{-3,3},{-2,2},{-1,1}};
        for(int i=0;i<spans.length;i++) {
            int yy=y-r+i*unit;
            int left=x+spans[i][0]*r/5, right=x+spans[i][1]*r/5;
            g.fill(left,yy,right+1,yy+unit,color);
        }
    }

    private static void drawBloom(GuiGraphics g,int x,int y,int r,int color,int glow) {
        BanGuiRender.roundedRect(g,x-r*2,y-r*2,r*4,r*4,r*2,glow);
        BanGuiRender.roundedRect(g,x-r,y-r,r*2,r*2,r,color);
        BanGuiRender.roundedRect(g,x-Math.max(1,r/3),y-Math.max(1,r/3),Math.max(2,r*2/3),Math.max(2,r*2/3),r/3,0xAAFFFFFF);
    }

    private static void line(GuiGraphics g,int x1,int y1,int x2,int y2,int color) {
        int steps=Math.max(Math.abs(x2-x1),Math.abs(y2-y1));
        if(steps==0) { g.fill(x1,y1,x1+1,y1+1,color); return; }
        for(int i=0;i<=steps;i++) {
            int x=x1+(x2-x1)*i/steps, y=y1+(y2-y1)*i/steps;
            g.fill(x,y,x+1,y+1,color);
        }
    }

    private static double random(double min,double max) { return min+RANDOM.nextDouble()*(max-min); }

    private static final class Particle {
        private double x,y,z,vx,vy,vz;
        private int age,maxAge;
        private Particle(double x,double y,double z,double vx,double vy,double vz) {
            this.x=x;this.y=y;this.z=z;this.vx=vx;this.vy=vy;this.vz=vz;
            age=100+RANDOM.nextInt(201);maxAge=age;
        }
        private boolean tick(LocalPlayer player) {
            if(player.distanceToSqr(x,y,z)>4096) age-=8; else age--;
            if(age<0) return true;
            x+=vx;y+=vy;z+=vz;vx*=.9;vz*=.9;vy*=.9;vy-=.001;
            return false;
        }
        private Vec3 position() { return new Vec3(x,y,z); }
    }
}
