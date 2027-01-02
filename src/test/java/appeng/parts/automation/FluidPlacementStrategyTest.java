package appeng.parts.automation;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import appeng.util.BootstrapMinecraft;

@BootstrapMinecraft
class FluidPlacementStrategyTest {
    @Test
    void onlyStandaloneFluidsAreIgnoredByItemPlanes() {
        assertTrue(FluidPlacementStrategy.isFluidBlock(Blocks.WATER.defaultBlockState()));
        assertTrue(FluidPlacementStrategy.isFluidBlock(Blocks.LAVA.defaultBlockState()));
        assertTrue(FluidPlacementStrategy.isFluidBlock(Blocks.BUBBLE_COLUMN.defaultBlockState()));
        assertFalse(FluidPlacementStrategy.isFluidBlock(Blocks.STONE.defaultBlockState()));
        assertFalse(FluidPlacementStrategy.isFluidBlock(Blocks.OAK_STAIRS.defaultBlockState()
                .setValue(BlockStateProperties.WATERLOGGED, true)));
    }
}
