package io.github.pulsecps;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class LogicTest {
    static long ms(long t) { return t * 1_000_000L; }

    @Test void boatAndColorSettings(@TempDir Path dir) throws Exception {
        Path file=dir.resolve("pulsecps.json");
        Files.writeString(file,"{\"accent\":2}");
        Settings s=Settings.load(file);
        assertEquals(0xffaf92ff,s.accentArgb());
        assertFalse(s.boatOutline);
        assertEquals(75,s.boatGlow);
        Settings edited=s.copy();
        edited.useCustomAccent=true;
        edited.customAccent=0x01234b;
        edited.boatOutline=true;
        edited.showOthers=false;
        edited.boatGlow=126;
        edited.save(file);
        Settings read=Settings.load(file);
        assertEquals(0xff01234b,read.accentArgb());
        assertTrue(read.boatOutline);
        assertFalse(read.showOthers);
        assertEquals(100,read.boatGlow);
        assertFalse(s.useCustomAccent);
        read.useCustomAccent=false;
        read.boatGlow=-5;
        read.save(file);
        read=Settings.load(file);
        assertEquals(0xffaf92ff,read.accentArgb());
        assertEquals(0,read.boatGlow);
        read.useCustomAccent=true;
        assertEquals(0xff01234b,read.accentArgb());
    }

    @Test void independentBoatStyle(@TempDir Path dir) throws Exception {
        Path file=dir.resolve("pulsecps.json");
        Files.writeString(file,"{\"boatOutline\":true,\"boatGlow\":62,\"accent\":3}");
        Settings s=Settings.load(file);
        assertTrue(s.boatFollowAccent);
        assertEquals(2.1f,s.boatPixels());
        assertEquals(s.accentArgb(),s.boatArgb());
        int original=s.accentArgb();
        s.followAccent(false);
        s.accent=1;
        assertEquals(original,s.boatArgb());
        s.setBoatColor(0x0721ab);
        assertEquals(0xff0721ab,s.boatArgb());
        assertEquals(0xffff9055,s.accentArgb());
        s.boatWidth=46;
        s.followAccent(true);
        s.save(file);
        s=Settings.load(file);
        assertEquals(s.accentArgb(),s.boatArgb());
        s.followAccent(false);
        assertEquals(0xff0721ab,s.boatArgb());
        assertEquals(4.6f,s.boatPixels());
        assertEquals(62,s.boatGlow);
        assertTrue(s.boatOutline);
        s.boatPreset=4;
        assertEquals(0xffff88a8,s.boatArgb());
        s.boatPreset=-1;
        assertEquals(0xff0721ab,s.boatArgb());
        s.setBoatColor(0);
        s.boatWidth=700;
        s.save(file);
        s=Settings.load(file);
        assertEquals(0xff000000,s.boatArgb());
        assertEquals(6f,s.boatPixels());
        s.boatWidth=-3;
        s.boatPreset=200;
        s.save(file);
        assertEquals(1f,Settings.load(file).boatPixels());
        assertEquals(0xff000000,Settings.load(file).boatArgb());
    }

    @Test void noLimitAndHalfOpenWindows() {
        var meter = new ClickMeter();
        for (int i = 0; i < 50; i++) meter.press(ms(20*i));
        assertEquals(50, meter.read(ms(999),10).cps());
        assertEquals(49, meter.read(ms(1000),10).cps());
        assertEquals(50, meter.read(ms(1500),10).peak());
        assertEquals(0, meter.read(ms(1980),10).cps());
        assertEquals(0, meter.read(ms(1980),0).peak());
        meter.clear();
        assertEquals(ClickMeter.Reading.ZERO,meter.read(ms(2000),10));
    }

    @Test void exactPeaksEvenBetweenTicks() {
        var meter = new ClickMeter();
        for (long t : new long[]{100,101,103,1099,1100,1101,6060,6061}) meter.press(ms(t));
        assertEquals(4, meter.read(ms(6200),10).peak());
        assertEquals(2, meter.read(ms(6200),5).peak());
        assertEquals(1, meter.read(ms(11060),5).peak());
        assertEquals(0, meter.read(ms(16061),10).peak());
    }

    @Test void randomizedPeaksMatchBruteForce() {
        var meter = new ClickMeter();
        var all = new ArrayList<Long>();
        Random rng = new Random(6);
        long now = 0;
        for(int i=0;i<350;i++) {
            now += rng.nextInt(225);
            meter.press(ms(now));
            all.add(now);
            for (int period : new int[]{5,10}) {
                int best = 0;
                for(long first:all) {
                    if (first <= now - period*1000L) continue;
                    int count = 0;
                    for(long t:all) if (t >= first && t-first < 1000) count++;
                    best = Math.max(best,count);
                }
                assertEquals(best,meter.read(ms(now),period).peak());
            }
        }
    }

    @Test void regularityNeedsEvidenceAndExpires() {
        var meter = new ClickMeter();
        for (int i=0;i<36;i++) meter.press(ms(i*80L));
        assertFalse(meter.read(ms(2800),10).regular());
        meter.press(ms(2880));
        assertTrue(meter.read(ms(2880),0).regular());
        assertTrue(meter.read(ms(6879),5).regular());
        assertFalse(meter.read(ms(6880),10).regular());
    }

    @Test void variableGapsAndBatchedInputAreNotRegular() {
        for (int jitter : new int[]{12,60}) {
            var meter = new ClickMeter();
            for(int i=0;i<=120;i++) meter.press(ms(i*60L+(i%2)*jitter));
            assertFalse(meter.read(ms(7200),10).regular());
        }
    }

    @Test void timerHandlesRefreshInfinityAndTickRate() {
        var clock = new EffectClock();
        assertEquals("1:01", clock.update(1201,20,3).time());
        assertEquals(0.5f, clock.update(600,20,3).fraction(),0.001f);
        assertEquals(1f, clock.update(900,20,3).fraction());
        assertEquals("0:01", clock.update(1,20,3).time());
        assertEquals("∞", clock.update(-1,20,3).time());
        assertEquals(EffectClock.Reading.EMPTY, clock.update(0,20,0));
        assertEquals("0:30", clock.update(300,10,0).time());
    }

    @Test void configRoundTripAndBounds(@TempDir Path temp) throws Exception {
        var file = temp.resolve("cfg/settings.json");
        Settings settings=Settings.load(file);
        assertFalse(settings.shareCps);
        settings.scale=125; settings.peak=5; settings.x=1.5; settings.y=-0.1;
        settings.shareCps=true;
        settings.save(file);
        var read=Settings.load(file);
        assertEquals(125,read.scale); assertEquals(5,read.peak);
        assertEquals(1, read.x); assertEquals(0, read.y);
        assertTrue(read.shareCps);
        read.peak=3; read.scale=400;
        read.save(file);
        assertTrue(Settings.load(file).shareCps);
        assertFalse(Files.readString(file).contains("server"));
        assertEquals(10, Settings.load(file).peak);
        assertEquals(85,Settings.load(file).scale);
    }

    @Test void malformedConfigIsBackedUp(@TempDir Path temp) throws Exception {
        var file=temp.resolve("settings.json");
        Files.writeString(file,"{broken");
        assertFalse(Settings.load(file).shareCps);
        try(var list=Files.list(temp)) {assertEquals(1,list.filter(p->p.toString().endsWith(".bak")).count());}
    }

    @Test void legacyProfileUsesMintAndRetainsPosition(@TempDir Path temp) throws Exception {
        var file = temp.resolve("pulsecps.json");
        Files.writeString(file, "{\"x\":0.65,\"y\":1,\"scale\":125,\"peak\":5,\"rhythm\":false,\"names\":false}");
        Settings old=Settings.load(file);
        assertEquals(0,old.accent);
        assertEquals(.65,old.x);
        assertEquals(1,old.y);
        assertEquals(125,old.scale);
        assertEquals(5,old.peak);
        old.save(file);
        assertFalse(Files.readString(file).contains("rhythm"));
        assertFalse(Files.readString(file).contains("names"));
        assertFalse(old.shareCps);
    }

    @Test void legacyConsentDoesNotEnableOptionalSharing(@TempDir Path temp) throws Exception {
        Path file=temp.resolve("settings.json");
        Files.writeString(file,"{\"visible\":false,\"multiplayerAccepted\":true,\"sharing\":true,\"showOthers\":false}");
        var prefs=Settings.load(file);
        assertFalse(prefs.shareCps);
        assertFalse(prefs.showOthers);
        prefs.save(file);
        String saved=Files.readString(file);
        assertFalse(saved.contains("\"visible\"") || saved.contains("\"sharing\""));
        prefs=Settings.load(file);
        assertFalse(prefs.shareCps);
        assertFalse(prefs.showOthers);
        Files.writeString(file,"{\"sharing\":false,\"visible\":false}");
        prefs=Settings.load(file);
        assertFalse(prefs.shareCps);
        assertTrue(prefs.showOthers);
    }

    @Test void migrateOnlyPreviousDefaults(@TempDir Path temp) throws Exception {
        var file=temp.resolve("settings.json");
        String old="{\"scale\":100,\"background\":75,\"rhythm\":false,\"names\":false,\"accent\":1}";
        Files.writeString(file,old);
        var settings=Settings.load(file);
        assertEquals(85,settings.scale);
        assertEquals(70,settings.background);
        assertEquals(1,settings.accent);
        Files.writeString(file,old.replace("75","45"));
        assertEquals(100,Settings.load(file).scale);
        settings.scale=100;
        settings.background=75;
        settings.save(file);
        assertEquals(100,Settings.load(file).scale);
    }

    @Test void paletteAndSlidersRoundTrip(@TempDir Path temp) throws Exception {
        var file=temp.resolve("pulsecps.json");
        var s=new Settings();
        for(int i=0;i<6;i++) {
            s.accent=i;
            s.scale=76+14*i;
            s.background=20*i;
            s.save(file);
            var actual=Settings.load(file);
            assertEquals(s.accent,actual.accent);
            assertEquals(s.scale,actual.scale);
            assertEquals(s.background,actual.background);
        }
        s.accent=6;
        s.scale=74;
        s.background=101;
        s.save(file);
        assertEquals(0,Settings.load(file).accent);
        assertEquals(85,Settings.load(file).scale);
        assertEquals(70,Settings.load(file).background);
    }

    @Test void legacyAddressCannotChangeDestination(@TempDir Path temp) throws Exception {
        Path file=temp.resolve("profile.json");
        for(String url:List.of("http://127.0.0.1:8081","https://cps.shimsk.ru.evil.test",
                "https://cps.shimsk.ru@other.test","https://cps.shimsk.ru/redirect","https://other.test")) {
            Files.writeString(file,"{\"shareCps\":true,\"server\":\""+url+"\"}");
            var s=Settings.load(file);
            assertFalse(s.shareCps);
            s.shareCps=true;
            s.save(file);
            assertFalse(Files.readString(file).contains(url));
        }
        Files.writeString(file,"{\"shareCps\":true,\"server\":\"https://cps.shimsk.ru/\"}");
        assertTrue(Settings.load(file).shareCps);
    }
}
