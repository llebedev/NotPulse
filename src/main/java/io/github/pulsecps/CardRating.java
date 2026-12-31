package io.github.pulsecps;

import io.github.pulsecps.PhlApi.Result;

final class CardRating {
    enum Series {
        ICE("Лёд",0xff385868,0xff85b7c2,0xffd5f5f3,0xff0b2836,0xffabe7ed),
        BRONZE("Бронза",0xff83412c,0xffda9568,0xffffdab0,0xff411c12,0xfff4b687),
        SILVER("Серебро",0xff52647f,0xffb0bfd4,0xfff2fbff,0xff1a2a3d,0xffd0e2f6),
        GOLD("Золото",0xff976426,0xffedc25c,0xffffedaa,0xff422801,0xffffd477),
        ELITE("Элита",0xff171832,0xff493482,0xffad86e5,0xffffecbc,0xffd2b1ff);
        final String title;
        final int dark,mid,light,ink,text;
        Series(String title,int dark,int mid,int light,int ink,int text){
            this.title=title;this.dark=dark;this.mid=mid;this.light=light;this.ink=ink;this.text=text;
        }
    }
    static Series series(int ovr){
        return ovr<=0?Series.ICE:ovr<70?Series.BRONZE:ovr<80?Series.SILVER:ovr<94?Series.GOLD:Series.ELITE;
    }
    // Same rounding and weights as PHL. Ranking rows contain raw stats only.
    static int rating(Result r){
        if(r==null)return 0;
        double grade;
        if(r.position()==2){
            double shots=(double)r.saves()+r.conceded();
            if(shots==0)return 0;
            grade=.72*Math.max(0,2*((r.saves()+15.)/(shots+20)-.5))+.28/(1+r.gaa()/300.);
        }else{
            double primary=r.position()==0?r.goals():r.assists();
            double other=r.position()==0?r.assists():r.goals();
            grade=1-Math.exp(-(primary+.55*other)/22);
        }
        return Math.min(99,(int)Math.rint(50+49*grade));
    }
}
