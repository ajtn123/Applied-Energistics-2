package appeng.client.model;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;

/** Extend NeoForge's context-free geometry fallback to the other two vanilla model queries. */
public interface AEBlockStateModel extends DynamicBlockStateModel {
    @Override
    Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state);

    @Override
    @BakedQuad.MaterialFlags
    int materialFlags(BlockAndTintGetter level, BlockPos pos, BlockState state);

    @Override
    @Deprecated
    default Material.Baked particleMaterial() {
        return particleMaterial(BlockAndTintGetter.EMPTY, BlockPos.ZERO, Blocks.AIR.defaultBlockState());
    }

    @Override
    @Deprecated
    default @BakedQuad.MaterialFlags int materialFlags() {
        return materialFlags(BlockAndTintGetter.EMPTY, BlockPos.ZERO, Blocks.AIR.defaultBlockState());
    }
}
