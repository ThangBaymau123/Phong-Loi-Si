package vn.raeke.pls;

import java.util.Random;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import org.joml.Vector3f;

/** All paths are computed in the wing frame so that banking also tilts the discharge. */
final class Storm {
    private static final int GOLD=0xffa52e, ICE=0x41beff, LILAC=0xad82ff;

    static void peripheral(MatrixStack.Entry m,VertexConsumer out,float edge,int age,float fade,float turbo,float delta) {
        Random r=new Random(age/3);
        for (int side:new int[]{-1,1}) {
            if (turbo>0) {
                for (int i=0;i<9;i++) {
                    float f=((age+delta)*.15f+i*.382f)%1f;
                    float x=side*edge*(.58f+.68f*f);
                    float h=edge*(i-4)*.105f*(.7f+f);
                    Vector3f head=new Vector3f(x,h,-1);
                    Arcs.segment(m,out,head,new Vector3f(x*1.21f,h*1.21f,-1),
                            .0017f,turbo>.5f && i%3==1?GOLD:ICE,turbo*(1-f)*.69f);
                }
            }
            float y=(r.nextFloat()-.5f)*.39f;
            Vector3f a=new Vector3f(side*edge*1.1f,y-.15f,-1);
            Vector3f b=new Vector3f(side*edge*.79f,y,-1);
            Vector3f c=new Vector3f(side*edge*1.05f,y+.18f,-1);
            bolt(m,out,a,b,r,.0028f,fade,ICE,14,.037f);
            bolt(m,out,b,c,r,.0019f,fade,GOLD,11,.045f);
        }
    }

    static void shock(MatrixStack.Entry m,VertexConsumer out,Vector3f dir,float age,long seed) {
        dir.normalize();
        var right=dir.cross(Math.abs(dir.y)>.96f?new Vector3f(1,0,0):new Vector3f(0,1,0),new Vector3f()).normalize();
        var up=new Vector3f(dir).cross(right);
        Random random=new Random(seed);
        for (int layer=0;layer<2;layer++) {
            float radius=(.56f+3.15f*(1-(1-age)*(1-age)))*(1-.18f*layer);
            Vector3f prev=null;
            for (int i=0;i<=64;i++) {
                float a=i*.09817477f+age*2;
                float d=radius*(1+(random.nextFloat()-.5f)*.09f);
                var point=new Vector3f(dir).mul(age*2.6f-layer*.48f+random.nextFloat()*.13f)
                        .fma(d*MathHelper.cos(a),right).fma(d*MathHelper.sin(a),up);
                if (prev!=null) Arcs.segment(m,out,prev,point,layer==0?.032f:.018f,layer==0?ICE:GOLD,1-age);
                if(i%8==2) {
                    var ray=new Vector3f(point).mul(1.31f).fma(-1.5f,dir);
                    bolt(m,out,point,ray,random,.026f,.94f*(1-age),LILAC,7,.19f);
                }
                prev=point;
            }
        }
    }

    static void seal(MatrixStack.Entry m,VertexConsumer out,float age,float progress) {
        float pulse=MathHelper.sin(progress*3.141593f);
        float radius=.11f+.69f*progress;
        Random r=new Random((long)(age*.65f)*313L);
        for (int ring=0;ring<2;ring++) {
            int color=ring==0?GOLD:ICE;
            Vector3f prev=null;
            for(int i=0;i<=44;i++) {
                float a=i*6.283185f/44+age*(ring==0?.25f:-.29f);
                float d=radius*(ring==0?1:.78f)+r.nextFloat()*.038f;
                Vector3f point=new Vector3f(MathHelper.cos(a)*d,MathHelper.sin(a)*d,.1f+ring*.065f);
                if(prev!=null) Arcs.segment(m,out,prev,point,.014f,color,pulse);
                if (i%11==1) {
                    var focus=new Vector3f(0,0,.05f);
                    bolt(m,out,focus,point,r,.016f,pulse,color,8,.076f);
                    var ray=new Vector3f(point).mul(1.57f);
                    bolt(m,out,point,ray,r,.01f,pulse,color,5,.062f);
                }
                prev=point;
            }
        }
    }

    static void discharge(MatrixStack.Entry m,VertexConsumer out,Vector3f tip,int side,float age,
                          int id,float glide,float opacity,float boost) {
        int phase=(int)(age+id%47+side*7);
        Random r=new Random((long)(phase/3)*7589+side);
        float pulse=.5f+.5f*MathHelper.cos((age+side)*.42f);
        float charge=opacity*(.68f+.3f*pulse);
        int color=side>0?ICE:GOLD;
        // Farther from the tip, split each filament and fade the branches into the slipstream.
        for (int line=0;line<(boost>.06f?4:2);line++) {
            float len=(.82f+glide*3.8f+7.5f*boost)*(1-line*.155f)*(.78f+r.nextFloat()*.38f);
            Vector3f prev=new Vector3f(tip);
            for(int i=1;i<=27;i++) {
                float f=i/27f;
                float a=f*9+line*2.09f-age*.43f;
                float swirl=(.041f+f*(.23f+boost*.62f))*MathHelper.sin(f*3.141593f);
                float flow=len*f;
                float jitter=.08f+.105f*f;
                Vector3f next=new Vector3f(tip).add(
                    side*(.47f*f-.84f*glide*f*f)+MathHelper.sin(a)*swirl+(r.nextFloat()-.5f)*jitter,
                    flow*(.30f+.65f*glide)+(r.nextFloat()-.5f)*jitter,
                    flow*(.87f-.62f*glide)+MathHelper.cos(a)*swirl+(r.nextFloat()-.5f)*jitter);
                float w=(line==0?.017f:.009f)*(1-.85f*f)*(1+boost*1.04f)*(line<2?1:boost);
                int tone=line==0?color:line==1?LILAC:line==2?GOLD:ICE;
                Arcs.segment(m,out,prev,next,w,tone,charge*(1-f*f));
                if (r.nextFloat()<.16f) {
                    var branch=new Vector3f(next).add(side*(r.nextFloat()-.33f)*.84f,.22f+glide*.55f,(r.nextFloat()-.38f)*.66f);
                    bolt(m,out,next,branch,r,w*.65f,charge*(1-f),tone,6,.115f);
                }
                prev=next;
            }
        }
        if (Math.floorMod(phase,21)<5 || boost>.34f) {
            var root=new Vector3f(side*.09f,.05f,.23f);
            var apex=new Vector3f(tip).mul(.53f).add(0,-.16f,.48f);
            bolt(m,out,root,apex,r,.033f,opacity,GOLD,12,.22f);
            bolt(m,out,apex,tip,r,.024f,opacity,ICE,12,.22f);
        }
    }

    private static void bolt(MatrixStack.Entry m,VertexConsumer out,Vector3f from,Vector3f to,
                             Random r,float width,float intensity,int color,int steps,float jitter) {
        Vector3f prev=from;
        for(int i=1;i<=steps;i++) {
            float f=(float)i/steps;
            Vector3f point=new Vector3f(from).lerp(to,f);
            if (i!=steps) point.add((r.nextFloat()-.5f)*jitter,(r.nextFloat()-.5f)*jitter,(r.nextFloat()-.5f)*jitter);
            Arcs.segment(m,out,prev,point,width*(1-.58f*f),color,intensity);
            prev=point;
        }
    }
}
