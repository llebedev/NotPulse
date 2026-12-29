package io.github.pulsecps;

import java.util.ArrayList;
import java.util.List;

/** A short skirmish on a 6x6 board. Take the enemy crown, or trap its army. */
public final class DragonBoard {
    public static final int KING=1,DRAGON=2,TOWER=3,PAWN=4;
    public final int[] cells=new int[36];
    public int turn=1, winner, moves, last=-1;
    public DragonBoard(){
        int[] back={TOWER,DRAGON,KING,DRAGON,PAWN,TOWER};
        for(int i=0;i<6;i++){
            cells[30+i]=back[i];cells[5-i]=-back[i];
            cells[24+i]=PAWN;cells[11-i]=-PAWN;
        }
    }
    public boolean legal(int from,int to){
        if(winner!=0 || from<0||to<0||from>=36||to>=36||from==to)return false;
        int piece=cells[from]*turn;
        if(piece<=0 || cells[to]*turn>0)return false;
        int dx=Math.abs(from%6-to%6), dy=Math.abs(from/6-to/6);
        if(piece==KING)return Math.max(dx,dy)==1;
        if(piece==DRAGON)return dx*dy==2 || dx==dy && dx<=2;
        if(piece==PAWN)return (from/6-to/6)==turn && dx==(cells[to]==0?0:1);
        if(dx*dy!=0)return false;
        int step=Integer.signum(to-from)*(dy==0?1:6);
        for(int i=from+step;i!=to;i+=step)if(cells[i]!=0)return false;
        return true;
    }
    public boolean move(int a,int b){
        if(!legal(a,b))return false;
        if(Math.abs(cells[b])==KING)winner=turn;
        cells[b]=cells[a];cells[a]=0;last=b;moves++;
        if(Math.abs(cells[b])==PAWN && (b<6||b>=30))cells[b]=turn*DRAGON;
        turn=-turn;
        if(winner==0 && options().isEmpty())winner=-turn;
        if(winner==0 && moves>=100)winner=2;
        return true;
    }
    private List<Integer> options(){
        List<Integer> list=new ArrayList<>();
        for(int i=0;i<36;i++)if(cells[i]*turn>0)
            for(int j=0;j<36;j++)if(legal(i,j))list.add(i*36+j);
        return list;
    }
    private int price(int n){return switch(Math.abs(n)){case KING->1000;case DRAGON->8;case TOWER->6;case PAWN->2;default->0;};}
    public void answer(){
        if(turn!=-1 || winner!=0)return;
        double top=-Double.MAX_VALUE;int best=-1;
        for(int code:options()){
            int a=code/36,b=code%36,taken=cells[b];
            double score=price(taken)+(cells[a]==-PAWN && b>=30?6:0)+Math.random()*.8;
            cells[b]=cells[a];cells[a]=0;turn=1;
            int loss=0;
            for(int opt:options())loss=Math.max(loss,price(cells[opt%36]));
            turn=-1;cells[a]=cells[b];cells[b]=taken;
            if(score-loss*.9>top){top=score-loss*.9;best=code;}
        }
        if(best>=0)move(best/36,best%36);
    }
}
