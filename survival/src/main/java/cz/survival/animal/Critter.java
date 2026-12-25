package cz.survival.animal;

import cz.survival.Content;
import cz.survival.Survival;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;

/** Divoké zvíře. Co umí, určuje druh; jednotlivé zvyky jsou v Habits. */
public final class Critter extends Animal {
    /** Co zrovna dělá: podle toho se hýbe model. */
    public static final int NORMAL = 0, EAT = 1, SLEEP = 2, STAND = 3, FLY = 4, CLIMB = 5;
    private static final EntityDataAccessor<Integer> POSE = SynchedEntityData.defineId(Critter.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> MALE = SynchedEntityData.defineId(Critter.class, EntityDataSerializers.BOOLEAN);
    @Nullable private Kind kind;
    /** Kdy naposledy něco stádo vyplašilo. */
    int alarm;
    /** Plynulý přechod mezi pózami, jen u hráče. */
    public final float[] blend = new float[6], blendOld = new float[6];

    public Critter(EntityType<? extends Critter> type, Level level) {
        super(type, level);
        if (kind().swims() || kind() == Kind.HERON) {
            setPathfindingMalus(PathType.WATER, 0);
            setPathfindingMalus(PathType.WATER_BORDER, 0);
        }
        if (kind() == Kind.DRAGONFLY) setNoGravity(true);
        xpReward = 1 + (int) (kind().health / 10);
    }

    /** Konstruktor předka se ptá na druh dřív, než se nastaví pole. */
    public Kind kind() {
        if (kind == null) for (var e : Animals.TYPES.entrySet()) if (e.getValue().get() == getType()) kind = e.getKey();
        return kind;
    }

    public static AttributeSupplier.Builder attributes(Kind k) {
        AttributeSupplier.Builder b = createMobAttributes().add(Attributes.MAX_HEALTH, k.health).add(Attributes.MOVEMENT_SPEED, k.speed).add(Attributes.ATTACK_DAMAGE, k.damage).add(Attributes.FOLLOW_RANGE, 18);
        if (k.swims()) b.add(Attributes.WATER_MOVEMENT_EFFICIENCY, k == Kind.BEAVER ? 1 : 0.7);
        if (k == Kind.DEER || k == Kind.BEAR || k == Kind.HERON) b.add(Attributes.STEP_HEIGHT, 1.1);
        if (k == Kind.BEAR || k == Kind.BOAR) b.add(Attributes.KNOCKBACK_RESISTANCE, 0.5).add(Attributes.ATTACK_KNOCKBACK, 0.8);
        return b;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(POSE, NORMAL).define(MALE, false);
    }

    public int pose() {
        return entityData.get(POSE);
    }

    void pose(int pose) {
        if (pose() != pose) entityData.set(POSE, pose);
    }

    public boolean male() {
        return entityData.get(MALE);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return kind() == Kind.SQUIRREL ? new WallClimberNavigation(this, level) : super.createNavigation(level);
    }

    @Override
    protected void registerGoals() {
        Kind k = kind();
        if (k == Kind.DRAGONFLY) {
            goalSelector.addGoal(1, new Habits.Hover(this));
            return;
        }
        if (k != Kind.CRAYFISH && k != Kind.SALAMANDER) goalSelector.addGoal(0, new FloatGoal(this));
        if (k.flies()) goalSelector.addGoal(1, new Habits.Flight(this));
        if (k == Kind.HEDGEHOG) goalSelector.addGoal(1, new Habits.Curl(this));
        if (k.damage >= 4) {
            goalSelector.addGoal(2, new Habits.Attack(this, k == Kind.BOAR ? 1.9 : 1.5));
            targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        } else if (!k.flies()) goalSelector.addGoal(2, new PanicGoal(this, k == Kind.DEER ? 2.1 : 1.7));
        switch (k) {
            case DEER -> {
                goalSelector.addGoal(2, new Habits.Alarm(this));
                goalSelector.addGoal(3, new Habits.Shy(this, 13, 1.5, 2));
            }
            case SQUIRREL -> {
                goalSelector.addGoal(1, new Habits.ClimbTree(this));
                goalSelector.addGoal(3, new Habits.Shy(this, 6, 1.3, 1.6));
                goalSelector.addGoal(6, new Habits.Work(this));
            }
            case BEAR -> {
                targetSelector.addGoal(2, new Habits.Defend(this));
                targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractFish.class, 60, true, false, null));
                goalSelector.addGoal(6, new Habits.Work(this));
            }
            case BOAR -> {
                targetSelector.addGoal(2, new Habits.Defend(this));
                goalSelector.addGoal(6, new Habits.Work(this));
            }
            case LYNX -> {
                goalSelector.addGoal(3, new Habits.Shy(this, 10, 1.2, 1.5));
                targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 200, true, false, e -> e instanceof Rabbit || e instanceof Chicken || e instanceof Critter c && (c.kind() == Kind.SQUIRREL || c.kind() == Kind.DUCK)));
            }
            case OWL -> targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 200, true, false, e -> !level().isDay() && (e instanceof Rabbit || e instanceof Critter c && c.kind() == Kind.SQUIRREL)));
            case BEAVER, HERON, CRAYFISH -> goalSelector.addGoal(6, new Habits.Work(this));
            default -> {}
        }
        if (k == Kind.BEAVER || k == Kind.CRAYFISH) goalSelector.addGoal(3, new Habits.Shy(this, 5, 1.2, 1.4));
        if (k == Kind.BADGER || k == Kind.OWL || k == Kind.HEDGEHOG) goalSelector.addGoal(4, new Habits.DaySleep(this));
        goalSelector.addGoal(4, new BreedGoal(this, 1));
        goalSelector.addGoal(5, new TemptGoal(this, 1.1, this::isFood, k == Kind.DEER || k == Kind.SQUIRREL));
        goalSelector.addGoal(5, new FollowParentGoal(this, 1.2));
        if (k == Kind.DEER || k == Kind.BOAR || k == Kind.DUCK) goalSelector.addGoal(6, new Habits.Herd(this));
        if (k.swims() || k == Kind.HERON) goalSelector.addGoal(7, new Habits.NearWater(this));
        goalSelector.addGoal(8, k == Kind.CRAYFISH || k.swims() ? new RandomStrollGoal(this, 0.9) : new WaterAvoidingRandomStrollGoal(this, 0.9));
        if (k == Kind.DEER) goalSelector.addGoal(7, new Habits.Graze(this));
        if (k == Kind.OWL || k == Kind.BEAR || k == Kind.LYNX || k == Kind.BOAR) goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, k == Kind.OWL ? 14 : 7));
        goalSelector.addGoal(10, new RandomLookAroundGoal(this));
    }

    /** Pes v kreativu ani plížící se hráč zvěř nevyplaší. */
    static boolean scary(LivingEntity e) {
        return e instanceof Player p && !p.isCreative() && !p.isSpectator() && !p.isShiftKeyDown();
    }

    boolean busy() {
        return pose() != NORMAL;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        Kind k = kind();
        if (level().isClientSide) {
            int now = pose();
            for (int i = 0; i < blend.length; i++) {
                blendOld[i] = blend[i];
                blend[i] = Mth.clamp(blend[i] + (i == now ? 0.15f : -0.15f), 0, 1);
            }
            if (now == EAT && tickCount % 5 == 0 && (k == Kind.BOAR || k == Kind.BADGER || k == Kind.BEAVER)) crumbs();
            return;
        }
        if (alarm > 0) alarm--;
        // Kachna plave na hladině, rak se drží dna
        if (k == Kind.DUCK && pose() != FLY && isInWater()) setDeltaMovement(getDeltaMovement().multiply(1, 0.5, 1).add(0, 0.045, 0));
        if (k == Kind.SQUIRREL) {
            if (horizontalCollision && !onGround() && pose() == NORMAL) pose(CLIMB);
            else if (pose() == CLIMB && !horizontalCollision) pose(NORMAL);
        }
        if (k == Kind.DUCK && !isBaby() && isAlive() && random.nextInt(14000) == 0) spawnAtLocation(random.nextInt(3) == 0 ? Items.EGG : Items.FEATHER);
    }

    private void crumbs() {
        BlockState ground = getBlockStateOn();
        if (ground.isAir()) return;
        Vec3 nose = position().add(Vec3.directionFromRotation(0, yBodyRot).scale(getBbWidth() * 0.8));
        for (int i = 0; i < 3; i++) level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), nose.x + random.nextGaussian() * 0.1, getY() + 0.1, nose.z + random.nextGaussian() * 0.1, 0, 0.1, 0);
    }

    @Override
    public boolean onClimbable() {
        return kind() == Kind.SQUIRREL && horizontalCollision || super.onClimbable();
    }

    @Override
    public boolean isPushedByFluid() {
        return !kind().swims();
    }

    @Override
    public float getWalkTargetValue(BlockPos pos, LevelReader level) {
        Kind k = kind();
        if (k == Kind.CRAYFISH || k == Kind.DUCK || k == Kind.BEAVER) return level.getFluidState(pos).isEmpty() ? 0 : 10;
        if (k == Kind.SALAMANDER) return 0;
        return super.getWalkTargetValue(pos, level);
    }

    @Override
    public int getMaxFallDistance() {
        return kind() == Kind.SQUIRREL ? 20 : super.getMaxFallDistance();
    }

    @Override
    public boolean causeFallDamage(float distance, float factor, DamageSource source) {
        return !kind().flies() && kind() != Kind.SQUIRREL && super.causeFallDamage(distance, factor, source);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide) return false;
        Kind k = kind();
        if (k == Kind.HEDGEHOG && pose() == SLEEP) {
            amount *= 0.4f;
            if (source.getDirectEntity() instanceof LivingEntity e) e.hurt(damageSources().thorns(this), 2);
        }
        if (k == Kind.SALAMANDER && source.getDirectEntity() instanceof LivingEntity e && e.getMainHandItem().isEmpty()) e.addEffect(new MobEffectInstance(MobEffects.POISON, 100), this);
        boolean hit = super.hurt(source, amount);
        if (hit) {
            if (pose() == SLEEP && k != Kind.HEDGEHOG || pose() == EAT) pose(NORMAL);
            startle(this, k == Kind.DEER || k == Kind.DUCK ? 18 : 0);
        }
        return hit;
    }

    /** Vyplaší celé stádo v okolí. */
    static void startle(Critter c, double range) {
        c.alarm = 100;
        if (range > 0) for (Critter other : c.level().getEntitiesOfClass(Critter.class, c.getBoundingBox().inflate(range), o -> o.kind() == c.kind())) other.alarm = Math.max(other.alarm, 60 + c.random.nextInt(50));
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        if (kind().health >= 10) super.playStepSound(pos, state);
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean player) {
        super.dropCustomDeathLoot(level, source, player);
        if (kind() == Kind.DEER && male() && !isBaby()) spawnAtLocation(new ItemStack(Content.thing("antler"), 1 + random.nextInt(2)));
    }

    // --- mláďata a krmení ---

    @Override
    public boolean isFood(ItemStack stack) {
        return stack.is(Content.itemTag(kind().food));
    }

    @Nullable
    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) {
        Critter baby = Animals.type(kind().id()).create(level);
        if (baby != null) baby.entityData.set(MALE, random.nextBoolean());
        return baby;
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType why, @Nullable SpawnGroupData group) {
        entityData.set(MALE, random.nextBoolean());
        return super.finalizeSpawn(level, difficulty, why, group);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return kind().category != net.minecraft.world.entity.MobCategory.CREATURE && !hasCustomName();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("samec", male());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(MALE, tag.getBoolean("samec"));
    }

    // --- hlasy ---

    @Override
    public int getAmbientSoundInterval() {
        return kind() == Kind.OWL ? 260 : 220;
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return switch (kind()) {
            case DEER -> random.nextInt(3) == 0 ? SoundEvents.LLAMA_AMBIENT : null;
            case BEAR -> isBaby() ? SoundEvents.POLAR_BEAR_AMBIENT_BABY : SoundEvents.POLAR_BEAR_AMBIENT;
            case SQUIRREL -> SoundEvents.RABBIT_AMBIENT;
            case BOAR -> SoundEvents.PIG_AMBIENT;
            case BEAVER, HEDGEHOG, BADGER -> SoundEvents.FOX_SNIFF;
            case OWL -> level().isDay() ? null : SoundEvents.NOTE_BLOCK_FLUTE.value();
            case DUCK -> SoundEvents.CHICKEN_AMBIENT;
            case HERON -> random.nextInt(3) == 0 ? SoundEvents.PARROT_AMBIENT : null;
            case LYNX -> level().isDay() ? null : SoundEvents.CAT_STRAY_AMBIENT;
            default -> null;
        };
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return switch (kind()) {
            case DEER -> SoundEvents.LLAMA_HURT;
            case BEAR -> SoundEvents.POLAR_BEAR_HURT;
            case BOAR -> SoundEvents.PIG_HURT;
            case BADGER, BEAVER, LYNX -> SoundEvents.FOX_HURT;
            case OWL, HERON -> SoundEvents.PARROT_HURT;
            case DUCK -> SoundEvents.CHICKEN_HURT;
            case CRAYFISH, DRAGONFLY -> SoundEvents.SILVERFISH_HURT;
            default -> SoundEvents.RABBIT_HURT;
        };
    }

    @Override
    protected SoundEvent getDeathSound() {
        return switch (kind()) {
            case DEER -> SoundEvents.LLAMA_DEATH;
            case BEAR -> SoundEvents.POLAR_BEAR_DEATH;
            case BOAR -> SoundEvents.PIG_DEATH;
            case BADGER, BEAVER, LYNX -> SoundEvents.FOX_DEATH;
            case OWL, HERON -> SoundEvents.PARROT_DEATH;
            case DUCK -> SoundEvents.CHICKEN_DEATH;
            case CRAYFISH, DRAGONFLY -> SoundEvents.SILVERFISH_DEATH;
            default -> SoundEvents.RABBIT_DEATH;
        };
    }

    @Override
    public float getVoicePitch() {
        float base = switch (kind()) {
            case DEER, SQUIRREL -> 1.4f;
            case BOAR, DUCK -> 0.7f;
            case OWL -> 0.55f;
            case HERON -> 0.5f;
            case BEAVER, LYNX -> 0.8f;
            case HEDGEHOG -> 1.7f;
            default -> 1;
        };
        return base * (isBaby() ? 1.4f : 1) + (random.nextFloat() - 0.5f) * 0.1f;
    }

    @Override
    protected float getSoundVolume() {
        return kind().health < 10 ? 0.4f : 0.8f;
    }

}
