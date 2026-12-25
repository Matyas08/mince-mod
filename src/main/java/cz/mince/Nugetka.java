package cz.mince;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.List;

/**
 * Zlatomil Nugetka bývá nemocný. Jestli dnes přijde do obchodu, vychází z herního času, takže není co ukládat;
 * postava se podle toho objeví v obchodě, nebo doma v posteli.
 */
public final class Nugetka {
    private static final long PERIOD = 24000;
    static final String IN_BED = "mince_v_posteli";
    private static final String SIGN = "mince_nemocny";
    /** Hlava postele v domku na severovýchodě města, od středu. */
    private static final BlockPos BED = new BlockPos(30, 1, -28);

    private Nugetka() {}

    /** Nejvýš dvakrát za sebou, potom se vždycky uzdraví. */
    static boolean sick(ServerLevel level) {
        long n = level.getGameTime() / PERIOD;
        return unlucky(level, n) && !(unlucky(level, n - 1) && unlucky(level, n - 2));
    }

    private static boolean unlucky(ServerLevel level, long n) {
        if (n < 1) return false;
        RandomSource random = RandomSource.create(level.getSeed() + n * 7919);
        random.nextInt(); // první hodnota je u blízkých semínek podobná
        return random.nextDouble() < Config.SICKNESS.get();
    }

    /** Kde má krám, se pozná podle něj samotného; funguje to i ve městech postavených dřív. */
    static void remember(ServerLevel level, Entity goldsmith) {
        if (goldsmith.getTags().contains(IN_BED)) return;
        SpawnData data = SpawnData.get(level);
        if (data.center == null || goldsmith.blockPosition().equals(data.shop)) return;
        data.shop = goldsmith.blockPosition();
        data.shopYaw = goldsmith.getYRot();
        data.setDirty();
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 40 != 0) return;
        ServerLevel level = event.getServer().overworld();
        SpawnData data = SpawnData.get(level);
        if (data.center == null || data.shop == null) return;
        boolean sick = sick(level);
        if (ready(level, data.shop)) shop(level, data, sick);
        BlockPos bed = data.center.offset(BED);
        if (data.radius == SpawnBuilder.RADIUS && ready(level, bed)) bed(level, bed, sick);
    }

    /** Bez načtených postav by se omylem objevil podruhé. */
    private static boolean ready(ServerLevel level, BlockPos pos) {
        return level.isPositionEntityTicking(pos) && level.areEntitiesLoaded(ChunkPos.asLong(pos));
    }

    private static List<Villager> find(ServerLevel level, BlockPos pos, boolean inBed) {
        return level.getEntitiesOfClass(Villager.class, new AABB(pos).inflate(2), v -> "goldsmith".equals(Merchants.role(v)) && v.getTags().contains(IN_BED) == inBed);
    }

    private static void shop(ServerLevel level, SpawnData data, boolean sick) {
        List<Villager> here = find(level, data.shop, false);
        var signs = level.getEntitiesOfClass(Entity.class, new AABB(data.shop).inflate(4), e -> e.getTags().contains(SIGN));
        if (sick) {
            boolean trading = false;
            for (Villager v : here) {
                if (v.isTrading()) trading = true; // rozdělaný obchod ještě dokončí
                else v.discard();
            }
            if (!trading && signs.isEmpty()) {
                Entity sign = Canvas.text(level, "mince.nugetka.closed", "red", 0.9f);
                if (sign == null) return;
                sign.moveTo(data.shop.getX() + 0.5, data.shop.getY() + 1.6, data.shop.getZ() + 0.5, 0, 0);
                sign.addTag(SIGN);
                level.addFreshEntity(sign);
            }
            return;
        }
        signs.forEach(Entity::discard);
        if (here.isEmpty()) Merchants.spawn(level, new Merchants.Place(data.shop, data.shopYaw, Merchants.Role.GOLDSMITH));
        for (int i = 1; i < here.size(); i++) here.get(i).discard();
    }

    private static void bed(ServerLevel level, BlockPos bed, boolean sick) {
        List<Villager> here = find(level, bed, true);
        if (!sick) {
            for (Villager v : here) {
                if (v.isSleeping()) v.stopSleeping();
                v.discard();
            }
            return;
        }
        if (!(level.getBlockState(bed).getBlock() instanceof BedBlock)) return;
        if (here.isEmpty()) {
            Villager v = Merchants.create(level, new Merchants.Place(bed, 0, Merchants.Role.GOLDSMITH));
            if (v == null) return;
            v.addTag(IN_BED);
            v.startSleeping(bed);
            level.addFreshEntity(v);
        } else if (!here.getFirst().isSleeping()) here.getFirst().startSleeping(bed);
    }

    /** Návštěva u nemocného. */
    static void visit(ServerPlayer player, Entity who) {
        player.serverLevel().playSound(null, who.blockPosition(), SoundEvents.PANDA_SNEEZE, SoundSource.NEUTRAL, 1, 0.8f);
        player.displayClientMessage(Component.translatable("mince.nugetka.sick").withStyle(ChatFormatting.YELLOW), true);
    }
}
