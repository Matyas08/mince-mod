package cz.truhly;

import com.mojang.logging.LogUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Kdo se podívá na truhlu, uvidí nad ní ikonky věcí a jejich počty.
 * Ikonky ve světě nejsou: server o nich pošle zprávu jen tomu, kdo se dívá. Kreslí je sama hra, mod proto stačí na serveru.
 */
@Mod(TruhlyMod.ID)
public final class TruhlyMod {
    public static final String ID = "truhly";
    private static final String PERSISTED = "PlayerPersisted"; // tuto část dat Forge kopíruje při oživení
    private static final int EVERY = 4, REACH = 6, COLUMNS = 6, MOST = 18;
    private static final float WIDE = 0.36f, HIGH = 0.44f;
    private static final Map<UUID, Shown> SHOWN = new HashMap<>();

    /** Domovy z modu Mince; bez něj jsou prázdné. Když se je nepodaří najít, raději se neukáže nic. */
    private static Method homes, ownerAt, allows;
    private static boolean broken;

    /** Co je v truhle: jedna věc a kolik jí je dohromady. */
    private record Line(ItemStack stack, int count) {
        boolean same(Line o) {
            return count == o.count && ItemStack.isSameItemSameComponents(stack, o.stack);
        }
    }

    /** Co hráč právě vidí. {@code sealed} je poklad, který ještě nikdo neotevřel. */
    private record View(Level level, Vec3 at, boolean sealed, List<Line> lines) {
        boolean same(View o) {
            if (o == null || level != o.level || sealed != o.sealed || !at.equals(o.at) || lines.size() != o.lines.size()) return false;
            for (int i = 0; i < lines.size(); i++) if (!lines.get(i).same(o.lines.get(i))) return false;
            return true;
        }
    }

    private record Shown(View view, int[] ids) {}

    public TruhlyMod() {
        MinecraftForge.EVENT_BUS.register(TruhlyMod.class);
        if (!ModList.get().isLoaded("mince")) return;
        try {
            Class<?> data = Class.forName("cz.mince.HomeData");
            homes = data.getMethod("get", MinecraftServer.class);
            ownerAt = data.getMethod("ownerAt", Level.class, BlockPos.class, int.class);
            allows = data.getMethod("allows", UUID.class, UUID.class);
        } catch (ReflectiveOperationException | LinkageError e) {
            broken = true;
            LogUtils.getLogger().warn("Truhly: nejde zjistit, komu patri domovy, obsah truhel se neukaze", e);
        }
    }

