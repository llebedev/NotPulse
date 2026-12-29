package io.github.pulsecps;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import static io.github.pulsecps.PulseCanvas.*;

final class LeagueButton extends AbstractWidget {
    private static final PulseTexture tex=new PulseTexture("title_league");
    private final Screen parent;
    private final Motion motion=new Motion();
    private double last=-1;
    private int accent=-1;
    private LeagueButton(Screen screen,int w,int h){
        super(7,7,w,h,Component.translatable("pulse.league"));parent=screen;
    }
    static void install(){
        ScreenEvents.AFTER_INIT.register((mc,screen,w,h)->{
            if(!(screen instanceof TitleScreen))return;
            var widgets=Screens.getWidgets(screen);
            if(widgets.stream().anyMatch(LeagueButton.class::isInstance))return;
            int height=Math.clamp((int)Math.round(38*PulseHud.density(mc.getWindow().getWidth(),
                    mc.getWindow().getHeight())/mc.getWindow().getGuiScale()),14,36);
            int width=Math.min(w/4,Math.round(height*3.35f));
            var btn=new LeagueButton(screen,width,height);
            for(int y=7;y<h-40;y+=height+3){
                int top=y;
                if(widgets.stream().noneMatch(a->a.visible && a.getX()<width+9 && a.getY()<top+height && a.getY()+a.getHeight()>top)){
                    btn.setY(y);break;
                }
            }
            widgets.add(btn);
        });
    }
    private void enter(){Minecraft.getInstance().gui.setScreen(new PhlScreen(parent));}
    @Override public void onClick(MouseButtonEvent e,boolean twice){enter();}
    @Override public boolean keyPressed(KeyEvent key){
        if(!key.isSelection())return false;
        playDownSound(Minecraft.getInstance().getSoundManager());enter();return true;
    }
    @Override protected void updateWidgetNarration(NarrationElementOutput out){defaultButtonNarrationText(out);}
    @Override protected void extractWidgetRenderState(GuiGraphicsExtractor graphics,int mx,int my,float delta){
        int gui=Minecraft.getInstance().getWindow().getGuiScale();
        int w=getWidth()*gui,h=getHeight()*gui;
        motion.begin(System.nanoTime(),PulseClient.settings.motion);
        double value=motion.at("hover",isHoveredOrFocused()?1:0,0,155);
        if(tex.needsSize(w,h)||last!=value||accent!=PulseClient.settings.accentArgb()){
            last=value;accent=PulseClient.settings.accentArgb();
            try(var c=tex.begin(w,h,accent)){
                c.g.scale(w/134d,h/40d);
                if(classic()){
                    c.box(0,0,134,40,15,0xc611171e);
                }else{
                    Crystal.gradient(c,0,0,134,40,15,0xd31c2f42,0xe0081020);
                }
                c.box(0,0,134,40,15,alpha(c.accent,(int)(value*38)));
                c.icon("pulse",22,20,20+value*2,c.accent);
                c.text("PHL",40,20,18,BOLD,FG);
                if(classic()){
                    c.text("→",103+value*4,20,19,SEMI,c.accent);
                }else{
                    c.icon("arrow",109+value*4,20,16,c.accent);
                }
            }
            tex.upload();
        }
        tex.blit(graphics,getX()*gui,getY()*gui,gui,false,false,96);
    }
}
