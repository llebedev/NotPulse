#version 330
#extension GL_ARB_separate_shader_objects : require
layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    mat4 TextureMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
};
uniform sampler2D InSampler;
layout(location=0) in vec2 texCoord;
layout(location=0) out vec4 fragColor;

void main(){
    vec3 point=(ModelViewMat*vec4(texCoord,0.,1.)).xyz;
    vec2 uv=point.xy;
    vec2 d=point.z/vec2(textureSize(InSampler,0));
    // Four bilinear pairs cover a full 4 x 4 footprint on the first reduction.
    vec3 a=texture(InSampler,uv+d).rgb+texture(InSampler,uv-d).rgb;
    vec3 b=texture(InSampler,uv+vec2(-d.x,d.y)).rgb+texture(InSampler,uv+vec2(d.x,-d.y)).rgb;
    fragColor=vec4((a+b)*.25,1.);
}
