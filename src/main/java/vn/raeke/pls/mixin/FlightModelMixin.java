package vn.raeke.pls.mixin;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vn.raeke.pls.Flight;
import vn.raeke.pls.Knees;
import net.minecraft.client.model.ModelPart;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerEntityModel.class)
abstract class FlightModelMixin {
    @Unique private final Knees phongloisi$knees=new Knees();

    @Inject(method="getBodyParts",at=@At("RETURN"),cancellable=true)
    private void phongloisi$bend(CallbackInfoReturnable<Iterable<ModelPart>> cir) {
        var original=cir.getReturnValue();
        var parts=phongloisi$knees.parts((PlayerEntityModel<?>)(Object)this,original);
        if(parts!=original) cir.setReturnValue(parts);
    }

    @Inject(method="setAngles(Lnet/minecraft/entity/LivingEntity;FFFFF)V",at=@At("TAIL"))
    private void phongloisi$streamline(LivingEntity entity,float limb,float amount,float age,
                                        float yaw,float pitch,CallbackInfo ci) {
        if (entity instanceof AbstractClientPlayerEntity pilot) {
            Flight.pose(pilot,(PlayerEntityModel<?>)(Object)this,age-pilot.age);
            phongloisi$knees.update(pilot,Math.clamp(age-pilot.age,0f,1f));
        }
    }
}
