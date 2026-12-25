package cz.mince.boss;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Boss výpravy nebo jeho pomocník. Neukládá se se světem, na místo ho vždy postaví výprava. */
public final class Raider extends Monster {
    public enum Kind {
        KING("Král banditů", 300, 8, 0.29, 1.35f, 0), KNIGHT("Prokletý rytíř", 350, 9, 0.26, 1.45f, 1), TROLL("Kamenný obr", 400, 11, 0.23, 1.75f, 2),
        BANDIT("Bandita", 22, 4, 0.3, 1, 0), SQUIRE("Prokletý zbrojnoš", 26, 5, 0.27, 1, 1), IMP("Kamenný skřet", 18, 4, 0.31, 0.62f, 2);

        public final String title;
        final double health, damage, speed;
        final float scale;
        /** Který model má: člověk, rytíř, nebo obr. */
        public final int family;

        Kind(String title, double health, double damage, double speed, float scale, int family) {
            this.title = title;
            this.health = health;
            this.damage = damage;
            this.speed = speed;
            this.scale = scale;
            this.family = family;
        }

        public boolean isBoss() {
            return ordinal() < 3;
        }

        Kind helper() {
            return values()[ordinal() % 3 + 3];
        }
    }

    /** Útoky s délkou v ticích a okamžikem, kdy zasáhnou; do té doby je nápřah vidět a dá se uhnout. */
    public enum Move {
        NONE(0, 0), SWING(16, 8), DASH(42, 20), SUMMON(40, 20), WHIRL(62, 16), FANGS(40, 20), SLAM(50, 14), THROW(34, 20);

        public final int length, hit;

        Move(int length, int hit) {
            this.length = length;
            this.hit = hit;
        }
    }

    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(Raider.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MOVE = SynchedEntityData.defineId(Raider.class, EntityDataSerializers.INT);

    private final ServerBossEvent bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
    private final Map<UUID, Float> fighters = new HashMap<>();
    private final Set<Entity> struck = new HashSet<>();
    @Nullable private BlockPos home;
    @Nullable private Raider master;
    @Nullable private java.util.function.Consumer<Raider> onDefeat;
    private int moveAge, meleeWait, specialWait = 60, calm;
    private boolean furious;

    public Raider(EntityType<? extends Raider> type, Level level) {
        super(type, level);
        setKind(Kind.BANDIT);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.FOLLOW_RANGE, 34).add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(KIND, Kind.BANDIT.ordinal());
        builder.define(MOVE, 0);
    }

    public Kind kind() {
        return Kind.values()[Math.floorMod(entityData.get(KIND), Kind.values().length)];
    }

    public Move move() {
        return Move.values()[Math.floorMod(entityData.get(MOVE), Move.values().length)];
    }

    /** Jak dlouho už současný útok trvá. */
    public int moveAge() {
        return moveAge;
    }

