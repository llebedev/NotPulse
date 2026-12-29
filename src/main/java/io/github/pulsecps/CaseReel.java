package io.github.pulsecps;

import static io.github.pulsecps.PhlApi.*;
import java.util.Random;

/** Presentation only. The prize has already been committed to the inventory. */
final class CaseReel {
    static final int END=34;
    static final double STOP=3.82,REVEAL=4.08,FINISH=4.54;
    final Drop[] slots=new Drop[END+5];
    final String name;
    final int balance;
    CaseReel(Crate crate,Drop prize,int balance){
        name=crate.title();this.balance=balance;
        Random r=new Random(prize.seed() ^ ((long)prize.id()<<32));
        for(int i=0;i<slots.length;i++){
            if(i==END){slots[i]=prize;continue;}
            int value=r.nextInt(10000);
            Drop tex=crate.items().getLast();
            for(var d:crate.items()){
                if((value-=d.weight())<0){tex=d;break;}
            }
            String text=tex.pool()==null?tex.name():tex.pool().get(r.nextInt(tex.pool().size()));
            slots[i]=new Drop(0,tex.kind(),text,tex.season(),tex.hash(),tex.rarity(),tex.weight(),
                    tex.shaft(),tex.tape(),tex.seed(),tex.wear(),null,null);
        }
    }
    static double position(double seconds){
        // Integrate a short start ramp followed by a smooth monotonic brake.
        double t=Math.clamp(seconds/STOP,0,1),p=.055;
        double distance=t<p?t*t/(2*p):p*.5+(1-p)*(1-Math.pow((1-t)/(1-p),2.52))/2.52;
        return 3+(END-3)*distance/(p*.5+(1-p)/2.52);
    }
}
