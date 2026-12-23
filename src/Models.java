import java.nio.*;
import org.lwjgl.BufferUtils;
import static org.lwjgl.opengl.GL33C.*;
import static java.lang.Math.*;

/** A batch of oriented boxes, with one affine transform per part. */
final class Models {
    final int program,vao=glGenVertexArrays(),buffer=glGenBuffers(),empty=glGenVertexArrays();
    final FloatBuffer data=BufferUtils.createFloatBuffer(16*4096);
    double x,y,z,c,s,tilt,flash;
    final java.util.HashMap<String,Integer> uniforms=new java.util.HashMap<>();
    int u(String name){return uniforms.computeIfAbsent(name,k->glGetUniformLocation(program,k));}
    Models()throws Exception{
        try(var a=World.asset("model.vert");var b=World.asset("model.frag")){
            program=Renderer.program(new String(a.readAllBytes()),new String(b.readAllBytes()));
        }
        glUseProgram(program);glUniform1i(u("materials"),2);glUniform1i(u("tiles"),1);glUniform1i(u("grid"),0);
        glBindVertexArray(vao);glBindBuffer(GL_ARRAY_BUFFER,buffer);
        for(int i=0;i<5;i++){
            glEnableVertexAttribArray(i);
            glVertexAttribPointer(i,i==4?4:3,GL_FLOAT,false,64,i*12L);
            glVertexAttribDivisor(i,1);
        }
        glBindVertexArray(empty);
    }
    void flush(int pass){
        if(data.position()==0)return;
        glUseProgram(program);glUniform1i(u("pass"),pass);
        glBindVertexArray(vao);glBindBuffer(GL_ARRAY_BUFFER,buffer);
        int count=data.position()/16;
        glBufferData(GL_ARRAY_BUFFER,data.flip(),GL_STREAM_DRAW);
        glDrawArraysInstanced(GL_TRIANGLES,0,36,count);
        data.clear();glBindVertexArray(empty);
    }
    void at(double x,double y,double z,double angle){
        this.x=x;this.y=y;this.z=z;c=cos(angle);s=sin(angle);tilt=flash=0;
    }
    void vec(double a,double b,double d){data.put((float)a).put((float)b).put((float)d);}
    void box(double a,double b,double d,double w,double h,double l,int rgb){part(a,b,d,w,h,l,rgb,0,0);}
    void part(double a,double b,double d,double w,double h,double l,int rgb,int tile,double pitch){
        if(data.remaining()<16)flush(0);
        double t=sin(tilt),r=cos(tilt),v=d*r+b*t;
        vec(x+a*c+v*s,y+b*r-d*t,z-a*s+v*c);
        t=sin(tilt+pitch);r=cos(tilt+pitch);
        vec(c*w,0,-s*w);vec(s*t*h,r*h,c*t*h);vec(s*r*l,-t*l,c*r*l);
        vec((rgb>>16&255)/255.+flash,(rgb>>8&255)/255.-flash*.45,(rgb&255)/255.-flash*.45);
        data.put(tile);
    }
    void vehicle(Ride ride,double time){
        int dark=0x57372a,oak=0xb76a33,light=0xe2a85c,brass=0xffc964,paint=0x25978b;
        if(ride.id==World.CART){
            for(int i=-2;i<=2;i++)box(i*.232,.39,0,.112,.064,.85,i%2==0?oak:light);
            for(int j=-1;j<=1;j+=2){
                box(0,.295,j*.54,.746,.066,.062,dark);
                for(int k=-1;k<=1;k+=2){
                    box(k*.545,.65,j*.795,.05,.28,.052,dark);
                    box(k*.549,.79,j*.858,.026,.026,.018,brass);
                    // Twelve rim segments and six spokes turn by distance travelled.
                    for(int i=0;i<12;i++){
                        double angle=i*PI/6-ride.travel/.3;
                        part(k*.677,.303+.257*cos(angle),j*.54+.257*sin(angle),.083,.049,.074,
                            i%2==0?dark:0x754027,0,angle);
                        if(i<3)part(k*.677,.303,j*.54,.05,.242,.034,light,0,angle);
                    }
                    box(k*.679,.303,j*.54,.099,.085,.085,paint);
                    box(k*.78,.303,j*.54,.027,.046,.046,brass);
                }
                for(int i=0;i<3;i++){
                    box(j*.553,.536+i*.135,0,.036,.062,.78,i==1?oak:light);
                    box(0,.536+i*.135,j*.81,.5,.062,.033,i==1?paint:oak);
                }
                box(j*.55,.935,0,.065,.039,.86,light);
            }
            box(0,.746,.858,.091,.112,.025,dark);
            box(0,.746,.89,.053,.067,.015,brass);
            box(0,1.02,.54,.041,.525,.04,dark);
            box(0,1.528,.54,.43,.042,.043,paint);
        }else{
            for(int i=-3;i<=3;i++){
                double l=1.19-.034*abs(i);
                box(i*.24,.018,0,.113,.121,l,i%2==0?oak:dark);
                for(int j=-1;j<=1;j+=2){
                    box(i*.24,.018,j*l,.094,.094,.01,light);
                    box(i*.24,.018,j*(l+.012),.05,.053,.01,oak);
                    box(i*.24,.018,j*.838,.123,.129,.061,0xe6b570);
                }
            }
            for(int i=-3;i<=3;i++)box(0,.18,i*.22,.765,.045,.105,i%2==0?light:oak);
            // A small offset pennant leaves a clear line of sight over the deck.
            box(.63,1.1,.695,.04,1,.04,dark);
            box(.63,2.1,.695,.069,.065,.068,brass);
            for(int i=0;i<9;i++){
                box(.63+.034*(9-i),2.02-.072*i,.7+.049*sin(time*3+i*.54),
                    .034*(9-i),.038,.021,i==2||i==3?0xffedbd:paint);
            }
            for(int j=-1;j<=1;j+=2){
                double swing=.57*sin(ride.travel*1.7);
                part(j*.9,.535,0,.037,.74,.037,light,0,swing);
                part(j*.9,.535-.65*cos(swing),-.65*sin(swing),.068,.217,.149,paint,0,swing);
                box(j*.84,.225,0,.117,.076,.058,dark);
            }
        }
    }
    void item(int id,double a,double b,double d,double size){
        if(id==0)return;
        if(id>=Vault.STAR&&id<=Vault.TONIC){
            int ice=0x85efff,fire=0xff6a32,gold=0xffcb59,iron=0x324264;
            if(id==Vault.TONIC){
                box(a,b,d,.53*size,.56*size,.52*size,0xff5244);
                box(a,b+.65*size,d,.26*size,.21*size,.26*size,gold);
                box(a,b+.86*size,d,.19*size,.09*size,.19*size,0x82422a);
            }else if(id<=Vault.CRYSTAL){
                for(int i=-1;i<=1;i++)part(a+i*.48*size,b,d,.23*size,(i==0?.87:.51)*size,
                    .33*size,id==Vault.STAR?ice:fire,-1,i*.31);
            }else if(id==Vault.ARBALEST){
                box(a,b,d,.21*size,.2*size,1.74*size,iron);
                for(int j=-1;j<=1;j+=2)for(int i=0;i<6;i++){
                    box(a+j*(.2+i*.23)*size,b,d+(.96-.03*i*i)*size,.16*size,.11*size,.135*size,i==5?ice:gold);
                    box(a+j*(.12+i*.23)*size,b,d+(-.68+.18*i)*size,.13*size,.033*size,.09*size,ice);
                }
                part(a,b+.22*size,d+.67*size,.07*size,.075*size,1.43*size,ice,-1,0);
            }else{
                box(a,b,d,.14*size,1.07*size,.14*size,iron);
                box(a,b-.84*size,d,.18*size,.11*size,.17*size,gold);
                if(id==Vault.SABER){
                    box(a,b+.56*size,d,.65*size,.108*size,.174*size,gold);
                    box(a,b+1.74*size,d,.22*size,1.13*size,.114*size,fire);
                    part(a,b+1.91*size,d,.099*size,1.18*size,.12*size,0xffef83,-1,0);
                }else{
                    box(a,b+1.06*size,d,1.11*size,.23*size,.21*size,ice);
                    for(int j=-1;j<=1;j+=2)box(a+j*1.07*size,b+.83*size,d,.156*size,.28*size,.18*size,iron);
                }
            }
            return;
        }
        if(id==World.CART||id==World.RAFT){
            boolean cart=id==World.CART;
            for(int j=-2;j<=2;j++)box(a+j*.36*size,b,d,.17*size,.2*size,size,j%2==0?0xcc8144:0x864822);
            for(int j=-1;j<=1;j+=2){
                box(a,b+.24*size,d+j*.7*size,.9*size,.077*size,.12*size,0xffc96d);
                if(cart){
                    box(a+j*.76*size,b+.36*size,d,.12*size,.3*size,size,0x42897c);
                    for(int k=-1;k<=1;k+=2)box(a+j*.93*size,b-.19*size,d+k*.67*size,
                        .16*size,.31*size,.31*size,0x57372a);
                }
            }
            return;
        }
        if(id==World.ROCK){
            box(a,b,d,size*.75,size*.63,size*.65,0x94a8b4);
            box(a,b+.58*size,d,size*.48,size*.19,size*.45,0xdce6dd);
            return;
        }
        if(id>=World.SLING&&id<=World.HAMMER){
            box(a,b,d,.145*size,1.17*size,.15*size,0x81492d);
            box(a,b-.6*size,d,.18*size,.31*size,.18*size,0x2f827e);
            box(a,b-.96*size,d,.19*size,.085*size,.19*size,0xe2ac58);
            if(id==World.SLING){
                for(int j=-1;j<=1;j+=2){
                    for(int i=0;i<4;i++){
                        box(a+j*size*(.14+i*.15),b+size*(.67+.16*i),d,.13*size,.14*size,.13*size,0xcc8144);
                        box(a+j*size*(.58-i*.17),b+size*(1.33-.07*i),d-size*.09*i,.12*size,.046*size,.06*size,0x51dabb);
                    }
                }
                box(a,b+size*1.1,d-size*.32,.21*size,.13*size,.12*size,0x4f403f);
            }else if(id==World.BAT){
                box(a,b+.65*size,d,.218*size,.45*size,.21*size,0xb56e37);
                box(a,b+1.55*size,d,.29*size,.77*size,.265*size,0xeca957);
                box(a,b+2.31*size,d,.22*size,.09*size,.22*size,0xffcf87);
                for(int j=0;j<2;j++)box(a,b+(1.76+j*.2)*size,d,.3*size,.05*size,.275*size,0x7f3c28);
            }else{
                box(a,b+size*1.24,d,size*.91,size*.45,size*.39,0x6f8292);
                for(int j=-1;j<=1;j+=2)box(a+j*.76*size,b+size*1.24,d,size*.205,size*.5,size*.44,0xbad0da);
                box(a,b+size*1.24,d,.18*size,size*.5,size*.42,0xf1b34e);
            }
            return;
        }
        if(World.placeable(id)&&!World.plant(id)){
            part(a,b,d,size,size,size,0xffffff,id,0);return;
        }
        if(id>=28&&id<=36||id==51||id==46||id==24){
            int metal=id==51?0xa2acb7:id<31?0xc8945e:id<34?0x869299:0xd8e1e4;
            box(a,b,d,size*.14,size*1.45,size*.14,0x784124);
            int type=(id-28)%3;
            if(id==24)part(a,b+size,d,size*.24,size*.45,size*.24,0xffd465,-1,0);
            else if(id==51){
                box(a,b+size*.26,d,size*.62,size*.12,size*.2,0xe7b854);
                box(a,b+size*1.4,d,size*.26,size*1.1,size*.13,metal);
            }else if(id!=46){
                box(a,b+size*1.28,d,size*(type==0?1.:.39),size*(type==0?.2:.57),size*.2,metal);
                if(type==0)for(int i=-1;i<=1;i+=2)box(a+i*size*.95,b+size,d,size*.17,size*.24,size*.16,metal);
                if(type==1)box(a-size*.49,b+size*1.2,d,size*.24,size*.69,size*.21,metal);
            }
        }else part(a,b,d,size,size,.025,0xffffff,id,0);
    }
    void person(Profile p,double walk,double wave,boolean ghost,int held){
        int skin=p.color(0),hair=p.color(1),shirt=p.color(2),pants=p.color(3);
        box(0,.985,0,.253,.325,.15,shirt);
        box(0,.73,0,.26,.057,.161,0x4c352d);
        box(0,.74,.17,.065,.045,.013,0xedb751);
        box(0,1.046,.153,.018,.25,.009,0x20383b);
        box(0,1.27,0,.27,.07,.175,0xe6c286);
        box(.145,1.11,.158,.067,.065,.01,0xeee5cf);
        box(0,1.54,0,.234,.222,.212,skin);
        if(p.style!=4){
            box(0,1.752,0,.25,.061,.229,hair);
            box(0,p.style==2?1.48:1.604,-.194,.249,p.style==2?.27:.114,.058,hair);
            if(p.style==1)box(.104,1.69,.2,.145,.056,.04,hair);
            if(p.style==3)box(0,1.8,-.195,.12,.11,.12,hair);
        }
        for(int j=-1;j<=1;j+=2){
            if(p.style!=4)box(.226*j,1.658,-.03,.025,.087,.176,hair);
            part(.106*j,1.54,.215,.058,.04,.009,0xfff9ed,ghost?-1:0,0);
            if(!ghost)box(.095*j,1.54,.227,.026,.039,.009,p.color(4));
            box(.11*j,1.614,.216,.061,.012,.011,hair);
            double leg=j*walk*.59,arm=held==-World.CART?-1.24:-leg+(j<0?wave:0);
            part(j*.128,.69-.29*cos(leg),-.29*sin(leg),.116,.3,.128,pants,0,leg);
            part(j*.128,.69-.59*cos(leg),.034-.59*sin(leg),.123,.099,.168,0x46332e,0,leg);
            part(j*.349,1.236-.215*cos(arm),-.215*sin(arm),.096,.24,.126,shirt,0,arm);
            part(j*.349,1.236-.49*cos(arm),-.49*sin(arm),.09,.106,.109,skin,0,arm);
            if(j<0&&held>0)item(held,-.36,1.24-.49*cos(arm),.22-.49*sin(arm),.126);
        }
        box(0,1.411,.217,.052,.012,.009,0x823f35);
        box(0,1,-.204,.205,.248,.082,0x79452b);
        box(0,1.136,-.29,.21,.073,.018,0xb37947);
        box(0,1.056,-.31,.037,.051,.012,0xf2c677);
    }
    void armor(Armor armor,double walk){
        int plate=0x7a94ae,trim=0xffbb57,edge=0xbde4ef;
        if(armor.worn[0]!=0){
            box(0,1.805,0,.282,.075,.262,plate);
            box(0,1.696,0,.285,.04,.26,edge);
            box(0,1.57,-.214,.275,.178,.069,plate);
            for(int j=-1;j<=1;j+=2)box(.25*j,1.545,0,.037,.137,.251,plate);
            part(0,1.712,.262,.048,.05,.009,armor.has(Armor.Perk.VISION)?0x35ffe7:trim,-1,0);
        }
        if(armor.worn[1]!=0){
            box(0,1.05,0,.283,.29,.187,plate);
            box(0,.81,0,.291,.038,.196,trim);
            box(0,1.14,.19,.244,.045,.022,edge);
            for(int j=-1;j<=1;j+=2){
                box(.361*j,1.241,0,.129,.118,.168,edge);
                box(.361*j,1.161,0,.133,.036,.171,trim);
            }
        }
        for(int j=-1;j<=1;j+=2){
            double leg=j*walk*.59;
            if(armor.worn[2]!=0){
                part(j*.132,.69-.25*cos(leg),-.25*sin(leg),.128,.238,.15,plate,0,leg);
                part(j*.132,.69-.35*cos(leg),-.35*sin(leg),.13,.052,.16,edge,0,leg);
            }
            if(armor.worn[3]!=0){
                part(j*.133,.69-.56*cos(leg),.034-.56*sin(leg),.132,.125,.189,0x45627a,0,leg);
                part(j*.133,.69-.47*cos(leg),-.47*sin(leg),.135,.035,.175,trim,0,leg);
            }
        }
    }
    void hand(Profile p,World w,double swing){
        double b=sin(w.stride)*w.gait;
        at(.416-.115*swing+.013*b,-.298+.098*swing+.012*b,.685+.12*swing,-.57);
        tilt=-.32+.38*swing;
        box(0,0,-.254,.088,.089,.18,p.color(2));
        box(0,0,-.102,.092,.094,.046,0x244046);
        box(0,0,-.073,.094,.095,.015,0xe4b864);
        int skin=p.color(0);
        box(0,0,.006,.08,.081,.091,skin);
        box(-.079,.04,.052,.039,.043,.067,skin);
        for(int i=0;i<4;i++)box(.006,.059-i*.038,.094,.076,.018,.037,skin);
        item(w.item(),-.055,.12,.145,.106);
    }
    void animal(World.Entity e,double time){
        at(e.x,e.y,e.z,e.heading);flash=max(0,e.flash*2);
        int k=e.kind,ink=0x28212a,cream=0xffe6c2;
        double step=sin(e.walk),wag=sin(time*3+e.x);
        if(k==World.SHOT){box(0,0,0,.098,.09,.1,0xb9c6c8);return;}
        if(k==Vault.BOSS){
            int basalt=0x44394c,slate=0x6f647b,brass=0xe9a649,magma=e.wind>0?0xffef81:0xff5424;
            box(0,1.44,0,.57,.54,.36,basalt);
            for(int i=0;i<4;i++)box(0,1.03+i*.24,.37,.53-.03*i,.094,.039,i==0?brass:slate);
            part(0,1.59,.442,.182,.173,.04,magma,-1,0);
            box(0,2.33,0,.448,.385,.36,basalt);
            box(0,2.674,0,.506,.075,.41,brass);
            for(int i=-2;i<=2;i++)box(i*.207,2.8,.32,.064,i%2==0?.21:.115,.074,brass);
            part(0,2.76,.421,.07,.13,.034,magma,-1,0);
            for(int j=-1;j<=1;j+=2){
                part(.203*j,2.38,.375,.155,.047,.029,magma,-1,0);
                box(.29*j,2.162,.369,.089,.143,.065,slate);
                box(.31*j,.607,j*.1*step,.216,.428,.227,basalt);
                box(.31*j,.192,j*.1*step+.035,.26,.176,.31,slate);
                box(.31*j,.33,j*.1*step,.26,.046,.31,brass);
                double raise=e.wind*.86;
                box(.77*j,1.99+.32*raise,0,.31,.204,.442,slate);
                box(.78*j,2.13+.32*raise,0,.329,.06,.46,brass);
                box(.81*j,1.48+raise,.13,.205,.389,.259,basalt);
                box(.81*j,1.17+raise,.3,.28,.296,.31,slate);
                part(.81*j,1.19+raise,.61,.19,.053,.025,magma,-1,0);
                for(int i=0;i<4;i++){
                    double t=time*1.83+i*1.57+j*.8;
                    part(1.2*cos(t),1.6+j*.93+.32*sin(2*t),1.2*sin(t),.034,.067,.034,magma,-1,t);
                }
            }
            return;
        }
        if(k==World.ZOMBIE){
            int moss=0x84a455,rag=0x874530;
            double lunge=e.wind*.19;
            box(0,.95,0,.282,.33,.185,rag);
            box(.09,1.07,.191,.12,.055,.012,0x463f33);
            box(0,1.54,.07+lunge,.288,.29,.246,moss);
            box(0,1.818,.07+lunge,.295,.058,.257,0x3d4732);
            box(-.095,1.344,.324+lunge,.128,.057,.018,ink);
            for(int j=-1;j<=1;j+=2){
                box(j*.125,1.561,.314+lunge,.092,.075,.025,ink);
                part(j*.122,1.551,.345+lunge,.042,.036,.015,e.wind>0?0xff4422:0xffb439,-1,0);
                box(j*.149,.346,j*step*.12,.127,.337,.152,0x424055);
                box(j*.149,.108,j*step*.12+.022,.138,.106,.185,0x3a3028);
                double h=1.1+.08*j*step+lunge;
                box(j*.367,h,.119,.104,.118,.258,rag);
                box(j*.367,h,.496+lunge,.094,.101,.235+lunge,moss);
                box(j*.367,h+.071,.716+lunge*2,.103,.046,.07,0xb2bc6e);
            }
            return;
        }
        if(k==World.GHOST){
            // A floating funeral mask in a ragged mantle. The jaw drops before a strike.
            double charge=e.wind,bob=.025*sin(4*time+e.walk);
            int cloth=0x392a49,fold=0x604264,voidColor=0x150f21;
            int ember=charge>0?0xff4826:0xffad49,bone=0xead6ae;
            box(0,.75+bob,0,.38,.30,.255,cloth);
            box(0,1.04+bob,-.015,.31,.155,.228,fold);
            box(0,1.20+bob,-.05,.185,.07,.155,cloth);
            part(0,.825+bob,.25,.293,.278,.028,voidColor,-1,0);
            part(0,.91+bob,.293,.223,.156,.034,bone,-1,0);
            part(0,.735+bob,.293,.145,.066,.034,bone,-1,0);
            part(0,.746+bob,.335,.038,.05,.01,voidColor,-1,0);
            part(0,.61+bob-.13*charge,.282,.134,.031,.035,0xbf9c81,-1,0);
            for(int j=-1;j<=1;j+=2){
                part(j*.116,.881+bob,.331,.078,.075,.016,voidColor,-1,0);
                part(j*.105,.875+bob,.355,.023+.027*charge,.035,.009,ember,-1,0);
                box(j*.36,.60+bob,0,.129,.105,.19,fold);
                part(j*(.40+.11*charge),.42+bob+.14*charge,.09,.063,.183,.076,cloth,0,-.38-charge);
                part(j*.425,.272+bob+.23*charge,.21+.13*charge,.062,.046,.056,bone,0,0);
            }
            for(int i=-2;i<=2;i++){
                double wave=sin(4*time+i*1.9),h=.23-.035*abs(i)+.043*wave;
                part(i*.139,.5-h,-.08,.072,h,.156,i%2==0?fold:cloth,0,.31+.19*wave);
            }
            part(0,.465,.215,.054,.067,.033,ember,-1,0);
            return;
        }
        if(k==3||k==4){box(0,0,0,.04,.04,.29,0xff993d);return;}
        if(k==7){
            for(int i=0;i<8;i++)box(.06*sin(time*4+i),.099+.028*cos(i+time*5),.35-.10*i,.09,.085,.059,i%2==0?0xc66363:0xf39a84);
            for(int i=-1;i<=1;i+=2)box(.06*sin(time*4)+.051*i,.13+.028*cos(time*5),.41,.016,.024,.012,ink);
            return;
        }
        if(k==1||k==8){
            int shell=k==8?0x362636:0x724078;
            box(0,.41,-.19,.32,.235,.328,shell);
            box(0,.35,.267,.254,.181,.194,ink);
            for(int i=-1;i<=1;i+=2){
                for(int n=0;n<3;n++)part(i*(.068+.073*n),.39-.016*n,.465,.027,.041,.012,k==8?0xff4233:0xffb546,-1,0);
                box(.124*i,.192,.45,.033,.086,.035,cream);
                for(int j=0;j<4;j++){
                    double dz=(j-1.5)*.281+i*step*.069,dy=sin(e.walk+j*PI)*i*.072;
                    box(.426*i,.344+dy,dz,.238,.05,.056,shell);
                    box(.646*i,.19+dy,dz,.053,.19,.057,ink);
                }
            }
            return;
        }
        if(k==2){
            box(0,.94,0,.31,.41,.21,0x204649);
            box(0,1.55,0,.28,.26,.25,cream);
            for(int i=-1;i<=1;i+=2){
                box(i*.13,1.55,.25,.061,.078,.03,ink);
                box(i*.22,1.87,0,.054,.21,.045,0x9c6b52);
                box(i*.15,.3,i*step*.11,.073,.31,.09,cream);
                box(i*.36,1.12,.15,.065,.08,.28,cream);
            }
            return;
        }
        boolean cow=k==5,fox=k==0;
        double h=cow?.87:fox?.447:.542,w=cow?.395:fox?.26:.345,l=cow?.62:.455;
        int coat=cow?0xf1e4cb:fox?0xe96722:0xf59a94;
        box(0,h,0,w,h*.47,l,coat);
        box(0,h+.18,l,.316,.27,.26,cow?0x503834:coat);
        box(0,h+.069,l+.276,.197,.105,.073,fox?cream:0xe4817c);
        if(fox){
            box(0,h+.12,l+.35,.054,.046,.029,ink);
            box(wag*.1,h+.13,-.67,.125,.14,.32,coat);
            box(wag*.1,h+.13,-.965,.132,.143,.117,cream);
        }else box(wag*.05,h+.06,-l-.054,.042,cow?.3:.089,.062,cow?ink:0xd97785);
        if(cow){
            box(.14,h+.315,-.21,.263,.102,.27,ink);
            box(-.262,h-.03,.14,.14,.26,.21,ink);
            box(.31,h,-.31,.094,.273,.22,ink);
            box(0,h+.266,l+.262,.072,.182,.012,cream);
        }
        for(int i=-1;i<=1;i+=2){
            box(.19*i,h+.24,l+.264,.044,.058,.014,ink);
            box(.18*i,h+.262,l+.28,.015,.017,.004,0xffffff);
            box(i*.26,h+.474,l,.077,fox?.137:.068,.085,cow||fox?ink:0xdd7378);
            if(cow)box(i*.189,h+.52,l-.081,.047,.127,.048,cream);
            if(!fox)box(i*.088,h+.071,l+.354,.034,.037,.012,0x743f41);
            for(int j=-1;j<=1;j+=2){
                double zz=l*.62*j+step*i*j*.106;
                box(i*w*.64,h*.292,zz,w*.255,h*.3,w*.255,fox?ink:coat);
                box(i*w*.64,.064,zz,w*.26,.066,w*.26,ink);
            }
        }
    }
}
