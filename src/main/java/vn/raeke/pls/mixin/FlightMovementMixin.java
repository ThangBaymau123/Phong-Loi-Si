package vn.raeke.pls.mixin;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vn.raeke.pls.Flight;

@Mixin(PlayerEntity.class)
abstract class FlightMovementMixin {
    @Inject(method="travel",at=@At("HEAD"),cancellable=true)
    private void phongloisi$travel(Vec3d input, CallbackInfo ci) {
        if ((Object)this instanceof ClientPlayerEntity pilot && Flight.move(pilot)) ci.cancel();
    }
}
