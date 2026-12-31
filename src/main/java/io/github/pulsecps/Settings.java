package io.github.pulsecps;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.file.*;

public final class Settings {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    public boolean showOthers = true, weakness = true, stock = true;
    public boolean motion = true, wallpaper;
    /** Missing on existing installations. Classic is the default even after upgrading from 2.40.0. */
    public boolean iosMenu,leagueKeys;
    // A previous mandatory acknowledgement does not opt in to sharing.
    boolean shareCps;
    public int peak = 10, scale = 85, background = 70;
    public boolean weather,bitcoin,ping,fps,clock,record,graph;
    public double latitude,longitude;
    public String region="";
    public String marker="!", city="",currency="USD";
    static final int[] ACCENTS={0xff5fe2bc, 0xffff9055, 0xffaf92ff, 0xff75baff, 0xffff88a8, 0xffffd168};
    public int accent = 0;
    public boolean useCustomAccent, boatOutline;
    public boolean puck=true,puckTrail=true,iceFx=true;
    public int customAccent = ACCENTS[0], boatGlow = 75;

    // Width is in tenths of a pixel, before distance scaling.
    public static final int BOAT_MIN=10, BOAT_MAX=60, BOAT_DEFAULT=21;
    public int boatWidth=BOAT_DEFAULT;
    public boolean boatFollowAccent=true;
    public int boatPreset=-1;
    public int boatColor; // Zero until first selection. Selected colors are always opaque.

    public int boatArgb() {
        if(boatFollowAccent)return accentArgb();
        if(boatPreset>=0)return ACCENTS[boatPreset];
        return boatColor==0?accentArgb():boatColor;
    }

    public void followAccent(boolean follow) {
        if(!follow && boatColor==0)boatColor=accentArgb();
        boatFollowAccent=follow;
    }

    public void setBoatColor(int rgb) {
        boatColor=rgb | 0xff000000;
        boatPreset=-1;
        boatFollowAccent=false;
    }

    public float boatPixels(){return boatWidth/10f;}

    public int accentArgb() {
        return useCustomAccent ? customAccent | 0xff000000 : ACCENTS[accent];
    }
    public static String validMark(String raw){
        if(raw==null || raw.isEmpty())return "!";
        int cp=raw.codePointAt(0);
        if(cp==0xA7 || cp==0x2800 || cp==0x3164 || Character.isWhitespace(cp) || Character.isSpaceChar(cp))return "!";
        return switch(Character.getType(cp)){
            case Character.OTHER_SYMBOL,Character.MATH_SYMBOL,Character.CURRENCY_SYMBOL,
                    Character.OTHER_PUNCTUATION,Character.DASH_PUNCTUATION,Character.START_PUNCTUATION,
                    Character.END_PUNCTUATION,Character.UPPERCASE_LETTER,Character.LOWERCASE_LETTER,
                    Character.DECIMAL_DIGIT_NUMBER -> Character.toString(cp);
            default -> "!";
        };
    }
    public double x = 0, y = 0;

    public Settings copy() { return JSON.fromJson(JSON.toJson(this), Settings.class); }

    private static double coordinate(double value) {
        return Double.isFinite(value) ? Math.clamp(value, 0, 1) : 0;
    }

    void normalize() {
        if (peak != 0 && peak != 5 && peak != 10) peak = 10;
        if (scale < 75 || scale > 150) scale = 85;
        if (background < 0 || background > 100) background = 70;
        if (accent < 0 || accent >= ACCENTS.length) accent = 0;
        customAccent |= 0xff000000;
        boatWidth = Math.clamp(boatWidth, BOAT_MIN, BOAT_MAX);
        if(boatPreset<0 || boatPreset>=ACCENTS.length)boatPreset=-1;
        if(boatColor!=0)boatColor|=0xff000000;
        followAccent(boatFollowAccent);
        boatGlow = Math.clamp(boatGlow, 0, 100);
        marker=validMark(marker);
        if(city==null || city.length()>64)city="";
        if(region==null || region.length()>120)region="";
        if(!Double.isFinite(latitude) || !Double.isFinite(longitude) || Math.abs(latitude)>90 || Math.abs(longitude)>180){
            city="";latitude=longitude=0;
        }
        city=city.strip();
        if(city.isEmpty())weather=false;
        if(!"EUR".equals(currency) && !"RUB".equals(currency))currency="USD";
        x = coordinate(x);
        y = coordinate(y);
    }

    public static Settings load(Path file) throws IOException {
        if (Files.notExists(file)) return new Settings();
        try {
            var saved = com.google.gson.JsonParser.parseString(Files.readString(file));
            Settings s = JSON.fromJson(saved, Settings.class);
            if (s == null) throw new JsonParseException("Empty settings");
            // Legacy writer always persisted both switches. Only replace the previous default pair.
            var fields = saved.getAsJsonObject();
            // Never transfer a previous consent to a different service.
            if (fields.has("server")) {
                var old=fields.get("server");
                if(!old.isJsonPrimitive() || !old.getAsJsonPrimitive().isString()
                        || !old.getAsString().strip().matches("(?i)https://cps\\.shimsk\\.ru/?"))
                    s.shareCps=false;
            }
            if (fields.has("rhythm") && fields.has("names") && s.scale == 100 && s.background == 75) {
                s.scale = 85;
                s.background = 70;
            }
            s.normalize();
            return s;
        } catch (JsonParseException | IllegalArgumentException e) {
            Files.copy(file, file.resolveSibling(file.getFileName() + "." + System.currentTimeMillis() + ".bak"));
            return new Settings();
        }
    }

    public void save(Path file) throws IOException {
        normalize();
        Files.createDirectories(file.getParent());
        Path tmp = Files.createTempFile(file.getParent(), "pulsecps-", ".tmp");
        try {
            Files.writeString(tmp, JSON.toJson(this));
            try {
                Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally { Files.deleteIfExists(tmp); }
    }
}
