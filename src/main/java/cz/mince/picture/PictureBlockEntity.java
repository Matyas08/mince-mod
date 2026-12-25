package cz.mince.picture;

import cz.mince.furniture.Furniture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Který obrázek tu visí a jak velký; samotný soubor leží ve složce světa a klienti si ho stáhnou. */
public final class PictureBlockEntity extends BlockEntity {
    public static final int MAX_SIZE = 8;

    /** Otisk souboru, prázdný = zatím nic. */
    private String hash = "";
    private int width = 1, height = 1, size = 2;
    private boolean frame = true;

    public PictureBlockEntity(BlockPos pos, BlockState state) {
        super(Furniture.PICTURE.get(), pos, state);
    }

    public String hash() {
        return hash;
    }

    /** Kolik bloků má delší strana. */
    public int size() {
        return size;
    }

    public boolean frame() {
        return frame;
    }

    public float wide() {
        return hash.isEmpty() ? 1 : (float) size * width / Math.max(width, height);
    }

    public float high() {
        return hash.isEmpty() ? 1 : (float) size * height / Math.max(width, height);
    }

    void setPicture(String hash, int width, int height) {
        this.hash = hash;
        this.width = Math.max(1, width);
        this.height = Math.max(1, height);
        changed();
    }

    void setLook(int size, boolean frame) {
        this.size = Mth.clamp(size, 1, MAX_SIZE);
        this.frame = frame;
        changed();
    }

    private void changed() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(MAX_SIZE / 2.0);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("obrazek", hash);
        tag.putInt("sirka", width);
        tag.putInt("vyska", height);
        tag.putInt("velikost", size);
        tag.putBoolean("ram", frame);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        hash = PictureNet.isHash(tag.getString("obrazek")) ? tag.getString("obrazek") : "";
        width = Math.max(1, tag.getInt("sirka"));
        height = Math.max(1, tag.getInt("vyska"));
        size = Mth.clamp(tag.contains("velikost") ? tag.getInt("velikost") : 2, 1, MAX_SIZE);
        frame = !tag.contains("ram") || tag.getBoolean("ram");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
