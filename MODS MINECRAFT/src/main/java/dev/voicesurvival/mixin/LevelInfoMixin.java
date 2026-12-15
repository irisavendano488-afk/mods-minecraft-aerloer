package dev.voicesurvival.mixin;

import net.minecraft.world.level.LevelInfo;
import dev.voicesurvival.accessor.MutableLevelInfo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LevelInfo.class)
public abstract class LevelInfoMixin implements MutableLevelInfo {
    @Shadow @Final @Mutable private boolean hardcore;
    @Override @Unique public void voiceSurvival$setHardcore(boolean value){hardcore=value;}
}
