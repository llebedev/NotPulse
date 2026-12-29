#version 330
#extension GL_ARB_separate_shader_objects : require
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
layout(location=0) in vec2 texCoord0;
layout(location=1) in vec4 vertexColor;
layout(location=0) out vec4 fragColor;

// Backdrop is cropped before this GUI pass. No reads from the active render target.
vec3 scene(vec2 uv) {return texture(Sampler1,uv).rgb;}
float shape(vec2 p,vec2 halfSize,float r) {
    vec2 d=abs(p)-halfSize+r;
    vec2 q=max(d,vec2(0.));
    // Rounded corners with a continuous shoulder.
    return pow(pow(q.x,2.4)+pow(q.y,2.4),1./2.4)+min(max(d.x,d.y),0.)-r;
}
vec3 frost(vec2 uv,vec2 r) {
    // Smooth separable tent on the prefiltered image, without repeating rings.
    vec3 s=scene(uv)*.25;
    s+=.125*(scene(uv+vec2(r.x,0.))+scene(uv-vec2(r.x,0.))+
             scene(uv+vec2(0.,r.y))+scene(uv-vec2(0.,r.y)));
    s+=.0625*(scene(uv+r)+scene(uv-r)+scene(uv+vec2(-r.x,r.y))+scene(uv+vec2(r.x,-r.y)));
    return s;
}
// Two asymmetrical folds of light. The far edge moves less than the near one.
vec3 fold(vec2 q,vec3 tone,float width){
    float d=q.y + q.x*(.52-.29*q.x) + .17*q.x*q.x*q.x;
    float lit=exp2(-abs(d)*width);
    float edge=exp2(-abs(d)*270.);
    float back=exp2(-abs(d+.08)*7.);
    return tone*(lit*(.09+.34*smoothstep(-.003,.003,d))+.11*back)+
           (.28*tone+.075)*edge;
}
vec3 silk(vec2 q,vec2 drift,vec3 hue){
    vec3 blue=vec3(.17,.39,.81);
    vec3 sky=mix(hue,vec3(.54,.91,1.),.3);
    vec2 p=q+drift*.044;
    vec3 base=vec3(.022,.032,.073)+blue*(.095+.12*p.x-.07*p.y);
    vec2 a=p-vec2(-.76,.04);
    vec2 b=p-vec2(.91,-.44);
    base+=sky*.28*exp2(-dot(a,a)*3.)+blue*.38*exp2(-dot(b,b)*3.);
    vec2 left=vec2(p.x-.15,p.y+.29);
    vec2 right=vec2(-q.x+.19,-q.y+.23)-drift*.09;
    base+=fold(left,sky,18.)+fold(left+vec2(.12,.06),blue,27.)*.68;
    base+=fold(right,mix(blue,hue,.3),11.)+fold(right+vec2(.08,.14),sky,23.)*.59;
    return base;
}
void sheet(){
    vec2 size=vec2(textureSize(Sampler0,0));
    vec2 view=8.*vec2(textureSize(Sampler1,0));
    float scale=size.x/(size.x/size.y<1.78?1000.:920.);
    vec2 p=(texCoord0-.5)*size;
    vec2 pos=.5+p/view;
    vec2 pointer=vertexColor.gb-.5;
    float paper=clamp((vertexColor.r*255.-128.)/127.,0.,1.);
    vec3 hue=texelFetch(Sampler0,ivec2(0),0).rgb;
    float r=31.*scale;
    vec2 q=abs(p)-size*.5+r;
    float d=length(max(q,0.))+min(max(q.x,q.y),0.)-r;
    float edge=1.-smoothstep(0.,24.*scale,-d);
    vec2 n=normalize(max(q,.0001)*sign(p)+vec2(.0001));
    if(max(q.x,q.y)<=0.)n=q.x>q.y?vec2(sign(p.x),0.):vec2(0.,sign(p.y));
    float bend=(1.-smoothstep(0.,22.*scale,abs(d)))*step(d,0.);
    vec2 uv=pos-n*(13.*scale*bend*bend)/view;
    vec2 coord=(uv-.5)*view/view.y;
    vec2 glint=coord-(pointer*view/view.y)*.86;
    vec3 sceneColor=vec3(0.);
    if(paper<.999){
        vec2 tap=vec2(6.5*scale)/view;
        vec3 world=(scene(uv+tap)+scene(uv-tap)+scene(uv+vec2(tap.x,-tap.y))+scene(uv+vec2(-tap.x,tap.y)))*.25;
        vec2 a=coord+vec2(.62,.44)-pointer*.12;
        vec2 b=coord-vec2(.67,.42)-pointer*.07;
        sceneColor=world*vec3(.39,.425,.49)+vec3(.018,.035,.057)
            +hue*(.24*exp2(-dot(a,a)*5.)+.16*exp2(-dot(b,b)*5.));
    }
    vec3 bg=sceneColor;
    if(paper>.001)bg=mix(bg,silk(coord,pointer,hue),paper);
    bg+=hue*.069*exp2(-dot(glint,glint)*12.);
    float cover=1.-smoothstep(-.65,.65,d);
    float shadow=exp2(-max(0.,d-n.y*12.*scale)/(17.*scale));
    vec3 outside=bg*(1.-shadow*.52);
    if(cover<=0.){fragColor=vec4(outside,vertexColor.a);return;}
    vec4 ink=texture(Sampler0,texCoord0);
    float key=dot(n,normalize(vec2(-.50,-.83)+pointer*.83));
    float rim=1.-smoothstep(.15,max(1.25,1.58*scale),abs(d));
    float shine=(.085+.49*max(key,0.)+.19*max(-key,0.))*rim;
    shine+=.069*edge*edge*(.5+.5*key);
    shine+=edge*.16*exp2(-dot(glint,glint)*42.);
    // The light follows the pointer under the controls. Opaque text and painted cells stay flat.
    float weight=ink.a*(1.-.32*edge*edge*(1.-smoothstep(.77,1.,ink.a)));
    vec3 inner=mix(bg,ink.rgb,weight)+vec3(.87,.95,1.)*shine;
    inner+=vec3(.55,.79,.91)*.042*exp2(-dot(glint,glint)*34.)*(1.-smoothstep(.82,.99,ink.a));
    fragColor=vec4(mix(outside,inner,cover),vertexColor.a);
}
void main() {
    if(vertexColor.r>.49){sheet();return;}
    bool menu=vertexColor.r>.125;
    bool pair=vertexColor.g>.5;
    float depth=vertexColor.b;
    vec2 uv=texCoord0;
    vec2 size=vec2(textureSize(Sampler0,0));
    vec4 ink=texture(Sampler0,uv);
    float scale=menu?size.x/(size.x/size.y<1.78?1000.:920.):size.x/(pair?210.:114.);
    vec2 p=(uv-.5)*size;
    float radius=(menu?24.:14.)*scale;
    float dist=shape(p,size*.5,radius);
    float aa=max(.55,.55*fwidth(dist));
    // Analytic normal in texture coordinates, independent of the framebuffer origin.
    vec2 local=abs(p)-size*.5+radius;
    vec2 corner=max(local,vec2(0.));
    vec2 normal=dot(corner,corner)>0.00001
        ? normalize(corner*sign(p))
        : (local.x>local.y?vec2(sign(p.x),0.):vec2(0.,sign(p.y)));
    float cover=1.-smoothstep(-aa,aa,dist);
    if(cover<=0.)discard;

    // Bend only the backdrop. The text plane stays perfectly flat.
    float falloff=max(1.,(menu?22.:7.)*scale);
    float edge=1.-smoothstep(0.,falloff,-dist);
    float curvature=edge*edge;
    vec2 sampleUv=uv-normal*(menu?12.:4.)*scale*curvature/size;
    vec2 spread=(menu?10.:1.65)*scale*(1.-edge*.62)/size;
    vec3 bg=frost(sampleUv,spread);
    if(menu){
        vec2 dispersion=normal*scale*edge*1.1/size;
        vec3 lens=vec3(scene(sampleUv+dispersion).r,scene(sampleUv).g,scene(sampleUv-dispersion).b);
        bg=mix(bg,lens,curvature*.50);
        bg=mix(bg,vec3(dot(bg,vec3(.2126,.7152,.0722))),.24);
        bg=bg*(.72+.14*curvature)+vec3(.012,.024,.036)*(1.-uv.y);
    }
    float key=dot(normal,vec2(-.60,-.80));
    float rim=1.-smoothstep(0.,max(1.35,1.85*scale),abs(dist));
    float shine=(.11+.45*max(key,0.)+.20*max(-key,0.))*rim;
    shine+=.066*curvature*(.56+.44*key);
    float glint=1.-smoothstep(0.,.44,abs(uv.x+.18*uv.y-1.42*vertexColor.a+.08));
    if(menu)shine+=.065*glint*edge;
    float weight=ink.a*(1.-curvature*(menu?.52:.22)*(1.-smoothstep(.85,1.,ink.a)));
    vec3 rgb=mix(bg,ink.rgb,weight)+vec3(.88,.96,1.)*shine;
    float coverage=menu?cover:cover*mix(min(1.,depth*4.),1.,smoothstep(depth,depth+.2,ink.a));
    fragColor=vec4(clamp(rgb,0.,1.),coverage*vertexColor.a);
}
