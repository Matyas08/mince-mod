package cz.mince;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.level.storage.loot.LootTable;

import javax.annotation.Nullable;
import java.util.List;

/** Zakope truhlu na náhodném místě v okolí spawnu a vyrobí k ní mapu. */
public final class Treasures {
    private static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(MinceMod.MODID, "treasure"));

    private Treasures() {}

    /** @return mapa, nebo null, pokud se místo nenašlo (třeba ostrov uprostřed oceánu) */
    @Nullable
    public static ItemStack create(ServerLevel anyLevel, RandomSource random) {
        ServerLevel level = anyLevel.getServer().overworld();
        BlockPos chest = bury(level, random);
        if (chest == null) return null;
        ItemStack map = MapItem.create(level, chest.getX(), chest.getZ(), (byte) 2, true, true);
        MapItem.renderBiomePreviewMap(level, map);
        MapItemSavedData.addTargetDecoration(map, chest, "+", MapDecorationTypes.RED_X);
        map.set(DataComponents.ITEM_NAME, Component.translatable("mince.treasure.map"));
        map.set(DataComponents.LORE, new ItemLore(List.of(Component.translatable("mince.treasure.lore", chest.getX(), chest.getZ()))));
        return map;
    }

    @Nullable
    private static BlockPos bury(ServerLevel level, RandomSource random) {
        BlockPos spawn = level.getSharedSpawnPos();
        int min = Config.TREASURE_MIN.get(), max = Math.max(min + 1, Config.TREASURE_MAX.get());
        for (int attempt = 0, loaded = 0; attempt < 200 && loaded < 8; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2, distance = min + random.nextDouble() * (max - min);
            BlockPos p = spawn.offset((int) (Math.cos(angle) * distance), 0, (int) (Math.sin(angle) * distance));
            if (!level.getWorldBorder().isWithinBounds(p)) continue;
            // Biom jde zjistit bez načítání mapy, takže voda se vyřadí levně
            Holder<Biome> biome = level.getUncachedNoiseBiome(p.getX() >> 2, level.getSeaLevel() >> 2, p.getZ() >> 2);
            if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER)) continue;
            loaded++;
            LevelChunk chunk = level.getChunk(p.getX() >> 4, p.getZ() >> 4);
            if (chunk.getInhabitedTime() > 6000) continue; // tady už někdo bydlí
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()) - 1;
            BlockPos top = new BlockPos(p.getX(), y, p.getZ()), chest = top.below(3);
            BlockState surface = level.getBlockState(top);
            if (!surface.getFluidState().isEmpty() || !surface.isSolidRender(level, top) || surface.hasBlockEntity()) continue;
            if (SpawnData.isProtected(level, chest, 32) || !level.getBlockState(chest).isSolidRender(level, chest)
                    || !level.getBlockState(chest.above()).isSolidRender(level, chest.above())) continue;
            level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
            if (level.getBlockEntity(chest) instanceof RandomizableContainerBlockEntity c) c.setLootTable(LOOT, random.nextLong());
            return chest;
        }
        return null;
    }
}
