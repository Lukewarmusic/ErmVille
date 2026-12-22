#version 330 core
layout(location=0) in vec3 center;
layout(location=1) in vec3 ax;
layout(location=2) in vec3 ay;
layout(location=3) in vec3 az;
layout(location=4) in vec4 paint;
uniform vec3 eye,forwardDir,rightDir,upDir;
uniform vec2 shift;
uniform float aspect,lens;
uniform int pass;
out vec3 albedo,normal,local,position;
out vec2 tex;
flat out int tile;
const int corners[6]=int[6](0,1,2,2,1,3);
void main(){
 int face=gl_VertexID/6;
 int k=corners[gl_VertexID%6];
 float x=float(k%2)*2.-1.,y=float(k/2)*2.-1.,z=face%2==0?-1.:1.;
 local=face<2?vec3(z,y,x):face<4?vec3(x,z,y):vec3(x,y,z);
 normal=normalize(face<2?ax:face<4?ay:az)*z;
 position=center+ax*local.x+ay*local.y+az*local.z;
 albedo=paint.rgb;tile=int(paint.w);
 tex=vec2(x,-y)*.5+.5;
 if(face==3){
    if(tile==5||tile==7||tile==9)tile=42+(tile-5)/2;
    if(tile==16)tile=45;
 }else if(tile==1)tile=face==2?2:41;
 if(pass==2){
    gl_Position=vec4((position.x*273.-486.)/(720.*aspect),(position.y-.89)*273./720.,-position.z*.4,1.);
 }else{
    vec3 p=position-eye;
    vec3 v=pass==1?position:vec3(dot(p,rightDir),dot(p,upDir),dot(p,forwardDir));
    vec2 clip=(v.xy-(pass==0?shift*v.z:vec2(0.)))/vec2(aspect,1.)/(pass==1?.57:lens);
    gl_Position=vec4(clip,v.z-.05,v.z);
 }
}
