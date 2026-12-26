package cz.mince.town;

import cz.mince.Voices;
import cz.mince.boss.Raider;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

import javax.annotation.Nullable;
import java.util.EnumSet;
import java.util.UUID;

/** Strážce vesnice: šermíř se štítem, nebo lučištník. Útočí jen na nepřátele, hráčům neublíží a oni jemu taky ne. */
public final class Guard extends PathfinderMob implements RangedAttackMob {
    /** První dva vzhledy jsou šermíři, další dva lučištníci. */
    public static final int LOOKS = 4;
    static final int POST = 24, HOME_POST = 16;
    private static final int PATROL_TIME = 24000;
    private static final String[] NAMES = {"Bohdan", "Matouš", "Radim", "Vavřinec", "Ctibor", "Hynek", "Oldřich", "Zbyněk", "Jaromír", "Prokop"};
    private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(Guard.class, EntityDataSerializers.INT);

    /** Zvon vesnice, kterou hlídá; hlídka ve světě ho nemá. */
    @Nullable private BlockPos post;
    /** Koho hlídka následuje. */
    @Nullable Guard leader;
    private int patrol;
    /** Hráč, který si ho najal k domovu. */
    @Nullable private UUID owner;

    public Guard(EntityType<? extends Guard> type, Level level) {
        super(type, level);
        if (getNavigation() instanceof GroundPathNavigation g) g.setCanOpenDoors(true);
        for (EquipmentSlot slot : EquipmentSlot.values()) setDropChance(slot, 0);
    }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.ARMOR, 10).add(Attributes.ATTACK_DAMAGE, 2)
                .add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 24).add(Attributes.STEP_HEIGHT, 1).add(Attributes.KNOCKBACK_RESISTANCE, 0.3);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(LOOK, 0);
    }

    public int look() {
        return Math.floorMod(entityData.get(LOOK), LOOKS);
    }

    public boolean isArcher() {
        return look() >= 2;
    }

    @Nullable
    BlockPos post() {
        return post;
    }

    void station(BlockPos bell) {
        post = bell.immutable();
        restrictTo(post, owner == null ? POST : HOME_POST);
        setPersistenceRequired();
    }

    @Nullable
    UUID owner() {
        return owner;
    }

    void serve(UUID owner) {
        this.owner = owner;
    }

    void startPatrol(Guard leader) {
        this.leader = leader == this ? null : leader;
        patrol = PATROL_TIME;
    }

    void arm(int look) {
        entityData.set(LOOK, look);
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(isArcher() ? Items.BOW : Items.IRON_SWORD));
        setItemSlot(EquipmentSlot.OFFHAND, isArcher() ? ItemStack.EMPTY : new ItemStack(Items.SHIELD));
        setCustomName(Component.translatable(isArcher() ? "mince.guard.archer" : "mince.guard.sword", NAMES[random.nextInt(NAMES.length)]));
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType type, @Nullable SpawnGroupData group) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, type, group);
        arm(random.nextInt(LOOKS));
        if (type == MobSpawnType.SPAWN_EGG || type == MobSpawnType.COMMAND) station(blockPosition());
        return data;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true) {
            @Override
            public boolean canUse() {
                return !isArcher() && super.canUse();
            }
        });
        goalSelector.addGoal(2, new RangedAttackGoal(this, 1, 25, 35, 15) {
            @Override
            public boolean canUse() {
                return isArcher() && super.canUse();
            }
        });
        goalSelector.addGoal(3, new MoveTowardsRestrictionGoal(this, 1));
        goalSelector.addGoal(4, new FollowLeader());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8, 0.01f));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 7));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, Player.class).setAlertOthers());
        // Nejdřív ten, kdo zrovna jde po vesničanovi, i když na něj není vidět
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Mob.class, 5, false, false, e -> enemy(e) && ((Mob) e).getTarget() instanceof AbstractVillager));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false, this::enemy));
    }

    private boolean enemy(LivingEntity e) {
        if (!(e instanceof Enemy) || e instanceof Raider || e instanceof Creeper && !isArcher()) return false;
        return !(e instanceof NeutralMob) || e instanceof Mob m && (m.getTarget() instanceof AbstractVillager || m.getTarget() instanceof Guard || owner != null && m.getTarget() instanceof Player);
    }

    /** Šermíř do creepera nesekne, ani když ho zranil: vybouchl by uprostřed vesnice. */
    @Override
    public boolean canAttack(LivingEntity target) {
        return !friend(target) && !(target instanceof Creeper && !isArcher()) && super.canAttack(target);
    }

    static boolean friend(Entity e) {
        return e instanceof Player || e instanceof AbstractVillager || e instanceof Guard || e instanceof Townsperson || e instanceof net.minecraft.world.entity.animal.IronGolem;
    }

    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        ItemStack bow = getMainHandItem();
        AbstractArrow arrow = ProjectileUtil.getMobArrow(this, new ItemStack(Items.ARROW), power, bow);
        double dx = target.getX() - getX(), dz = target.getZ() - getZ(), dy = target.getY(1 / 3.0) - arrow.getY();
        arrow.shoot(dx, dy + Math.sqrt(dx * dx + dz * dz) * 0.2, dz, 1.6f, 4);
        playSound(SoundEvents.ARROW_SHOOT, 1, 1 / (random.nextFloat() * 0.4f + 0.8f));
        level().addFreshEntity(arrow);
    }

    @Override
    public void aiStep() {
        updateSwingTime();
        super.aiStep();
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        // Propuštěný strážce nebo ten, za kterého už u přestěhovaného domova stojí jiný
        if (owner != null && tickCount % 100 == 5 && !HomeGuards.known((ServerLevel) level(), owner, getUUID())) {
            discard();
            return;
        }
        setAggressive(getTarget() != null);
        if (tickCount % 60 == 0 && getTarget() == null && getHealth() < getMaxHealth()) heal(1);
        if (patrol > 0 && --patrol == 0) {
            // Hlídka odejde, až ji nikdo neuvidí
            if (level().getNearestPlayer(this, 48) == null) discard();
            else patrol = 200;
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        Entity by = source.getEntity();
        if (by != null && by != this && friend(by) && !(by instanceof Player p && p.isCreative())) return false;
        return super.hurt(source, amount);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (owner != null && level() instanceof ServerLevel server) HomeGuards.died(server, owner, getUUID());
    }

    /** Najatý strážce zůstává doma. */
    @Override
    public boolean canUsePortal(boolean passenger) {
        return owner == null && super.canUsePortal(passenger);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!level().isClientSide() && getTarget() == null) Voices.speak(this);
        return InteractionResult.sidedSuccess(level().isClientSide());
    }

    /** Hlídka by jinak mizela hráčům před očima. */
    @Override
    public boolean removeWhenFarAway(double distanceSquared) {
        return distanceSquared > 96 * 96;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("vzhled", look());
        tag.putInt("hlidka", patrol);
        if (owner != null) tag.putUUID("majitel", owner);
        if (post != null) tag.putLong("zvon", post.asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(LOOK, tag.getInt("vzhled"));
        patrol = tag.getInt("hlidka");
        if (tag.hasUUID("majitel")) owner = tag.getUUID("majitel");
        if (tag.contains("zvon")) station(BlockPos.of(tag.getLong("zvon")));
    }

    /** Hlídka drží pohromadě. */
    private final class FollowLeader extends Goal {
        FollowLeader() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return leader != null && leader.isAlive() && getTarget() == null && distanceToSqr(leader) > 7 * 7;
        }

        @Override
        public boolean canContinueToUse() {
            return leader != null && leader.isAlive() && getTarget() == null && distanceToSqr(leader) > 3 * 3;
        }

        @Override
        public void tick() {
            if (getNavigation().isDone() || random.nextInt(20) == 0) getNavigation().moveTo(leader, 1);
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }
    }
}
