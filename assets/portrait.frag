#version 330 core
in vec3 local,position,N;
in float tint;
flat in int material;
uniform vec3 eye;
uniform sampler2D portrait;
uniform bool hasPhoto;
uniform float clockHour,viewRange;
uniform vec4 lights[12];
uniform int lightCount;
out vec4 color;
float grain(vec3 p){
    vec3 v=fract(p*.1031);
    v+=dot(v,v.yzx+33.33);
    return fract((v.x+v.y)*v.z);
}
void main(){
    if(material==9&&hasPhoto)discard;
    vec3 n=normalize(N),v=normalize(eye-position);
    float r=length(position-eye)/viewRange;
    if(r>=1.)discard;
    float phase=(clockHour-6.)*.2617994;
    float day=smoothstep(-.21,.22,sin(phase));
    vec3 sun=normalize(vec3(.87*cos(phase),abs(sin(phase)),-.86));
    vec3 skin=vec3(.71,.506,.447);
    vec3 base=skin;
    float sheen=.024,gloss=22.;
    float u=abs(local.x);
    if(material==1){
        vec2 px=vec2(438.+local.x*1930.,400.-(local.y-1.693)*1905.+local.x*56.);
        vec3 albedo=texture(portrait,px/vec2(767.,1024.)).rgb;
        float blend=smoothstep(.025,.069,local.z)*(1.-smoothstep(.06,.075,u));
        blend*=smoothstep(1.554,1.573,local.y)*(1.-smoothstep(1.772,1.792,local.y));
        float balance=.77+.47*smoothstep(-.053,.015,local.x);
        albedo=albedo*vec3(1.032,.962,.881)*balance+vec3(.015,.007,.003);
        blend*=1.-smoothstep(.058,.073,u+.49*max(0.,1.652-local.y));
        albedo=mix(albedo,skin,.13+.22*smoothstep(.043,.073,u));
        if(hasPhoto){
            base=mix(skin,albedo,blend);
            // Continue the outer curves where the reference fades into the temples.
            float y=(local.y-1.692+.001*sign(local.x))/.023;
            float lens=pow(abs((u-.036)/.031),2.6)+pow(abs(y),2.6);
            float rim=(1.-smoothstep(.045,.22,abs(lens-1.)))*smoothstep(.049,.061,u)*step(.023,local.z);
            base=mix(base,vec3(.066,.052,.067),rim);
        }
        else if(local.z>.072&&length(vec2((u-.033)*.48,local.y-1.693))<.005)base=vec3(.12,.09,.075);
        sheen=.016;
    }else if(material==2){
        base=vec3(.205,.159,.135);sheen=.11;gloss=38.;
    }else if(material==3||material==9){
        base=vec3(.039,.035,.047);sheen=.54;gloss=128.;
    }else if(material==4){
        base=vec3(.143,.292,.46);
        if(local.y>1.488-.023*smoothstep(0.,.09,local.z)+1.9*u*u)base=vec3(.05,.081,.137);
        if(u>.117+(1.48-local.y)*.68&&local.y>1.29)base=vec3(.075,.11,.194);
    }else if(material==5)base=vec3(.065,.098,.176);
    else if(material==6)base=vec3(.155,.191,.243)*(.89+.21*smoothstep(.01,.08,local.z));
    else if(material==7)base=vec3(.099,.117,.146);
    else if(material==8)base=vec3(.68,.662,.609);
    float detail=1.-smoothstep(.75,3.,length(eye-position));
    float noise=grain(floor(local*840.))-.5;
    base*=tint*(1.+noise*detail*(material>=4?.21:.055));
    vec3 key=vec3(1.,.87,.72)*(.2+.64*day);
    vec3 fill=mix(vec3(.24,.30,.49),vec3(.84,.884,.99),day);
    vec3 light=fill*(.83+.13*n.y)+key*max(0.,dot(n,sun));
    for(int i=0;i<lightCount;i++){
        vec3 dir=lights[i].xyz-position;
        light+=vec3(1.,.68,.31)*max(.12,dot(n,normalize(dir)))*2.4/(1.+dot(dir,dir));
    }
    float edge=pow(1.-clamp(dot(n,v),0.,1.),3.);
    float shine=pow(max(0.,dot(n,normalize(v+sun))),gloss);
    if(material<=1)light=mix(light,fill*1.07,.52);
    vec3 c=base*light+key*sheen*shine+fill*edge*(material==2?.108:.044);
    if(material==0&&local.y>1.45)c*=.89-.24*smoothstep(1.51,1.604,local.y);
    if(material==4||material==5){
        float seam=smoothstep(.9,1.,cos(local.y*310.));
        c*=.96+.027*seam-.20*smoothstep(1.37,1.49,local.y)*(1.-smoothstep(.05,.146,u));
        c*=1.-.17*exp(-abs(u-.201)*40.)*smoothstep(1.11,1.27,local.y);
    }
    if(material==6)c*=.74+.26*smoothstep(.016,.09,u)*smoothstep(.29,.45,1.22-local.y);
    c*=mix(.59,1.,smoothstep(.01,.17,local.y));
    color=vec4(mix(c,mix(vec3(.055,.09,.17),vec3(.78,.86,.97),day),max(.13*r*r,smoothstep(.84,1.,r))),1.);
}
