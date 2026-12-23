import static java.lang.Math.*;

/** Four ramp planes, encoded only in the renderer. The world keeps its original block IDs. */
final class Slopes {
    static final int FIRST=72;
    // A ramp replaces the upper surface of a natural step. The high end needs support.
    static int direction(byte[] cells,int i,int side){
        int plane=side*side;
        int b=cells[i];
        if((b!=1&&b!=4)||cells[i+plane]!=0||!World.solid(cells[i-plane]))return -1;
        int best=-1,score=0;
        for(int dir=0;dir<4;dir++){
            int stride=switch(dir){case 0->1;case 1->-1;case 2->side;default->-side;};
            int high=cells[i+stride],low=cells[i-stride-plane],air=cells[i-stride];
            if(high!=1&&high!=4||World.solid(cells[i+stride+plane]))continue;
            if(low!=1&&low!=4&&low!=38)continue;
            if(air!=0&&!World.plant(air)||cells[i-stride+plane]!=0)continue;
            int across=dir<2?side:1;
            int run=0;
            for(int j=-across;j<=across;j+=across*2){
                if(cells[i+j]==b&&cells[i+j-stride]==0&&cells[i+j+stride]==high)run++;
            }
            if(run>score){best=dir;score=run;}
        }
        return best;
    }
    static int at(World w,int x,int y,int z){
        if(x<1||z<1||y<1||x>=127||z>=127||y>=World.H-1)return -1;
        return direction(w.blocks,World.idx(x,y,z),World.N);
    }
    static double height(int dir,double x,double z){
        return switch(dir){case 0->x;case 1->1-x;case 2->z;case 3->1-z;default->1;};
    }
    static double top(World w,int x,int y,int z,double a,double c,double radius){
        int dir=at(w,x,y,z);
        if(dir<0)return y+1.;
        return y+clamp(height(dir,a-x,c-z)+radius,0.,1.);
    }
    static double floorAt(World w,double x,double feet,double z,double radius,double rise){
        double top=Double.NEGATIVE_INFINITY;
        int y=(int)floor(feet+rise);
        for(int i=(int)floor(x-radius);i<=x+radius;i++)
            for(int k=(int)floor(z-radius);k<=z+radius;k++)
                for(int j=y;j>=y-2;j--){
                    if(!World.solid(w.get(i,j,k)))continue;
                    double h=top(w,i,j,k,x,z,radius);
                    if(h<=feet+rise+.0001)top=max(top,h);
                    break;
                }
        return top;
    }
    static boolean inside(World w,double x,double y,double z){
        int i=(int)floor(x),j=(int)floor(y),k=(int)floor(z);
        return World.solid(w.get(i,j,k))&&y<top(w,i,j,k,x,z,0)-.00001;
    }
}
