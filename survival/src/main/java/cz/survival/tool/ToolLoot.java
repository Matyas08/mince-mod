package cz.survival.tool;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import cz.survival.Content;
import cz.survival.Survival;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.Tags;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** Rubínový krumpáč vytěženou rudu rovnou přetaví. */
public final class ToolLoot extends LootModifier {
    public static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> MODIFIERS = DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, Survival.ID);
    private static final MapCodec<ToolLoot> CODEC = RecordCodecBuilder.mapCodec(i -> codecStart(i).apply(i, ToolLoot::new));

    static {
        MODIFIERS.register("tools", () -> CODEC);
    }

    public ToolLoot(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        ItemStack tool = context.getParamOrNull(LootContextParams.TOOL);
        BlockState state = context.getParamOrNull(LootContextParams.BLOCK_STATE);
        if (tool == null || state == null || !tool.is(Content.RUBY_PICKAXE.get()) || !state.is(Tags.Blocks.ORES)) return loot;
        ObjectArrayList<ItemStack> out = new ObjectArrayList<>();
        for (ItemStack s : loot) {
            var level = context.getLevel();
            var recipe = level.getRecipeManager().getRecipeFor(RecipeType.BLASTING, new SingleRecipeInput(s), level);
            out.add(recipe.map(r -> r.value().getResultItem(level.registryAccess()).copyWithCount(s.getCount())).orElse(s));
        }
        return out;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
