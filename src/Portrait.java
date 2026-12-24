import java.util.*;
import javax.imageio.ImageIO;
import static java.lang.Math.*;
import static org.lwjgl.opengl.GL33C.*;

/** Indexed surfaces in metres, built once. The face uses a calibrated frontal projection. */
final class Portrait {
    static final int SKIN=0, FACE=1, HAIR=2, FRAME=3, SHIRT=4, NAVY=5, DENIM=6, SHOE=7, SOLE=8, RIM=9;
    static final int BODY=0, HEAD=1;
    final int program,vao=glGenVertexArrays(),count;
    final Map<String,Integer> uniforms=new HashMap<>();
    int u(String name){return uniforms.computeIfAbsent(name,k->glGetUniformLocation(program,k));}
    Portrait(int empty)throws Exception{
        try(var a=World.asset("portrait.vert");var b=World.asset("portrait.frag")){
            program=Renderer.program(new String(a.readAllBytes()),new String(b.readAllBytes()));
        }
        glUseProgram(program);
        glUniform1i(u("portrait"),4);
        glActiveTexture(GL_TEXTURE4);
        Renderer.texture(GL_TEXTURE_2D,GL_LINEAR);
        if(World.class.getResource("/travylew.png")!=null){
            try(var file=World.asset("travylew.png")){Renderer.upload(ImageIO.read(file));}
            glUniform1i(u("hasPhoto"),1);
        }else Renderer.upload(new java.awt.image.BufferedImage(1,1,2));
        glGenerateMipmap(GL_TEXTURE_2D);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR_MIPMAP_LINEAR);
        glActiveTexture(GL_TEXTURE0);
        glBindVertexArray(vao);
        Mesh mesh=new Mesh();
        mesh.build();
        count=mesh.indices;
        glBindBuffer(GL_ARRAY_BUFFER,glGenBuffers());
        glBufferData(GL_ARRAY_BUFFER,Arrays.copyOf(mesh.v,mesh.n*9),GL_STATIC_DRAW);
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER,glGenBuffers());
        glBufferData(GL_ELEMENT_ARRAY_BUFFER,Arrays.copyOf(mesh.idx,count),GL_STATIC_DRAW);
        for(int i=0;i<3;i++){
            glEnableVertexAttribArray(i);
            glVertexAttribPointer(i,3,GL_FLOAT,false,36,12L*i);
        }
        glBindVertexArray(empty);
    }
    void draw(World w,double time,int empty){
        Travylew t=w.travylew;
        if(!t.present)return;
        glUseProgram(program);
        glUniform4f(u("origin"),(float)t.x(w),(float)t.y,(float)t.z(w),(float)t.yaw);
        glUniform4f(u("motion"),(float)time,(float)t.stride,(float)t.gait,(float)t.mouth());
        glBindVertexArray(vao);
        glDrawElements(GL_TRIANGLES,count,GL_UNSIGNED_INT,0L);
        glBindVertexArray(empty);
    }

    record P(double x,double y,double z){
        P plus(P b){return new P(x+b.x,y+b.y,z+b.z);}
        P mul(double s){return new P(x*s,y*s,z*s);}
        P cross(P b){return new P(y*b.z-z*b.y,z*b.x-x*b.z,x*b.y-y*b.x);}
        P unit(){return mul(1/max(.0000001,sqrt(x*x+y*y+z*z)));}
    }
    interface Surface{P point(double angle,double t);}
    interface Path{P at(double t);}
    static double bump(double a,double b){return exp(-a*a-b*b);}
    static final class Mesh{
        int n,indices;
        float[] v=new float[9*131072];
        int[] idx=new int[6*131072];
        double tone=1;
        void triangle(int a,int b,int c){
            idx[indices++]=a;idx[indices++]=b;idx[indices++]=c;
            a*=9;b*=9;c*=9;
            float x=v[b]-v[a],y=v[b+1]-v[a+1],z=v[b+2]-v[a+2];
            float i=v[c]-v[a],j=v[c+1]-v[a+1],k=v[c+2]-v[a+2];
            for(int h=0;h<3;h++){
                int o=h==0?a:h==1?b:c;
                v[o+3]+=y*k-z*j;v[o+4]+=z*i-x*k;v[o+5]+=x*j-y*i;
            }
        }
        void surface(int mat,int bone,int sides,int rows,Surface surface){
            int base=n;
            if((n+sides*(rows+1))*9>v.length)v=Arrays.copyOf(v,v.length*2);
            if(indices+6*sides*rows>idx.length)idx=Arrays.copyOf(idx,idx.length*2);
            for(int j=0;j<=rows;j++)for(int i=0;i<sides;i++){
                P p=surface.point(2*PI*i/sides,(double)j/rows);
                int k=n++*9;
                v[k]=(float)p.x;v[k+1]=(float)p.y;v[k+2]=(float)p.z;
                v[k+6]=mat;v[k+7]=bone;v[k+8]=(float)tone;
                if(j==0)continue;
                int a=base+(j-1)*sides+i,b=base+(j-1)*sides+(i+1)%sides;
                triangle(a,b,a+sides);triangle(b,b+sides,a+sides);
            }
            for(int i=base*9;i<n*9;i+=9){
                P normal=new P(v[i+3],v[i+4],v[i+5]).unit();
                v[i+3]=(float)normal.x;v[i+4]=(float)normal.y;v[i+5]=(float)normal.z;
            }
        }
        void oval(int mat,int bone,double x,double y,double z,double a,double b,double c){
            surface(mat,bone,28,17,(q,t)->{
                double h=(t-.5)*3.14;
                return new P(x+a*sin(q)*cos(h),y+b*sin(h),z+c*cos(q)*cos(h));
            });
        }
        // Cubic interpolation through rings [height, horizontal radius, depth radius, centre x, centre z].
        static double sample(double[] r,int i,int k,double t){
            double a=r[max(0,i-1)*5+k],b=r[i*5+k],c=r[i*5+k+5],d=r[min(r.length/5-1,i+2)*5+k];
            return b+.5*t*(c-a+t*(2*a-5*b+4*c-d+t*(3*(b-c)+d-a)));
        }
        void rings(int mat,int bone,double... r){
            int m=r.length/5-1;
            surface(mat,bone,mat==FACE?144:52,mat==FACE?110:m*5,(a,t)->{
                int i=min(m-1,(int)(m*t));double f=t*m-i;
                double y=sample(r,i,0,f),rx=sample(r,i,1,f),rz=sample(r,i,2,f);
                double x=rx*sin(a)+sample(r,i,3,f),z=rz*cos(a)+sample(r,i,4,f);
                if(mat==FACE&&cos(a)>0){
                    double u=abs(x),front=smooth(cos(a));
                    double nose=.014*bump(u/.014,(y-1.665)/.033)+.010*bump(u/.015,(y-1.657)/.012)+.005*bump((u-.013)/.008,(y-1.654)/.006);
                    double cheeks=.009*bump((u-.045)/.023,(y-1.668)/.023);
                    double brow=.007*bump((u-.032)/.029,(y-1.72)/.011);
                    double sockets=-.007*bump((u-.035)/.022,(y-1.695)/.012);
                    double lips=.006*bump(u/.03,(y-1.626)/.008)+.005*bump(u/.024,(y-1.59)/.018);
                    z+=front*(nose+cheeks+brow+sockets+lips+.011*bump((u-.049)/.022,(y-1.685)/.094));
                }
                if(mat==SHIRT||mat==DENIM||mat==NAVY){
                    double fold=.0023*sin(y*92+4*sin(a*3)+a*2)+.0016*sin(a*13+y*18);
                    if(mat==SHIRT)fold+=.0035*sin(61*y+4*cos(a))*bump((y-1.08)/.15,0);
                    x+=fold*sin(a);z+=fold*cos(a);
                }
                return new P(x,y,z);
            });
        }
        double smooth(double t){return t*t*(3-2*t);}
        void tube(int mat,int bone,int count,double start,double end,Path path){
            P axis=new P(0,0,1);
            int sides=mat==HAIR?7:12;
            P[] centers=new P[count+1],xs=centers.clone(),zs=centers.clone();
            for(int i=0;i<=count;i++){
                double t=(double)i/count;
                centers[i]=path.at(t);
                P dy=path.at(t+.0001).plus(path.at(t-.0001).mul(-1)).unit();
                if(abs(dy.z)>.98&&i==0)axis=new P(1,0,0);
                P dx=dy.cross(axis).unit();
                axis=dx.cross(dy).unit();
                double size=start+(end-start)*pow(t,2);
                xs[i]=dx.mul(size);zs[i]=axis.mul(size*(mat==HAIR?.62:1));
            }
            surface(mat,bone,sides,count,(a,t)->{
                int i=(int)round(t*count);
                return centers[i].plus(xs[i].mul(sin(a))).plus(zs[i].mul(cos(a)));
            });
        }
        void head(){
            rings(FACE,HEAD,
                1.554,.002,.003,0,.061, 1.563,.038,.047,0,.046, 1.582,.059,.077,0,.021,
                1.616,.071,.094,0,.004, 1.666,.079,.101,0,-.005,1.71,.081,.106,0,-.009,
                1.749,.078,.103,0,-.009,1.78,.063,.084,0,-.009,1.801,.043,.057,0,-.01,1.81,.002,.003,0,-.01);
            for(int side:new int[]{-1,1}){
                oval(SKIN,HEAD,.078*side,1.662,-.002,.013,.032,.019);
                tone=.72;oval(SKIN,HEAD,.088*side,1.663,.002,.004,.021,.011);tone=1;
                // Rounded rectangular acetate frames with curved temples.
                tube(RIM,HEAD,64,.0018,.0018,t->{
                    double a=t*2*PI,s=sin(a),c=cos(a);
                    double x=side*(.037+.031*copySign(pow(abs(s),.82),s)*(.985+.068*c));
                    return new P(x,1.692+.023*copySign(pow(abs(c),.81),c)-side*.002,.115-3.6*x*x);
                });
                tube(FRAME,HEAD,18,.00185,.00135,t->new P(side*(.064+.025*sin(t*2)),1.706-.017*t*t,.076-.104*t));
            }
            tube(RIM,HEAD,14,.00265,.00265,t->new P(.019*(t-.5),1.7+.004*sin(t*PI),.115));
            hair();
        }
        void hair(){
            Random random=new Random(846);
            // Vary the hairline from forehead to nape, then layer locks across the part.
            surface(HAIR,HEAD,96,44,(a,t)->{
                double edge=acos(-.89+1.56*smooth(clamp((cos(a)-.16)/.53,0.,1.)));
                double b=edge*(1-t)+.001;
                return new P(.093*sin(a)*sin(b),1.706+.112*cos(b),-.023+.119*cos(a)*sin(b));
            });
            for(int side:new int[]{-1,1})for(int j=0;j<175;j++){
                double t0=random.nextDouble(),q=random.nextDouble();
                double a=.98+2.17*t0,phase=random.nextDouble()*6;
                double end=1.64+.89*sin(t0*PI*.74)+.18*q;
                double amplitude=.003+.006*q,offset=.004+q*.011;
                tone=.57+random.nextDouble()*.8;
                tube(HAIR,HEAD,27,.0026+random.nextDouble()*.005,.00016,t->{
                    double h=.22+end*t;
                    double angle=a+.24*t+.06*sin(phase+5*t)*t;
                    double r=(.097+offset)*sin(min(1.69,h))+amplitude*t*sin(11*t+phase);
                    double x=side*r*sin(angle)-.031*(1-t)*(1-t);
                    double y=1.704+(.111+offset)*cos(h)-.006*t*t-.02*pow(1-t,12);
                    double z=-.016+(r+.012)*cos(angle)+.041*(1-t)*(1-t);
                    return new P(x,y,z);
                });
            }
            for(int side:new int[]{-1,1})for(int j=0;j<95;j++){
                double u=random.nextDouble(),q=random.nextDouble(),bend=random.nextDouble();
                tone=.6+q*.6;
                tube(HAIR,HEAD,22,.0012+.0029*u,.00017,t->{
                    double x=.036+(.058+.008*q)*sin(t*2)+.013*t*t+.013*sin(t*9+q)*t;
                    double z=.048+.036*u-.091*t+.015*sin(5*t)*q;
                    double y=1.768+.022*q-(.101+bend*.088)*t*t;
                    return new P(x*side,y,z);
                });
            }
            for(int j=0;j<105;j++){
                double u=random.nextDouble(),side=j<72?1:-1;
                double q=random.nextDouble(),phase=random.nextDouble()*PI;
                tone=.69+q*.67;
                tube(HAIR,HEAD,29,.002+.006*q,.0001,t->{
                    double a=t*1.53;
                    double x=-.025*cos(a)+side*(.102+q*.008)*sin(a)+side*.013*sin(t*7)*t;
                    double y=1.785+.025*u+.022*sin(PI*t)-(.058+.068*q)*t*t-.012*pow(1-t,10);
                    double z=.086-.038*u-.046*t*t+.011*sin(phase+4*t)*t;
                    if(side<0){x+=.014*sin(t*PI);z-=.021*sin(PI*t);}
                    return new P(x,y,z);
                });
            }
            tone=1;
        }
        void limbs(int s){
            int arm=s*2,leg=s*3;
            rings(NAVY,arm,
                1.184,.049,.052,.259*s,.006, 1.19,.069,.076,.258*s,.004,1.26,.074,.081,.245*s,.001,
                1.341,.074,.089,.222*s,0,1.404,.067,.087,.204*s,-.006,1.455,.061,.078,.185*s,-.008,
                1.49,.042,.049,.16*s,-.003,1.495,.007,.01,.148*s,0);
            rings(SKIN,arm,
                .849,.027,.031,.284*s,.066,.90,.035,.037,.283*s,.052,1.01,.05,.057,.274*s,.011,
                1.087,.054,.061,.27*s,-.002,1.13,.049,.05,.266*s,-.006,1.22,.059,.065,.25*s,.006,1.305,.052,.06,.236*s,0);
            oval(SKIN,arm,.282*s,.815,.069,.031,.065,.048);
            for(int k=0;k<4;k++){
                double z=.036+.021*k,len=new double[]{.067,.08,.088,.079}[k];
                tube(SKIN,arm,13,.011,.008,t->new P(s*(.282-.026*t*t),.789-t*len,z+.005*t));
                oval(SKIN,arm,s*.256,.789-len,z+.005,.008,.01,.008);
            }
            tube(SKIN,arm,12,.016,.01,t->new P(s*(.275-.027*t),.84-.071*t,.098+.023*sin(t*2)));
            oval(SKIN,arm,s*.248,.769,.119,.01,.012,.01);
            rings(DENIM,leg,
                .105,.061,.065,.121*s,-.019,.129,.078,.074,.12*s,-.016,.18,.068,.067,.12*s,-.014,
                .303,.072,.077,.119*s,-.022,.452,.073,.079,.116*s,.001,.49,.078,.084,.114*s,.01,
                .53,.074,.081,.112*s,.012,.68,.091,.106,.105*s,0,.794,.103,.116,.098*s,-.009,
                .883,.103,.12,.092*s,-.012,.958,.085,.106,.086*s,0);
            rings(SOLE,leg,.004,.053,.131,.121*s,.041,.012,.072,.148,.121*s,.041,
                 .036,.073,.15,.121*s,.041,.047,.069,.145,.121*s,.04);
            rings(SHOE,leg,.039,.07,.145,.121*s,.041,.066,.071,.144,.121*s,.042,
                .09,.068,.127,.121*s,.027,.129,.064,.085,.121*s,-.012,.163,.058,.068,.121*s,-.018);
            for(int j=0;j<5;j++){
                double k=j/4.;
                tube(SOLE,leg,10,.003,.003,t->new P(.121*s+.081*(t-.5),.098+.033*k+.007*sin(PI*t),.119-.061*k));
            }
        }
        void build(){
            rings(SKIN,BODY,1.398,.106,.088,0,0,1.49,.081,.079,0,0,1.562,.064,.065,0,-.003,1.643,.06,.062,0,-.006);
            rings(DENIM,BODY,.783,.147,.084,0,0,.861,.197,.134,0,-.012,.966,.173,.126,0,0);
            rings(SHIRT,BODY,.891,.17,.127,0,.001,.902,.201,.153,0,.002,.93,.204,.152,0,.002,
                1.004,.189,.145,0,.004,1.108,.177,.139,0,.007,1.242,.196,.14,0,.001,
                1.346,.221,.145,0,0,1.414,.233,.124,0,-.005,1.462,.207,.108,0,-.008,
                1.49,.148,.092,0,-.005,1.499,.074,.071,0,0);
            for(int side:new int[]{-1,1})limbs(side);
            head();
        }
    }
}
