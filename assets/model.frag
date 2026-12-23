#version 330 core
in vec3 albedo,normal,local,position;
in vec2 tex;
flat in int tile;
uniform sampler2D tiles;
uniform sampler3D grid;
uniform sampler2DArray materials;
uniform vec4 lights[12];
uniform int lightCount;
uniform int pass,pad;
uniform float viewRange;
int cellAt(vec3 p){
 ivec3 b=ivec3(floor(p.xzy))+ivec3(pad,pad,0);
 if(any(lessThan(b,ivec3(0)))||any(greaterThanEqual(b,textureSize(grid,0))))return 0;
 return int(texelFetch(grid,b,0).r*255.+.5);
}
uniform float clockHour;
uniform vec3 eye;
out vec4 color;
void main(){
 vec3 base=albedo;
 if(tile>0){
    vec4 t=texture(tiles,(vec2(tile%8,tile/8)+.017+tex*.966)/8.);
    if(t.a<.42)discard;
    base*=t.rgb;
    float family=tile==1?1.:tile==5||tile==7||tile==9?3.:tile==15||tile==61?4.:
                 tile==4||tile==26?5.:tile==57?7.:tile>=42&&tile<=44?9.:2.;
    float h=texture(materials,vec3(tex,family)).r;
    if(tile==1)base=mix(vec3(.19,.305,.097),vec3(.59,.702,.284),smoothstep(.24,.85,h));
    if(tile==57)base=mix(vec3(.58,.54,.48),vec3(.63,.272,.161),smoothstep(.34,.54,h));
    base*=.67+.61*h;
 }
 float phase=(clockHour-6.)*.2617994;
 float day=pass==2?1.:smoothstep(-.21,.22,sin(phase));
 vec3 sun=pass==0?normalize(vec3(.87*cos(phase),abs(sin(phase)),-.86)):normalize(vec3(-.5,.8,pass==2?.6:-.6));
 float shade=1.;
 if(pass==0){
    for(int j=1;j<=12;j++){
        vec3 p=position+sun*(float(j)*.46);
        int b=cellAt(p);
        if(b>0&&(b<64||b>=80)&&b!=11&&b!=58&&(b<18||b>25)){shade=.28;break;}
    }
 }
 vec3 q=abs(local);
 float edge=smoothstep(1.89,2.,max(q.x+q.y,max(q.y+q.z,q.x+q.z)));
 float grain=fract(sin(dot(floor(local*9.),vec3(14.12,45.3,5.1)))*124.6);
 vec3 ambient=mix(vec3(.23,.29,.45),vec3(.75,.81,.94),day);
 vec3 light=ambient*(.75+.22*normal.y)+vec3(1.,.85,.64)*max(0.,dot(normal,sun))*shade*(.19+.65*day);
 if(pass!=2){
    for(int i=0;i<lightCount;i++){
       vec3 v=lights[i].xyz-(pass==1?eye:position);
       float d=dot(v,v);
       light+=mix(vec3(1.,.49,.17),vec3(.08,.85,1.),lights[i].w)*1.8*max(0.,1.-.02*d)/(1.+d);
    }
 }
 vec3 c=base*(light+.07*edge+.045*grain);

 if(tile<0)c=base;
 if(pass==0){
    float r=length(position.xz-eye.xz)/viewRange;
    if(r>=1.)discard;
    c=mix(c,mix(vec3(.055,.09,.17),vec3(.78,.86,.97),day),max(.13*r*r,smoothstep(.84,1.,r)));
 }
 if(pass!=2){
    int b=cellAt(eye);
    if(b==11||(b>=64&&b<=70&&fract(eye.y)<float(71-b)*.125)){
       float path=pass==1?.61:length(position-eye);
       c=mix(c*vec3(.58,.94,1.),vec3(.04,.42,.51)*(.24+.76*day),1.-exp(-path*.23));
    }
 }
 color=vec4(c,1);
}
