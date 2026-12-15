package dev.voicesurvival;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.util.Identifier;
import net.minecraft.util.WorldSavePath;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateManager;
import net.minecraft.world.World;
import net.minecraft.world.Heightmap;
import net.minecraft.entity.boss.dragon.EnderDragonFight;
import net.minecraft.entity.ItemEntity;
import dev.voicesurvival.accessor.MutableHardcoreProperties;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Server-owned player timers, Hell sessions, and world-scoped mod settings. */
public final class GameState extends PersistentState {
    private static final Type<GameState> TYPE=new Type<>(GameState::new,GameState::new,null);
    private static final int TICKS_PER_SECOND=20;
    private static final Identifier MOD_SPEED_ID=Identifier.of(VoiceSurvival.MOD_ID,"hell_mob_speed");
    private static final Map<MinecraftServer,Path> PENDING_WORLD_DELETIONS=new ConcurrentHashMap<>();
    private final Map<UUID,PlayerState> players=new HashMap<>();
    private final List<WallBlock> walls=new ArrayList<>();
    private final Map<String,Boolean> previousDaylightCycle=new HashMap<>();
    private final Map<String,Long> previousWorldTime=new HashMap<>();
    private int limit=30,cooldown=5,deathThreshold=3,hellMinutes=5,tick,originalDifficulty=Difficulty.NORMAL.getId();
    private float mobSpeed=2.0f;
    private boolean deleteConsent,globalHellSettingsSaved,originalDifficultyLocked,originalHardcore,worldDeletionPending;
    private int shutdownDelay;
    private UUID finalLoser;
    private boolean eggCountdownStarted,sceneActive,sceneComplete;
    private int eggCountdown;
    private UUID sceneNpc;
    private final Set<UUID> sceneParticipants=new HashSet<>(),sceneExited=new HashSet<>();

    private static final class PlayerState {
        int remaining=600,silence,deaths,hellTicks,spawnDelay,wallDelay,previousGameMode=GameMode.SURVIVAL.getId();
        boolean speaking,hardcore,triggered,lost,hellCleanupPending;
        StatusEffectInstance previousBlindness;
    }
    private record WallBlock(UUID owner,String dimension,long packedPos){}
    private GameState(){}
    private GameState(NbtCompound n,RegistryWrapper.WrapperLookup lookup){
        limit=clamp(n.getInt("limit"),5,60);cooldown=clamp(n.getInt("cooldown"),1,15);deathThreshold=clamp(n.getInt("deathThreshold"),1,10);hellMinutes=clamp(n.getInt("hellMinutes"),1,30);mobSpeed=clamp(n.getFloat("mobSpeed"),1f,5f);deleteConsent=n.getBoolean("deleteConsent");
        globalHellSettingsSaved=n.getBoolean("globalHellSettingsSaved");originalDifficulty=clamp(n.getInt("originalDifficulty"),0,3);originalDifficultyLocked=n.getBoolean("originalDifficultyLocked");originalHardcore=n.getBoolean("originalHardcore");worldDeletionPending=n.getBoolean("worldDeletionPending");shutdownDelay=n.getInt("shutdownDelay");
        NbtCompound all=n.getCompound("players");for(String key:all.getKeys())try{NbtCompound d=all.getCompound(key);PlayerState p=new PlayerState();p.remaining=Math.max(0,d.getInt("remaining"));p.deaths=Math.max(0,d.getInt("deaths"));p.hardcore=d.getBoolean("hardcore");p.hellTicks=Math.max(0,d.getInt("hellTicks"));p.spawnDelay=d.getInt("spawnDelay");p.wallDelay=d.getInt("wallDelay");p.previousGameMode=d.getInt("previousGameMode");p.lost=d.getBoolean("lost");p.hellCleanupPending=d.getBoolean("hellCleanupPending");players.put(UUID.fromString(key),p);}catch(Exception ignored){}
        if(n.containsUuid("finalLoser"))finalLoser=n.getUuid("finalLoser");
        eggCountdownStarted=n.getBoolean("eggCountdownStarted");eggCountdown=n.getInt("eggCountdown");sceneActive=n.getBoolean("sceneActive");sceneComplete=n.getBoolean("sceneComplete");if(n.containsUuid("sceneNpc"))sceneNpc=n.getUuid("sceneNpc");readUuidSet(n.getList("sceneParticipants",10),sceneParticipants);readUuidSet(n.getList("sceneExited",10),sceneExited);
        NbtList wallList=n.getList("walls",10);for(int i=0;i<wallList.size();i++){NbtCompound w=wallList.getCompound(i);try{walls.add(new WallBlock(w.getUuid("owner"),w.getString("dimension"),w.getLong("pos")));}catch(Exception ignored){}}
        NbtCompound rules=n.getCompound("previousDaylightCycle");for(String key:rules.getKeys())previousDaylightCycle.put(key,rules.getBoolean(key));NbtCompound times=n.getCompound("previousWorldTime");for(String key:times.getKeys())previousWorldTime.put(key,times.getLong(key));
    }
    static GameState of(MinecraftServer s){PersistentStateManager m=s.getOverworld().getPersistentStateManager();return m.getOrCreate(TYPE,"voice_survival");}
    private static int clamp(int x,int a,int b){return Math.max(a,Math.min(x,b));}
    private static float clamp(float x,float a,float b){return Math.max(a,Math.min(x,b));}
    private static void readUuidSet(NbtList list,Set<UUID> out){for(int i=0;i<list.size();i++)try{out.add(list.getCompound(i).getUuid("id"));}catch(Exception ignored){}}

