package vn.raeke.pls;

import java.io.*;
import java.util.Random;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.*;
import net.minecraft.client.render.entity.feature.*;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import org.joml.Vector3f;

final class WingRenderer extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
    private static final RenderLayer LAYER = RenderLayer.getEntityCutoutNoCull(PhongLoiSi.id("textures/entity/wings.png"));
    private static final Mesh NEAR = new Mesh("near"), FAR = new Mesh("far");

    WingRenderer(FeatureRendererContext<AbstractClientPlayerEntity,PlayerEntityModel<AbstractClientPlayerEntity>> context) {
        super(context);
    }

    @Override public void render(MatrixStack stack, VertexConsumerProvider buffers, int light,
            AbstractClientPlayerEntity p, float limb, float amount, float partial, float age, float yaw, float pitch) {
        var motion = Flight.rendered(p);
        if (motion==null || p.isInvisible() || p.isSpectator()) return;
        float reveal=motion.reveal(partial);
        if (reveal<.002f) return;
        float unfurl=reveal*reveal*(3-2*reveal);
        MinecraftClient client = MinecraftClient.getInstance();
        double dist = client.gameRenderer.getCamera().getPos().squaredDistanceTo(p.getPos());
        float air = motion.spread(partial);
        float speed = motion.glide(partial);
        WingRig pose=motion.rig;
        pose.prepare(partial,air,speed,unfurl,motion.transition);
        stack.push();
        getContextModel().body.rotate(stack);
        stack.translate(0,.18,.20);
        boolean effects = dist < 625 && !client.options.getHideLightningFlashes().getValue();
        if (effects && reveal<1)
            Storm.seal(stack.peek(),buffers.getBuffer(Arcs.EFFECT),age,reveal);
        float size=Math.min(1f,reveal*2.8f)*(.55f+.45f*unfurl);
        stack.scale(size,size,size);
        int glow = LightmapTextureManager.pack(Math.max(10,LightmapTextureManager.getBlockLightCoordinates(light)),
                LightmapTextureManager.getSkyLightCoordinates(light));
        (dist > 144 ? FAR : NEAR).draw(stack.peek(),buffers.getBuffer(LAYER),pose,glow);
        if (effects) {
            VertexConsumer layer = buffers.getBuffer(Arcs.EFFECT);
            for (int side : new int[]{-1,1}) {
                if (air>.08f && unfurl>.12f) {
                    Vector3f tip=pose.locate(new Vector3f(),side*.478f,-.122f,-.007f);
                    Storm.discharge(stack.peek(),layer,tip,side,age,p.getId(),speed,air*unfurl,motion.turbo(partial));
                }
                Random r = new Random((long)(age/3)*341 + p.getId()*5L + side);
                for (int face : new int[]{-1,1}) {
                    int count = air > .3f ? 4 : 2;
                    for (int j=0;j<count;j++) {
                        float offset = j == 0 ? .04f : (r.nextFloat()-.5f)*.18f;
                        Vector3f prev = new Vector3f(0,0,face*.09f);
                        float reach = j == 0 ? .91f : .46f+r.nextFloat()*.51f;
                        for (int i=1;i<=24;i++) {
                            float f = reach*i/24;
                            float y = .111f + (.034f+offset)*MathHelper.sin(f*3.65f) - .196f*f*f
                                    + (r.nextFloat()-.5f)*(.025f+.023f*f);
                            Vector3f next = pose.locate(new Vector3f(), side*f*.50f,y,
                                    face*(.019f+.028f*MathHelper.sin(f*3.14f)+r.nextFloat()*.007f));
                            int color = j%2==0 ? 0xffbd46 : 0x53d9ff;
                            float width = (.006f + air*.003f)*(1-.72f*f);
                            Arcs.segment(stack.peek(),layer,prev,next,width,color,.9f);
                            if (r.nextFloat()<.085f) {
                                float slope=(r.nextFloat()-.5f)*.13f;
                                Vector3f twig=next;
                                for (int k=0;k<5;k++) {
                                    Vector3f tip=new Vector3f(twig).add(side*(.042f+r.nextFloat()*.055f),
                                            slope+(r.nextFloat()-.5f)*.09f,-face*.009f);
                                    Arcs.segment(stack.peek(),layer,twig,tip,width*(.63f-.08f*k),color,.84f);
                                    twig=tip;
                                }
                            }
                            prev=next;
                        }
                    }
                }
            }
        }
        stack.pop();
    }

    private static final class Mesh {
        final float[] data;
        final Vector3f[] pos,norm;
        final int[] order;
        Mesh(String name) {
            String path="/assets/phongloisi/models/"+name+".bin";
            try (DataInputStream in=new DataInputStream(new BufferedInputStream(WingRenderer.class.getResourceAsStream(path)))) {
                int size=in.readInt(), indices=in.readInt();
                data=new float[size*8];
                pos=new Vector3f[size];
                norm=new Vector3f[size];
                for (int i=0;i<data.length;i++) data[i]=in.readFloat();
                for (int i=0;i<size;i++) {
                    pos[i]=new Vector3f();
                    norm[i]=new Vector3f();
                }
                // Minecraft entity layers use quads. A duplicate final corner leaves one triangle.
                order=new int[indices/3*4];
                for (int i=0;i<order.length;i+=4) {
                    order[i]=in.readUnsignedShort();
                    order[i+1]=in.readUnsignedShort();
                    order[i+2]=order[i+3]=in.readUnsignedShort();
                }
            } catch (IOException e) { throw new UncheckedIOException(e); }
        }
        void draw(MatrixStack.Entry matrix,VertexConsumer out,WingRig pose,int light) {
            for (int i=0;i<pos.length;i++) {
                int j=i*8;
                pose.skin(pos[i],norm[i],data[j],data[j+1],data[j+2],data[j+5],data[j+6],data[j+7]);
                pos[i].mulPosition(matrix.getPositionMatrix());
                norm[i].mul(matrix.getNormalMatrix()).normalize();
            }
            for (int i:order) {
                Vector3f p=pos[i],n=norm[i];
                out.vertex(p.x,p.y,p.z,0xffffffff,data[i*8+3],data[i*8+4],OverlayTexture.DEFAULT_UV,light,n.x,n.y,n.z);
            }
        }
    }
}
