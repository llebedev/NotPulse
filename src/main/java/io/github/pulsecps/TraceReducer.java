package io.github.pulsecps;

import java.awt.geom.Line2D;
import java.util.*;

/** Split the least accurate segment first. Costs are measured in the drawing plane. */
final class TraceReducer {
    private record Split(int line,int start,int end,int pick,double error){}
    // Subdivide the least accurate segment first. Even a very long stroke keeps its endpoints.
    private static void split(List<? extends List<Integer>> paths,int shift,double[] squash,PriorityQueue<Split> queue,int line,int start,int end){
        var points=paths.get(line);int mask=(1<<shift)-1;double s=squash==null?1:squash[line];
        int a=points.get(start),b=points.get(end),pick=-1;
        double max=.26;
        for(int i=start+1;i<end;i++){
            int p=points.get(i);
            double distance=Line2D.ptSegDistSq(a>>shift,(a&mask)*s,b>>shift,(b&mask)*s,p>>shift,(p&mask)*s);
            if(distance>max){max=distance;pick=i;}
        }
        if(pick>0)queue.add(new Split(line,start,end,pick,max));
    }
    static boolean[][] simplify(List<? extends List<Integer>> paths,int shift,double[] squash,int limit){
        int lines=paths.size();
        var queue=new PriorityQueue<>(Comparator.comparingDouble(Split::error).reversed());
        boolean[][] keep=new boolean[lines][];
        int used=0;
        for(int i=0;i<lines;i++){
            int n=paths.get(i).size();
            keep[i]=new boolean[n];
            keep[i][0]=keep[i][n-1]=true;
            used+=Math.min(n,2);split(paths,shift,squash,queue,i,0,n-1);
        }
        while(!queue.isEmpty() && used<limit){
            var s=queue.remove();
            keep[s.line][s.pick]=true;used++;
            split(paths,shift,squash,queue,s.line,s.start,s.pick);split(paths,shift,squash,queue,s.line,s.pick,s.end);
        }
        return keep;
    }
}
