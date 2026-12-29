package io.github.pulsecps;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MenuLightTest {
    @Test void classicIsTheDefaultAndSwitchingPreservesTheIosBackground(){
        var light=new MenuLight();
        var legacy=PhlApi.JSON.fromJson("{'wallpaper':true}",Settings.class);
        assertFalse(new Settings().iosMenu);
        assertFalse(legacy.iosMenu);
        light.update(legacy,.4,.6,1);
        assertEquals(0x400000,light.packed());
        assertFalse(light.fullScreen());
        legacy.iosMenu=true;
        var saved=legacy.copy();
        light.update(saved,.4,.6,2);
        assertTrue(light.fullScreen());
        assertEquals(255,light.packed()>>16);
        saved.iosMenu=false;
        light.update(saved,.4,.6,3);
        assertEquals(0x400000,light.packed());
        assertTrue(saved.wallpaper);
    }

    @Test void worldIsTheDefaultAndMotionCanBeDisabled() {
        var config=new Settings();config.iosMenu=true;
        var light=new MenuLight();
        config.motion=false;
        light.update(config,1,1,1);
        assertEquals(0x808080,light.packed());
        config.wallpaper=true;
        var copy=config.copy();
        light.update(copy,-1,-1,2);
        assertEquals(0xff8080,light.packed());
    }

    @Test void successiveMouseSamplesConvergeAtTheSameSpeed() {
        var config=new Settings();config.iosMenu=true;
        var a=new MenuLight();var b=new MenuLight();
        a.update(config,0,1,1);b.update(config,0,1,1);
        config.wallpaper=true;
        a.update(config,1,0,100000001);
        for(int i=1;i<=20;i++)b.update(config,1,0,1+i*5000000L);
        assertEquals(a.packed(),b.packed());
        assertTrue((a.packed()>>16)>128 && (a.packed()>>16)<255);
        a.update(config,12,-73,1100000001);
        assertEquals(0xffff00,a.packed());
        config.wallpaper=false;
        a.update(config,0,1,2100000001);
        assertEquals(0x8000ff,a.packed());
    }
}
