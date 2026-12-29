package io.github.pulsecps;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Neutral eye coordinates and attach points in model pixels. Shared by the game,
 * preview, third-person display and chain collision solver. */
record StickSockets(float x,float y,float z,float size,int side) {
    static final float X=8.57f,Y=6.30f,Z=11.16f;
    private static final StickSockets[] PRESETS={
        new StickSockets(7.09f,5.25f,10.36f,1,-1),new StickSockets(8.91f,5.25f,10.36f,1,1),
        new StickSockets(7.20f,1.52f,4.44f,.81f,-1),new StickSockets(8.80f,1.52f,4.44f,.81f,1)
    };
    static StickSockets at(boolean altai,int side){return PRESETS[(altai?2:0)+(side>0?1:0)];}
    Vector3f anchor(Vector3f dst){return dst.set(x,y,z);}
    Matrix4f mount(Matrix4f dst,float units){
        return dst.translation(x*units,y*units,z*units).rotateY(side*1.5707963f)
                .scale(size).translate(-X*units,-Y*units,-Z*units);
    }
    Matrix4f hanging(){
        return new Matrix4f().translation(x/16,y/16,z/16).rotateY(side*2.85f)
                .rotateX(.3f).rotateZ(1.5707963f).scale(size).translate(-X/16,-Y/16,-Z/16);
    }
}