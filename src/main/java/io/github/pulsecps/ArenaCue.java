package io.github.pulsecps;

import io.github.pulsecps.PhlApi.ArenaSignal;

/** Only a fresh, explicit command from the official may start an arena cue. */
enum ArenaCue {
    FIRST("period2","1-й период","Выход на лёд",2.400),
    SECOND("period3","2-й период","Рёв трибун",2.800),
    THIRD("period1","3-й период","Аплодисменты",2.600),
    HORN("siren","Конец периода","Сирена",6.5),
    WHISTLE("whistle","Пауза и продолжение","Свисток судьи",.96);

    final String sound,label,title;
    final double duration;
    ArenaCue(String sound,String label,String title,double duration){
        this.sound=sound;this.label=label;this.title=title;this.duration=duration;
    }
    boolean organ(){return this==FIRST || this==SECOND || this==THIRD;}

    static ArenaCue requested(ArenaSignal previous,ArenaSignal signal,double now){
        if(signal==null || signal.equals(previous) || signal.at()>now || now-signal.at()>1.5)return null;
        return switch(signal.cue()){
            case "first" -> FIRST;
            case "second" -> SECOND;
            case "third" -> THIRD;
            case "horn" -> HORN;
            case "whistle" -> WHISTLE;
            default -> null;
        };
    }
}