    void setConfig(MinecraftServer server,VoiceSurvival.Config c){
        if(c.reset()){limit=30;cooldown=5;deathThreshold=3;hellMinutes=5;mobSpeed=2f;deleteConsent=false;}
        else{limit=clamp(c.limit(),5,60);cooldown=clamp(c.cooldown(),1,15);deathThreshold=clamp(c.deathThreshold(),1,10);hellMinutes=clamp(c.hellMinutes(),1,30);mobSpeed=clamp(c.mobSpeed(),1f,5f);deleteConsent=server.isSingleplayer()&&c.deleteConsent();}
        for(PlayerState p:players.values())p.remaining=Math.min(p.remaining,limit*TICKS_PER_SECOND);markDirty();
        for(ServerPlayerEntity player:server.getPlayerManager().getPlayerList()){PlayerState p=state(player);send(player,p);}
    }
    void voice(ServerPlayerEntity player,boolean speaking){PlayerState p=state(player);if(isScenePlayer(player))return;p.speaking=speaking;if(speaking)p.silence=0;send(player,p);}
    private boolean isScenePlayer(ServerPlayerEntity player){return sceneActive&&sceneParticipants.contains(player.getUuid());}
    private PlayerState state(ServerPlayerEntity player){return players.computeIfAbsent(player.getUuid(),u->new PlayerState());}
    private boolean hellActive(){return players.values().stream().anyMatch(p->p.hellTicks>0);}
    static boolean isHellActive(ServerPlayerEntity player){MinecraftServer s=player.getServer();if(s==null)return false;PlayerState p=of(s).players.get(player.getUuid());return p!=null&&p.hellTicks>0;}
    static float configuredMobSpeed(ServerPlayerEntity player){MinecraftServer s=player.getServer();return s==null?2f:of(s).mobSpeed;}