    public void setKind(Kind kind) {
        entityData.set(KIND, kind.ordinal());
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(kind.health);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(kind.damage);
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(kind.speed);
        getAttribute(Attributes.SCALE).setBaseValue(kind.scale);
        getAttribute(Attributes.ARMOR).setBaseValue(kind.isBoss() ? 6 : 2);
        getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(kind.isBoss() ? 0.9 : 0);
        setHealth(getMaxHealth());
        xpReward = kind.isBoss() ? 120 : 5;
        setCustomName(Component.literal(kind.title));
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(switch (kind) {
            case KING -> Bosses.SABER.get();
            case KNIGHT -> Bosses.BLADE.get();
            case TROLL -> Bosses.CLUB.get();
            case SQUIRE -> Items.STONE_SWORD;
            case IMP -> Items.AIR;
            default -> Items.IRON_SWORD;
        }));
        setDropChance(EquipmentSlot.MAINHAND, 0);
        bar.setName(getDisplayName());
    }

    /** Připraví bosse výpravy: víc hráčů poblízku znamená víc životů. */
    public void prepare(BlockPos home, int players, java.util.function.Consumer<Raider> onDefeat) {
        this.home = home;
        this.onDefeat = onDefeat;
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(kind().health * (1 + 0.6 * (Math.clamp(players, 1, 6) - 1)));
        setHealth(getMaxHealth());
    }

    /** Kdo a jak moc bossovi ublížil. */
    public Map<UUID, Float> fighters() {
        return fighters;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new Busy());
        goalSelector.addGoal(2, new Chase());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, Raider.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    // --- souboj ---

    private void begin(Move move) {
        moveAge = 0;
        struck.clear();
        entityData.set(MOVE, move.ordinal());
        getNavigation().stop();
        switch (move) {
            case DASH -> say("mince.boss.dash", SoundEvents.PILLAGER_CELEBRATE, 0.7f);
            case SUMMON -> say("mince.boss.summon." + kind().family, SoundEvents.RAID_HORN.value(), 1);
            case WHIRL -> say(null, SoundEvents.RAVAGER_ROAR, 1.3f);
            case FANGS -> say("mince.boss.fangs", SoundEvents.EVOKER_PREPARE_ATTACK, 0.7f);
            case SLAM -> say("mince.boss.slam", SoundEvents.RAVAGER_ROAR, 0.6f);
            case THROW -> say(null, SoundEvents.RAVAGER_STUNNED, 0.7f);
            default -> {}
        }
    }

    /** Hned předvede daný útok. */
    public void perform(Move move) {
        begin(move);
        specialWait = 200;
    }

    private void say(@Nullable String key, SoundEvent sound, float pitch) {
        level().playSound(null, this, sound, getSoundSource(), 1.6f, pitch);
        if (key == null) return;
        Component text = Component.literal(kind().title + ": ").withStyle(net.minecraft.ChatFormatting.RED)
                .append(Component.translatable(key).withStyle(net.minecraft.ChatFormatting.WHITE));
        for (Player p : level().players()) if (distanceToSqr(p) < 30 * 30) p.displayClientMessage(text, true);
    }

    private List<Raider> helpers() {
        return level().getEntitiesOfClass(Raider.class, getBoundingBox().inflate(40), r -> r.master == this && r.isAlive());
    }

    private void chooseMove(LivingEntity target) {
        double distance = distanceTo(target);
        double reach = reach() * 0.85;
        if (kind().isBoss() && --specialWait <= 0) {
            specialWait = furious ? 50 : 85;
            boolean call = random.nextInt(4) == 0 && helpers().size() < 2;
            begin(call ? Move.SUMMON : switch (kind()) {
                case KING -> Move.DASH;
                case KNIGHT -> distance < 5 && random.nextInt(3) > 0 ? Move.WHIRL : Move.FANGS;
                default -> distance < 7 && random.nextInt(3) > 0 ? Move.SLAM : Move.THROW;
            });
        } else if (meleeWait <= 0 && distance < reach + target.getBbWidth() / 2 && Math.abs(target.getY() - getY()) < getBbHeight()) {
            meleeWait = kind().isBoss() ? furious ? 22 : 30 : 26;
            begin(Move.SWING);
        }
    }

    private double reach() {
        return 1.6 + 1.5 * getScale();
    }

    private void hit(LivingEntity target, double damage, double push) {
        if (target instanceof Raider || !struck.add(target)) return;
        if (target.hurt(damageSources().mobAttack(this), (float) damage)) target.knockback(push, getX() - target.getX(), getZ() - target.getZ());
    }

    private List<LivingEntity> around(double radius) {
        return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius, 1.5, radius),
                e -> !(e instanceof Raider) && e.isAlive() && !(e instanceof Player p && (p.isCreative() || p.isSpectator())) && distanceTo(e) <= radius + getBbWidth() / 2 + e.getBbWidth() / 2);
    }

    private void act() {
        Move move = move();
        ServerLevel level = (ServerLevel) level();
        LivingEntity target = getTarget();
        double damage = getAttributeValue(Attributes.ATTACK_DAMAGE);
        moveAge++;
        if (target != null && moveAge < move.hit) {
            getLookControl().setLookAt(target, 30, 30);
            setYRot(net.minecraft.util.Mth.rotLerp(0.3f, getYRot(), (float) Math.toDegrees(Math.atan2(target.getZ() - getZ(), target.getX() - getX())) - 90));
            yBodyRot = getYRot();
        }
        Vec3 front = Vec3.directionFromRotation(0, getYRot());
        switch (move) {
            case SWING -> {
                if (moveAge == move.hit) {
                    level.playSound(null, this, SoundEvents.PLAYER_ATTACK_SWEEP, getSoundSource(), 1, kind().isBoss() ? 0.7f : 1.1f);
                    for (LivingEntity e : around(reach())) {
                        if (e == target || e instanceof Player) if (e.position().subtract(position()).normalize().dot(front) > 0.25) hit(e, damage, 0.6);
                    }
                }
            }
            case DASH -> {
                if (moveAge < move.hit && moveAge % 3 == 0) burst(ParticleTypes.CLOUD, 3, 0.4);
                if (moveAge == move.hit && target != null) {
                    // Skočí i na toho, kdo utekl do výšky
                    Vec3 way = target.position().subtract(position());
                    double far = Math.clamp(way.horizontalDistance() * 0.17, 0.6, 2.2);
                    Vec3 flat = way.multiply(1, 0, 1).normalize().scale(far);
                    setDeltaMovement(flat.x, 0.38 + Math.clamp(way.y * 0.14, 0, 0.8), flat.z);
                    hasImpulse = true;
                    level.playSound(null, this, SoundEvents.TRIDENT_RIPTIDE_1.value(), getSoundSource(), 1, 0.8f);
                }
                if (moveAge > move.hit && moveAge < 38) for (LivingEntity e : around(1.4)) if (e == target || e instanceof Player) hit(e, damage * 1.25, 1.2);
            }
            case SUMMON -> {
                if (moveAge == move.hit) {
                    int count = Math.min(4, 2 + fighters.size() / 2);
                    for (int i = 0; i < count; i++) {
                        Raider helper = Bosses.RAIDER.get().create(level);
                        if (helper == null) break;
                        helper.setKind(kind().helper());
                        helper.master = this;
                        helper.home = home;
                        double angle = Math.PI * 2 * i / count + random.nextDouble();
                        Vec3 at = new Vec3(getX() + Math.cos(angle) * 3, getY(), getZ() + Math.sin(angle) * 3);
                        helper.moveTo(at.x, at.y, at.z, getYRot(), 0);
                        if (!level.noCollision(helper)) helper.moveTo(getX(), getY(), getZ(), getYRot(), 0);
                        helper.setTarget(target);
                        level.addFreshEntity(helper);
                        helper.burst(ParticleTypes.POOF, 12, 0.4);
                    }
                }
            }
            case WHIRL -> {
                if (moveAge < move.hit || moveAge > 56) break;
                if (moveAge % 8 == 0) {
                    struck.clear();
                    level.playSound(null, this, SoundEvents.PLAYER_ATTACK_SWEEP, getSoundSource(), 1.2f, 0.6f);
                    for (LivingEntity e : around(3.4)) if (e == target || e instanceof Player) hit(e, damage * 0.6, 0.5);
                    for (int i = 0; i < 12; i++) {
                        double a = Math.PI * 2 * i / 12;
                        level.sendParticles(ParticleTypes.SWEEP_ATTACK, getX() + Math.cos(a) * 3, getY(0.5), getZ() + Math.sin(a) * 3, 1, 0, 0, 0, 0);
                    }
                }
                if (target != null) {
                    Vec3 way = target.position().subtract(position()).multiply(1, 0, 1);
                    if (way.length() > 1) way = way.normalize().scale(0.21);
                    setDeltaMovement(way.x, getDeltaMovement().y, way.z);
                }
            }
            case FANGS -> {
                if (moveAge < move.hit && moveAge % 2 == 0) burst(ParticleTypes.SOUL_FIRE_FLAME, 4, 0.5);
                if (moveAge == move.hit && target != null) {
                    double angle = Math.atan2(target.getZ() - getZ(), target.getX() - getX());
                    for (int line = furious ? -1 : 0; line <= (furious ? 1 : 0); line++) {
                        for (int i = 1; i <= 14; i++) {
                            double a = angle + line * 0.45, x = getX() + Math.cos(a) * (1 + i * 1.15), z = getZ() + Math.sin(a) * (1 + i * 1.15);
                            double y = ground(x, Math.max(getY(), target.getY()) + 2, z);
                            if (!Double.isNaN(y)) level.addFreshEntity(new EvokerFangs(level, x, y, z, (float) a, i, this));
                        }
                    }
                }
            }
            case SLAM -> {
                if (moveAge == move.hit) {
                    Vec3 way = target == null ? Vec3.ZERO : target.position().subtract(position()).multiply(1, 0, 1);
                    way = way.length() > 0.1 ? way.normalize().scale(Math.min(0.6, way.length() * 0.07)) : Vec3.ZERO;
                    setDeltaMovement(way.x, 0.85, way.z);
                    hasImpulse = true;
                }
                if (moveAge > move.hit + 5 && (onGround() || moveAge == 44) && struck.add(this)) {
                    level.playSound(null, this, SoundEvents.GENERIC_EXPLODE.value(), getSoundSource(), 1.4f, 0.6f);
                    BlockState floor = level.getBlockState(getBlockPosBelowThatAffectsMyMovement());
                    for (int r = 2; r <= 8; r += 2) for (int i = 0; i < r * 6; i++) {
                        double a = Math.PI * 2 * i / (r * 6);
                        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, floor.isAir() ? net.minecraft.world.level.block.Blocks.STONE.defaultBlockState() : floor),
                                getX() + Math.cos(a) * r, getY() + 0.2, getZ() + Math.sin(a) * r, 3, 0.2, 0.2, 0.2, 0.1);
                    }
                    // Kdo je zrovna ve vzduchu, tomu se vlna vyhne
                    for (LivingEntity e : around(7.5)) if ((e == target || e instanceof Player) && (e.onGround() || distanceTo(e) < 2.5)) {
                        hit(e, damage * (distanceTo(e) < 4 ? 1.2 : 0.7), 0.9);
                        e.push(0, 0.45, 0);
                        e.hurtMarked = true;
                    }
                }
            }
            case THROW -> {
                if (moveAge == move.hit && target != null) {
                    for (int i = furious ? -1 : 0; i <= (furious ? 1 : 0); i++) {
                        Boulder stone = new Boulder(level, this);
                        stone.setPos(getX() + front.x, getY() + getBbHeight() * 0.95, getZ() + front.z);
                        Vec3 way = target.getEyePosition().subtract(stone.position()).yRot(i * 0.25f);
                        stone.shoot(way.x, way.y + way.horizontalDistance() * 0.12, way.z, 1.35f, 1);
                        level.addFreshEntity(stone);
                    }
                    level.playSound(null, this, SoundEvents.SNOWBALL_THROW, getSoundSource(), 1.5f, 0.4f);
                }
            }
            default -> {}
        }
        if (moveAge >= move.length) entityData.set(MOVE, 0);
    }

    private double ground(double x, double from, double z) {
        for (int i = 0; i < 8; i++) {
            BlockPos p = BlockPos.containing(x, from - i, z);
            if (level().getBlockState(p.below()).isFaceSturdy(level(), p.below(), net.minecraft.core.Direction.UP) && level().getBlockState(p).getCollisionShape(level(), p).isEmpty()) return p.getY();
        }
        return Double.NaN;
    }

    private void burst(ParticleOptions what, int count, double spread) {
        ((ServerLevel) level()).sendParticles(what, getX(), getY(0.4), getZ(), count, spread, spread, spread, 0.03);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || home != null && target.distanceToSqr(Vec3.atCenterOf(home)) > 34 * 34)) {
            setTarget(null);
            target = null;
        }
        if (meleeWait > 0) meleeWait--;
        if (move() != Move.NONE) act();
        else if (target != null) chooseMove(target);
        if (!kind().isBoss()) {
            if (master != null && !master.isAlive()) kill();
            return;
        }
        bar.setProgress(getHealth() / getMaxHealth());
        if (!furious && getHealth() < getMaxHealth() / 2) {
            furious = true;
            specialWait = 10;
            say("mince.boss.furious." + kind().family, SoundEvents.RAVAGER_ROAR, 0.8f);
            burst(ParticleTypes.ANGRY_VILLAGER, 15, 1);
        }
        // Když všichni utečou, pomalu se uzdraví
        calm = target == null ? calm + 1 : 0;
        if (calm > 200 && tickCount % 20 == 0) heal(getMaxHealth() / 25);
        if (home != null && tickCount % 20 == 0) {
            double away = distanceToSqr(Vec3.atCenterOf(home));
            if (away > 38 * 38) {
                burst(ParticleTypes.POOF, 20, 0.6);
                moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
            } else if (target == null && away > 12 * 12) getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0.9);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide() && move() != Move.NONE) moveAge++;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key.equals(MOVE) && level().isClientSide()) moveAge = 0;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof Raider) return false;
        float before = getHealth();
        boolean hurt = super.hurt(source, amount);
        if (hurt && source.getEntity() instanceof ServerPlayer player) fighters.merge(player.getUUID(), Math.max(0, before - getHealth()), Float::sum);
        return hurt;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level().isClientSide() || !kind().isBoss()) return;
        bar.removeAllPlayers();
        helpers().forEach(LivingEntity::kill);
        if (onDefeat != null) onDefeat.accept(this);
        onDefeat = null;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (kind().isBoss()) bar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    @Override
    public boolean isAlliedTo(Entity other) {
        return other instanceof Raider || super.isAlliedTo(other);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean fireImmune() {
        return kind().isBoss() || super.fireImmune();
    }

    @Override
    public boolean canUsePortal(boolean vehicles) {
        return false;
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return switch (kind().family) {
            case 1 -> SoundEvents.WITHER_SKELETON_HURT;
            case 2 -> SoundEvents.IRON_GOLEM_HURT;
            default -> SoundEvents.PILLAGER_HURT;
        };
    }

    @Override
    protected SoundEvent getDeathSound() {
        return switch (kind().family) {
            case 1 -> SoundEvents.WITHER_SKELETON_DEATH;
            case 2 -> SoundEvents.IRON_GOLEM_DEATH;
            default -> SoundEvents.PILLAGER_DEATH;
        };
    }

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * (kind().isBoss() ? 0.7f : 1);
    }

    /** Během útoku nikam nejde. */
    private final class Busy extends Goal {
        Busy() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return move() != Move.NONE;
        }
    }

    private final class Chase extends Goal {
        private int wait;

        Chase() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return getTarget() != null;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity target = getTarget();
            if (target == null) return;
            getLookControl().setLookAt(target, 30, 30);
            if (--wait > 0) return;
            wait = 8;
            if (distanceTo(target) < reach() * 0.6) getNavigation().stop();
            else getNavigation().moveTo(target, furious ? 1.2 : 1);
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }
    }
}
