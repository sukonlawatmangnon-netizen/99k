package com.kensei.quest;

import com.kensei.data.KenseiWorldData;
import com.kensei.registry.ModBlocks;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * "ศาลเจ้าบนยอดเขา". Built on demand (first time the Journal is read) at the highest point
 * near the closest mountain biome, instead of a worldgen structure (needs NBT templates).
 */
public final class ShrineBuilder {
    private ShrineBuilder() {}

    public static BlockPos ensure(ServerLevel level, BlockPos from) {
        KenseiWorldData d = KenseiWorldData.get(level.getServer());
        if (d.shrinePos != null) return d.shrinePos;
        BlockPos base;
        Pair<BlockPos, Holder<Biome>> r = level.findClosestBiome3d(h -> h.is(BiomeTags.IS_MOUNTAIN), from, 6400, 32, 64);
        base = r != null ? r.getFirst() : from.offset(320, 0, 0);
        int bx = base.getX(), bz = base.getZ(), by = Integer.MIN_VALUE;
        for (int dx = -48; dx <= 48; dx += 6) {
            for (int dz = -48; dz <= 48; dz += 6) {
                int x = base.getX() + dx, z = base.getZ() + dz;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (y > by) { by = y; bx = x; bz = z; }
            }
        }
        BlockPos c = new BlockPos(bx, by, bz);
        build(level, c);
        d.shrinePos = c;
        d.setDirty();
        return c;
    }

    private static void set(ServerLevel l, BlockPos p, Block b) { l.setBlock(p, b.defaultBlockState(), 3); }

    private static void build(ServerLevel l, BlockPos c) {
        // clear
        for (int dx = -6; dx <= 6; dx++)
            for (int dz = -6; dz <= 6; dz++)
                for (int dy = 0; dy <= 9; dy++) set(l, c.offset(dx, dy, dz), Blocks.AIR);
        // platform + foundation
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                boolean edge = Math.abs(dx) == 5 || Math.abs(dz) == 5;
                set(l, c.offset(dx, -1, dz), edge ? Blocks.POLISHED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS);
                for (int dy = 2; dy <= 12; dy++) {
                    BlockPos p = c.offset(dx, -dy, dz);
                    if (l.getBlockState(p).isAir() || l.getBlockState(p).canBeReplaced()) set(l, p, Blocks.STONE_BRICKS);
                }
            }
        }
        // altar
        set(l, c, ModBlocks.SHRINE_ALTAR.get());
        // corner lantern posts
        for (int sx : new int[]{-4, 4}) {
            for (int sz : new int[]{-4, 4}) {
                for (int h = 0; h < 3; h++) set(l, c.offset(sx, h, sz), Blocks.CRIMSON_FENCE);
                set(l, c.offset(sx, 3, sz), Blocks.LANTERN);
            }
        }
        // torii gate on the south side
        for (int sx : new int[]{-3, 3}) for (int h = 0; h < 5; h++) set(l, c.offset(sx, h, 7), Blocks.CRIMSON_STEM);
        for (int dx = -4; dx <= 4; dx++) {
            set(l, c.offset(dx, 4, 7), Blocks.CRIMSON_PLANKS);
            set(l, c.offset(dx, 5, 7), Blocks.POLISHED_BLACKSTONE_SLAB);
        }
        for (int dz = 5; dz <= 6; dz++) set(l, c.offset(0, -1, dz), Blocks.POLISHED_BLACKSTONE_BRICKS);
        for (int dz = 5; dz <= 7; dz++) for (int dx = -1; dx <= 1; dx++) set(l, c.offset(dx, -1, dz), Blocks.POLISHED_BLACKSTONE_BRICKS);
    }
}