    static void tick(MinecraftServer server){
        GameState g=of(server);g.tick++;g.tickFinalScene(server);if(g.worldDeletionPending&&server.isSingleplayer()){PENDING_WORLD_DELETIONS.putIfAbsent(server,server.getSavePath(WorldSavePath.ROOT).toAbsolutePath().normalize());if(g.shutdownDelay<=0)g.shutdownDelay=20;}
        if(g.worldDeletionPending&&g.shutdownDelay>0&&--g.shutdownDelay==0){ServerPlayerEntity loser=g.finalLoser==null?null:server.getPlayerManager().getPlayer(g.finalLoser);if(loser!=null)ServerPlayNetworking.send(loser,new VoiceSurvival.FinalLoss());server.stop(false);return;}
        for(Map.Entry<UUID,PlayerState> e:g.players.entrySet()){
            PlayerState p=e.getValue();if(p.hellTicks<=0)continue;p.hellTicks--;if(p.spawnDelay>0)p.spawnDelay--;if(p.wallDelay>0)p.wallDelay--;
            if(p.hellTicks==0){ServerPlayerEntity player=server.getPlayerManager().getPlayer(e.getKey());if(player!=null)g.finishHell(server,player,p);else g.finishHellOffline(server,e.getKey(),p);}
            else if(g.tick%20==0)g.markDirty();
        }
        if(!g.walls.isEmpty())g.cleanExpiredWalls(server);
        boolean hell=g.hellActive();if(hell)g.keepHellWorldSettings(server);else if(g.globalHellSettingsSaved)g.restoreWorldSettings(server);
        for(ServerPlayerEntity player:server.getPlayerManager().getPlayerList()){
            PlayerState p=g.state(player);
            if(g.isScenePlayer(player)){p.speaking=false;if(g.tick%10==0)g.send(player,p);continue;}
            if(!player.isAlive()){p.triggered=false;continue;}
            if(p.hellCleanupPending){player.removeStatusEffect(StatusEffects.BLINDNESS);player.changeGameMode(GameMode.SURVIVAL);p.hellCleanupPending=false;g.send(player,p);g.markDirty();}
            if(p.lost){player.changeGameMode(GameMode.SURVIVAL);continue;}
            if(p.hellTicks>0){
                if(player.getStatusEffect(StatusEffects.BLINDNESS)==null||player.getStatusEffect(StatusEffects.BLINDNESS).getDuration()<40)player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS,60,0,false,false,true));
                if(g.tick%10==0)g.hunt(player);
                if(p.spawnDelay==0){g.spawnHunterNear(player);p.spawnDelay=40;}
                if(p.wallDelay==0)p.wallDelay=g.createWall(player)?600:20;
            }else if(p.speaking){if(p.remaining>0)p.remaining--;if(p.remaining==0&&!p.triggered){p.triggered=true;p.deaths++;if(p.deaths>=g.deathThreshold)p.hardcore=true;player.kill();g.markDirty();}}
            else if(p.silence<g.cooldown*TICKS_PER_SECOND){p.silence++;if(p.silence>=g.cooldown*TICKS_PER_SECOND)p.remaining=g.limit*TICKS_PER_SECOND;}
            if(g.tick%10==0)g.send(player,p);
        }
    }

    private void tickFinalScene(MinecraftServer server){
        ServerWorld end=server.getWorld(World.END);if(end==null||sceneComplete)return;
        EnderDragonFight fight=end.getEnderDragonFight();
        if(!eggCountdownStarted&&fight!=null&&fight.hasPreviouslyKilled()){
            boolean egg=false;for(int x=-1;x<=1&&!egg;x++)for(int z=-1;z<=1&&!egg;z++)for(int y=45;y<=100;y++)if(end.getBlockState(new BlockPos(x,y,z)).isOf(Blocks.DRAGON_EGG)){egg=true;break;}
            if(egg){eggCountdownStarted=true;eggCountdown=200;markDirty();return;}
        }
        if(eggCountdownStarted&&!sceneActive&&eggCountdown>0){eggCountdown--;if(eggCountdown==0)spawnFinalNpc(server,end);if(tick%20==0)markDirty();}
        if(sceneActive){FinalNpcEntity npc=sceneNpc==null?null:(FinalNpcEntity)end.getEntity(sceneNpc);if(npc==null&&sceneNpc!=null){for(net.minecraft.entity.Entity entity:end.iterateEntities())if(entity instanceof FinalNpcEntity candidate){npc=candidate;sceneNpc=npc.getUuid();break;}}
            if(npc==null&&sceneNpc==null)spawnFinalNpc(server,end);
        }
    }
    private void spawnFinalNpc(MinecraftServer server,ServerWorld end){
        if(sceneComplete||sceneActive)return;sceneActive=true;eggCountdown=0;sceneParticipants.clear();sceneExited.clear();
        for(ServerPlayerEntity p:server.getPlayerManager().getPlayerList())if(p.getWorld()==end)sceneParticipants.add(p.getUuid());
        if(sceneParticipants.isEmpty()){sceneActive=false;eggCountdown=1;return;}
        ServerPlayerEntity anchor=server.getPlayerManager().getPlayerList().stream().filter(p->p.getWorld()==end).min(Comparator.comparingDouble(p->p.squaredDistanceTo(0,64,0))).orElse(null);
        double yaw=anchor==null?0:Math.toRadians(anchor.getYaw());double forwardX=-Math.sin(yaw),forwardZ=Math.cos(yaw);double targetX=anchor==null?.5:anchor.getX()+forwardX*2.5,targetZ=anchor==null?.5:anchor.getZ()+forwardZ*2.5;int x=MathHelper.floor(targetX),z=MathHelper.floor(targetZ);int top=end.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,x,z);double landY=Math.max(50,top);
        FinalNpcEntity npc=VoiceSurvival.FINAL_NPC.create(end);if(npc==null){sceneActive=false;return;}
        npc.refreshPositionAndAngles(targetX,140,targetZ,(float)(anchor==null?0:anchor.getYaw()+180),0);npc.setLanding(targetX,landY,targetZ);npc.setNoGravity(true);npc.setPersistent();if(!end.spawnEntity(npc)){sceneActive=false;eggCountdown=1;return;}sceneNpc=npc.getUuid();for(UUID id:sceneParticipants){ServerPlayerEntity participant=server.getPlayerManager().getPlayer(id);if(participant!=null)send(participant,state(participant));}markDirty();
    }
    static void playerChangedWorld(ServerPlayerEntity player,ServerWorld origin,ServerWorld destination){MinecraftServer server=player.getServer();if(server==null)return;GameState g=of(server);if(!g.sceneActive)return;UUID id=player.getUuid();if(destination.getRegistryKey().equals(World.END)&&!origin.getRegistryKey().equals(World.END)){g.sceneParticipants.add(id);g.sceneExited.remove(id);g.send(player,g.state(player));g.markDirty();return;}if(g.sceneParticipants.contains(id)&&origin.getRegistryKey().equals(World.END)&&destination.getRegistryKey().equals(World.OVERWORLD)){g.sceneExited.add(id);if(g.sceneExited.containsAll(g.sceneParticipants)){ServerWorld end=server.getWorld(World.END);if(end!=null&&g.sceneNpc!=null){net.minecraft.entity.Entity entity=end.getEntity(g.sceneNpc);if(entity!=null)entity.discard();}g.sceneActive=false;g.sceneComplete=true;for(UUID participantId:g.sceneParticipants){ServerPlayerEntity participant=server.getPlayerManager().getPlayer(participantId);if(participant!=null)g.send(participant,g.state(participant));}g.markDirty();}else g.markDirty();}}

    private void beginHell(MinecraftServer server,ServerPlayerEntity player,PlayerState p){
        p.hellTicks=hellMinutes*60*TICKS_PER_SECOND;p.hardcore=true;p.speaking=false;p.remaining=limit*TICKS_PER_SECOND;p.silence=0;p.spawnDelay=0;p.wallDelay=600;
        p.previousGameMode=player.interactionManager.getGameMode().getId();p.previousBlindness=player.getStatusEffect(StatusEffects.BLINDNESS);
        if(!globalHellSettingsSaved){originalDifficulty=server.getSaveProperties().getDifficulty().getId();originalDifficultyLocked=server.getSaveProperties().isDifficultyLocked();originalHardcore=server.getSaveProperties().isHardcore();previousDaylightCycle.clear();previousWorldTime.clear();for(ServerWorld w:server.getWorlds()){String dim=w.getRegistryKey().getValue().toString();previousDaylightCycle.put(dim,w.getGameRules().getBoolean(GameRules.DO_DAYLIGHT_CYCLE));previousWorldTime.put(dim,w.getTimeOfDay());}globalHellSettingsSaved=true;}
        // Keep the save's original Hardcore setting. The mod's challenge flag is
        // player state; enabling vanilla Hardcore would turn later deaths into spectating.
        ((MutableHardcoreProperties)(Object)server.getSaveProperties()).voiceSurvival$setHardcore(originalHardcore);
        player.changeGameMode(GameMode.SURVIVAL);server.setDifficulty(Difficulty.HARD,true);keepHellWorldSettings(server);player.getServerWorld().setTimeOfDay(18000L);
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS,p.hellTicks+40,0,false,false,true));markDirty();send(player,p);
    }
    private void keepHellWorldSettings(MinecraftServer server){server.setDifficulty(Difficulty.HARD,true);((MutableHardcoreProperties)(Object)server.getSaveProperties()).voiceSurvival$setHardcore(originalHardcore);for(ServerWorld w:server.getWorlds()){String dim=w.getRegistryKey().getValue().toString();previousDaylightCycle.putIfAbsent(dim,w.getGameRules().getBoolean(GameRules.DO_DAYLIGHT_CYCLE));previousWorldTime.putIfAbsent(dim,w.getTimeOfDay());w.getGameRules().get(GameRules.DO_DAYLIGHT_CYCLE).set(false,server);w.setTimeOfDay(18000L);}}
    private void restoreWorldSettings(MinecraftServer server){
        server.setDifficulty(Difficulty.byId(originalDifficulty),true);server.setDifficultyLocked(originalDifficultyLocked);((MutableHardcoreProperties)(Object)server.getSaveProperties()).voiceSurvival$setHardcore(originalHardcore);
        for(ServerWorld w:server.getWorlds()){String dim=w.getRegistryKey().getValue().toString();Boolean old=previousDaylightCycle.get(dim);if(old!=null)w.getGameRules().get(GameRules.DO_DAYLIGHT_CYCLE).set(old,server);Long time=previousWorldTime.get(dim);if(time!=null)w.setTimeOfDay(time);}
        globalHellSettingsSaved=false;previousDaylightCycle.clear();previousWorldTime.clear();removeAllSpeedModifiers(server);markDirty();
    }
    private void finishHell(MinecraftServer server,ServerPlayerEntity player,PlayerState p){
        clearTargets(player);removeHellBlindness(player,p);cleanWalls(server,player.getUuid());
        p.hellTicks=0;p.hardcore=false;p.deaths=0;p.lost=false;p.speaking=false;p.remaining=limit*TICKS_PER_SECOND;p.silence=0;p.triggered=false;
        player.changeGameMode(GameMode.SURVIVAL);send(player,p);markDirty();
    }
    private void finishHellOffline(MinecraftServer server,UUID owner,PlayerState p){cleanWalls(server,owner);p.hardcore=false;p.deaths=0;p.lost=false;p.speaking=false;p.remaining=limit*TICKS_PER_SECOND;p.silence=0;p.triggered=false;p.hellCleanupPending=true;markDirty();}
    private void removeHellBlindness(ServerPlayerEntity player,PlayerState p){player.removeStatusEffect(StatusEffects.BLINDNESS);if(p.previousBlindness!=null)player.addStatusEffect(p.previousBlindness);p.previousBlindness=null;}
    private void hunt(ServerPlayerEntity player){
        for(net.minecraft.entity.Entity e:player.getServerWorld().iterateEntities())if(e instanceof HostileEntity mob&&mob.isAlive()){
            if(!(mob.getTarget() instanceof ServerPlayerEntity target)||!isHellActive(target)||mob.getTarget().squaredDistanceTo(mob)>player.squaredDistanceTo(mob))mob.setTarget(player);
        }
    }
    private void clearTargets(ServerPlayerEntity player){for(net.minecraft.entity.Entity e:player.getServerWorld().iterateEntities())if(e instanceof HostileEntity mob&&mob.getTarget()==player)mob.setTarget(null);}
    private void spawnHunterNear(ServerPlayerEntity player){
        ServerWorld world=player.getServerWorld();Box area=player.getBoundingBox().expand(32);if(world.getEntitiesByClass(HostileEntity.class,area,e->e.isAlive()).size()>=16)return;
        EntityType<? extends HostileEntity>[] types=new EntityType[]{EntityType.ZOMBIE,EntityType.SKELETON,EntityType.SPIDER,EntityType.CREEPER};
        for(int i=0;i<20;i++){double a=world.random.nextDouble()*Math.PI*2;int r=8+world.random.nextInt(25);int x=MathHelper.floor(player.getX()+Math.cos(a)*r),z=MathHelper.floor(player.getZ()+Math.sin(a)*r),y=player.getBlockY()+world.random.nextInt(9)-4;BlockPos feet=new BlockPos(x,y,z),floor=feet.down();if(!world.isChunkLoaded(new ChunkPos(feet).toLong())||!world.getBlockState(floor).isSolidBlock(world,floor)||!world.getBlockState(feet).isAir())continue;HostileEntity mob=types[world.random.nextInt(types.length)].create(world);if(mob==null)continue;mob.refreshPositionAndAngles(x+.5,y,z+.5,world.random.nextFloat()*360,0);if(world.isSpaceEmpty(mob)&&world.spawnEntity(mob))return;}
    }
    private boolean createWall(ServerPlayerEntity player){
        ServerWorld world=player.getServerWorld();double vx=player.getVelocity().x,vz=player.getVelocity().z;if(vx*vx+vz*vz<.0025)return false;int dx=Math.abs(vx)>=Math.abs(vz)?(vx<0?-1:1):0,dz=dx==0?(vz<0?-1:1):0;
        int cx=MathHelper.floor(player.getX()+dx*7),cz=MathHelper.floor(player.getZ()+dz*7),baseY=player.getBlockY();List<BlockPos> cells=new ArrayList<>(25);
        for(int w=-2;w<=2;w++)for(int h=0;h<5;h++){BlockPos pos=new BlockPos(cx-dz*w,baseY+h,cz+dx*w);if(pos.isWithinDistance(player.getBlockPos(),4)||!world.isChunkLoaded(new ChunkPos(pos).toLong())||!world.getBlockState(pos).isAir())return false;cells.add(pos);}
        for(BlockPos pos:cells){world.setBlockState(pos,Blocks.STONE.getDefaultState(),3);walls.add(new WallBlock(player.getUuid(),world.getRegistryKey().getValue().toString(),pos.asLong()));}markDirty();return true;
    }
    private void cleanWalls(MinecraftServer server,UUID owner){
        Iterator<WallBlock> it=walls.iterator();while(it.hasNext()){WallBlock w=it.next();if(!w.owner().equals(owner))continue;try{ServerWorld world=server.getWorld(RegistryKey.of(RegistryKeys.WORLD,Identifier.of(w.dimension())));if(world!=null){BlockPos pos=BlockPos.fromLong(w.packedPos());if(!world.isChunkLoaded(new ChunkPos(pos).toLong()))continue;if(world.getBlockState(pos).isOf(Blocks.STONE))world.setBlockState(pos,Blocks.AIR.getDefaultState(),3);}}catch(Exception ignored){}it.remove();}markDirty();
    }
    private void cleanExpiredWalls(MinecraftServer server){Set<UUID> expired=new HashSet<>();for(WallBlock w:walls){PlayerState p=players.get(w.owner());if(p==null||p.hellTicks==0||p.lost)expired.add(w.owner());}for(UUID id:expired)cleanWalls(server,id);}
    private void removeAllSpeedModifiers(MinecraftServer server){for(ServerWorld w:server.getWorlds())for(net.minecraft.entity.Entity e:w.iterateEntities())if(e instanceof HostileEntity m)HardcorePursuit.removeSpeed(m);}
    static void mobDiedOrTick(HostileEntity mob){if(!(mob.getTarget() instanceof ServerPlayerEntity p)||!isHellActive(p))HardcorePursuit.removeSpeed(mob);else HardcorePursuit.applySpeed(mob,configuredMobSpeed(p));}

    static void playerDied(ServerPlayerEntity player){
        MinecraftServer server=player.getServer();if(server==null)return;GameState g=of(server);PlayerState p=g.state(player);if(p.hellTicks<=0||p.lost)return;p.lost=true;p.hardcore=false;p.hellTicks=0;g.removeHellBlindness(player,p);g.clearTargets(player);g.cleanWalls(server,player.getUuid());g.markDirty();
        if(server.isSingleplayer()&&g.deleteConsent){g.worldDeletionPending=true;g.finalLoser=player.getUuid();g.shutdownDelay=20;Path root=server.getSavePath(WorldSavePath.ROOT).toAbsolutePath().normalize();PENDING_WORLD_DELETIONS.put(server,root);g.markDirty();}
        else if(server.isSingleplayer())player.sendMessage(net.minecraft.text.Text.literal("Hell challenge lost. This world was kept because permanent deletion was not confirmed in settings."),false);
    }
    static void respawn(ServerPlayerEntity player){
        GameState g=of(player.getServer());PlayerState p=g.state(player);
        if(p.lost){player.changeGameMode(GameMode.SURVIVAL);g.send(player,p);return;}
        if(p.deaths>=g.deathThreshold)p.hardcore=true;
        if(p.hardcore&&p.hellTicks==0)g.beginHell(player.getServer(),player,p);
        else{p.remaining=g.limit*TICKS_PER_SECOND;p.silence=0;p.speaking=false;p.triggered=false;g.send(player,p);}g.markDirty();
    }
    private void send(ServerPlayerEntity p,PlayerState s){int hunt=isScenePlayer(p)?Math.max(0,eggCountdown):0;ServerPlayNetworking.send(p,new VoiceSurvival.State(s.remaining,s.deaths,s.hardcore,s.hellTicks>0?0:limit,s.hellTicks>0?0:cooldown,s.speaking,false,s.hellTicks,deathThreshold,hellMinutes,mobSpeed,deleteConsent,isScenePlayer(p),hunt));}
    static void serverStopped(MinecraftServer server){Path root=PENDING_WORLD_DELETIONS.remove(server);if(root==null||!server.isSingleplayer())return;try{Path real=root.toRealPath();if(!Files.isRegularFile(real.resolve("level.dat"))||real.getParent()==null||!"saves".equalsIgnoreCase(real.getParent().getFileName().toString()))return;try(var stream=Files.walk(real)){stream.sorted(Comparator.reverseOrder()).forEach(path->{try{Files.deleteIfExists(path);}catch(IOException ex){System.err.println("[Voice Survival] Could not delete lost world path "+path+": "+ex.getMessage());}});}}catch(IOException ex){System.err.println("[Voice Survival] Could not remove confirmed lost world: "+ex.getMessage());}}
    @Override public NbtCompound writeNbt(NbtCompound n,RegistryWrapper.WrapperLookup lookup){
        n.putInt("limit",limit);n.putInt("cooldown",cooldown);n.putInt("deathThreshold",deathThreshold);n.putInt("hellMinutes",hellMinutes);n.putFloat("mobSpeed",mobSpeed);n.putBoolean("deleteConsent",deleteConsent);n.putBoolean("globalHellSettingsSaved",globalHellSettingsSaved);n.putInt("originalDifficulty",originalDifficulty);n.putBoolean("originalDifficultyLocked",originalDifficultyLocked);n.putBoolean("originalHardcore",originalHardcore);n.putBoolean("worldDeletionPending",worldDeletionPending);n.putInt("shutdownDelay",shutdownDelay);if(finalLoser!=null)n.putUuid("finalLoser",finalLoser);n.putBoolean("eggCountdownStarted",eggCountdownStarted);n.putInt("eggCountdown",eggCountdown);n.putBoolean("sceneActive",sceneActive);n.putBoolean("sceneComplete",sceneComplete);if(sceneNpc!=null)n.putUuid("sceneNpc",sceneNpc);NbtList participants=new NbtList();for(UUID id:sceneParticipants){NbtCompound v=new NbtCompound();v.putUuid("id",id);participants.add(v);}n.put("sceneParticipants",participants);NbtList exited=new NbtList();for(UUID id:sceneExited){NbtCompound v=new NbtCompound();v.putUuid("id",id);exited.add(v);}n.put("sceneExited",exited);
        NbtCompound all=new NbtCompound();players.forEach((id,p)->{NbtCompound s=new NbtCompound();s.putInt("remaining",p.remaining);s.putInt("deaths",p.deaths);s.putBoolean("hardcore",p.hardcore);s.putInt("hellTicks",p.hellTicks);s.putInt("spawnDelay",p.spawnDelay);s.putInt("wallDelay",p.wallDelay);s.putInt("previousGameMode",p.previousGameMode);s.putBoolean("lost",p.lost);s.putBoolean("hellCleanupPending",p.hellCleanupPending);all.put(id.toString(),s);});n.put("players",all);
        NbtList wallList=new NbtList();for(WallBlock w:walls){NbtCompound d=new NbtCompound();d.putUuid("owner",w.owner());d.putString("dimension",w.dimension());d.putLong("pos",w.packedPos());wallList.add(d);}n.put("walls",wallList);NbtCompound rules=new NbtCompound();previousDaylightCycle.forEach(rules::putBoolean);n.put("previousDaylightCycle",rules);NbtCompound times=new NbtCompound();previousWorldTime.forEach(times::putLong);n.put("previousWorldTime",times);return n;
    }
}
