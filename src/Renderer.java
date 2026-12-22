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
        int p=glCreateProgram();
        int a=shader(GL_VERTEX_SHADER,VERTEX),b=shader(GL_FRAGMENT_SHADER,frag);
        glAttachShader(p,a);glAttachShader(p,b);glLinkProgram(p);
        if(glGetProgrami(p,GL_LINK_STATUS)==0)throw new IllegalStateException(glGetProgramInfoLog(p));
        glDeleteShader(a);glDeleteShader(b);return p;
    }
    final int scene,overlay,grid,tiles,hud,frame,fbo;
    final HashMap<String,Integer> uniforms=new HashMap<>();
    final ByteBuffer data=BufferUtils.createByteBuffer(World.S*World.H);
    final ArrayList<Integer> lamps=new ArrayList<>();
    int revision,rw,rh,quality=2,preset=0;
    double scale=.8;
    World previous;
    int u(String key){return uniforms.computeIfAbsent(key,k->glGetUniformLocation(scene,k));}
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
        overlay=program(OVERLAY);
        glUseProgram(scene);
        glUniform1i(u("grid"),0);glUniform1i(u("tiles"),1);
        glActiveTexture(GL_TEXTURE0);
        grid=texture(GL_TEXTURE_3D,GL_NEAREST);
        glTexImage3D(GL_TEXTURE_3D,0,GL_R8,World.N,World.N,World.H,0,GL_RED,GL_UNSIGNED_BYTE,0L);
        hud=texture(GL_TEXTURE_2D,GL_LINEAR);
        frame=texture(GL_TEXTURE_2D,GL_LINEAR);
        fbo=glGenFramebuffers();
        glActiveTexture(GL_TEXTURE1);
        tiles=texture(GL_TEXTURE_2D,GL_NEAREST);
        try(var in=World.asset("tiles.png")){upload(ImageIO.read(in));}
        glActiveTexture(GL_TEXTURE0);
        glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);
    }
    void updateWorld(World w){
        if(w!=previous||revision!=w.revision){
            revision=w.revision;previous=w;
            data.clear();data.put(w.blocks).flip();
            glTexSubImage3D(GL_TEXTURE_3D,0,0,0,0,World.N,World.N,World.H,GL_RED,GL_UNSIGNED_BYTE,data);
            lamps.clear();
            for(int i=0;i<w.blocks.length;i++)if(w.blocks[i]==24||w.blocks[i]==37)lamps.add(i);
        }
        if(lamps.size()>12)lamps.sort(Comparator.comparingDouble(i->World.dist(i%128+.5-w.x,i/World.S-.5-w.y,i/128%128+.5-w.z)));
        int n=min(12,lamps.size());
        glUniform1i(u("lightCount"),n);
        for(int i=0;i<n;i++){
            int p=lamps.get(i);
            glUniform4f(u("lights["+i+"]"),p%128+.5f,p/World.S+.5f,p/128%128+.5f,w.blocks[p]==37?1:0);
        }
        n=min(24,w.entities.size());glUniform1i(u("entityCount"),n);
        for(int i=0;i<n;i++){
            var e=w.entities.get(i);
            glUniform4f(u("entity["+i+"]"),(float)e.x,(float)e.y,(float)e.z,e.kind);
            glUniform4f(u("motion["+i+"]"),(float)e.heading,(float)max(0,e.flash*3),0,0);
        }
    }
    String mode(){return new String[]{"Auto","Max","Fast"}[preset];}
    void cycle(){
        preset=(preset+1)%3;quality=preset==2?0:2;scale=preset==1?1:preset==2?.6:.8;
    }
    void adjust(double seconds){
        if(preset!=0)return;
        if(seconds>.018){
            if(scale>.51)scale=max(.50,scale-.1);
            else if(quality>0)quality--;
        }else if(seconds<.014){
            if(quality<2)quality++;
            else scale=min(1,scale+.05);
        }
    }
    void render(World w,int width,int height,double time,World.Hit hit,double progress,BufferedImage ui){
        glBindFramebuffer(GL_FRAMEBUFFER,fbo);
        int tw=max(1,(int)(width*scale)),th=max(1,(int)(height*scale));
        if(rw!=tw||rh!=th){
            rw=tw;rh=th;glBindTexture(GL_TEXTURE_2D,frame);
            glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,rw,rh,0,GL_RGBA,GL_UNSIGNED_BYTE,0L);
            glFramebufferTexture2D(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,frame,0);
            if(glCheckFramebufferStatus(GL_FRAMEBUFFER)!=GL_FRAMEBUFFER_COMPLETE)throw new IllegalStateException("Frame buffer");
        }
        glViewport(0,0,rw,rh);glUseProgram(scene);
        updateWorld(w);
        glUniform3f(u("eye"),(float)w.x,(float)(w.y+1.62),(float)w.z);
        glUniform3f(u("forwardDir"),(float)w.dx(),(float)w.dy(),(float)w.dz());
        glUniform3f(u("rightDir"),(float)cos(w.yaw),0,(float)-sin(w.yaw));
        glUniform3f(u("upDir"),(float)(sin(w.yaw)*sin(w.pitch)),(float)cos(w.pitch),(float)(cos(w.yaw)*sin(w.pitch)));
        if(hit==null)glUniform3f(u("marked"),-10,-10,-10);
        else glUniform3f(u("marked"),hit.a(),hit.b(),hit.c());
        glUniform1f(u("aspect"),(float)width/height);
        glUniform1f(u("clockHour"),(float)(w.hour%24));glUniform1f(u("time"),(float)time);
        glUniform1f(u("progress"),(float)progress);glUniform1i(u("quality"),quality);
        glDrawArrays(GL_TRIANGLES,0,3);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER,0);
        glBlitFramebuffer(0,0,rw,rh,0,0,width,height,GL_COLOR_BUFFER_BIT,GL_LINEAR);
        glBindFramebuffer(GL_FRAMEBUFFER,0);
        glViewport(0,0,width,height);
        glUseProgram(overlay);glBindTexture(GL_TEXTURE_2D,hud);
        if(ui!=null)upload(ui);
        glEnable(GL_BLEND);glDrawArrays(GL_TRIANGLES,0,3);glDisable(GL_BLEND);
    }
    static void snapshot(int w,int h,Path path)throws Exception{
        var buf=BufferUtils.createByteBuffer(w*h*4);
        glReadPixels(0,0,w,h,GL_RGBA,GL_UNSIGNED_BYTE,buf);
        BufferedImage img=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<h;y++)for(int x=0;x<w;x++)img.setRGB(x,h-1-y,Integer.reverseBytes(buf.getInt())>>8);
        ImageIO.write(img,"png",path.toFile());
    }
}
