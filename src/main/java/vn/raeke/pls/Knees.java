package vn.raeke.pls;

import java.util.*;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.util.math.Direction;

/** Temporary segmented skin legs. Keep the shared vanilla parts intact for other players and layers. */
public final class Knees {
    private final Leg right=new Leg(0,16,0), left=new Leg(16,48,0);
    private final Leg rightOuter=new Leg(0,32,.25f), leftOuter=new Leg(0,48,.25f);
    private float angle;
    private static class Leg {
        final ModelPart hip,thigh,shin;
        final float padding;
        Leg(int u,int v,float pad) {
            padding=pad;
            var sides=EnumSet.of(Direction.NORTH,Direction.SOUTH,Direction.EAST,Direction.WEST);
            var top=EnumSet.copyOf(sides);
            top.add(Direction.UP);
            thigh=new ModelPart(List.of(new ModelPart.Cuboid(u,v,-2,0,-2,4,6,4,
                    pad,pad,pad,false,64,64,top)),Map.of());
            // The shoe sole has its own UV island at the original V coordinate.
            shin=new ModelPart(List.of(
                    new ModelPart.Cuboid(u,v+6,-2,-6,-2,4,6,4,pad,pad,pad,false,64,64,sides),
                    new ModelPart.Cuboid(u,v,-2,-6,-2,4,6,4,pad,pad,pad,false,64,64,Set.of(Direction.DOWN))
            ),Map.of());
            hip=new ModelPart(List.of(),Map.of("thigh",thigh,"shin",shin));
        }
        ModelPart bend(ModelPart source,float a) {
            hip.copyTransform(source);
            hip.visible=source.visible && !source.hidden;
            hip.pitch-=a*.5f;
            shin.pitch=a;
            // Rotate around y=6. Overlap the inside faces just enough for the outer edges to meet.
            float overlap=(2+padding)*(float)Math.tan(a*.5);
            shin.setPivot(0,6+6*(float)Math.cos(a),6*(float)Math.sin(a));
            thigh.yScale=shin.yScale=1+overlap/(6+padding);
            return hip;
        }
    }

    static boolean free(AbstractClientPlayerEntity p) {
        return p.getEquippedStack(EquipmentSlot.LEGS).isEmpty() && p.getEquippedStack(EquipmentSlot.FEET).isEmpty();
    }
    public void update(AbstractClientPlayerEntity p,float delta) {
        angle=0;
        var m=Flight.rendered(p);
        if (m==null || !p.isAlive() || !PhongLoiSi.wearing(p) || p.hasVehicle() || p.isSleeping() || !free(p)) return;
        var t=m.transition;
        angle=Math.min(1.19f,1.09f*t.coil(delta)+.21f*t.flare(delta)+.65f*t.kick(delta));
    }
    public Iterable<ModelPart> parts(PlayerEntityModel<?> model, Iterable<ModelPart> original) {
        if (angle<.01f) return original;
        var parts=new ArrayList<ModelPart>(12);
        for (var part:original) {
            if (part==model.leftLeg) part=left.bend(part,angle);
            else if (part==model.rightLeg) part=right.bend(part,angle);
            else if (part==model.leftPants) part=leftOuter.bend(part,angle);
            else if (part==model.rightPants) part=rightOuter.bend(part,angle);
            parts.add(part);
        }
        return parts;
    }
}
