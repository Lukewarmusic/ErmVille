#version 330 core
layout(location=0) in vec3 point;
layout(location=1) in vec3 normal;
layout(location=2) in vec3 surface;
uniform vec3 eye,forwardDir,rightDir,upDir;
uniform vec2 shift;
uniform float aspect,lens;
uniform vec4 origin,motion;
out vec3 local,position,N;
out float tint;
flat out int material;
mat2 turn(float a){return mat2(cos(a),sin(a),-sin(a),cos(a));}
void pivot(inout vec3 p,inout vec3 n,float height,float angle){
    mat2 m=turn(angle);
    p.y-=height;p.yz=m*p.yz;p.y+=height;n.yz=m*n.yz;
}
void main(){
    float t=motion.x,phase=motion.y,gait=motion.z;
    local=point;
    vec3 p=point,n=normal;
    material=int(surface.x);tint=surface.z;
    if(material==4)p.y-=.021*smoothstep(1.437,1.508,p.y)*smoothstep(.01,.08,p.z);
    float bone=surface.y,side=sign(bone);
    float stepAngle=gait*side*sin(phase);
    if(abs(bone)==3.){
        float bend=.43*gait*max(0.,side*cos(phase));
        pivot(p,n,.484,bend*(1.-smoothstep(.433,.545,p.y)));
        pivot(p,n,.87,-.29*stepAngle*(1.-smoothstep(.84,.96,p.y)));
    }else if(abs(bone)==2.){
        pivot(p,n,1.392,.26*stepAngle+.019*sin(t*1.74+side)*side);
    }else if(bone==1.){
        float jaw=(1.-smoothstep(1.60,1.63,p.y))*motion.w;
        p.y-=jaw*.006;
        mat2 look=turn(.027*sin(1.39*t));
        p.xz=look*p.xz;n.xz=look*n.xz;
        pivot(p,n,1.55,.018*sin(t*2.3)+motion.w*.028);
    }
    p.y-=.018*smoothstep(1.492,1.55,p.y);
    p.y+=.004*sin(t*2.2)*smoothstep(1.,1.5,p.y)-.026*gait*(sin(phase)*sin(phase));
    mat2 yaw=turn(-origin.w);
    p.xz=yaw*p.xz;n.xz=yaw*n.xz;
    position=p+origin.xyz;N=n;
    vec3 d=position-eye;
    vec3 v=vec3(dot(d,rightDir),dot(d,upDir),dot(d,forwardDir));
    gl_Position=vec4((v.xy-shift*v.z)/vec2(aspect,1.)/lens,v.z-.05,v.z);
}
