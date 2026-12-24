import java.awt.image.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import org.lwjgl.BufferUtils;
import static org.lwjgl.opengl.GL33C.*;
import static java.lang.Math.*;

final class Renderer {
    static final String VERTEX="""
        #version 330 core
        out vec2 uv;
        void main(){
            uv=vec2((gl_VertexID<<1)&2,gl_VertexID&2);
            gl_Position=vec4(uv*2.-1.,0.,1.);
        }
        """;
    static final String OVERLAY="""
        #version 330 core
        in vec2 uv;
        uniform sampler2D hud;
        out vec4 color;
        void main(){color=texture(hud,vec2(uv.x,1.-uv.y));}
        """;
    static int shader(int type,String src){
        int id=glCreateShader(type);
        glShaderSource(id,src);
        glCompileShader(id);
        if(glGetShaderi(id,GL_COMPILE_STATUS)==0)throw new IllegalStateException(glGetShaderInfoLog(id));
        return id;
    }
    static int program(String frag){
        return program(VERTEX,frag);
    }
    static int program(String vert,String frag){
        int p=glCreateProgram();
        int a=shader(GL_VERTEX_SHADER,vert),b=shader(GL_FRAGMENT_SHADER,frag);
        glAttachShader(p,a);glAttachShader(p,b);glLinkProgram(p);
        if(glGetProgrami(p,GL_LINK_STATUS)==0)throw new IllegalStateException(glGetProgramInfoLog(p));
        glDeleteShader(a);glDeleteShader(b);return p;
    }
    final Models models;
    final Portrait portrait;
    final int depth=glGenRenderbuffers();
    final int scene,finish,overlay,grid,tiles,hud,frame,fbo;
    final HashMap<String,Integer> uniforms=new HashMap<>();
    final Scenery scenery=new Scenery();
    final ArrayList<Integer> lamps=new ArrayList<>();
    final FloatBuffer lights=BufferUtils.createFloatBuffer(4*12);
    boolean lightsDirty;
    final int finishQuality,finishVision;
    int lampCell=-1,lightRevision;
    int revision,rw,rh,quality=2,preset=0;
    double scale=1;
    World previous;
    int u(String key){return uniforms.computeIfAbsent(key,k->glGetUniformLocation(scene,k));}
    int uniform(int program,String name){return program==scene?u(name):program==models.program?models.u(name):portrait.u(name);}
    static int texture(int type,int filter){
        int id=glGenTextures();
        glBindTexture(type,id);
        glTexParameteri(type,GL_TEXTURE_MIN_FILTER,filter);
        glTexParameteri(type,GL_TEXTURE_MAG_FILTER,filter);
        glTexParameteri(type,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);
        glTexParameteri(type,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);
        return id;
    }
    static void upload(BufferedImage image){
        int w=image.getWidth(),h=image.getHeight();
        int[] pixels=image.getType()==BufferedImage.TYPE_INT_ARGB ?
            ((DataBufferInt)image.getRaster().getDataBuffer()).getData() :
            image.getRGB(0,0,w,h,null,0,w);
        glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,w,h,0,GL_BGRA,GL_UNSIGNED_INT_8_8_8_8_REV,pixels);
    }
    Renderer()throws Exception{
        glBindVertexArray(glGenVertexArrays());
        try(var in=World.asset("world.frag")){scene=program(new String(in.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8));}
        try(var in=World.asset("finish.frag")){finish=program(new String(in.readAllBytes()));}
        finishQuality=glGetUniformLocation(finish,"quality");
        finishVision=glGetUniformLocation(finish,"vision");
        models=new Models();
        portrait=new Portrait(models.empty);
        overlay=program(OVERLAY);
        glUseProgram(scene);
        glUniform1i(u("grid"),0);glUniform1i(u("tiles"),1);
        glActiveTexture(GL_TEXTURE0);
        glUniform1i(u("materials"),2);
        glActiveTexture(GL_TEXTURE2);new Materials().upload();glActiveTexture(GL_TEXTURE0);
        grid=texture(GL_TEXTURE_3D,GL_NEAREST);
        glTexImage3D(GL_TEXTURE_3D,0,GL_R8,World.N,World.N,World.H,0,GL_RED,GL_UNSIGNED_BYTE,0L);
        hud=texture(GL_TEXTURE_2D,GL_LINEAR);
        frame=texture(GL_TEXTURE_2D,GL_LINEAR);
        fbo=glGenFramebuffers();
        glActiveTexture(GL_TEXTURE3);
        texture(GL_TEXTURE_2D,GL_LINEAR);upload(new SiteArt().image);
        glUniform1i(u("sites"),3);
        glActiveTexture(GL_TEXTURE1);
        tiles=texture(GL_TEXTURE_2D,GL_NEAREST);
        try(var in=World.asset("tiles.png")){upload(ImageIO.read(in));}
        glActiveTexture(GL_TEXTURE0);
        glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);
    }
    void updateWorld(World w,int distance){
        if(w!=previous||revision!=w.revision||scenery.pad!=Scenery.padding(distance)){
            boolean lightsChanged=w!=previous||scenery.generation!=w.frontier.generation||w.lightRevision!=lightRevision;
            revision=w.revision;previous=w;
            int before=scenery.side;
            scenery.rebuild(w,distance);
            int side=scenery.side;
            if(before!=side)glTexImage3D(GL_TEXTURE_3D,0,GL_R8,side,side,World.H,0,GL_RED,GL_UNSIGNED_BYTE,0L);
            glPixelStorei(GL_UNPACK_ALIGNMENT,1);
            glTexSubImage3D(GL_TEXTURE_3D,0,scenery.x0,scenery.z0,scenery.y0,scenery.width,scenery.depth,
                scenery.layers,GL_RED,GL_UNSIGNED_BYTE,scenery.upload);
            glPixelStorei(GL_UNPACK_ALIGNMENT,4);
            glUniform1i(u("ceiling"),scenery.ceiling);
            if(lightsChanged){
                lightsDirty=true;lightRevision=w.lightRevision;lampCell=-1;lamps.clear();
                for(int i=0;i<w.blocks.length;i++)if(w.blocks[i]==24||w.blocks[i]==37)lamps.add(i);
            }
        }
        int current=World.idx((int)w.x,(int)w.y,(int)w.z);
        if(lamps.size()>12&&current!=lampCell){
            lightsDirty=true;lampCell=current;
            lamps.sort(Comparator.comparingDouble(i->{
                double a=i%128+.5-w.x,b=i/World.S-.5-w.y,c=i/128%128+.5-w.z;
                return a*a+b*b+c*c;
            }));
        }
        if(lightsDirty){
            lights.clear();
            for(int i=0;i<min(12,lamps.size());i++){
                int p=lamps.get(i);
                lights.put(p%128+.5f).put(p/World.S+.5f).put(p/128%128+.5f).put(w.blocks[p]==37?1:0);
            }
            lights.flip();
        }
        int count=0;
        var t=w.travylew;
        if(t.present)glUniform4f(u("feet["+(count++)+"]"),(float)t.x(w),(float)t.y,(float)t.z(w),1.83f);
        for(var e:w.entities){
            if(e.kind==3||e.kind==4||e.kind==World.SHOT)continue;
            glUniform4f(u("feet["+count+"]"),(float)e.x,(float)e.y,(float)e.z,(float)e.height());
            if(++count==15)break;
        }
        glUniform4f(u("feet["+count+"]"),(float)w.x,(float)w.y,(float)w.z,1.8f);
        glUniform1i(u("footCount"),count+1);
        glUniform1i(u("vehicle"),w.ride.id);
        Vault v=w.vault;
        if(v.boss!=null&&v.boss.wind>0)glUniform4f(u("hazard"),(float)(v.x(w)+v.markX),
            (float)(v.z(w)+v.markZ),(float)v.radius,(float)v.boss.wind);
        else glUniform4f(u("hazard"),0,0,0,0);
    }
    String mode(){return new String[]{"Auto","Max","Fast"}[preset];}
    void cycle(){
        preset=(preset+1)%3;quality=preset==2?0:2;scale=preset==2?.65:1;
    }
    void adjust(double seconds){
        if(preset!=0)return;
        if(seconds>.0168){
            if(scale>.51)scale=max(.50,scale-.075);
            else if(quality>0)quality--;
        }else if(seconds<.014){
            if(quality<2)quality++;
            else scale=min(1,scale+.05);
        }
    }
    void render(World w,int width,int height,double time,World.Hit hit,double progress,BufferedImage ui,Hud menu,double swing){
        glBindFramebuffer(GL_FRAMEBUFFER,fbo);
        int tw=max(1,(int)(width*scale)),th=max(1,(int)(height*scale));
        if(rw!=tw||rh!=th){
            rw=tw;rh=th;glBindTexture(GL_TEXTURE_2D,frame);
            glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,rw,rh,0,GL_RGBA,GL_UNSIGNED_BYTE,0L);
            glFramebufferTexture2D(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,frame,0);
            glBindRenderbuffer(GL_RENDERBUFFER,depth);
            glRenderbufferStorage(GL_RENDERBUFFER,GL_DEPTH_COMPONENT24,rw,rh);
            glFramebufferRenderbuffer(GL_FRAMEBUFFER,GL_DEPTH_ATTACHMENT,GL_RENDERBUFFER,depth);
            if(glCheckFramebufferStatus(GL_FRAMEBUFFER)!=GL_FRAMEBUFFER_COMPLETE)throw new IllegalStateException("Frame buffer");
        }
        glViewport(0,0,rw,rh);glUseProgram(scene);
        updateWorld(w,menu.profile.distance);
        var profile=menu.profile;
        double aspect=(double)width/height,lens=tan(toRadians(profile.fov*.5))/aspect;
        double ex=w.x,ey=w.y+1.62,ez=w.z;
        double rx=cos(w.yaw),rz=-sin(w.yaw),ux=sin(w.yaw)*sin(w.pitch),uy=cos(w.pitch),uz=cos(w.yaw)*sin(w.pitch);
        double back=0,fx=-sin(w.yaw)*uy,fy=sin(w.pitch),fz=-rx*uy;
        if((profile.third||w.ride.id!=0)&&menu.screen!=Hud.TITLE&&menu.screen!=Hud.CREATE){
            double offset=w.ride.id!=0?.29:.215,lift=w.ride.id!=0?.045:.13;
            for(double t=.05;t<=(w.ride.id!=0?5.4:4.2);t+=.05){
                double a=w.x+t*(-fx+offset*rx+lift*ux),b=w.y+1.62+t*(-fy+lift*uy),c=w.z+t*(-fz+offset*rz+lift*uz);
                if(a<.18||c<.18||a>127.82||c>127.82||b<.18||blocked(w,a,b,c))break;
                back=t;ex=a;ey=b;ez=c;
            }
            if(back<1){back=0;ex=w.x;ey=w.y+1.62;ez=w.z;}
        }
        double focus=back+(hit==null?6:hit.d());
        for(int i=0;i<3;i++){
            int program=i==0?scene:i==1?models.program:portrait.program;
            glUseProgram(program);
            glUniform3f(uniform(program,"eye"),(float)ex,(float)ey,(float)ez);
            glUniform3f(uniform(program,"forwardDir"),(float)fx,(float)fy,(float)fz);
            glUniform3f(uniform(program,"rightDir"),(float)rx,0,(float)rz);
            glUniform3f(uniform(program,"upDir"),(float)ux,(float)uy,(float)uz);
            glUniform2f(uniform(program,"shift"),(float)(-.215*back/focus),(float)(-.13*back/focus));
            glUniform1f(uniform(program,"lens"),(float)lens);
            glUniform1f(uniform(program,"aspect"),(float)aspect);
            glUniform1i(uniform(program,"pad"),scenery.pad);
            glUniform1f(uniform(program,"viewRange"),profile.distance);
            glUniform1f(uniform(program,"clockHour"),(float)(w.hour%24));
            if(lightsDirty){
                glUniform1i(uniform(program,"lightCount"),lights.remaining()/4);
                if(lights.hasRemaining())glUniform4fv(uniform(program,"lights[0]"),lights);
            }
        }
        lightsDirty=false;
        glUseProgram(scene);
        if(hit==null)glUniform3f(u("marked"),-10,-10,-10);
        else glUniform3f(u("marked"),hit.a(),hit.b(),hit.c());
        glUniform2f(u("origin"),(float)(w.frontier.ox&4095),(float)(w.frontier.oz&4095));
        glUniform1f(u("time"),(float)time);
        glUniform1f(u("progress"),(float)progress);glUniform1i(u("quality"),quality);
        glEnable(GL_DEPTH_TEST);glDepthFunc(GL_ALWAYS);
        glDrawArrays(GL_TRIANGLES,0,3);
        glDepthFunc(GL_LESS);
        for(var e:w.entities)models.animal(e,time);
        if(w.echo!=null){
            models.at(w.echo.x,w.echo.y,w.echo.z,w.echo.heading);
            models.person(profile,0,0,true,0);
        }
        for(var d:w.drops){
            if(hypot(d.x-w.x,d.z-w.z)>profile.distance||!World.in((int)d.x,(int)d.y,(int)d.z))continue;
            models.at(d.x,d.y+.087+.045*sin(time*3+d.x),d.z,time*1.7+d.x);
            models.item(d.id,0,0,0,.135);
        }
        double wave=swing>0?sin(min(1,swing/.19)*PI):sin(progress*PI*4)*.46;
        if(back>0){
            models.at(w.x,w.y,w.z,w.yaw+PI);
            if(w.ride.id!=0){
                models.vehicle(w.ride,time);
                models.at(w.x,w.y+(w.ride.id==World.CART?.45:.225),w.z,w.yaw+PI);
            }
            models.person(profile,sin(w.stride)*w.gait,-.28-wave,false,w.ride.id==0?w.item():-w.ride.id);
            models.armor(w.armor,sin(w.stride)*w.gait);
        }
        models.flush(0);
        portrait.draw(w,time,models.empty);
        if(menu.screen==Hud.PLAY&&back==0&&w.ride.id==0){
            glClear(GL_DEPTH_BUFFER_BIT);
            models.hand(profile,w,wave);
            models.flush(1);
        }
        glDisable(GL_DEPTH_TEST);
        glBindFramebuffer(GL_FRAMEBUFFER,0);
        glViewport(0,0,width,height);
        glUseProgram(finish);glBindTexture(GL_TEXTURE_2D,frame);
        glUniform1i(finishQuality,quality);
        glUniform1i(finishVision,w.armor.has(Armor.Perk.VISION)?1:0);
        glDrawArrays(GL_TRIANGLES,0,3);
        glUseProgram(overlay);glBindTexture(GL_TEXTURE_2D,hud);
        if(ui!=null)upload(ui);
        glEnable(GL_BLEND);glDrawArrays(GL_TRIANGLES,0,3);glDisable(GL_BLEND);
        if(menu.screen==Hud.CREATE){
            glEnable(GL_DEPTH_TEST);glClear(GL_DEPTH_BUFFER_BIT);
            models.at(0,0,0,.36*sin(time*.75));models.person(profile,0,0,false,0);
            models.flush(2);glDisable(GL_DEPTH_TEST);
        }
    }
    boolean blocked(World w,double x,double y,double z){
        for(int i=(int)(x-.16);i<=x+.16;i++)for(int j=(int)(y-.16);j<=y+.16;j++)
            for(int k=(int)(z-.16);k<=z+.16;k++)if(World.solid(w.get(i,j,k))&&y-.16<Slopes.top(w,i,j,k,x,z,.16))return true;
        return false;
    }
    static void snapshot(int w,int h,Path path)throws Exception{
        var buf=BufferUtils.createByteBuffer(w*h*4);
        glReadPixels(0,0,w,h,GL_RGBA,GL_UNSIGNED_BYTE,buf);
        BufferedImage img=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<h;y++)for(int x=0;x<w;x++)img.setRGB(x,h-1-y,Integer.reverseBytes(buf.getInt())>>8);
        ImageIO.write(img,"png",path.toFile());
    }
}
