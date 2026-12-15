package dev.voicesurvival.mixin;

import net.minecraft.world.level.LevelInfo;
import net.minecraft.world.level.LevelProperties;
import dev.voicesurvival.accessor.MutableHardcoreProperties;
import dev.voicesurvival.accessor.MutableLevelInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LevelProperties.class)
public abstract class LevelPropertiesMixin implements MutableHardcoreProperties {
    @Shadow private LevelInfo levelInfo;
    @Override @Unique public void voiceSurvival$setHardcore(boolean value){((MutableLevelInfo)(Object)levelInfo).voiceSurvival$setHardcore(value);}
}
