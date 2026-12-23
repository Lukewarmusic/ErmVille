import java.util.Random;
import org.lwjgl.BufferUtils;
import static java.lang.Math.*;
import static org.lwjgl.opengl.GL33C.*;

/** Tileable relief and tangent normals, generated once on the CPU. */
final class Materials {
    static final int N=256,LAYERS=10;
    final float[] field=new float[N*N];
    final Random random=new Random(226);
    final double[] height=new double[N*N];
    Materials(){for(int i=0;i<field.length;i++)field[i]=random.nextFloat();}
    static int index(int x,int y){return (y&255)*N+(x&255);}
    double blend(double a,double b,double t){return a+(b-a)*t*t*(3-2*t);}
    double noise(double x,double y,int w,int h){
        x*=w;y*=h;
        int a=(int)floor(x),b=(int)floor(y),i=a&(w-1),j=b&(h-1),k=(a+1)&(w-1),l=(b+1)&(h-1);
        return blend(blend(field[index(i,j)],field[index(k,j)],x-a),
                     blend(field[index(i,l)],field[index(k,l)],x-a),y-b);
    }
    // Distance to the divide between two neighbouring mineral grains.
    double fracture(double x,double y,int n){
        int a=(int)floor(x*n),b=(int)floor(y*n);
        double first=10,second=10;
        for(int i=a-1;i<=a+1;i++)for(int j=b-1;j<=b+1;j++){
            int k=index(i&(n-1),j&(n-1));
            double dx=x*n-i-.12-.76*field[k],dy=y*n-j-.12-.76*field[k+63];
            double d=dx*dx+dy*dy;
            if(d<first){second=first;first=d;}
            else if(d<second)second=d;
        }
        return sqrt(second)-sqrt(first);
    }
    double relief(int id,double x,double y){
        double f=noise(x,y,8,8),m=noise(x,y,32,32),fine=noise(x,y,128,128);
        double grit=.49*f+.28*m+.15*fine+.08*random.nextDouble();
        double u=x+.013*f+.006*m;
        return switch(id){
            case 0->grit; // earth
            case 1->.5*grit+.5*noise(u,y,128,32); // turf
            case 2->{
                double gap=fracture(x+.047*f+.019*m,y+.042*m+.006*fine,4);
                double strata=noise(x,y+.083*f+.017*m,8,32);
                yield .74*grit+.26*strata+.042-.34*exp(-gap*24)*(.42+f);
            }
            case 3->{
                double a=u+.043*noise(x,y,4,4)+.007*noise(x,y,16,16);
                double furrow=noise(a,y,16,4);
                yield .31*grit+.3*noise(a,y,64,4)+.35*furrow+.1-.34*exp(-25*abs(furrow-.43));
            }
            case 4->{
                double knot=hypot(.38*sin(PI*(x-.23)),sin(PI*(y-.39)));
                double a=y+.029*f+.01*m+.038*exp(-7*knot);
                yield .49*grit+.33*noise(x,a,4,128)+.13+.08*cos(a*PI*56)
                    +.14*cos(143*knot)*exp(-9*knot)-.38*exp(-36*knot);
            }
            case 5->.58*grit+.23*random.nextDouble()+.1+.048*sin(PI*12*(y+.091*noise(x,y,4,4)+.013*m));
            case 6->.5*grit+.5*noise(x,y,16,16); // canopy
            case 7->{ // staggered masonry
                double a=x*3+.5*floor(y*6)+.018*f,b=y*6+.036*f;
                double seam=min((.5-abs(a-floor(a)-.5))*2,.5-abs(b-floor(b)-.5));
                yield .53*grit+.47*clamp((seam-.025)*27,0.,1.);
            }
            case 8->.55*grit+.45*noise(x+.03*f,y+.012*m,4,64); // strata
            default->.64*grit+.18+.18*sin(109*hypot(x-.48,y-.51)+3*f); // heartwood
        };
    }
    void blades(){
        for(int n=0;n<6800;n++){
            int x=random.nextInt(N),y=random.nextInt(N),length=4+random.nextInt(16);
            double drift=random.nextGaussian()*.6+.35,h=random.nextDouble()*.36;
            for(int j=0;j<length;j++){
                int k=index(x+(int)(drift*j),y-j);
                height[k]=.48*height[k]+h+.12+.19*j/length;
            }
        }
    }
    // Scatter overlapping leaves, and rounded stones embedded in topsoil. Wrap at tile seams.
    void scatter(boolean canopy){
        for(int i=0;i<(canopy?635:94);i++){
            int a=random.nextInt(N),b=random.nextInt(N);
            double angle=random.nextDouble()*PI,c=cos(angle),s=sin(angle);
            double length=canopy?7+random.nextDouble()*11:2+random.nextDouble()*5;
            double width=length*(canopy?.51:.72),value=.39+.38*random.nextDouble();
            int extent=(int)ceil(length);
            for(int x=-extent;x<=extent;x++)for(int y=-extent;y<=extent;y++){
                double u=(x*c-y*s)/length,v=(x*s+y*c)/width;
                double edge=1-u*u-(canopy?abs(v):v*v);
                if(edge<=0)continue;
                int k=index(a+x,b+y);
                double vein=canopy&&abs(v)<.095?.12:0;
                height[k]=.2*height[k]+.8*value+.15*edge+vein-.18*exp(-edge*9);
            }
        }
    }
    static byte channel(double v){return (byte)clamp((int)(255*v),0,255);}
    void upload(){
        var pixels=BufferUtils.createByteBuffer(N*N*LAYERS*4);
        for(int id=0;id<LAYERS;id++){
            for(int y=0;y<N;y++)for(int x=0;x<N;x++)height[index(x,y)]=relief(id,x/(double)N,y/(double)N);
            if(id==1)blades();
            if(id==0||id==6)scatter(id==6);
            for(int y=0;y<N;y++)for(int x=0;x<N;x++){
                double dx=height[index(x-1,y)]-height[index(x+1,y)];
                double dy=height[index(x,y-1)]-height[index(x,y+1)];
                pixels.put(channel(height[index(x,y)])).put(channel(.5+dx)).put(channel(.5+dy)).put(channel(random.nextDouble()));
            }
        }
        glBindTexture(GL_TEXTURE_2D_ARRAY,glGenTextures());
        glTexImage3D(GL_TEXTURE_2D_ARRAY,0,GL_RGBA8,N,N,LAYERS,0,GL_RGBA,GL_UNSIGNED_BYTE,pixels.flip());
        glTexParameteri(GL_TEXTURE_2D_ARRAY,GL_TEXTURE_MIN_FILTER,GL_LINEAR_MIPMAP_LINEAR);
        glTexParameteri(GL_TEXTURE_2D_ARRAY,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
        glGenerateMipmap(GL_TEXTURE_2D_ARRAY);
    }
}
