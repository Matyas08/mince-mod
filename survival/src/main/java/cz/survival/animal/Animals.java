package cz.survival.animal;

import cz.survival.Content;
import cz.survival.Survival;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.RegistryObject;

import java.util.EnumMap;
import java.util.Map;

/** Registrace zvířat, jejich vajíček a míst, kde se rodí. */
public final class Animals {
    public static final Map<Kind, RegistryObject<EntityType<Critter>>> TYPES = new EnumMap<>(Kind.class);

    private Animals() {}

    public static void register(IEventBus bus) {
        for (Kind k : Kind.values()) {
            RegistryObject<EntityType<Critter>> type = Survival.ENTITIES.register(k.id(), () -> EntityType.Builder.of(Critter::new, k.category).sized(k.width, k.height).eyeHeight(k.height * 0.8f).clientTrackingRange(10).build(k.id()));
            TYPES.put(k, type);
            Content.item(k.id() + "_spawn_egg", p -> new ForgeSpawnEggItem(type, k.color, k.spots, p));
        }
        bus.addListener(Animals::attributes);
        bus.addListener(Animals::placements);
    }

    public static EntityType<Critter> type(String id) {
        return TYPES.get(Kind.valueOf(id.toUpperCase(java.util.Locale.ROOT))).get();
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        TYPES.forEach((k, t) -> event.put(t.get(), Critter.attributes(k).build()));
    }

    private static void placements(SpawnPlacementRegisterEvent event) {
        TYPES.forEach((k, t) -> event.register(t.get(), k == Kind.CRAYFISH ? SpawnPlacementTypes.IN_WATER : k == Kind.DRAGONFLY ? SpawnPlacementTypes.NO_RESTRICTIONS : SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (type, level, why, pos, random) -> fits(k, level, pos, random), SpawnPlacementRegisterEvent.Operation.REPLACE));
    }

    private static boolean fits(Kind k, ServerLevelAccessor level, BlockPos pos, RandomSource random) {
        return switch (k) {
            case CRAYFISH -> level.getFluidState(pos).is(FluidTags.WATER) && pos.getY() > level.getSeaLevel() - 12 && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
            case SALAMANDER -> pos.getY() < level.getSeaLevel() - 6 && level.getRawBrightness(pos, 0) < 8 && level.getBlockState(pos.below()).is(net.minecraft.world.level.block.Blocks.MOSS_BLOCK);
            case DRAGONFLY -> pos.getY() >= level.getSeaLevel() - 1 && level.getRawBrightness(pos, 0) > 9 && water(level, pos, 4);
            case DUCK, HERON, BEAVER -> level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP) && level.getRawBrightness(pos, 0) > 8 && water(level, pos, 6);
            default -> (level.getBlockState(pos.below()).is(BlockTags.ANIMALS_SPAWNABLE_ON) || level.getBlockState(pos.below()).is(BlockTags.DIRT)) && level.getRawBrightness(pos, 0) > 8;
        };
    }

    private static boolean water(ServerLevelAccessor level, BlockPos pos, int r) {
        for (int i = 0; i < 24; i++) {
            BlockPos p = pos.offset(level.getRandom().nextInt(r * 2 + 1) - r, -level.getRandom().nextInt(3), level.getRandom().nextInt(r * 2 + 1) - r);
            if (level.hasChunkAt(p) && level.getFluidState(p).is(FluidTags.WATER)) return true;
        }
        return false;
    }

    /** Usadí zvíře už při tvorbě krajiny (bobr v hrázi, mlok v síni). */
    public static void settle(WorldGenLevel level, EntityType<Critter> type, BlockPos pos) {
        if (!level.ensureCanWrite(pos)) return;
        Critter c = type.create(level.getLevel());
        if (c == null) return;
        c.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.getRandom().nextFloat() * 360, 0);
        c.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null);
        c.setPersistenceRequired();
        level.addFreshEntityWithPassengers(c);
    }
}
