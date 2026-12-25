package cz.mince;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.logging.LogUtils;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Clearable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Příkazy /mince spawn a /mince spawn zpet. */
public final class SpawnManager {
    private static final int SIZE = 2 * SpawnBuilder.RADIUS + 1;
    private static final Vec3i BOX = new Vec3i(SIZE, SpawnBuilder.BELOW + SpawnBuilder.ABOVE + 1, SIZE);

    private SpawnManager() {}

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("mince").requires(s -> s.hasPermission(2))
                .then(Commands.literal("spawn")
                        .executes(c -> report(c.getSource(), build(c.getSource().getLevel(), BlockPos.containing(c.getSource().getPosition()).below())))
                        .then(Commands.literal("zpet").executes(c -> report(c.getSource(), undo(c.getSource().getServer().overworld()))))));
    }

    /** Výsledek je klíč překladu; vše kromě „mince.spawn.ok.*“ je chyba. */
    private static int report(CommandSourceStack source, String key) {
        if (key.startsWith("mince.spawn.ok.")) {
            source.sendSuccess(() -> Component.translatable(key), true);
            return 1;
        }
        source.sendFailure(Component.translatable(key));
        return 0;
    }

    /** @param center blok, na kterém hráč stojí; stane se středem dlažby */
    public static String build(ServerLevel level, BlockPos center) {
        if (level != level.getServer().overworld()) return "mince.spawn.overworld";
        SpawnData data = SpawnData.get(level);
        if (data.center != null) return "mince.spawn.exists";
        if (center.getY() - SpawnBuilder.BELOW <= level.getMinBuildHeight() || center.getY() + SpawnBuilder.ABOVE >= level.getMaxBuildHeight()) {
            return "mince.spawn.height";
        }

        BlockPos corner = corner(center, SpawnBuilder.RADIUS);
        StructureTemplate original = new StructureTemplate();
        original.fillFromWorld(level, corner, BOX, false, null);
        try {
            NbtIo.writeCompressed(original.save(new CompoundTag()), undoFile(level));
        } catch (IOException e) {
            // Bez zálohy se nestaví
            LogUtils.getLogger().error("Zalohu terenu se nepodarilo ulozit", e);
            return "mince.spawn.backup";
        }

        data.center = center.immutable();
        data.radius = SpawnBuilder.RADIUS;
        data.oldSpawn = level.getSharedSpawnPos();
        data.oldAngle = level.getSharedSpawnAngle();
        data.oldRadius = level.getGameRules().getInt(GameRules.RULE_SPAWN_RADIUS);
        data.setDirty();

        clearContainers(level, corner, BOX);
        new SpawnBuilder(level, center).build();
        Merchants.spawnAll(level, center);
        SpawnBuilder.labels(level, center);
        level.setDefaultSpawnPos(center.offset(0, 1, 11), 180);
        level.getGameRules().getRule(GameRules.RULE_SPAWN_RADIUS).set(0, level.getServer());
        return "mince.spawn.ok.built";
    }

    public static String undo(ServerLevel level) {
        SpawnData data = SpawnData.get(level);
        if (data.center == null) return "mince.spawn.none";
        StructureTemplate original = new StructureTemplate();
        try {
            original.load(level.holderLookup(Registries.BLOCK), NbtIo.readCompressed(undoFile(level), NbtAccounter.unlimitedHeap()));
        } catch (IOException e) {
            LogUtils.getLogger().error("Zalohu terenu se nepodarilo nacist", e);
            return "mince.spawn.backup";
        }
        BlockPos corner = corner(data.center, data.radius);
        Vec3i size = original.getSize();
        // Nejdřív načíst okolí, jinak by se vzdálení obchodníci nenašli
        for (int x = corner.getX() >> 4; x <= corner.getX() + size.getX() >> 4; x++) {
            for (int z = corner.getZ() >> 4; z <= corner.getZ() + size.getZ() >> 4; z++) level.getChunk(x, z);
        }
        level.getEntitiesOfClass(Entity.class, AABB.encapsulatingFullBlocks(corner, corner.offset(size)), e -> e.getTags().contains(Merchants.TAG)).forEach(Entity::discard);
        clearContainers(level, corner, size);
        original.placeInWorld(level, corner, corner, new StructurePlaceSettings().setKnownShape(true).setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING),
                level.getRandom(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);

        level.setDefaultSpawnPos(data.oldSpawn, data.oldAngle);
        level.getGameRules().getRule(GameRules.RULE_SPAWN_RADIUS).set(data.oldRadius, level.getServer());
        data.center = null;
        data.setDirty();
        return "mince.spawn.ok.undone";
    }

    /** Aby se při nahrazení truhel jejich obsah nevysypal na zem (v záloze zůstává). */
    private static void clearContainers(ServerLevel level, BlockPos corner, Vec3i size) {
        for (BlockPos pos : BlockPos.betweenClosed(corner, corner.offset(size).offset(-1, -1, -1))) {
            if (level.getBlockState(pos).hasBlockEntity()) Clearable.tryClear(level.getBlockEntity(pos));
        }
    }

    private static BlockPos corner(BlockPos center, int radius) {
        return center.offset(-radius, -SpawnBuilder.BELOW, -radius);
    }

    private static Path undoFile(ServerLevel level) throws IOException {
        Path dir = level.getServer().getWorldPath(LevelResource.ROOT).resolve("data");
        Files.createDirectories(dir);
        return dir.resolve("mince_spawn_zaloha.nbt");
    }
}
