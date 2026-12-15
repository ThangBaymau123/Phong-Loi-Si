package vn.raeke.pls;

import java.util.*;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

final class Arcs {
    // Keep depth testing against the terrain but let water render behind translucent sparks.
    private static final class StormLayer extends RenderLayer {
        StormLayer() {
            super("phongloisi_storm",VertexFormats.POSITION_COLOR,VertexFormat.DrawMode.QUADS,65536,
                false,false,()->{
                    RenderLayer.getLightning().startDrawing();
                    COLOR_MASK.startDrawing();
                },()->{
                    COLOR_MASK.endDrawing();
                    RenderLayer.getLightning().endDrawing();
                });
        }
    }
    static final RenderLayer EFFECT = new StormLayer();
    static final int BOOST=4;
    record Trail(Packets.Flash flash,long start) {
        int duration() { return flash.skill()==Packets.THUNDER ? Rift.LIFE : 10; }
    }
    static final List<Trail> trails = new ArrayList<>();

    static void segment(MatrixStack.Entry m,VertexConsumer out,Vector3f a,Vector3f b,float w,int color,float fade) {
        // Crossed strips avoid a disappearing bolt when seen along either axis.
        float dx=b.x-a.x,dy=b.y-a.y,dz=b.z-a.z;
        float length=(float)Math.sqrt(dx*dx+dy*dy+dz*dz);
        if (length<1e-5f) return;
        float u=dx/length,v=dy/length,t=dz/length;
        float scale=w/(float)Math.sqrt(Math.max(.0001f,u*u+v*v));
        float x=-v*scale,y=u*scale;
        if (Math.abs(t)>.999f) {x=w;y=0;}
        for (int pass=0;pass<2;pass++) {
            float k=pass==0 ? 3.2f : 1f;
            int c=pass==0 ? ((int)(38*fade)<<24)|color : ((int)(211*fade)<<24)|(color|0x555544);
            strip(m,out,a,b,x*k,y*k,0,c);
            strip(m,out,a,b,-t*y*k,t*x*k,(u*y-v*x)*k,c);
        }
    }

    private static void strip(MatrixStack.Entry m,VertexConsumer out,Vector3f a,Vector3f b,float x,float y,float z,int c) {
        out.vertex(m,a.x-x,a.y-y,a.z-z).color(c);
        out.vertex(m,a.x+x,a.y+y,a.z+z).color(c);
        out.vertex(m,b.x+x,b.y+y,b.z+z).color(c);
        out.vertex(m,b.x-x,b.y-y,b.z-z).color(c);
        out.vertex(m,b.x-x,b.y-y,b.z-z).color(c);
        out.vertex(m,b.x+x,b.y+y,b.z+z).color(c);
        out.vertex(m,a.x+x,a.y+y,a.z+z).color(c);
        out.vertex(m,a.x-x,a.y-y,a.z-z).color(c);
    }

    static void render(WorldRenderContext ctx) {
        var client=MinecraftClient.getInstance();
        if (ctx.consumers()==null || client.options.getHideLightningFlashes().getValue()) return;
        if (client.player!=null && ctx.camera().getFocusedEntity()==client.player && !ctx.camera().isThirdPerson()) {
            var motion=Flight.rendered(client.player);
            if (motion!=null) {
                float delta=ctx.tickCounter().getTickDelta(false);
                float show=motion.reveal(delta);
                float fade=Math.max(motion.glide(delta)*.63f, (float)Math.sin(show*Math.PI));
                int age=client.player.age;
                float turbo=motion.turbo(delta);
                if (fade>.12f && (age%15<7 || show<1 || turbo>0)) {
                    var stack=ctx.matrixStack();
                    stack.push();
                    stack.multiply(ctx.camera().getRotation());
                    var win=client.getWindow();
                    float edge=(float)(Math.tan(Math.toRadians(client.options.getFov().getValue()*.5))
                            *win.getFramebufferWidth()/Math.max(1,win.getFramebufferHeight()));
                    Storm.peripheral(stack.peek(),ctx.consumers().getBuffer(EFFECT),edge,age,fade,turbo,delta);
                    stack.pop();
                }
            }
        }
        if (trails.isEmpty()) return;
        MatrixStack stack=ctx.matrixStack();
        for (Trail trail:trails) {
            var fx=trail.flash();
            float time=ctx.world().getTime()-trail.start()+ctx.tickCounter().getTickDelta(false);
            if (time<0 || time>=trail.duration()) continue;
            float age=time/10f;
            Vec3d start=fx.from().subtract(ctx.camera().getPos());
            Vector3f dir=fx.to().subtract(fx.from()).toVector3f();
            if (fx.skill()==Packets.THUNDER) {
                Rift.draw(stack,ctx.consumers(),start,time,trail.start(),false);
                Rift.draw(stack,ctx.consumers(),fx.to().subtract(ctx.camera().getPos()),time,trail.start(),true);
                if (age>=1) continue;
                start=start.add(0,1,0);
            }
            var out=ctx.consumers().getBuffer(EFFECT);
            stack.push();
            stack.translate(start.x,start.y,start.z);
            if (fx.skill()==BOOST) {
                Storm.shock(stack.peek(),out,dir,age,trail.start());
                stack.pop();
                continue;
            }
            Random r=new Random(trail.start()*55+(long)(age*5));
            boolean wind=fx.skill()==Packets.WIND;
            for (int j=0;j<4;j++) {
                Vector3f prev=new Vector3f();
                int count=Math.max(10,(int)(dir.length()*3));
                for (int i=1;i<=count;i++) {
                    float f=(float)i/count;
                    float amp=(float)Math.sin(f*Math.PI)*(j==0?.19f:.55f);
                    Vector3f point=new Vector3f(dir).mul(f);
                    if (wind) point.add((float)Math.cos(f*10+j*1.57f)*amp,(float)Math.sin(f*10+j*1.57f)*amp,0);
                    else point.add((r.nextFloat()-.5f)*amp,(r.nextFloat()-.5f)*amp,(r.nextFloat()-.5f)*amp);
                    segment(stack.peek(),out,prev,point,j==0?.026f:.012f,wind ? 0x2cfac8 : j%2==0 ? 0x5c9eff : 0xffbd43,1-age);
                    prev=point;
                }
            }
            if (fx.skill()!=Packets.THUNDER) for (int j=0;j<2;j++) {
                Vector3f prev=null;
                for (int i=0;i<=48;i++) {
                    double a=i*Math.PI/24;
                    float radius=.37f+age*1.8f;
                    var next=new Vector3f(dir).add((float)Math.cos(a)*radius,(j-.5f)*(.5f+age)+(r.nextFloat()-.5f)*.14f,(float)Math.sin(a)*radius);
                    if (prev!=null) segment(stack.peek(),out,prev,next,.014f,wind?0x43ffce:0xafcaff,1-age);
                    prev=next;
                }
            }
            stack.pop();
        }
    }
}
