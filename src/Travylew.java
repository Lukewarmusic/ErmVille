import static java.lang.Math.*;

/** Home meadow resident. Coordinates stay in world space as terrain windows change. */
final class Travylew {
    static final String[] LINES={"Hey, I'm Travylew.","I'm Travylew.","Wonderland? I barely know her."};
    static final double[] LENGTH={2.9,2.35,4.25};
    double ax=65.76,az=75.32,y=26,yaw=-.38,stride,gait,timer=5,heading;
    double speaking,away=60;
    boolean present,near,walking,greeted;
    int line;
    final java.util.Random random=new java.util.Random();
    double x(World w){return ax-w.frontier.ox;}
    double z(World w){return az-w.frontier.oz;}
    String caption(){
        if(!present)return "";
        if(speaking>0)return "TRAVYLEW    "+LINES[(line+2)%3];
        return near?"[T]   Talk to TRAVYLEW":"";
    }
    void talk(Sound audio){
        if(!near||speaking>0)return;
        audio.voice(line);speaking=LENGTH[line];line=(line+1)%3;
        greeted=true;away=0;
    }
    double mouth(){
        if(speaking<=0)return 0;
        int i=(line+2)%3;
        double t=LENGTH[i]-speaking;
        if(t>LENGTH[i]-.47||i==0&&t>.73&&t<1.01||i==2&&t>1.03&&t<2.35)return 0;
        return .5+.29*sin(t*29)+.21*sin(t*14);
    }
    void tick(World w,Sound audio,double dt){
        speaking=max(0,speaking-dt);
        double x=x(w),z=z(w),dx=w.x-x,dz=w.z-z;
        double distance=World.dist(dx,w.y-y,dz);
        present=near=false;
        if(w.training||distance>56||x<2||z<2||x>126||z>126)return;
        if(w.collision(x,y,z)||w.wet(x,y+.1,z)||y<20){
            // Find an open nearby spot if building has buried his usual route.
            boolean found=false;
            for(int i=0;i<25;i++){
                double a=65.76+i%5-2-w.frontier.ox,c=75.32+i/5-2-w.frontier.oz;
                int b=w.ground((int)a,(int)c);
                if(b<23||b>28||w.collision(a,b,c)||w.wet(a,b+.1,c))continue;
                ax=a+w.frontier.ox;az=c+w.frontier.oz;y=b;found=true;break;
            }
            if(!found)return;
            x=x(w);z=z(w);dx=w.x-x;dz=w.z-z;
        }
        present=true;
        near=distance<3.05&&w.clear(x,y+1.6,z,dx,w.y-y,dz);
        if(distance>6){away+=dt;if(away>25)greeted=false;}
        if(near&&!greeted)talk(audio);
        boolean watching=distance<3.7||speaking>0;
        if(watching){walking=false;timer=1.8;heading=atan2(dx,dz);}
        else if((timer-=dt)<=0){
            walking=!walking;
            timer=walking?1.4+random.nextDouble()*1.3:2.8+random.nextDouble()*3;
            heading=hypot(ax-65,az-75)>2.7?atan2(65-ax,75-az):random.nextDouble()*2*PI;
        }
        double delta=atan2(sin(heading-yaw),cos(heading-yaw));
        yaw+=clamp(delta,-3.6*dt,3.6*dt);
        boolean moving=walking&&abs(delta)<.45;
        if(moving){
            double a=x+sin(yaw)*dt*.82,c=z+cos(yaw)*dt*.82;
            double b=Slopes.floorAt(w,a,y,c,.29,.15);
            if(abs(b-y)>.17||w.collision(a,b,c)||w.wet(a,b+.1,c)){timer=0;moving=false;}
            else{ax+=a-x;az+=c-z;y=b;stride+=dt*5.2;}
        }
        gait+=clamp((moving?1:0)-gait,-dt*5,dt*5);
        double floor=Slopes.floorAt(w,x(w),y,z(w),.29,.01);
        y=max(floor,y-6*dt);
    }
}
