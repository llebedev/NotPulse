package io.github.pulsecps;

import java.nio.file.*;
import java.util.StringJoiner;
import static io.github.pulsecps.PhlApi.*;

final class MatchLog {
    static void save(State state,Match m){
        StringBuilder text=new StringBuilder("PHL    /    Протокол № "+m.id()+"    /    "+m.label()+"\n");
        text.append(m.home()+" — "+m.away());
        if(m.scored(state.self()))text.append("    "+m.score()[0]+" : "+m.score()[1]+(m.shootWin()?" Б":m.period()==4?" ОТ":""));
        text.append("\nСудья    "+state.name(m.ref())+"\n");
        if(m.finished()>0)text.append("Завершён    "+java.time.Instant.ofEpochSecond((long)m.finished())+"\n");
        for(int i=0;i<2;i++){
            StringJoiner roster=new StringJoiner(", ");
            for(int uid:m.teams().get(i))roster.add(state.name(uid));
            text.append(m.team(i)+"    "+roster+"\n");
        }
        text.append("\nХод матча\n");
        for(var e:state.report().allEvents()){
            text.append((e.period()==4?"ОТ":"П"+e.period())+"   "+duration(Math.max(0,e.elapsed()-(e.period()-1)*420))+
                    "    "+(e.side()>=0?m.team(e.side())+"    ":"")+e.kind()+"    "+e.info()+"\n");
        }
        try{
            var dest=Phl.folder.resolve("protocols");
            Files.createDirectories(dest);
            String filename="phl-"+m.id()+(m.scored(state.self())?"-judge":"")+".txt";
            Files.writeString(dest.resolve(filename),text);
            Phl.notice("Сохранено в notpulse/protocols/"+filename);
        }catch(java.io.IOException e){Phl.notice("Не удалось сохранить протокол");}
    }
}