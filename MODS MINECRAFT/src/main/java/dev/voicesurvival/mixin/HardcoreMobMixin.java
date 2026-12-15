package dev.voicesurvival.mixin;

import dev.voicesurvival.HardcorePursuit;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MobEntity.class)
public abstract class HardcoreMobMixin {
    @Inject(method="tick",at=@At("TAIL"))
    private void voiceSurvival$breakPursuitObstacle(CallbackInfo ci){
        if((Object)this instanceof HostileEntity hostile)HardcorePursuit.tick(hostile);
    }
}
