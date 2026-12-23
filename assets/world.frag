#version 330 core
out vec4 color;
uniform sampler3D grid;
uniform sampler2DArray materials;
uniform sampler2D tiles;
uniform vec3 eye,forwardDir,rightDir,upDir,marked;
uniform float aspect,clockHour,time,progress;
uniform int quality,footCount,lightCount;
uniform vec4 feet[16],lights[12];
uniform vec2 shift;
uniform float lens;
uniform int ceiling;
uniform vec2 origin;
in vec2 uv;
const vec3 extent=vec3(128,68,128);
const vec3 Y=vec3(0,1,0);
float day;
vec3 sun,skyLight,sunLamp;
int rawCell(ivec3 p){
 if(any(lessThan(p,ivec3(0)))||any(greaterThanEqual(p,ivec3(extent))))return 0;
 return int(texelFetch(grid,p.xzy,0).r*255.+.5);
}
int cell(ivec3 p){int b=rawCell(p);return b>=64?11:b;}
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
  if(p.y>ceiling&&rd.y>=0.)break;
  int b=cell(p);
  if(b!=0&&!(b==11&&skipWater)){
   float exitT=min(next.x,min(next.y,next.z));
   if(b==11){
    int v=rawCell(p);
    float waterLine=float(p.y)+(v==11?1.:float(71-v)*.125);
    if(ro.y+t*rd.y<=waterLine)return Hit(t,n,p,b,vec4(0));
    float surfaceT=(waterLine-ro.y)/rd.y;
    if(surfaceT>=t&&surfaceT<=exitT)return Hit(surfaceT,Y,p,b,vec4(0));
   }else if(herb(b)){
    vec3 plane=b==25?Y:normalize(vec3(-rd.x,0,-rd.z)+vec3(.00001,0,0));
    float s=dot(vec3(p)+vec3(.5,b==25?.015:.5,.5)-ro,plane)/dot(rd,plane);
    if(s>=t&&s<=exitT){
     vec3 local=ro+rd*s-vec3(p);
     vec2 tc=b==25?local.xz:vec2(.5+dot(local-.5,cross(plane,Y)),1.-local.y);
     if(b!=24&&b!=25&&b!=39)tc.x+=.034*local.y*local.y*sin(2.1*time+float(p.x)+.47*float(p.z));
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
float shadow(vec3 start,vec3 sun){
 vec3 inv=1./sun,delta=abs(inv);
 ivec3 p=ivec3(floor(start)),s=ivec3(sign(sun));
 vec3 side=(vec3(p)+max(sign(sun),vec3(0))-start)*inv;
 for(int i=0;i<54;i++){
  if(p.y>ceiling||i>14+quality*13)break;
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
// Select a relief family per face. The atlas supplies the crafted patterns and ore masks.
vec3 surface(Hit h,vec3 ro,vec3 rd,bool indirect){
 if(h.b==0)return sky(rd);
 int b=h.b;
 vec3 p=ro+h.d*rd,n=h.n,base=h.base.rgb;
 bool plant=herb(b),leaf=b==6||b==8||b==10||b==27;
 bool trunk=b==5||b==7||b==9,plank=b==15||b==16||b==61;
 bool metal=(b==13||b==14)&&abs(base.r-base.b)>.13;
 bool grass=b==1&&(n.y>.5||(n.y==0.&&base.g>base.r));
 float depth=smoothstep(15.,26.,p.y);
 vec3 q=p+n*.006;
 float shade=indirect?1.:shadow(q,sun);
 float occlusion=indirect||plant||quality==0?1.:ao(p,n);
 float rough=metal?.21:b==58?.09:b==60||b==63?.26:b==26?.49:trunk?.78:.86;
 float grain=.5;
 if(!indirect&&quality>0){
  vec3 U=abs(n.x)>.5?vec3(0,0,1):vec3(1,0,0);
  vec3 V=abs(n.y)>.5?vec3(0,0,1):-Y;
  vec2 st=vec2(dot(p,U),dot(p,V));
  float layer=grass?1.:trunk?(abs(n.y)>.5?9.:3.):plank?4.:b==4||b==26||b==38?5.:
              leaf||plant?6.:b==57?7.:b==59||b==62?8.:b==2||b==1?0.:2.;
  float lod=max(0.,log2(max(.01,h.d)*.255/max(.22,abs(dot(n,rd)))));
  vec4 mat=textureLod(materials,vec3(st,layer),lod);
  if(quality==2&&h.d<11.&&!plant){
    vec2 parallax=vec2(dot(U,rd),dot(V,rd))*(.55-mat.r)*.024/max(.32,abs(dot(n,rd)));
    mat=textureLod(materials,vec3(st+parallax,layer),lod);
  }
  vec3 absolutePos=p+vec3(origin.x,0.,origin.y);
  vec2 worldUV=vec2(dot(absolutePos,U),dot(absolutePos,V));
  float variation=noise(worldUV*.58+vec2(h.p.y))-.5;
  if(grass)variation+=.48*(noise(worldUV*2.75)-.5);
  grain=mat.r;
  vec2 slope=mat.gb-.5;
  if(grass){
    base=mix(vec3(.19,.305,.097),vec3(.59,.702,.284),smoothstep(.24,.85,mat.r+.35*variation));
    base+=vec3(.10,.035,-.025)*variation;
  }else if(b==1||b==2)base=mix(base,vec3(.39,.256,.15),.69);
  else if(b==3||b==17||b==59||b==62)base=mix(base,vec3(dot(base,vec3(.30,.55,.15)))*vec3(.96,.96,.99),.65);
  else if(trunk&&b!=7)base=mix(base,b==5?vec3(.41,.238,.117):vec3(.29,.19,.116),.57);
  else if(leaf){
   vec3 foliage=b==6?vec3(.23,.42,.085):b==8?vec3(.34,.55,.115):b==10?vec3(.1,.304,.155):vec3(.8,.42,.079);
   float vein=noise(st*vec2(49.,27.)+vec2(.16*sin(time+absolutePos.z),mat.r));
   base=mix(foliage,base,.29)*(.61+.74*vein)+vec3(.045,.023,.01);
  }
  else if(b==57)base=mix(vec3(.58,.54,.48),vec3(.63,.272,.161),smoothstep(.34,.54,mat.r));
  else if(b==38)base=mix(base,vec3(.63,.49,.31),.77);
  base*=max(.28,1.+(grain-.52)*(trunk?1.39:leaf?1.25:grass?.81:.73)+variation*.24+(mat.a-.5)*.13);
  float strength=b==58?.02:b==4||b==26?.33:trunk||leaf?1.68:grass?1.08:1.24;
  vec3 bevel=vec3(0.);
  if(!plant&&!leaf&&quality==2&&h.d<17.){
   vec3 edge=(fract(p)-.5)*(1.-abs(n));
   bevel=sign(edge)*smoothstep(vec3(.485),vec3(.502),abs(edge));
   if(abs(bevel.x)>.001&&opaque(cell(h.p+ivec3(sign(edge.x),0,0))))bevel.x=0.;
   if(abs(bevel.y)>.001&&opaque(cell(h.p+ivec3(0,sign(edge.y),0))))bevel.y=0.;
   if(abs(bevel.z)>.001&&opaque(cell(h.p+ivec3(0,0,sign(edge.z)))))bevel.z=0.;
  }
  n=normalize(n+strength*(U*slope.x+V*slope.y)+.63*bevel);
  if(quality==2&&h.d<18.&&dot(h.n,sun)>0.){
    vec3 J=normalize(cross(sun,vec3(.35,1.,.25)))*.016;
    shade=(shade*1.5+shadow(q,sun+J)+shadow(q,sun-J))/3.5;
  }
 }
 float lambert=plant?.73:max(dot(n,sun),0.);
 vec3 ambient=skyLight*(.48+.52*max(n.y,0.))*(.32+.68*depth);
 vec3 illum=ambient+sunLamp*lambert*shade;
 if(leaf||plant)illum+=sunLamp*vec3(.55,.76,.31)*(.085+.27*pow(max(dot(rd,sun),0.),3.));
 if(!indirect){
  for(int i=0;i<12;i++){
   if(i>=lightCount)break;
   vec3 l=lights[i].xyz-p;
   float v=dot(l,l);
   float flicker=lights[i].w>.5?1.:.96+.06*sin(15.*time+float(i))+.045*sin(8.*time);
   illum+=mix(vec3(1.,.38,.085),vec3(.08,.85,1.),lights[i].w)*max(.0,1.-v*.018)*(.42+.58*max(dot(normalize(l),n),0.))*7.*flicker/(1.+v);
  }
  if(quality==2&&!plant&&h.d<20.){
   vec3 bounce=normalize(h.n+vec3(.56,.62,.39));
   Hit r=trace(q,bounce,9,true);
   if(r.b!=0)illum+=r.base.rgb*day*.23/(1.+r.d*.7);
   if(r.b!=0)occlusion*=.87+.13*smoothstep(0.,3.,r.d);
  }
 }
 vec3 tint=base*base;
 vec3 col=illum*tint*occlusion;
 if(b==37||b==14||b==24||b==55)col+=tint*max(0.,max(base.g,base.r)-.5)*(b==37?3.1:1.45);
 if(!indirect){
  vec3 halfVec=normalize(sun-rd);
  float fresnel=pow(1.-clamp(dot(n,-rd),0.,1.),5.);
  float spec=pow(max(dot(halfVec,n),0.),mix(210.,8.,rough))*shade;
  col+=spec*sunLamp*(metal?1.1:mix(.36,.013,rough))*(.54+grain);
  if(rough<.4)col+=skyLight*(.03+fresnel*.28);
  if(all(equal(h.p,ivec3(marked)))&&!plant){
   vec3 f=abs(fract(p)-.5)*(1.-abs(h.n));
   if(max(max(f.x,f.y),f.z)>.487)col=mix(col,vec3(1.,.94,.64),.66);
   if(progress>0.&&hash(floor((p.xy+p.zy+p.xz)*17.))<progress*.65)col*=.26;
  }
 }
 return col;
}
vec3 water(Hit h,vec3 rd){
 vec3 p=eye+h.d*rd;
 vec2 x=p.xz+origin;
 float a=time*.82;
 vec2 ripple=vec2(sin(x.x*5.+a)+sin(x.y*4.-a*2.),cos(x.y*6.+a)+sin((x.x+x.y)*9.+a));
 if(quality>0){
  vec2 d1=textureLod(materials,vec3(x*.27+vec2(.04,.014)*a,0.),1.3).gb-.5;
  vec2 d2=textureLod(materials,vec3(x.yx*.62-vec2(.025,.05)*a,2.),1.65).gb-.5;
  ripple=ripple*.49+7.2*d1+3.8*d2;
 }
 vec3 n=normalize(h.n+vec3(ripple.x,0,ripple.y)*.046);
 vec3 refl=reflect(rd,n);
 vec3 mirrored=sky(refl);
 if(quality>0){
  Hit r=trace(p+.018*h.n,refl,quality==2?62:36,true);
  if(r.b!=0)mirrored=surface(r,p+.018*h.n,refl,true);
 }
 vec3 blue=vec3(.007,.127,.162)*(.07+day);
 float foam=0.;
 if(quality>0){
  vec3 refDir=refract(rd,n,.75),inside=p-.014*h.n;
  Hit r=trace(inside,refDir,18,true);
  if(r.b!=0){
   vec2 floorUV=(inside+r.d*refDir).xz+origin;
   float caustic=abs(noise(floorUV*3.+ripple*.095+a*.34)-.5);
   vec3 bed=surface(r,inside,refDir,true)*vec3(.47,.92,.88)*(1.+1.8*exp(-34.*caustic));
   blue=mix(blue,bed,exp(-r.d*.65));
   foam=(1.-smoothstep(.02,.31,r.d))*noise(x*13.+a);
  }
 }
 float fresnel=.055+.945*pow(1.-clamp(dot(-rd,n),0.,1.),3.);
 return mix(blue,mirrored,fresnel)+sunLamp*(foam*.58+pow(max(dot(refl,sun),0.),740.)*1.27);
}
void main(){
 float phase=(clockHour-6.)*.2617994;
 day=smoothstep(-.21,.22,sin(phase));
 sun=normalize(vec3(.87*cos(phase)+.006,max(.10,abs(sin(phase))),-.86));
 skyLight=mix(vec3(.087,.124,.23),vec3(.32,.435,.645),day);
 sunLamp=mix(vec3(.085,.11,.2),vec3(1.72,1.42,1.04),day);
 sunLamp*=mix(vec3(1.32,.54,.26),vec3(1.),smoothstep(.06,.54,sun.y));
 vec2 q=2.*uv-1.;
 vec3 rd=normalize(forwardDir+(q.x*aspect*lens+shift.x)*rightDir+(q.y*lens+shift.y)*upDir);
 int current=rawCell(ivec3(floor(eye)));
 bool wet=current==11||(current>=64&&fract(eye.y)<float(71-current)*.125);
 Hit h=trace(eye,rd,quality==0?79:quality==1?116:174,wet);
 float d=h.d;
 vec3 col=h.b==11?water(h,rd):surface(h,eye,rd,false);
 gl_FragDepth=clamp(1.-.025/max(.025,d*dot(rd,forwardDir)),0.,1.);
 if(h.n.y>.9&&d<32.&&h.b!=0){
  vec3 pos=eye+d*rd;
  for(int i=0;i<footCount;i++){
   vec3 q=pos-feet[i].xyz;
   if(q.y>0.06||q.y< -1.5)continue;
   float radius=.29+.34*feet[i].w;
   vec2 offset=q.xz+sun.xz*feet[i].w*.24;
   col*=1.-.75*(1.-smoothstep(.0,radius,length(offset)))*exp(q.y*2.);
  }
 }
 vec3 mist=mix(vec3(.016,.022,.037),mix(vec3(.028,.046,.088),vec3(.65,.79,1.),day),smoothstep(16.,25.,eye.y));
 // The eye is always at least 43 blocks from the edge of the resident grid.
 // Fade by horizontal distance, so a high camera can still see the ground below.
 float range=d*length(rd.xz);
 if(d<99.)col=mix(col,mist,max(1.-exp(-.000125*d*d),smoothstep(24.,43.,range)));
 else col=mix(mist,col,smoothstep(-.02,.18,rd.y)*smoothstep(15.,26.,eye.y));
 if(quality==2&&day>.15&&!wet&&eye.y>19.){
  // March short sections of the view ray to catch sunbeams through tree cover.
  float lengthM=min(d,16.),light=0.;
  float jitter=hash(gl_FragCoord.xy);
  for(int i=0;i<4;i++){
   vec3 v=eye+rd*((float(i)+jitter)*lengthM/4.);
   float lit=1.;
   for(int j=1;j<=7;j++){
    if(opaque(cell(ivec3(floor(v+sun*float(j)*.86))))){lit=0.;break;}
   }
   light+=lit;
  }
  col+=sunLamp*(light*lengthM/64.)*(.013+.11*pow(max(dot(rd,sun),0.),7.));
 }
 if(wet){
  float caustic=abs(noise((eye+d*rd).xz*3.+time*.25)-.5);
  col=mix(col*vec3(.46,.9,.98)*(1.+exp(-32.*caustic)),vec3(.006,.13,.19)*(.12+.88*day),1.-exp(-.25*d));
 }
 col*=1.-.105*dot(q,q);
 col=clamp((col*(2.51*col+.03))/(col*(2.43*col+.59)+.14),0.,1.);
 color=vec4(pow(col,vec3(.45455)),1);
}
