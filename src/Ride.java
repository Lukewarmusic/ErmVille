import static java.lang.Math.*;

/** Reusable vehicles. The player stays in the simulation window and owns the inventory item. */
final class Ride {
    int id;
    double speed,travel;
    void pack(){id=0;speed=travel=0;}
    static double lake(World w,double x,double y,double z){
        int a=(int)floor(x),c=(int)floor(z);
        for(int j=(int)floor(y+1.8);j>=y-1.25;j--)
            if(w.raw(a,j,c)==11&&w.get(a,j+1,c)!=11)return j+1;
        return Double.NaN;
    }
    // Check hull clearance at the edges too. Leave room for the wheels on an incline.
    static boolean blocked(World w,double x,double y,double z,boolean cart){
        if(w.collision(x,y,z)||w.collision(x,y+(cart?.45:.225),z))return true;
        double radius=cart?.69:.79;
        for(int a=(int)(x-radius);a<=x+radius;a++)for(int c=(int)(z-radius);c<=z+radius;c++){
            int j=(int)floor(y+.025);
            if(!cart&&World.solid(w.get(a,j-1,c)))return true;
            if(World.solid(w.get(a,j,c))&&Slopes.at(w,a,j,c)<0&&j+1-y>.52)return true;
            if(World.solid(w.get(a,j+1,c))&&j+1-y<.9)return true;
        }
        return false;
    }
    void toggle(World w){
        if(id!=0){pack();w.message("Vehicle packed");return;}
        int item=w.item();
        if((item!=World.CART&&item!=World.RAFT)||w.inv[item]<1){
            w.message("Equip a cart or raft first");return;
        }
        boolean cart=item==World.CART;
        double deck=cart?Slopes.floorAt(w,w.x,w.y,w.z,.29,.01):lake(w,w.x,w.y,w.z);
        if(!Double.isFinite(deck)||cart&&(abs(deck-w.y)>.4||w.wet(w.x,deck+.01,w.z))){
            w.message(cart?"Stand on dry land to ride":"Move into open water to launch");return;
        }
        if(blocked(w,w.x,deck,w.z,cart)){
            w.message("Find a wider, clear spot");return;
        }
        id=item;w.y=deck;w.vy=w.gait=0;w.fly=w.swimming=w.submerged=w.airJump=false;
        w.grounded=cart;w.pitch=min(-.19,w.pitch);w.notice=0;
    }
    void move(World w,double dt,int steer,int throttle,boolean brake){
        boolean cart=id==World.CART;
        w.yaw-=steer*dt*(cart?2.1:1.65);
        double target=brake?0:throttle*(throttle<0?3.8:cart?10.8:7.5);
        double dv=dt*(brake?34:throttle==0?(cart?4.5:3.6):cart?9:6);
        speed+=clamp(target-speed,-dv,dv);
        double step=speed*dt;
        double a=w.x-sin(w.yaw)*step,c=w.z-cos(w.yaw)*step;
        double deck=cart?(w.grounded?w.stepHeight(a,w.y,c):w.y):lake(w,a,w.y,c);
        if(!cart&&!Double.isFinite(lake(w,w.x,w.y,w.z))){
            pack();w.message("Raft packed");return;
        }
        if(!Double.isFinite(deck)||!cart&&abs(deck-w.y)>.01||cart&&w.wet(a,deck+.01,c)
            ||blocked(w,a,deck,c,cart))speed=0;
        else {w.x=a;w.z=c;w.y=deck;travel+=step;}
        if(cart){
            w.vy=max(-35,w.vy-43*dt);
            w.grounded=w.collision(w.x,w.y+w.vy*dt,w.z);
            if(w.grounded){w.y=w.support(w.x,w.y,w.z);w.vy=0;}
            else w.y+=w.vy*dt;
            if(w.wet(w.x,w.y+.04,w.z)){pack();w.message("Cart packed");}
        }
    }
}
