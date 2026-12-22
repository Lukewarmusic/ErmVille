#version 330 core
out vec4 color;
uniform sampler3D grid;
uniform sampler2D tiles;
uniform vec3 eye,forwardDir,rightDir,upDir,marked;
uniform float aspect,clockHour,time,progress;
uniform int quality,entityCount,lightCount;
uniform vec4 entity[24],motion[24],lights[12];
in vec2 uv;
const vec3 extent=vec3(128,68,128);
const vec3 Y=vec3(0,1,0);
float day;
vec3 sun,skyLight,sunLamp;
int cell(ivec3 p){
 if(any(lessThan(p,ivec3(0)))||any(greaterThanEqual(p,ivec3(extent))))return 0;
 return int(texelFetch(grid,p.xzy,0).r*255.+.5);
}
bool herb(int b){return (b>=18&&b<=25)||b==39||b==40;}
bool opaque(int b){return b!=0&&b!=11&&b!=58&&!herb(b);}
float hash(vec2 p){
 vec3 q=fract(vec3(p.xyx)*vec3(.1031,.103,.0973));q+=dot(q,q.yzx+33.33);
 return fract((q.x+q.y)*q.z);
}
float noise(vec2 p){
 vec2 a=floor(p),t=fract(p);t=t*t*(3.-2.*t);
 return mix(mix(hash(a),hash(a+vec2(1,0)),t.x),mix(hash(a+vec2(0,1)),hash(a+1.),t.x),t.y);
}
vec3 sky(vec3 d){
 float m=clamp(d.y,0.,1.),glow=max(dot(d,sun),0.);
 vec3 blue=mix(vec3(.74,.84,1.),vec3(.073,.30,.77),pow(m,.5));
 float gold=smoothstep(.0,.5,day)*(1.-smoothstep(.45,.95,day));
 vec3 col=mix(vec3(.009,.017,.046),blue,day);
 col=mix(col,vec3(1.5,.39,.12),gold*(1.-m)*.68);
 if(m>.035&&quality>0){
  vec2 p=d.xz/(m+.035)*3.+vec2(time*.012,0);
  float f=noise(p)*.56+noise(p*2.09)*.28+noise(p*4.21)*.16;
  if(quality>1)f+=noise(p*8.)*.066+noise(p*16.)*.035;
  float density=smoothstep(.53,.8,f)*smoothstep(.03,.28,m);
  col=mix(col,vec3(.95,.92,.88)*(day+.04)*(1.48-f*.64)+sunLamp*pow(glow,9.)*.28,density);
 }
 col+=sunLamp*(pow(glow,14.)*.12+pow(glow,155.)*.9+smoothstep(.9994,.99963,glow)*5.);
 if(day<.4&&m>0.)col+=(.4-day)*step(.9984,hash(floor(d.xz/(m+.15)*415.)))*vec3(1.1,1.4,2.);
 return col;
}
vec4 atlas(int t,vec2 q){
 return textureLod(tiles,(vec2(t%8,t/8)+.017+.966*fract(q))/8.,0.);
}
struct Hit{float d;vec3 n;ivec3 p;int b;vec4 base;};
Hit trace(vec3 ro,vec3 rd,int limit,bool skipWater){
 vec3 inv=1./(rd+vec3(1e-7)),stepLen=abs(inv);
 ivec3 stepDir=ivec3(sign(rd));
 vec3 bound0=-ro*inv,bound1=(extent-ro)*inv,lo=min(bound0,bound1),hi=max(bound0,bound1);
 float t=max(.001,max(lo.x,max(lo.y,lo.z))+.0001),endT=min(95.,min(hi.x,min(hi.y,hi.z)));
 ivec3 p=ivec3(floor(ro+rd*t));
 vec3 next=(vec3(p)+max(sign(rd),vec3(0))-ro)*inv;
 vec3 n=Y;
 for(int i=0;i<180;i++){
  if(i>=limit||t>endT)break;
  int b=cell(p);
  if(b!=0&&!(b==11&&skipWater)){
   float exitT=min(next.x,min(next.y,next.z));
   if(herb(b)){
    vec3 plane=b==25?Y:normalize(vec3(-rd.x,0,-rd.z)+vec3(.00001,0,0));
    float s=dot(vec3(p)+vec3(.5,b==25?.015:.5,.5)-ro,plane)/dot(rd,plane);
    if(s>=t&&s<=exitT){
     vec3 local=ro+rd*s-vec3(p);
     vec2 tc=b==25?local.xz:vec2(.5+dot(local-.5,cross(plane,Y)),1.-local.y);
     vec4 tex=atlas(b,tc);
     if(tex.a>.45)return Hit(s,plane,p,b,tex);
    }
   }else{
    vec3 pos=ro+t*rd;
    vec2 q=n.y!=0.?pos.xz:vec2(n.x!=0.?pos.z:pos.x,-pos.y);
    int tile=b;
    if(b==1)tile=n.y>0.?1:n.y<0.?2:41;
    if(n.y!=0.&&(b==5||b==7||b==9))tile=42+(b-5)/2;
    if(b==16&&n.y>0.)tile=45;
    vec4 tex=atlas(tile,q);
    if(b!=58||tex.a>.45)return Hit(t,n,p,b,tex);
   }
  }
  if(next.x<next.y&&next.x<next.z){t=next.x;next.x+=stepLen.x;p.x+=stepDir.x;n=vec3(-stepDir.x,0,0);}
  else if(next.y<next.z){t=next.y;next.y+=stepLen.y;p.y+=stepDir.y;n=vec3(0,-stepDir.y,0);}
  else{t=next.z;next.z+=stepLen.z;p.z+=stepDir.z;n=vec3(0,0,-stepDir.z);}
 }
 return Hit(100.,Y,ivec3(-1),0,vec4(0));
}
float shadow(vec3 start){
 vec3 inv=1./sun,delta=abs(inv);
 ivec3 p=ivec3(floor(start)),s=ivec3(sign(sun));
 vec3 side=(vec3(p)+max(sign(sun),vec3(0))-start)*inv;
 for(int i=0;i<54;i++){
  if(p.y>=68||i>15+quality*18)break;
  if(opaque(cell(p)))return 0.;
  if(side.x<side.y&&side.x<side.z){side.x+=delta.x;p.x+=s.x;}
  else if(side.y<side.z){side.y+=delta.y;p.y+=s.y;}
  else{side.z+=delta.z;p.z+=s.z;}
 }
 return 1.;
}
float ao(vec3 pos,vec3 n){
 vec3 a=abs(n.y)>.5?vec3(1,0,0):Y,b=cross(a,n);
 vec2 f=fract(vec2(dot(a,pos),dot(b,pos)))-.5;
 vec3 q=pos+n*.02;
 float u=opaque(cell(ivec3(floor(q+a*sign(f.x)))))?pow(abs(f.x)*2.,3.):0.;
 float v=opaque(cell(ivec3(floor(q+b*sign(f.y)))))?pow(abs(f.y)*2.,3.):0.;
 return 1.-.52*max(u,v)-.2*min(u,v);
}
vec3 surface(Hit h,vec3 ro,vec3 rd,bool indirect){
 if(h.b==0)return sky(rd);
 vec3 p=ro+h.d*rd,n=h.n,base=h.base.rgb;
 bool plant=herb(h.b);
 float depth=smoothstep(15.,26.,p.y);
 vec3 q=p+n*.005;
 float shade=indirect?1.:shadow(q);
 float occlusion=indirect||plant||quality==0?1.:ao(p,n);
 float lambert=plant?.77:max(dot(n,sun),0.);
 vec3 ambient=skyLight*(.52+.48*max(n.y,0.))*(.39+.61*depth);
 vec3 illum=ambient+sunLamp*lambert*shade;
 if(!indirect){
  for(int i=0;i<12;i++){
   if(i>=lightCount)break;
   vec3 l=lights[i].xyz-p;
   float v=dot(l,l);
   illum+=mix(vec3(1.,.43,.13),vec3(.08,.85,1.),lights[i].w)*max(.0,1.-v*.018)*(.45+.55*max(dot(normalize(l),n),0.))*6./(1.+v);
  }
  if(quality==2&&!plant){
   vec3 bounce=normalize(n+vec3(.56,.62,.39));
   Hit r=trace(q,bounce,9,true);
   if(r.b!=0)illum+=r.base.rgb*day*.29/(1.+r.d*.7);
  }
 }
 vec3 tint=base*base;
 vec3 col=illum*tint*occlusion;
 if(h.b==37||h.b==14||h.b==24||h.b==55)col+=tint*max(0.,max(base.g,base.r)-.5)*(h.b==37?3.1:1.45);
 if(!indirect){
  vec3 halfVec=normalize(sun-rd);
  float spec=pow(max(dot(halfVec,n),0.),32.)*shade*(h.b==13||h.b==14||h.b==58?.53:.032);
  col+=spec*sunLamp;
  if(all(equal(h.p,ivec3(marked)))&&!plant){
   vec3 f=abs(fract(p)-.5)*(1.-abs(n));
   if(max(max(f.x,f.y),f.z)>.487)col=mix(col,vec3(1.,.94,.64),.66);
   if(progress>0.&&hash(floor((p.xy+p.zy+p.xz)*17.))<progress*.65)col*=.26;
  }
 }
 return col;
}
vec3 water(Hit h,vec3 rd){
 vec3 p=eye+h.d*rd;
 vec2 x=p.xz;
 float a=time*.82;
 vec2 ripple=vec2(sin(x.x*5.+a)+sin(x.y*4.-a*2.),cos(x.y*6.+a)+sin((x.x+x.y)*9.+a));
 if(quality>0)ripple+=vec2(noise(x*7.+a),noise(x*11.-a))-.5;
 vec3 n=normalize(h.n+vec3(ripple.x,0,ripple.y)*.046);
 vec3 refl=reflect(rd,n);
 vec3 mirrored=sky(refl);
 if(quality>0){
  Hit r=trace(p+.018*h.n,refl,quality==2?88:40,true);
  if(r.b!=0)mirrored=surface(r,p+.018*h.n,refl,true);
 }
 vec3 blue=vec3(.015,.245,.265)*(.1+day);
 if(quality>0){
  vec3 refDir=refract(rd,n,.75),inside=p-.014*h.n;
  Hit r=trace(inside,refDir,18,true);
  if(r.b!=0)blue=mix(blue,surface(r,inside,refDir,true)*vec3(.3,.86,.96),exp(-r.d*.58));
 }
 float fresnel=.19+.81*pow(1.-clamp(dot(-rd,n),0.,1.),3.);
 return mix(blue,mirrored,fresnel)+sunLamp*pow(max(dot(refl,sun),0.),380.)*2.;
}
// Small, articulated voxel models in local coordinates.
void part(vec3 o,vec3 inv,vec3 center,vec3 halfSize,vec3 albedo,inout float d,inout vec3 col){
 vec3 a=(center-halfSize-o)*inv,b=(center+halfSize-o)*inv;
 vec3 near=min(a,b),far=max(a,b);
 float t=max(near.x,max(near.y,near.z));
 if(t>.01&&t<d&&t<min(far.x,min(far.y,far.z))){
  d=t;col=albedo*(near.y==t?1.:near.x==t?.57:.82);
 }
}
void figures(vec3 rd,inout float d,inout vec3 col){
 for(int i=0;i<24;i++){
  if(i>=entityCount)break;
  int k=int(entity[i].w);
  vec3 diff=entity[i].xyz-eye+Y*.7;
  float t=dot(diff,rd);
  if(t<-.6||t>d+1.5||length(diff-rd*t)>1.6)continue;
  float angle=motion[i].x;
  mat2 rot=mat2(cos(angle),sin(angle),-sin(angle),cos(angle));
  vec3 o=eye-entity[i].xyz,v=rd;o.xz=rot*o.xz;v.xz=rot*v.xz;
  vec3 inv=1./(v+.000001),c=vec3(0),ink=vec3(.024,.012,.035),cream=vec3(.93,.79,.59);
  float old=d,w=sin(time*7.+float(i))*.055;
  if(k==0){
   vec3 rust=vec3(.98,.25,.037);
   part(o,inv,vec3(0,.43,0),vec3(.27,.23,.46),rust,d,c);
   part(o,inv,vec3(0,.63,.42),vec3(.33,.28,.27),rust,d,c);
   part(o,inv,vec3(0,.49,.7),vec3(.26,.11,.08),cream,d,c);
   part(o,inv,vec3(0,.54,.8),vec3(.07,.05,.055),ink,d,c);
   part(o,inv,vec3(w,.55,-.65),vec3(.13,.14,.31),rust,d,c);
   part(o,inv,vec3(w,.55,-.95),vec3(.135,.145,.13),cream,d,c);
   for(int j=-1;j<=1;j+=2){
    float s=float(j);
    part(o,inv,vec3(s*.2,.95,.43),vec3(.08,.15,.07),ink,d,c);
    part(o,inv,vec3(s*.16,.66,.7),vec3(.037,.054,.025),ink,d,c);
    for(int l=-1;l<=1;l+=2)part(o,inv,vec3(s*.18,.14,float(l)*.29),vec3(.07,.145,.07),ink,d,c);
   }
  }else if(k==1){
   part(o,inv,vec3(0,.4,0),vec3(.41,.28,.44),vec3(.33,.12,.39),d,c);
   part(o,inv,vec3(0,.34,.45),vec3(.28,.19,.19),ink,d,c);
   for(int j=-1;j<=1;j+=2){
    part(o,inv,vec3(float(j)*.14,.38,.65),vec3(.064,.055,.032),vec3(2.,.69,.04),d,c);
    for(int l=0;l<4;l++)part(o,inv,vec3(float(j)*.48,.2+w,float(l)*.205-.32),vec3(.22,.18,.046),ink,d,c);
   }
  }else if(k==2){
   part(o,inv,vec3(0,.94,0),vec3(.31,.41,.21),vec3(.05,.19,.18),d,c);
   part(o,inv,vec3(0,1.55,0),vec3(.28,.26,.25),cream,d,c);
   for(int j=-1;j<=1;j+=2){
    float s=float(j);
    part(o,inv,vec3(s*.13,1.55,.25),vec3(.061,.078,.03),ink,d,c);
    part(o,inv,vec3(s*.22,1.87,0),vec3(.054,.21,.045),vec3(.41,.22,.09),d,c);
    part(o,inv,vec3(s*.15,.3,s*w),vec3(.073,.31,.09),cream,d,c);
    part(o,inv,vec3(s*.36,1.12,.15),vec3(.065,.08,.28),cream,d,c);
   }
  }else part(o,inv,vec3(0),vec3(.04,.04,.29),vec3(1.,.55,.18),d,c);
  if(old>d)col=mix(c*(skyLight+sunLamp*.56),vec3(1.,.1,.05),motion[i].y);
 }
}
void main(){
 float phase=(clockHour-6.)*.2617994;
 day=smoothstep(-.21,.22,sin(phase));
 sun=normalize(vec3(.87*cos(phase)+.006,max(.10,abs(sin(phase))),-.86));
 skyLight=mix(vec3(.087,.124,.23),vec3(.44,.57,.8),day);
 sunLamp=mix(vec3(.085,.11,.2),vec3(1.48,1.21,.89),day);
 vec2 q=2.*uv-1.;
 vec3 rd=normalize(forwardDir+.63*(q.x*aspect*rightDir+q.y*upDir));
 bool wet=cell(ivec3(floor(eye)))==11;
 Hit h=trace(eye,rd,quality==0?79:quality==1?116:174,wet);
 float d=h.d;
 vec3 col=h.b==11?water(h,rd):surface(h,eye,rd,false);
 figures(rd,d,col);
 vec3 mist=mix(vec3(.016,.022,.037),mix(vec3(.028,.046,.088),vec3(.65,.79,1.),day),smoothstep(16.,25.,eye.y));
 if(d<99.)col=mix(col,mist,1.-exp(-.00026*d*d));
 if(wet)col=mix(col,vec3(.006,.16,.24),1.-exp(-.29*d));
 col*=1.-.105*dot(q,q);
 col=clamp((col*(2.51*col+.03))/(col*(2.43*col+.59)+.14),0.,1.);
 color=vec4(pow(col,vec3(.45455)),1);
}
