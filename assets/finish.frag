#version 330 core
uniform sampler2D frame;
uniform int quality,vision;
vec3 adapt(vec3 rgb){
 if(vision==0)return rgb;
 vec3 c=clamp(rgb,0.,1.);
 float dark=1.-smoothstep(.13,.63,max(c.x,max(c.y,c.z)));
 return mix(c,pow(c,vec3(.65))*vec3(.91,1.08,1.03)+vec3(.004,.016,.011),dark*.82);
}
in vec2 uv;
out vec4 color;
float luma(vec3 c){return dot(c,vec3(.299,.587,.114));}
vec3 highlight(vec2 p){
 vec3 c=textureLod(frame,p,0.).rgb;
 return c*smoothstep(.74,1.,max(c.x,max(c.y,c.z)));
}
void main(){
 vec2 pixel=1./vec2(textureSize(frame,0));
 vec3 center=texture(frame,uv).rgb;
 if(quality==0){color=vec4(adapt(center),1);return;}
 vec2 dx=vec2(pixel.x,0),dy=vec2(0,pixel.y);
 vec3 left=texture(frame,uv-dx).rgb,right=texture(frame,uv+dx).rgb;
 vec3 above=texture(frame,uv+dy).rgb,below=texture(frame,uv-dy).rgb;
 vec3 around=.25*(left+right+above+below);
 vec2 normal=vec2(luma(right-left),luma(above-below));
 float contrast=length(normal);
 vec2 tangent=pixel*vec2(-normal.y,normal.x)/max(.01,contrast);
 vec3 edge=.5*(texture(frame,uv-.84*tangent).rgb+texture(frame,uv+.84*tangent).rgb);
 float mask=smoothstep(.10,.36,contrast);
 vec3 result=mix(center+.14*(center-around),mix(edge,around,.27),.62*mask);
 if(quality==2){
  vec3 halo=vec3(0.);
  vec2 dir=vec2(1.,0.);
  for(int i=0;i<8;i++){
   vec2 offset=dir*pixel*(1.5+float(i)*1.8);
   halo+=highlight(uv+offset);
   dir=mat2(-.737,.676,-.676,-.737)*dir;
  }
  result+=halo*.019*(1.-clamp(result,0.,1.));
 }
 color=vec4(adapt(result),1);
}
