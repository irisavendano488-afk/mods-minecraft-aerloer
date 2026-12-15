package dev.voicesurvival;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.util.Identifier;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.minecraft.entity.mob.MobEntity;

public class VoiceSurvival implements ModInitializer {
 public static final String MOD_ID="voice_survival";
 public static final EntityType<FinalNpcEntity> FINAL_NPC=Registry.register(Registries.ENTITY_TYPE,Identifier.of(MOD_ID,"final_npc"),FabricEntityTypeBuilder.create(SpawnGroup.MISC,FinalNpcEntity::new).dimensions(net.minecraft.entity.EntityDimensions.fixed(.6f,1.8f)).trackRangeBlocks(128).trackedUpdateRate(1).build());
 public record Voice(boolean speaking) implements CustomPayload { public static final Id<Voice> ID=new Id<>(Identifier.of(MOD_ID,"voice")); public static final PacketCodec<RegistryByteBuf,Voice> CODEC=PacketCodec.tuple(PacketCodecs.BOOL,Voice::speaking,Voice::new); public Id<? extends CustomPayload> getId(){return ID;} }
 public record State(int remaining,int deaths,boolean hardcore,int limit,int cooldown,boolean speaking,boolean micError,int hellTicks,int deathThreshold,int hellMinutes,float mobSpeed,boolean deleteConsent,boolean cutsceneActive,int huntTicks) implements CustomPayload { public static final Id<State> ID=new Id<>(Identifier.of(MOD_ID,"state")); public static final PacketCodec<RegistryByteBuf,State> CODEC=PacketCodec.of((v,b)->{b.writeVarInt(v.remaining);b.writeVarInt(v.deaths);b.writeBoolean(v.hardcore);b.writeVarInt(v.limit);b.writeVarInt(v.cooldown);b.writeBoolean(v.speaking);b.writeBoolean(v.micError);b.writeVarInt(v.hellTicks);b.writeVarInt(v.deathThreshold);b.writeVarInt(v.hellMinutes);b.writeFloat(v.mobSpeed);b.writeBoolean(v.deleteConsent);b.writeBoolean(v.cutsceneActive);b.writeVarInt(v.huntTicks);},b->new State(b.readVarInt(),b.readVarInt(),b.readBoolean(),b.readVarInt(),b.readVarInt(),b.readBoolean(),b.readBoolean(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readFloat(),b.readBoolean(),b.readBoolean(),b.readVarInt())); public Id<? extends CustomPayload> getId(){return ID;} }
 public record Config(int limit,int cooldown,int deathThreshold,int hellMinutes,float mobSpeed,boolean reset,boolean deleteConsent) implements CustomPayload { public static final Id<Config> ID=new Id<>(Identifier.of(MOD_ID,"config")); public static final PacketCodec<RegistryByteBuf,Config> CODEC=PacketCodec.of((v,b)->{b.writeVarInt(v.limit);b.writeVarInt(v.cooldown);b.writeVarInt(v.deathThreshold);b.writeVarInt(v.hellMinutes);b.writeFloat(v.mobSpeed);b.writeBoolean(v.reset);b.writeBoolean(v.deleteConsent);},b->new Config(b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readFloat(),b.readBoolean(),b.readBoolean())); public Id<? extends CustomPayload> getId(){return ID;} }
 public record FinalLoss() implements CustomPayload {public static final Id<FinalLoss> ID=new Id<>(Identifier.of(MOD_ID,"final_loss"));public static final PacketCodec<RegistryByteBuf,FinalLoss> CODEC=PacketCodec.unit(new FinalLoss());public Id<? extends CustomPayload> getId(){return ID;}}
 public void onInitialize(){FabricDefaultAttributeRegistry.register(FINAL_NPC,MobEntity.createMobAttributes().build());PayloadTypeRegistry.playC2S().register(Voice.ID,Voice.CODEC);PayloadTypeRegistry.playC2S().register(Config.ID,Config.CODEC);PayloadTypeRegistry.playS2C().register(State.ID,State.CODEC);PayloadTypeRegistry.playS2C().register(FinalLoss.ID,FinalLoss.CODEC);ServerPlayNetworking.registerGlobalReceiver(Voice.ID,(p,c)->c.server().execute(()->GameState.of(c.server()).voice(c.player(),p.speaking())));ServerPlayNetworking.registerGlobalReceiver(Config.ID,(p,c)->c.server().execute(()->{if(c.server().isSingleplayer()||c.player().hasPermissionLevel(2))GameState.of(c.server()).setConfig(c.server(),p);}));ServerTickEvents.END_SERVER_TICK.register(GameState::tick);ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer,newPlayer,alive)->GameState.respawn(newPlayer));ServerLivingEntityEvents.AFTER_DEATH.register((entity,source)->{if(entity instanceof net.minecraft.server.network.ServerPlayerEntity p)GameState.playerDied(p);});ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player,from,to)->GameState.playerChangedWorld(player,from,to));ServerLifecycleEvents.SERVER_STOPPED.register(GameState::serverStopped);}
}
