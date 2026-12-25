package cz.survival.world;

import cz.survival.Content;
import cz.survival.Survival;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** Registrace tvorby krajiny. Kde a kdy se spustí, říkají soubory z tools/svet.py. */
public final class WorldGen {
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(ForgeRegistries.FEATURES, Survival.ID);

    static {
        FEATURES.register("water", WaterFeature::new);
        FEATURES.register("forest", ForestFeature::new);
        FEATURES.register("caves", CaveFeature::new);
        FEATURES.register("rooms", Rooms::new);
        FEATURES.register("finish", Rooms.Finish::new);
        for (String w : Content.WOODS) FEATURES.register(w + "_tree", () -> new Sapling(w));
    }

    private WorldGen() {}

    public static void register(IEventBus bus) {
        FEATURES.register(bus);
    }

    /** Strom ze sazenice. */
    private static final class Sapling extends Feature<NoneFeatureConfiguration> {
        private final String kind;

        Sapling(String kind) {
            super(NoneFeatureConfiguration.CODEC);
            this.kind = kind;
        }

        @Override
        public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> c) {
            return Trees.grow(c.level(), c.random(), c.origin(), kind, c.random().nextInt(3));
        }
    }
}
