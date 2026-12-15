package dev.voicesurvival;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/** Server-spawned, passive actor for the once-per-world dragon victory scene. */
public final class FinalNpcEntity extends PathAwareEntity {
    private static final TrackedData<Integer> PHASE = DataTracker.registerData(FinalNpcEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer> PHASE_TICKS = DataTracker.registerData(FinalNpcEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final int DESCENDING=0, ROSE=1, SPEECH=2, IDLE=3;
    private int phaseTicks;
    private double landingX,landingY,landingZ;

    public FinalNpcEntity(EntityType<? extends PathAwareEntity> type, World world) { super(type, world); this.setNoGravity(true); this.setPersistent(); this.experiencePoints=0; }
    @Override protected void initGoals() { }
    @Override protected void initDataTracker(DataTracker.Builder builder) { super.initDataTracker(builder);builder.add(PHASE,DESCENDING);builder.add(PHASE_TICKS,0); }
    @Override public boolean damage(net.minecraft.entity.damage.DamageSource source,float amount){return false;}
    @Override public boolean isPushable(){return false;}
    @Override public boolean canHit(){return false;}
    @Override public void tick(){
        super.tick();if(getWorld().isClient())return;
        PlayerEntity target=getWorld().getClosestPlayer(this,128);if(target!=null){float desired=(float)(MathHelper.atan2(target.getZ()-getZ(),target.getX()-getX())*57.295776)-90;setYaw(approach(getYaw(),desired,3.0f));setBodyYaw(getYaw());setHeadYaw(getYaw());}
        int phase=dataTracker.get(PHASE);phaseTicks++;
        if(phase==DESCENDING){double dx=landingX-getX(),dz=landingZ-getZ();double horizontal=Math.sqrt(dx*dx+dz*dz);double nx=horizontal>.12?getX()+dx/horizontal*.055:landingX,nz=horizontal>.12?getZ()+dz/horizontal*.055:landingZ;double ny=getY()>landingY+.12?getY()-.12:landingY;setPosition(nx,ny,nz);if(horizontal<=.12&&getY()<=landingY+.12){setPosition(landingX,landingY,landingZ);dataTracker.set(PHASE,ROSE);phaseTicks=0;}}
        else if(phase==ROSE&&phaseTicks>=80){net.minecraft.world.World w=getWorld();if(w instanceof net.minecraft.server.world.ServerWorld sw){var item=new net.minecraft.entity.ItemEntity(sw,getX()+getRotationVector().x,getY()+.8,getZ()+getRotationVector().z,new net.minecraft.item.ItemStack(net.minecraft.item.Items.POPPY));item.setVelocity(getRotationVector().multiply(.16).add(0,.12,0));sw.spawnEntity(item);}dataTracker.set(PHASE,SPEECH);phaseTicks=0;}
        dataTracker.set(PHASE_TICKS,phaseTicks);
    }
    public int phase(){return dataTracker.get(PHASE);} public int phaseTicks(){return dataTracker.get(PHASE_TICKS);}
    public void setLanding(double x,double y,double z){landingX=x;landingY=y;landingZ=z;}
    private static float approach(float a,float b,float step){float d=MathHelper.wrapDegrees(b-a);return a+MathHelper.clamp(d,-step,step);}
    @Override public void readCustomDataFromNbt(NbtCompound n){super.readCustomDataFromNbt(n);dataTracker.set(PHASE,n.getInt("ScenePhase"));phaseTicks=n.getInt("SceneTicks");dataTracker.set(PHASE_TICKS,phaseTicks);landingX=n.getDouble("LandingX");landingY=n.getDouble("LandingY");landingZ=n.getDouble("LandingZ");}
    @Override public void writeCustomDataToNbt(NbtCompound n){super.writeCustomDataToNbt(n);n.putInt("ScenePhase",phase());n.putInt("SceneTicks",phaseTicks);n.putDouble("LandingX",landingX);n.putDouble("LandingY",landingY);n.putDouble("LandingZ",landingZ);}
}
