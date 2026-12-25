package cz.mince;

import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/** Úsporná záloha velkého kusu světa: paleta bloků, čísla do ní a obsah truhel. */
final class Snapshot {
    final BlockPos corner;
    final Vec3i size;
    private final List<BlockState> palette = new ArrayList<>();
    private final int[] data;
    private final ListTag contents;

    private Snapshot(BlockPos corner, Vec3i size, int[] data, ListTag contents) {
        this.corner = corner;
        this.size = size;
        this.data = data;
        this.contents = contents;
    }

    private BlockPos.MutableBlockPos at(int i, BlockPos.MutableBlockPos p) {
        int layer = size.getX() * size.getZ();
        return p.set(corner.getX() + i % size.getX(), corner.getY() + i / layer, corner.getZ() + i % layer / size.getX());
    }

    static Snapshot take(ServerLevel level, BlockPos corner, Vec3i size) {
        Snapshot s = new Snapshot(corner, size, new int[size.getX() * size.getY() * size.getZ()], new ListTag());
        Object2IntOpenHashMap<BlockState> ids = new Object2IntOpenHashMap<>();
        ids.defaultReturnValue(-1);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 0; i < s.data.length; i++) {
            BlockState state = level.getBlockState(s.at(i, p));
            int id = ids.getInt(state);
            if (id < 0) {
                id = s.palette.size();
                ids.put(state, id);
                s.palette.add(state);
            }
            s.data[i] = id;
            if (state.hasBlockEntity() && level.getBlockEntity(p) instanceof BlockEntity be) {
                CompoundTag t = new CompoundTag();
                t.putInt("i", i);
                t.put("nbt", be.saveWithFullMetadata(level.registryAccess()));
                s.contents.add(t);
            }
        }
        return s;
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putLong("corner", corner.asLong());
        tag.putIntArray("size", new int[]{size.getX(), size.getY(), size.getZ()});
        ListTag states = new ListTag();
        for (BlockState s : palette) states.add(NbtUtils.writeBlockState(s));
        tag.put("palette", states);
        tag.putIntArray("data", data);
        tag.put("contents", contents);
        return tag;
    }

    static Snapshot load(ServerLevel level, CompoundTag tag) {
        int[] size = tag.getIntArray("size");
        Snapshot s = new Snapshot(BlockPos.of(tag.getLong("corner")), new Vec3i(size[0], size[1], size[2]), tag.getIntArray("data"), tag.getList("contents", Tag.TAG_COMPOUND));
        HolderGetter<Block> blocks = level.holderLookup(Registries.BLOCK);
        for (Tag t : tag.getList("palette", Tag.TAG_COMPOUND)) s.palette.add(NbtUtils.readBlockState(blocks, (CompoundTag) t));
        return s;
    }

    void restore(ServerLevel level) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 0; i < data.length; i++) {
            BlockState state = palette.get(data[i]);
            if (level.getBlockState(at(i, p)) != state) level.setBlock(p, state, Canvas.FLAGS);
        }
        for (Tag t : contents) {
            CompoundTag c = (CompoundTag) t;
            BlockEntity be = level.getBlockEntity(at(c.getInt("i"), p));
            if (be != null) {
                be.loadWithComponents(c.getCompound("nbt"), level.registryAccess());
                be.setChanged();
            }
        }
    }
}
