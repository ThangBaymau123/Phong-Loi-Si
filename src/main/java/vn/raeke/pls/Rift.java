package vn.raeke.pls;

import java.io.*;
import java.util.Random;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.*;
import org.joml.Vector3f;

/** Broken mirror, anchored in world space at the two server-approved feet positions. */
final class Rift {
    static final int LIFE=34;
    private static final Shard[] shards;
    static {
        try (var in=new DataInputStream(new BufferedInputStream(Rift.class.getResourceAsStream("/assets/phongloisi/models/rift.bin")))) {
            shards=new Shard[in.readUnsignedShort()];
            for (int i=0;i<shards.length;i++) shards[i]=new Shard(in);
        } catch (IOException e) {throw new UncheckedIOException(e);}
    }
    private static final class Shard {
        final Vector3f[] points;
        final Vector3f pivot=new Vector3f();
        final int[] indices,color;
        Shard(DataInputStream in) throws IOException {
            points=new Vector3f[in.readUnsignedShort()];
            color=new int[in.readUnsignedShort()];
            indices=new int[color.length*3];
            for (int j=0;j<points.length;j++) {
                points[j]=new Vector3f(in.readFloat(),in.readFloat(),in.readFloat());
                pivot.add(points[j]);
            }
            pivot.div(points.length);
            for (var v:points) v.sub(pivot);
            for (int j=0;j<indices.length;j++) indices[j]=in.readUnsignedShort();
            for (int j=0;j<color.length;j++) color[j]=(in.readUnsignedByte()<<16)|(in.readUnsignedByte()<<8)|in.readUnsignedByte();
        }
        void draw(MatrixStack stack,VertexConsumer out,float time,float pulse,int seed) {
            float phase=seed*2.39996f, drift=.5f+.5f*MathHelper.sin(phase*5.31f);
            float lift=(.08f+drift*drift*.52f)*pulse;
            float spread=.74f+pulse*(.12f+drift*.52f);
            stack.push();
            stack.translate(pivot.x*spread,pivot.y+lift*(.77f+.23f*MathHelper.sin(phase+time*.34f)),pivot.z*spread);
            stack.multiply(RotationAxis.POSITIVE_X.rotation(lift*MathHelper.cos(phase)*1.23f));
            stack.multiply(RotationAxis.POSITIVE_Z.rotation(lift*MathHelper.sin(phase)*1.5f));
            float scale=.31f+.43f*drift;
            stack.scale(scale,scale,scale);
            var m=stack.peek();
            int alpha=(int)(225*pulse)<<24;
            for (int j=0;j<color.length;j++) {
                int c=alpha|color[j];
                for (int k=0;k<4;k++) {
                    var pt=points[indices[j*3+Math.min(2,k)]];
                    out.vertex(m,pt.x,pt.y,pt.z).color(c);
                }
            }
            stack.pop();
        }
    }
    private static float ease(float f) {
        f=Math.clamp(f,0f,1f);
        return f*f*(3-2*f);
    }
    static void draw(MatrixStack stack,VertexConsumerProvider buffers,Vec3d center,float time,long seed,boolean exit) {
        if (center.lengthSquared()>64*64) return;
        float pulse=ease((time+1)/5f)*ease((LIFE-time)/14f);
        if (pulse<.01f) return;
        stack.push();
        stack.translate(center.x,center.y+.028,center.z);
        float spin=(exit?-1:1)*(.24f*ease(time/18f)+.5f*(1-pulse));
        stack.multiply(RotationAxis.POSITIVE_Y.rotation(spin+(seed%23)*.43f));
        float size=.24f+.76f*pulse;
        stack.scale(size,size,size);
        VertexConsumer dark=buffers.getBuffer(RenderLayer.getDebugQuads());
        int violet=exit?0x7443fa:0x3b23b9;
        // A broken, nearly black aperture between the moving fragments.
        var m=stack.peek();
        for(int i=0;i<36;i++) {
            Vector3f a=edge(i),b=edge(i+1);
            dark.vertex(m,0,.001f,0).color(((int)(255*pulse)<<24)|0x070416);
            dark.vertex(m,a.x,.017f,a.z).color(((int)(245*pulse)<<24)|violet);
            dark.vertex(m,b.x,.017f,b.z).color(((int)(245*pulse)<<24)|violet);
            dark.vertex(m,0,.001f,0).color(((int)(255*pulse)<<24)|0x070416);
        }
        // Split the floor into jagged channels and trace both lips after drawing the glass.
        fissures(m,dark,seed,pulse,exit,false);
        for (int i=0;i<shards.length;i++) shards[i].draw(stack,dark,time,pulse,i+(exit?9:0));
        VertexConsumer out=buffers.getBuffer(Arcs.EFFECT);
        int hot=exit?0x3eeeff:0xdc79ff;
        fissures(m,out,seed,pulse,exit,true);
        for (int i=0;i<36;i++) Arcs.segment(m,out,edge(i),edge(i+1),.022f,hot,pulse);
        Random r=new Random(seed+(exit?71:0));
        for (int j=0;j<8;j++) {
            float a=(j+r.nextFloat()*.5f)*6.283185f/13;
            float reach=1.36f+r.nextFloat()*1.18f;
            float x=MathHelper.cos(a),z=MathHelper.sin(a);
            Vector3f prev=new Vector3f(x*.38f,.055f,z*.38f);
            for (int i=1;i<=9;i++) {
                float f=i/9f,d=f*reach,spread=(r.nextFloat()-.5f)*.34f;
                var next=new Vector3f(d*x-z*spread,.053f+r.nextFloat()*.049f,d*z+x*spread);
                float w=(1.13f-f)*.014f;
                Arcs.segment(m,out,prev,next,w, j%3==0?0xffcb66:hot,pulse);
                if (i==4 || i==6) {
                    var branch=new Vector3f(next);
                    for (int k=0;k<4;k++) {
                        float side=(i==4?1:-1)*(.08f+r.nextFloat()*.16f);
                        var twig=new Vector3f(branch).add(x*.10f-z*side,.007f,z*.10f+x*side);
                        Arcs.segment(m,out,branch,twig,w*(.68f-.14f*k),0x9780ff,pulse);
                        branch=twig;
                    }
                }
                prev=next;
            }
            float h=((time*.067f+j*.313f)%1);
            var spark=new Vector3f(x*(.65f+h*.74f),.12f+h*1.54f,z*(.65f+h*.74f));
            Arcs.segment(m,out,spark,new Vector3f(spark).add(.025f*x,.13f,.025f*z),.018f,hot,pulse*(1-h));
        }
        stack.pop();
    }
    private static void fissures(MatrixStack.Entry m,VertexConsumer out,long seed,float pulse,boolean exit,boolean glow) {
        Random rng=new Random(seed*377+52);
        int tone=exit?0x38cfff:0xcd53ff;
        int dark=((int)(250*pulse)<<24)|0x06051a;
        for(int j=0;j<9;j++) {
            float angle=(j+rng.nextFloat()*.65f)*6.283185f/9;
            float x=MathHelper.cos(angle),z=MathHelper.sin(angle);
            float length=(j%3==0?3.28f:2.12f)+.64f*rng.nextFloat();
            var prev=new Vector3f(x*.28f,.024f,z*.28f);
            float before=.17f;
            for (int i=1;i<=11;i++) {
                float f=i/11f,r=.28f+f*length;
                float shift=(rng.nextFloat()-.5f)*.53f;
                var next=new Vector3f(x*r-z*shift,.024f,z*r+x*shift);
                float width=(1-f)*(.05f+.12f*rng.nextFloat());
                var a=new Vector3f(prev).add(z*before,0,-x*before);
                var b=new Vector3f(prev).add(-z*before,0,x*before);
                var c=new Vector3f(next).add(-z*width,0,x*width);
                var d=new Vector3f(next).add(z*width,0,-x*width);
                if (glow) {
                    Arcs.segment(m,out,a,d,.009f+.01f*(1-f),tone,pulse);
                    Arcs.segment(m,out,b,c,.008f+.008f*(1-f),0x8b5cff,pulse*.88f);
                    if (i==5 || i==8) {
                        var end=new Vector3f(next).add(x*.42f-z*.51f,0,z*.42f+x*.51f);
                        Arcs.segment(m,out,c,end,.011f,tone,pulse);
                        Arcs.segment(m,out,end,new Vector3f(end).add(x*.42f,0,z*.42f),.006f,tone,pulse);
                    }
                } else {
                    out.vertex(m,a.x,a.y,a.z).color(dark);
                    out.vertex(m,b.x,b.y,b.z).color(dark);
                    out.vertex(m,c.x,c.y,c.z).color(dark);
                    out.vertex(m,d.x,d.y,d.z).color(dark);
                }
                before=width;
                prev=next;
            }
        }
    }
    private static Vector3f edge(int i) {
        float a=i*6.283185f/36;
        float d=(i%2==0?.41f:.78f)+.12f*MathHelper.sin(5*a);
        return new Vector3f(d*MathHelper.cos(a),.035f,d*MathHelper.sin(a));
    }
}
