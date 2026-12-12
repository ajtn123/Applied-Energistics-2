package appeng.server.testplots;

import net.minecraft.core.BlockPos;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.storage.TagValueOutput;

import appeng.block.misc.SuspiciousSkyStoneBlock;
import appeng.core.definitions.AEBlocks;
import appeng.server.testworld.PlotBuilder;
import appeng.server.testworld.SavedBlockEntity;

@TestPlotClass
public final class SuspiciousSkyStoneTestPlots {
    private SuspiciousSkyStoneTestPlots() {
    }

    @TestPlot("suspicious_sky_stone_brushable_state")
    public static void brushableState(PlotBuilder plot) {
        var pos = BlockPos.ZERO;
        plot.block(pos, AEBlocks.SUSPICIOUS_SKY_STONE);
        plot.block(pos.below(), Blocks.AIR);

        plot.test(helper -> helper.startSequence()
                .thenExecute(() -> {
                    var entity = helper.getBlockEntity(pos, BrushableBlockEntity.class);
                    helper.assertEquals(pos, SuspiciousSkyStoneBlock.LOOT_TABLE.identifier().toString(),
                            lootId(entity));
                    helper.getLevel().scheduleTick(helper.absolutePos(pos), AEBlocks.SUSPICIOUS_SKY_STONE.block(), 1);
                })
                .thenExecuteAfter(4, () -> {
                    helper.check(helper.getBlockState(pos).is(AEBlocks.SUSPICIOUS_SKY_STONE.block()),
                            "Brushable Sky Stone fell without support");
                    var saved = new SavedBlockEntity(helper);
                    saved.saveAndRemove(pos);
                    var restored = (BrushableBlockEntity) saved.restore();
                    helper.assertEquals(pos, SuspiciousSkyStoneBlock.LOOT_TABLE.identifier().toString(),
                            lootId(restored));
                    restored.setLootTable(null, 0);
                    saved.saveAndRemove(pos);
                    helper.assertEquals(pos, "", lootId((BrushableBlockEntity) saved.restore()));
                })
                .thenSucceed());
    }

    private static String lootId(BrushableBlockEntity entity) {
        var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, entity.getLevel().registryAccess());
        entity.saveWithId(output);
        return output.buildResult().getStringOr("LootTable", "");
    }
}
