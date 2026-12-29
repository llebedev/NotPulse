package io.github.pulsecps;

/** Only the local HUD. The referee panel and network protocol use the original match. */
record MatchOverlay(String home,String away,String score,String time,String period,String status,String keys,String line,String bench) {
    MatchOverlay withBench(String text){return new MatchOverlay(home,away,score,time,period,status,keys,line,text);}
    static final class Options {
        boolean teams=true,score=true,clock=true,period=true,bindings=true,lines=true,bench=true;

        MatchOverlay select(boolean active,String home,String away,String score,String time,int period,
                            String status,String keys,String line){
            boolean names=active && teams,details=active && this.period;
            return new MatchOverlay(names?home:"",names?away:"",active && this.score?score:"",
                    active && clock?time:"",details?(period==4?"ОТ":"Период "+period):"",details?status:"",
                    active && bindings?keys:"",lines?line:"","");
        }
    }
    boolean names(){return !home.isEmpty() || !away.isEmpty();}
    boolean top(){return names() || !score.isEmpty();}
    boolean bottom(){return !period.isEmpty() || !time.isEmpty() && !score.isEmpty();}
    boolean singleClock(){return !time.isEmpty() && !top() && period.isEmpty();}
    int width(){
        if(names() || !period.isEmpty() || !keys.isEmpty() || !line.isEmpty() || !bench.isEmpty())return 364;
        return 148;
    }
    int height(){
        int content=top() && bottom()?(!score.isEmpty()?76:65):top() || bottom() || singleClock()?46:0;
        if(!keys.isEmpty())content+=content==0?38:29;
        if(!line.isEmpty())content+=content==0?38:32;
        if(!bench.isEmpty())content+=content==0?38:29;
        return content;
    }
}
