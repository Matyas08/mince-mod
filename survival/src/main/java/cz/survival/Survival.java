package cz.survival;

import cz.survival.camp.ZiplineSeat;
import cz.survival.tool.ToolLoot;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(Survival.ID)
public final class Survival {
    public static final String ID = "survival";

    private static final ForgeConfigSpec.Builder CONFIG = new ForgeConfigSpec.Builder();
    public static final ForgeConfigSpec.BooleanValue STUMPS = CONFIG.comment("Zustane po pokacenem strome parez?").define("priroda.parezy", true);
    public static final ForgeConfigSpec.IntValue ROPE_LENGTH = CONFIG.comment("Nejvetsi delka lanoveho prejezdu v blocich.").defineInRange("kempovani.delkaLana", 80, 8, 120);
    public static final ForgeConfigSpec.IntValue FIRE_MINUTES = CONFIG.comment("Kolik minut hori ohniste na jeden kus uhli.").defineInRange("kempovani.minutNaUhli", 5, 1, 100);
    private static final ForgeConfigSpec SPEC = CONFIG.build();

    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    public static final RegistryObject<EntityType<ZiplineSeat>> SEAT = ENTITIES.register("zipline_seat", () -> EntityType.Builder.<ZiplineSeat>of(ZiplineSeat::new, MobCategory.MISC)
            .sized(0.4f, 0.4f).clientTrackingRange(10).updateInterval(20).noSummon().noSave().fireImmune().build("zipline_seat"));

    public Survival(FMLJavaModLoadingContext context) {
        IEventBus bus = context.getModEventBus();
        Content.register(bus);
        ENTITIES.register(bus);
        ToolLoot.MODIFIERS.register(bus);
        cz.survival.world.WorldGen.register(bus);
        cz.survival.animal.Animals.register(bus);
        TABS.register("tab", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.survival")).icon(() -> new ItemStack(Content.CAMPING_PACK.get()))
                .displayItems((p, out) -> Content.SHOWN.forEach(i -> out.accept(i.get()))).build());
        TABS.register(bus);
        bus.addListener(Survival::setup);
        context.registerConfig(ModConfig.Type.COMMON, SPEC);
        MinecraftForge.EVENT_BUS.register(Events.class);
    }

    private static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            FireBlock fire = (FireBlock) Blocks.FIRE;
            Content.FLAMMABLE.forEach((block, odds) -> fire.setFlammable(block.get(), odds[0], odds[1]));
        });
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }
}
