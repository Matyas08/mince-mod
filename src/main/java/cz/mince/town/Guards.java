package cz.mince.town;

import cz.mince.Config;
import cz.mince.MinceMod;
import cz.mince.SpawnData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Doplňuje strážce do vesnic (i do těch, které už ve světě stojí) a občas pošle krajinou hlídku. */
public final class Guards {
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, MinceMod.MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MinceMod.MODID);
    public static final RegistryObject<EntityType<Guard>> GUARD = TYPES.register("guard", () -> EntityType.Builder.<Guard>of(Guard::new, MobCategory.MISC)
            .sized(0.6f, 1.95f).eyeHeight(1.65f).clientTrackingRange(8).build("guard"));
    public static final RegistryObject<Item> EGG = ITEMS.register("guard_spawn_egg", () -> new ForgeSpawnEggItem(GUARD, 0x8E9299, 0x2F5FA8, new Item.Properties()));

    private static final int NEAR = 32, AREA = 32;
    /** Za padlého strážce přijde nový až za 10 minut. */
    private static final int REPLACE = 12000;
    private static final Map<BlockPos, Long> NEXT = new HashMap<>();
    private static final Set<BlockPos> COMPLETE = new HashSet<>();

    private Guards() {}

    public static void register(IEventBus bus) {
        TYPES.register(bus);
        ITEMS.register(bus);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(GUARD.get(), Guard.attributes().build()));
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent.Post event) {
        int now = event.getServer().getTickCount();
        ServerLevel level = event.getServer().overworld();
        if (now % 100 == 50) HomeGuards.tick(event.getServer());
        if (now % 100 == 0 && Config.GUARDS.get() > 0) {
            Set<BlockPos> done = new HashSet<>();
            for (ServerPlayer player : level.players()) {
                if (player.isSpectator()) continue;
                level.getPoiManager().findClosest(t -> t.is(PoiTypes.MEETING), player.blockPosition(), NEAR, PoiManager.Occupancy.ANY)
                        .filter(done::add).ifPresent(bell -> village(level, bell));
            }
        }
        // Každou minutu se losuje, průměrná doba tak odpovídá nastavení
        if (now % 1200 == 600 && Config.PATROLS.get() > 0 && !level.players().isEmpty() && level.random.nextInt(Config.PATROLS.get()) == 0) {
            patrol(level, level.players().get(level.random.nextInt(level.players().size())));
        }
    }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent event) {
        NEXT.clear();
        COMPLETE.clear();
    }

    private static void village(ServerLevel level, BlockPos bell) {
        if (SpawnData.isProtected(level, bell, 0) || level.getGameTime() < NEXT.getOrDefault(bell, 0L) || !loaded(level, bell)) return;
        AABB area = new AABB(bell).inflate(AREA);
        if (level.getEntitiesOfClass(Villager.class, area).size() < 2) return;
        // Kdo se za nepřítelem zaběhl o kus dál, se pořád počítá
        int count = level.getEntitiesOfClass(Guard.class, area.inflate(16), g -> bell.equals(g.post())).size();
        if (count >= Config.GUARDS.get()) {
            COMPLETE.add(bell);
            return;
        }
        if (COMPLETE.remove(bell)) {
            NEXT.put(bell, level.getGameTime() + REPLACE);
            return;
        }
        for (int i = 0; i < 12; i++) {
            BlockPos at = ground(level, bell.offset(level.random.nextInt(25) - 12, 0, level.random.nextInt(25) - 12));
            if (at == null || Math.abs(at.getY() - bell.getY()) > 8) continue;
            Guard guard = spawn(level, at, MobSpawnType.EVENT);
            if (guard == null) return;
            guard.arm(count % 2 == 0 ? level.random.nextInt(2) : 2 + level.random.nextInt(2)); // napůl šermíři a lučištníci
            guard.station(bell);
            level.addFreshEntity(guard);
            return;
        }
    }

    /** Jinak by se strážci v nenačteném okolí přidávali znovu a znovu. */
    private static boolean loaded(ServerLevel level, BlockPos p) {
        int r = AREA + 16;
        for (int x = p.getX() - r >> 4; x <= p.getX() + r >> 4; x++) for (int z = p.getZ() - r >> 4; z <= p.getZ() + r >> 4; z++) {
            if (!level.areEntitiesLoaded(ChunkPos.asLong(x, z))) return false;
        }
        return true;
    }

    private static void patrol(ServerLevel level, ServerPlayer player) {
        if (player.isSpectator() || SpawnData.isProtected(level, player.blockPosition(), 40)) return;
        if (!level.getEntitiesOfClass(Guard.class, player.getBoundingBox().inflate(96), g -> g.post() == null).isEmpty()) return;
        double angle = level.random.nextDouble() * Math.PI * 2;
        BlockPos middle = player.blockPosition().offset((int) (Math.cos(angle) * 40), 0, (int) (Math.sin(angle) * 40));
        Guard leader = null;
        int size = 2 + level.random.nextInt(2);
        for (int i = 0; i < 20 && size > 0; i++) {
            BlockPos at = ground(level, middle.offset(level.random.nextInt(9) - 4, 0, level.random.nextInt(9) - 4));
            if (at == null || SpawnData.isProtected(level, at, 0)) continue;
            Guard guard = spawn(level, at, MobSpawnType.PATROL);
            if (guard == null) return;
            if (leader == null) leader = guard;
            guard.startPatrol(leader);
            level.addFreshEntity(guard);
            size--;
        }
    }

    static Guard spawn(ServerLevel level, BlockPos at, MobSpawnType type) {
        Guard guard = GUARD.get().create(level);
        if (guard == null) return null;
        guard.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360, 0);
        guard.finalizeSpawn(level, level.getCurrentDifficultyAt(at), type, null);
        return guard;
    }

    /** Suchá pevná zem pod širým nebem. */
    static BlockPos ground(ServerLevel level, BlockPos p) {
        if (!level.isPositionEntityTicking(p)) return null;
        BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p);
        BlockState below = level.getBlockState(at.below());
        return below.isFaceSturdy(level, at.below(), net.minecraft.core.Direction.UP) && below.getFluidState().isEmpty()
                && level.getBlockState(at).getCollisionShape(level, at).isEmpty() && level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty() ? at : null;
    }

    /** Zatoulaný šíp strážce neublíží nikomu, koho má chránit. */
    @SubscribeEvent
    public static void onAttack(LivingAttackEvent event) {
        if (event.getSource().getEntity() instanceof Guard && Guard.friend(event.getEntity())) event.setCanceled(true);
    }
}
