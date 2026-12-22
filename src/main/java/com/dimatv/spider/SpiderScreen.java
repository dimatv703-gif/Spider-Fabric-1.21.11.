package com.dimatv.spider;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Touch-friendly module menu. Left-side module buttons toggle; settings are shown on the right. */
public final class SpiderScreen extends Screen {
    private String selected = "Spider";
    public SpiderScreen(){ super(Component.literal("Spider Client")); }

    @Override protected void init() {
        clearWidgets();
        int panelW=Math.min(430,width-20);
        int left=(width-panelW)/2;
        int top=Math.max(12,(height-250)/2);
        int listW=Math.min(145,panelW/3);
        int buttonH=28, gap=6;
        addRenderableWidget(Button.builder(Component.literal("Spider  "+(SpiderClient.isEnabled()?"§aON":"§cOFF")),b->{
            SpiderClient.setEnabled(!SpiderClient.isEnabled()); selected="Spider"; init();
        }).bounds(left,top,listW,buttonH).build());
        addRenderableWidget(Button.builder(Component.literal("Fly  "+(SpiderClient.isFlyEnabled()?"§aON":"§cOFF")),b->{
            SpiderClient.setFlyEnabled(!SpiderClient.isFlyEnabled()); selected="Fly"; init();
        }).bounds(left,top+(buttonH+gap),listW,buttonH).build());
        addRenderableWidget(Button.builder(Component.literal("AirWalk  "+(SpiderClient.isAirWalkEnabled()?"§aON":"§cOFF")),b->{
            SpiderClient.setAirWalkEnabled(!SpiderClient.isAirWalkEnabled()); selected="AirWalk"; init();
        }).bounds(left,top+2*(buttonH+gap),listW,buttonH).build());
        addRenderableWidget(Button.builder(Component.literal("ClickTP  "+(SpiderClient.isClickTpEnabled()?"§aON":"§cOFF")),b->{
            SpiderClient.setClickTpEnabled(!SpiderClient.isClickTpEnabled()); selected="ClickTP"; init();
        }).bounds(left,top+3*(buttonH+gap),listW,buttonH).build());

        int sx=left+listW+10, sw=panelW-listW-10;
        if(selected.equals("Spider")) {
            addRenderableWidget(Button.builder(SpiderClient.modeText(),b->{SpiderClient.cycleMode();init();}).bounds(sx,top,sw,buttonH).build());
            addRenderableWidget(Button.builder(Component.literal("Motion −"),b->SpiderClient.changeMotion(-.05f)).bounds(sx,top+34,sw/2-3,buttonH).build());
            addRenderableWidget(Button.builder(Component.literal("Motion +"),b->SpiderClient.changeMotion(.05f)).bounds(sx+sw/2+3,top+34,sw/2-3,buttonH).build());
            addRenderableWidget(Button.builder(Component.literal("JumpHeight −"),b->SpiderClient.changeJumpHeight(-.02f)).bounds(sx,top+68,sw/2-3,buttonH).build());
            addRenderableWidget(Button.builder(Component.literal("JumpHeight +"),b->SpiderClient.changeJumpHeight(.02f)).bounds(sx+sw/2+3,top+68,sw/2-3,buttonH).build());
        } else if(selected.equals("Fly")) {
            addRenderableWidget(Button.builder(Component.literal("Mode: "+SpiderClient.getFlyMode().label()),b->{SpiderClient.cycleFlyMode();init();}).bounds(sx,top,sw,buttonH).build());
            addRenderableWidget(Button.builder(Component.literal("Скорость −"),b->{SpiderClient.changeFlySpeed(-.05);init();}).bounds(sx,top+34,sw/2-3,buttonH).build());
            addRenderableWidget(Button.builder(Component.literal("Скорость +"),b->{SpiderClient.changeFlySpeed(.05);init();}).bounds(sx+sw/2+3,top+34,sw/2-3,buttonH).build());
            addRenderableWidget(Button.builder(Component.literal("Вертикаль −"),b->{SpiderClient.changeVerticalSpeed(-.05);init();}).bounds(sx,top+68,sw/2-3,buttonH).build());
            addRenderableWidget(Button.builder(Component.literal("Вертикаль +"),b->{SpiderClient.changeVerticalSpeed(.05);init();}).bounds(sx+sw/2+3,top+68,sw/2-3,buttonH).build());
        } else if(selected.equals("ClickTP")) {

        }
        addRenderableWidget(Button.builder(Component.literal("Закрыть"),b->onClose()).bounds(left,top+210,panelW,buttonH).build());
    }

    @Override public void render(GuiGraphics g,int mx,int my,float delta) {
        renderTransparentBackground(g);
        super.render(g,mx,my,delta);
        int panelW=Math.min(430,width-20),left=(width-panelW)/2,top=Math.max(12,(height-250)/2);
        g.drawCenteredString(font,"SPIDER CLIENT",width/2,top-18,0xFFFFFF);
        int sx=left+Math.min(145,panelW/3)+10;
        if(selected.equals("Spider")) {
            g.drawString(font,String.format(java.util.Locale.ROOT,"Motion %.2f | Jump %.2f",SpiderClient.getMotion(),SpiderClient.getJumpHeight()),sx,top+108,0xBBBBFF);
            g.drawString(font,"Режимы: Vanilla / Polar / Vulcan",sx,top+126,0xBBBBFF);
        } else if(selected.equals("Fly")) {
            g.drawString(font,String.format(java.util.Locale.ROOT,"H %.2f | V %.2f",SpiderClient.getFlySpeed(),SpiderClient.getVerticalSpeed()),sx,top+108,0xBBBBFF);
            g.drawString(font,"F — включить/выключить Fly",sx,top+126,0xBBBBFF);
            g.drawString(font,"Vulcan 2.7.7 — контроль падения",sx,top+144,0xFFCC88);
            g.drawString(font,"Creative требует прав сервера",sx,top+162,0xFFCC88);
        } else if(selected.equals("ClickTP")) {
            g.drawString(font,"Средняя кнопка мыши — выбрать блок",sx,top+8,0xBBBBFF);
            g.drawString(font,"Дальность: 60 блоков",sx,top+26,0xBBBBFF);
            g.drawString(font,"Экспериментальный Vulcan 2.8.6",sx,top+44,0xFFCC88);
            g.drawString(font,"Не гарантирует обход на сервере.",sx,top+62,0xFFCC88);
        } else {
            g.drawString(font,"Удерживайте прыжок / присед",sx,top+8,0xBBBBFF);
        }
        g.drawCenteredString(font,"B — меню | G — Spider | ClickTP — средняя кнопка мыши",width/2,Math.min(height-12,top+248),0xAAAAAA);
    }
    @Override public boolean isPauseScreen(){return false;}
}
