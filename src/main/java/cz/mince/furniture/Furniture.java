package cz.mince.furniture;

import cz.mince.MinceMod;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import cz.mince.PostOffice;
import cz.mince.Quests;
import cz.mince.StarterKit;
import cz.mince.pets.FoodBowlBlock;
import cz.mince.pets.PetBedBlock;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Všechen nábytek. Pořadí registrace je i pořadí v kreativní záložce. */
public final class Furniture {
    public static final List<String> WOODS = List.of("oak", "spruce", "dark_oak");
    public static final List<String> COLORS = List.of("white", "gray", "black", "red", "blue", "green");

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MinceMod.MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MinceMod.MODID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MinceMod.MODID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MinceMod.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, MinceMod.MODID);

    public static final Map<String, RegistryObject<Block>> ALL = new LinkedHashMap<>();
    private static final List<RegistryObject<Block>> STORAGE_BLOCKS = new ArrayList<>();

    static {
        VoxelShape chair = Shapes.or(Block.box(2, 0, 2, 14, 9, 14), Block.box(2, 9, 12, 14, 20, 14));
        for (String w : WOODS) add(w + "_chair", () -> new FurnitureBlock(wood(), chair, 0.5625));
        for (String w : WOODS) add(w + "_table", () -> new TableBlock(wood(), 16));
        for (String w : WOODS) add(w + "_coffee_table", () -> new TableBlock(wood(), 8));
        for (String c : COLORS) add(c + "_sofa", () -> new SofaBlock(wood().sound(SoundType.WOOL)));
        storage("kitchen_counter", () -> new StorageBlock(wood(), Shapes.block()));
        add("kitchen_sink", () -> new SinkBlock(wood()));
        add("stove", () -> new SwitchBlock(metal().lightLevel(s -> s.getValue(SwitchBlock.LIT) ? 9 : 0), Shapes.block(), true, SoundEvents.FLINTANDSTEEL_USE));
        storage("kitchen_cabinet", () -> new StorageBlock(wood(), Block.box(0, 2, 7, 16, 16, 16)));
        storage("fridge", () -> new FridgeBlock(metal()));
        storage("nightstand", () -> new StorageBlock(wood(), Block.box(1, 0, 1, 15, 14, 16)));
        add("lamp", () -> new SwitchBlock(wood().lightLevel(s -> s.getValue(SwitchBlock.LIT) ? 14 : 0),
                Shapes.or(Block.box(5, 0, 5, 11, 7, 11), Block.box(3, 7, 3, 13, 15, 13)), false, SoundEvents.LEVER_CLICK));

        // drobnosti a dekorace
        VoxelShape pedestal = Shapes.or(Block.box(2, 0, 2, 14, 3, 14), Block.box(4, 3, 4, 12, 11, 12), Block.box(2, 11, 2, 14, 14, 14));
        add("pedestal", () -> new DisplayBlock(Properties.of().strength(1.5f, 6).sound(SoundType.STONE).noOcclusion(), pedestal, false));
        add("jar", () -> new DisplayBlock(Properties.of().strength(0.3f).sound(SoundType.GLASS).noOcclusion(),
                Shapes.or(Block.box(3, 0, 3, 13, 12, 13), Block.box(5, 12, 5, 11, 15, 11)), true));
        storage("sack", () -> new StorageBlock(wood().sound(SoundType.WOOL), Block.box(2, 0, 2, 14, 13, 14)));
        gadget("globe", wood(), Shapes.or(Block.box(5, 0, 5, 11, 2, 11), Block.box(3, 3, 3, 13, 13, 13)), GadgetBlock.Kind.GLOBE, null);
        gadget("weathervane", metal(), Shapes.or(Block.box(7, 0, 7, 9, 12, 9), Block.box(6, 9, 1, 10, 16, 15)), GadgetBlock.Kind.WEATHERVANE, null);
        gadget("wall_clock", wood(), Block.box(2, 2, 14, 14, 14, 16), GadgetBlock.Kind.CLOCK, null);
        add("flower_box", () -> new FurnitureBlock(wood(), Block.box(0, 0, 8, 16, 7, 16), 0));
        add("picture", () -> new cz.mince.picture.PictureBlock(wood().strength(0.5f)));
        gadget("notice_board", wood(), Block.box(0, 1, 13, 16, 15, 16), GadgetBlock.Kind.MENU, Quests::open);
        gadget("mailbox", metal(), Shapes.or(Block.box(6, 0, 6, 10, 8, 10), Block.box(4, 8, 2, 12, 16, 14)), GadgetBlock.Kind.MENU, PostOffice::collect);

        // mazlíčci
        for (String c : COLORS) add(c + "_pet_bed", () -> new PetBedBlock(wood().strength(0.8f).sound(SoundType.WOOL)));
        add("food_bowl", () -> new FoodBowlBlock(Properties.of().strength(0.6f).sound(SoundType.STONE).noOcclusion()));

        // jen pro spawn, bez receptu a nerozbitné
        gadget("starter_chest", Properties.of().strength(-1, 3600000).noLootTable().sound(SoundType.WOOD).noOcclusion().lightLevel(s -> 9),
                Block.box(1, 0, 2, 15, 13, 14), GadgetBlock.Kind.MENU, StarterKit::open);
        gadget("post_counter", Properties.of().strength(-1, 3600000).noLootTable().sound(SoundType.WOOD).noOcclusion(),
                Shapes.block(), GadgetBlock.Kind.MENU, PostOffice::open);
    }

    public static final RegistryObject<BlockEntityType<DisplayBlockEntity>> DISPLAY = BLOCK_ENTITIES.register("display", () ->
            BlockEntityType.Builder.of(DisplayBlockEntity::new, get("pedestal"), get("jar")).build(null));

    public static final RegistryObject<BlockEntityType<cz.mince.picture.PictureBlockEntity>> PICTURE = BLOCK_ENTITIES.register("picture", () ->
            BlockEntityType.Builder.of(cz.mince.picture.PictureBlockEntity::new, get("picture")).build(null));

    public static final RegistryObject<BlockEntityType<StorageBlockEntity>> STORAGE = BLOCK_ENTITIES.register("storage", () ->
            BlockEntityType.Builder.of(StorageBlockEntity::new, STORAGE_BLOCKS.stream().map(RegistryObject::get).toArray(Block[]::new)).build(null));

    public static final RegistryObject<EntityType<SeatEntity>> SEAT = ENTITIES.register("seat", () ->
            EntityType.Builder.<SeatEntity>of(SeatEntity::new, MobCategory.MISC).sized(0.01f, 0.01f).noSave().noSummon().fireImmune()
                    .clientTrackingRange(8).updateInterval(20).build("mince:seat"));

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("nabytek", () -> CreativeModeTab.builder()
            .withTabsBefore(MinceMod.TAB.getKey())
            .title(Component.translatable("itemGroup.mince.nabytek"))
            .icon(() -> get("red_sofa").asItem().getDefaultInstance())
            .displayItems((parameters, output) -> ALL.values().forEach(b -> output.accept(b.get())))
            .build());

    private Furniture() {}

    public static Block get(String name) {
        return ALL.get(name).get();
    }

    private static Properties wood() {
        return Properties.of().strength(1.5f, 3).sound(SoundType.WOOD).noOcclusion();
    }

    private static Properties metal() {
        return Properties.of().strength(2.5f, 6).sound(SoundType.METAL).noOcclusion();
    }

    private static RegistryObject<Block> add(String name, Supplier<Block> factory) {
        RegistryObject<Block> block = BLOCKS.register(name, factory);
        ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        ALL.put(name, block);
        return block;
    }

    private static void gadget(String name, Properties properties, VoxelShape shape, GadgetBlock.Kind kind, java.util.function.Consumer<net.minecraft.server.level.ServerPlayer> menu) {
        add(name, () -> new GadgetBlock(properties, shape, kind, menu));
    }

    private static void storage(String name, Supplier<Block> factory) {
        STORAGE_BLOCKS.add(add(name, factory));
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TABS.register(bus);
        ENTITIES.register(bus);
        BLOCK_ENTITIES.register(bus);
    }
}
