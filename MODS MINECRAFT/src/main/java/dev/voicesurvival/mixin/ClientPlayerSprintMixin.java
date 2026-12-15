package dev.voicesurvival.mixin;

import dev.voicesurvival.client.VoiceSurvivalClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.entity.effect.StatusEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Keeps the vanilla sprint checks, except blindness must not disable sprint in Hell. */
@Mixin(ClientPlayerEntity.class)
public abstract class ClientPlayerSprintMixin {
    @Redirect(
        method = "canStartSprinting",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/network/ClientPlayerEntity;hasStatusEffect(Lnet/minecraft/registry/entry/RegistryEntry;)Z"
        )
    )
    private boolean voiceSurvival$sprintDespiteHellBlindness(ClientPlayerEntity player, RegistryEntry<StatusEffect> effect) {
        if (VoiceSurvivalClient.hellTicks > 0 && effect.equals(StatusEffects.BLINDNESS)) return false;
        return player.hasStatusEffect(effect);
    }
}