    // --- zapnout a vypnout ---

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("truhly").executes(c -> {
            ServerPlayer player = c.getSource().getPlayerOrException();
            CompoundTag root = player.getPersistentData(), kept = root.getCompound(PERSISTED);
            boolean off = !kept.getBoolean(ID + "_vypnuto");
            kept.putBoolean(ID + "_vypnuto", off);
            root.put(PERSISTED, kept);
            player.sendSystemMessage(Component.literal(off ? "Obsah truhel se ti už neukazuje. Zapneš ho znovu příkazem /truhly" : "Podívej se na truhlu a uvidíš, co v ní je")
                    .withStyle(off ? ChatFormatting.RED : ChatFormatting.GREEN));
            return 1;
        }));
    }

    private static boolean off(ServerPlayer player) {
        return player.getPersistentData().getCompound(PERSISTED).getBoolean(ID + "_vypnuto");
    }

    // --- na co se hráč dívá ---

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent.Post event) {
        if (broken || event.getServer().getTickCount() % EVERY != 0) return;
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            Shown old = SHOWN.get(player.getUUID());
            View view = look(player);
            if (view == null ? old == null : old != null && view.same(old.view)) continue;
            if (old != null) player.connection.send(new ClientboundRemoveEntitiesPacket(old.ids));
            if (view == null) SHOWN.remove(player.getUUID());
            else SHOWN.put(player.getUUID(), new Shown(view, draw(player, view)));
        }
    }

    private static View look(ServerPlayer player) {
        // S otevřenou truhlou by ikonky jen překážely
        if (!player.isAlive() || player.containerMenu != player.inventoryMenu || off(player)) return null;
        if (!(player.pick(REACH, 1, false) instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return null;
        ServerLevel level = player.serverLevel();
        BlockPos pos = hit.getBlockPos();
        var block = level.getBlockEntity(pos);
        List<Container> parts = new ArrayList<>();
        Vec3 middle = Vec3.atCenterOf(pos);
        boolean sealed = false;
        if (block instanceof EnderChestBlockEntity) {
            parts.add(player.getEnderChestInventory());
        } else if (block instanceof RandomizableContainerBlockEntity box) {
            if (!allowed(player, level, pos)) return null;
            parts.add(box);
            sealed = box.getLootTable() != null;
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                BlockPos second = pos.relative(ChestBlock.getConnectedDirection(state));
                if (level.getBlockState(second).is(state.getBlock()) && level.getBlockEntity(second) instanceof RandomizableContainerBlockEntity other) {
                    parts.add(other);
                    sealed |= other.getLootTable() != null;
                    middle = middle.add(Vec3.atCenterOf(second)).scale(0.5);
                }
            }
        } else {
            return null;
        }
        // Do pokladu se nesahá: už samotné čtení by ho rozlosovalo
        List<Line> lines = sealed ? List.of() : count(parts);
        return new View(level, place(player, level, pos, middle), sealed, lines);
    }

    /** Nad truhlou; když je nad ní něco postavené, tak před ní. */
    private static Vec3 place(ServerPlayer player, ServerLevel level, BlockPos pos, Vec3 middle) {
        if (level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) return middle.add(0, 0.65, 0);
        // Zaokrouhlené na čtyři strany, aby se s každým krokem neposouvalo
        double x = player.getX() - middle.x, z = player.getZ() - middle.z;
        return Math.abs(x) > Math.abs(z) ? middle.add(Math.signum(x) * 0.8, -0.3, 0) : middle.add(0, -0.3, Math.signum(z) * 0.8);
    }

    private static List<Line> count(List<Container> parts) {
        List<Line> lines = new ArrayList<>();
        for (Container part : parts) {
            next:
            for (int slot = 0; slot < part.getContainerSize(); slot++) {
                ItemStack stack = part.getItem(slot);
                if (stack.isEmpty()) continue;
                for (int i = 0; i < lines.size(); i++) {
                    Line line = lines.get(i);
                    if (!ItemStack.isSameItemSameComponents(line.stack, stack)) continue;
                    lines.set(i, new Line(line.stack, line.count + stack.getCount()));
                    continue next;
                }
                lines.add(new Line(stack.copyWithCount(1), stack.getCount()));
            }
        }
        lines.sort(Comparator.comparingInt(Line::count).reversed());
        return lines;
    }

    /** Do cizího domova nevidí nikdo, kdo by tam truhlu nesměl otevřít. */
    private static boolean allowed(ServerPlayer player, ServerLevel level, BlockPos pos) {
        if (homes == null) return true;
        try {
            Object data = homes.invoke(null, level.getServer());
            Object owner = ownerAt.invoke(data, level, pos, 0);
            return owner == null || (boolean) allows.invoke(data, owner, player.getUUID());
        } catch (ReflectiveOperationException e) {
            broken = true;
            LogUtils.getLogger().warn("Truhly: nejde zjistit, komu patri domovy, obsah truhel se neukaze", e);
            return false;
        }
    }

    // --- kreslení ---

    private static int[] draw(ServerPlayer player, View view) {
        List<Integer> ids = new ArrayList<>();
        int shown = Math.min(MOST, view.lines.size()), rows = (shown + COLUMNS - 1) / COLUMNS;
        if (view.sealed) text(player, view.at, ids, Component.literal("Ještě neotevřená").withStyle(ChatFormatting.GOLD), 0, 0, 0.6f);
        else if (shown == 0) text(player, view.at, ids, Component.literal("Prázdná").withStyle(ChatFormatting.GRAY), 0, 0, 0.6f);
        for (int i = 0; i < shown; i++) {
            Line line = view.lines.get(i);
            int row = i / COLUMNS, inRow = Math.min(COLUMNS, shown - row * COLUMNS);
            float x = (i % COLUMNS - (inRow - 1) / 2f) * WIDE, y = (rows - 1 - row) * HIGH;
            CompoundTag tag = style(x, y + 0.27f, 0.28f);
            tag.put("item", line.stack.save(player.registryAccess()));
            tag.putString("item_display", "gui");
            send(player, view.at, ids, new Display.ItemDisplay(EntityType.ITEM_DISPLAY, player.level()), tag);
            text(player, view.at, ids, Component.literal(String.valueOf(line.count)), x, y, 0.42f);
        }
        if (view.lines.size() > shown) {
            text(player, view.at, ids, Component.literal("a další druhy: " + (view.lines.size() - shown)).withStyle(ChatFormatting.GRAY), 0, rows * HIGH + 0.02f, 0.42f);
        }
        return ids.stream().mapToInt(Integer::intValue).toArray();
    }

    private static void text(ServerPlayer player, Vec3 at, List<Integer> ids, Component text, float x, float y, float size) {
        CompoundTag tag = style(x, y, size);
        tag.putString("text", Component.Serializer.toJson(text, player.registryAccess()));
        tag.putBoolean("shadow", true);
        tag.putInt("background", 0);
        send(player, at, ids, new Display.TextDisplay(EntityType.TEXT_DISPLAY, player.level()), tag);
    }

    /** Otočené k hráči, plně osvětlené; posun platí v rovině, na kterou se hráč dívá. */
    private static CompoundTag style(float x, float y, float size) {
        CompoundTag tag = new CompoundTag(), shape = new CompoundTag(), light = new CompoundTag();
        shape.put("translation", floats(x, y, 0));
        shape.put("scale", floats(size, size, size));
        shape.put("left_rotation", floats(0, 0, 0, 1));
        shape.put("right_rotation", floats(0, 0, 0, 1));
        tag.put("transformation", shape);
        tag.putString("billboard", "center");
        light.putInt("sky", 15);
        light.putInt("block", 15);
        tag.put("brightness", light);
        return tag;
    }

    private static ListTag floats(float... values) {
        ListTag list = new ListTag();
        for (float f : values) list.add(FloatTag.valueOf(f));
        return list;
    }

    /** Věc se do světa nepřidá, dozví se o ní jen tenhle hráč. */
    private static void send(ServerPlayer player, Vec3 at, List<Integer> ids, Display display, CompoundTag tag) {
        display.load(tag);
        display.setPos(at);
        player.connection.send(new ClientboundAddEntityPacket(display.getId(), display.getUUID(), at.x, at.y, at.z, 0, 0, display.getType(), 0, Vec3.ZERO, 0));
        var data = display.getEntityData().getNonDefaultValues();
        if (data != null) player.connection.send(new ClientboundSetEntityDataPacket(display.getId(), data));
        ids.add(display.getId());
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        SHOWN.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent event) {
        SHOWN.clear();
    }
}
