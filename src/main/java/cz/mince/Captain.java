package cz.mince;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.List;

/** Kapitán Zasebloudil: mapy za denní úkoly a za sehnané zboží tajemství utopené lodi s jeho ukrytou truhlou. */
public final class Captain {
    private static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(MinceMod.MODID, "shipwreck"));

    private record Want(Item item, int count) {}

    /** Co kapitán postupně chce; každému hráči začíná jinde. */
    private static final List<List<Want>> WANTS = List.of(
            List.of(new Want(Items.INK_SAC, 12), new Want(Items.GLOW_INK_SAC, 6), new Want(Items.COMPASS, 1)),
            List.of(new Want(Items.COOKED_COD, 24), new Want(Items.PUFFERFISH, 2), new Want(Items.GOLDEN_CARROT, 8)),
            List.of(new Want(Items.SPYGLASS, 1), new Want(Items.ENDER_PEARL, 3), new Want(Items.LEAD, 4)),
            List.of(new Want(Items.NAUTILUS_SHELL, 1), new Want(Items.DRIED_KELP_BLOCK, 8), new Want(Items.GOLD_INGOT, 8)),
            List.of(new Want(Items.CLOCK, 1), new Want(Items.HONEY_BOTTLE, 6), new Want(Items.TROPICAL_FISH, 4)));

    private Captain() {}

    private static List<Want> wants(ServerPlayer player) {
        return WANTS.get(Math.floorMod(player.getUUID().hashCode() + PlayerStore.forever(player).getInt("vraky"), WANTS.size()));
    }

    static void open(ServerPlayer player) {
        Gui.open(player, Component.translatable("mince.captain.title"), 3, gui -> {
            int maps = Quests.waitingMaps(player);
            gui.button(11, Gui.icon(new ItemStack(maps > 0 ? Items.FILLED_MAP : Items.MAP), Component.translatable("mince.quest.maps", maps).withStyle(ChatFormatting.GOLD),
                    Component.translatable(maps > 0 ? "mince.captain.map" : "mince.quest.no_map")), p -> {
                if (Quests.waitingMaps(p) <= 0) return;
                p.closeContainer();
                Quests.claim(p);
            });
            gui.button(13, Gui.icon(new ItemStack(Items.WRITABLE_BOOK), Component.translatable("mince.quest.title").withStyle(ChatFormatting.GREEN)), p -> Gui.later(p, () -> Quests.open(p)));
            List<Want> wants = wants(player);
            Component[] lore = new Component[wants.size() + 2];
            lore[0] = Component.translatable("mince.captain.wreck.lore");
            for (int i = 0; i < wants.size(); i++) {
                Want w = wants.get(i);
                int has = Math.min(w.count, player.getInventory().countItem(w.item));
                lore[i + 1] = Component.literal((has >= w.count ? "✔ " : "✘ ") + has + "/" + w.count + " ").append(w.item.getDescription())
                        .withStyle(has >= w.count ? ChatFormatting.GREEN : ChatFormatting.RED);
            }
            lore[wants.size() + 1] = Component.translatable(PlayerStore.get(player, "vrak") > 0 ? "mince.captain.wreck.tomorrow" : "mince.captain.wreck.click");
            gui.button(15, Gui.icon(new ItemStack(Items.HEART_OF_THE_SEA), Component.translatable("mince.captain.wreck").withStyle(ChatFormatting.AQUA), lore), Captain::secret);
        });
    }

    private static void say(ServerPlayer player, String key) {
        player.sendSystemMessage(Component.translatable("mince.captain.says", Component.translatable(key)).withStyle(ChatFormatting.AQUA));
    }

    static void secret(ServerPlayer player) {
        player.closeContainer();
        if (PlayerStore.get(player, "vrak") > 0) {
            say(player, "mince.captain.wreck.tomorrow");
            return;
        }
        List<Want> wants = wants(player);
        if (wants.stream().anyMatch(w -> player.getInventory().countItem(w.item) < w.count)) {
            say(player, "mince.captain.wreck.missing");
            player.playNotifySound(SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 0.6f, 0.8f);
            return;
        }
        // Zboží se vezme, až když je co prozradit
        ItemStack book = search(player.server.overworld(), player.getRandom());
        if (book == null) {
            say(player, "mince.captain.wreck.nowhere");
            return;
        }
        for (Want w : wants) player.getInventory().clearOrCountMatchingItems(s -> s.is(w.item), w.count, player.inventoryMenu.getCraftSlots());
        PlayerStore.add(player, "vrak", 1);
        var data = PlayerStore.forever(player);
        data.putInt("vraky", data.getInt("vraky") + 1);
        StarterKit.hand(player, book);
        say(player, "mince.captain.wreck.done");
        player.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.NEUTRAL, 1, 1);
    }

    /** Najde vrak, ukryje u něj truhlu a sepíše zápisník; null, když v okolí žádný vrak není. */
    private static ItemStack search(ServerLevel level, RandomSource random) {
        BlockPos spawn = level.getSharedSpawnPos();
        for (int attempt = 0; attempt < 3; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2, distance = 300 + random.nextDouble() * 1500;
            BlockPos from = spawn.offset((int) (Math.cos(angle) * distance), 0, (int) (Math.sin(angle) * distance));
            BlockPos at = level.findNearestMapStructure(StructureTags.SHIPWRECK, from, 12, false);
            if (at == null || !level.getWorldBorder().isWithinBounds(at)) continue;
            BoundingBox ship = null;
            var structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
            for (var e : level.getChunk(at.getX() >> 4, at.getZ() >> 4).getAllStarts().entrySet()) {
                StructureStart start = e.getValue();
                if (start.isValid() && structures.wrapAsHolder(e.getKey()).is(StructureTags.SHIPWRECK)) ship = start.getBoundingBox();
            }
            if (ship == null) continue;
            BlockPos middle = ship.getCenter();
            // Dva bloky západně od vraku, dva bloky pod dnem
            int x = ship.minX() - 2, z = middle.getZ();
            level.getChunk(x >> 4, z >> 4);
            int floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
            BlockPos chest = new BlockPos(x, floor - 2, z);
            if (chest.getY() <= level.getMinBuildHeight() + 5 || SpawnData.isProtected(level, chest, 32)) continue;
            if (level.getBlockEntity(chest) != null && !level.getBlockState(chest).is(Blocks.CHEST)) continue;
            if (!level.getBlockState(chest).is(Blocks.CHEST)) level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
            if (level.getBlockEntity(chest) instanceof RandomizableContainerBlockEntity c && c.getLootTable() == null && c.isEmpty()) c.setLootTable(LOOT, random.nextLong());
            return book(middle, chest, Math.max(0, level.getSeaLevel() - 1 - floor));
        }
        return null;
    }

    private static ItemStack book(BlockPos ship, BlockPos chest, int depth) {
        MutableComponent where = Component.translatable("mince.captain.book.1", ship.getX(), ship.getZ(),
                depth > 0 ? Component.translatable("mince.captain.book.depth", depth) : Component.translatable("mince.captain.book.beach"));
        Component hidden = Component.translatable("mince.captain.book.2", chest.getX(), chest.getY(), chest.getZ());
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Tajemství utopené lodi"), "Kapitán Zasebloudil", 0,
                List.of(Filterable.passThrough(where), Filterable.passThrough(hidden)), true));
        book.set(DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(List.of(Component.translatable("mince.captain.book.lore", ship.getX(), ship.getZ()))));
        return book;
    }
}
