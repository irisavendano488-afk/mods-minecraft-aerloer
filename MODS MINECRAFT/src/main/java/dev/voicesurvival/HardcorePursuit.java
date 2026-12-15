package dev.voicesurvival;

import net.minecraft.block.BlockState;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameRules;
import net.minecraft.world.RaycastContext;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Breaks only a nearby, breakable block directly obstructing an active hunter's target. */
public final class HardcorePursuit {
    private static final class Progress { final BlockPos pos; int ticks; Progress(BlockPos p){pos=p.toImmutable();} }
    private static final Map<UUID,Progress> BREAKING=new HashMap<>();
    private static final Identifier SPEED_ID=Identifier.of("voice_survival","hell_mob_speed");
    private HardcorePursuit() {}

    public static void tick(HostileEntity mob){
        if(!(mob.getWorld() instanceof ServerWorld world)){return;}
        GameState.mobDiedOrTick(mob);
        if(!(mob.getTarget() instanceof ServerPlayerEntity player)||!GameState.isHellActive(player)||!world.getGameRules().getBoolean(GameRules.DO_MOB_GRIEFING)){
            BREAKING.remove(mob.getUuid());return;
        }
        BlockHitResult hit=world.raycast(new RaycastContext(mob.getEyePos(),player.getEyePos(),RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,mob));
        if(hit.getType()!=HitResult.Type.BLOCK){BREAKING.remove(mob.getUuid());return;}
        BlockPos pos=hit.getBlockPos();
        if(mob.squaredDistanceTo(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5)>8.0){BREAKING.remove(mob.getUuid());return;}
        BlockState state=world.getBlockState(pos);float hardness=state.getHardness(world,pos);
        if(state.isAir()||state.hasBlockEntity()||hardness<0){BREAKING.remove(mob.getUuid());return;}
        Progress progress=BREAKING.compute(mob.getUuid(),(id,old)->old==null||!old.pos.equals(pos)?new Progress(pos):old);
        int needed=Math.max(2,Math.min(120,(int)Math.ceil(hardness*20.0)));
        progress.ticks++;
        if(progress.ticks>=needed){world.breakBlock(pos,true,mob);BREAKING.remove(mob.getUuid());}
    }

    static void applySpeed(HostileEntity mob,float multiplier){
        EntityAttributeInstance attribute=mob.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED);if(attribute==null)return;
        EntityAttributeModifier existing=attribute.getModifier(SPEED_ID);double amount=Math.max(0,multiplier-1.0);
        if(existing!=null&&Math.abs(existing.value()-amount)<.0001)return;
        if(existing!=null)attribute.removeModifier(SPEED_ID);
        attribute.addTemporaryModifier(new EntityAttributeModifier(SPEED_ID,amount,EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }
    static void removeSpeed(HostileEntity mob){EntityAttributeInstance attribute=mob.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED);if(attribute!=null)attribute.removeModifier(SPEED_ID);BREAKING.remove(mob.getUuid());}
}
