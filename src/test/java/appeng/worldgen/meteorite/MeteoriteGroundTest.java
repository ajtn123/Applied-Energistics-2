package appeng.worldgen.meteorite;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import net.minecraft.world.level.block.Blocks;

import appeng.util.BootstrapMinecraft;

@BootstrapMinecraft
class MeteoriteGroundTest {
    @Test
    void craterFillerReplacesGroundAndForcedSolidsOnly() {
        assertTrue(MeteoritePlacer.isCraterGround(Blocks.STONE.defaultBlockState()));
        assertTrue(MeteoritePlacer.isCraterGround(Blocks.COBWEB.defaultBlockState()));
        assertTrue(MeteoritePlacer.isCraterGround(Blocks.BAMBOO_SAPLING.defaultBlockState()));
        assertFalse(MeteoritePlacer.isCraterGround(Blocks.AIR.defaultBlockState()));
        assertFalse(MeteoritePlacer.isCraterGround(Blocks.WATER.defaultBlockState()));
        assertFalse(MeteoritePlacer.isCraterGround(Blocks.SHORT_GRASS.defaultBlockState()));
    }
}
