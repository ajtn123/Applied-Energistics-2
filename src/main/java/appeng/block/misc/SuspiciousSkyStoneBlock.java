package appeng.block.misc;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BrushableBlock;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;

import appeng.core.AppEng;
import appeng.core.definitions.AEBlocks;

public final class SuspiciousSkyStoneBlock extends BrushableBlock {
    public static final MapCodec<BrushableBlock> CODEC = simpleCodec(SuspiciousSkyStoneBlock::new);
    public static final ResourceKey<LootTable> LOOT_TABLE = ResourceKey.create(Registries.LOOT_TABLE,
            AppEng.makeId("archaeology/suspicious_sky_stone"));

    public SuspiciousSkyStoneBlock(Properties properties) {
        super(AEBlocks.SKY_STONE_BLOCK.block(), SoundEvents.BRUSH_GRAVEL, SoundEvents.BRUSH_GRAVEL_COMPLETED,
                properties.strength(0.25f).noLootTable());
    }

    @Override
    public MapCodec<BrushableBlock> codec() {
        return CODEC;
    }

    @Override
    public BrushableBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        var entity = new BrushableBlockEntity(pos, state);
        entity.setLootTable(LOOT_TABLE, 0);
        return entity;
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof BrushableBlockEntity entity) {
            entity.checkReset(level);
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
    }
}
