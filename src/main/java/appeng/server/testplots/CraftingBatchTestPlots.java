package appeng.server.testplots;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

import appeng.api.config.Actionable;
import appeng.api.config.LockCraftingMode;
import appeng.api.config.Settings;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.crafting.CraftingBatch;
import appeng.api.networking.crafting.PatternPushResult;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.crafting.CraftingBlockEntity;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.crafting.CraftingPlan;
import appeng.me.service.CraftingService;
import appeng.server.testworld.PlotBuilder;

@TestPlotClass
public final class CraftingBatchTestPlots {
    private CraftingBatchTestPlots() {
    }

    @TestPlot("crafting_cpu_batch_keeps_unaccepted_inputs")
    public static void cpuKeepsUnacceptedInputs(PlotBuilder plot) {
        var cpuPos = BlockPos.ZERO;
        var providerPos = cpuPos.east();
        var targetPos = providerPos.above();
        var input = AEItemKey.of(Items.OAK_LOG);
        var output = AEItemKey.of(Items.OAK_PLANKS);
        var pattern = PatternDetailsHelper.encodeProcessingPattern(
                List.of(new GenericStack(input, 1)), List.of(new GenericStack(output, 2)));
        var chestContents = new ItemStack[27];
        Arrays.setAll(chestContents, slot -> new ItemStack(Items.COBBLESTONE, 64));
        chestContents[0] = new ItemStack(Items.OAK_LOG, 62);

        plot.block(cpuPos, AEBlocks.CRAFTING_STORAGE_1K);
        plot.creativeEnergyCell(cpuPos.below());
        plot.storageDrive(cpuPos.south(), Direction.SOUTH);
        plot.blockEntity(providerPos, AEBlocks.PATTERN_PROVIDER,
                provider -> provider.getLogic().getPatternInv().addItems(pattern));
        plot.chest(targetPos, chestContents);

        plot.test(helper -> helper.startSequence()
                .thenWaitUntil(() -> helper.assertGridOnline(cpuPos))
                .thenExecute(() -> {
                    var grid = helper.getGrid(cpuPos);
                    var craftingService = (CraftingService) grid.getCraftingService();
                    var energyService = grid.getEnergyService();
                    var cpu = helper.getBlockEntity(cpuPos, CraftingBlockEntity.class).getCluster().craftingLogic;
                    var source = IActionSource.empty();
                    var details = PatternDetailsHelper.decodePattern(pattern, helper.getLevel());
                    var used = new KeyCounter();
                    used.add(input, 5);
                    var plan = new CraftingPlan(new GenericStack(output, 10), 1, false, false, used,
                            new KeyCounter(), new KeyCounter(), Map.of(details, 5L));

                    var storage = grid.getStorageService().getInventory();
                    helper.assertEquals(cpuPos, 5L, storage.insert(input, 5, Actionable.MODULATE, source));
                    helper.check(cpu.trySubmitJob(grid, plan, source, null).successful(), "Failed to start the job");
                    helper.assertEquals(cpuPos, 0,
                            cpu.executeCrafting(0, craftingService, energyService, helper.getLevel()));
                    helper.assertEquals(cpuPos, 2,
                            cpu.executeCrafting(5, craftingService, energyService, helper.getLevel()));
                    helper.assertEquals(targetPos, 64L, helper.countContainerContentAt(targetPos).get(input));
                    helper.assertEquals(cpuPos, 3L, cpu.getInventory().extract(input, 5, Actionable.SIMULATE));
                    helper.assertEquals(cpuPos, 4L, cpu.getWaitingFor(output));

                    helper.getBlockEntity(targetPos, ChestBlockEntity.class).clearContent();
                    helper.assertEquals(cpuPos, 2,
                            cpu.executeCrafting(2, craftingService, energyService, helper.getLevel()));
                    helper.assertEquals(cpuPos, 1L, cpu.getInventory().extract(input, 5, Actionable.SIMULATE));
                    helper.assertEquals(cpuPos, 8L, cpu.getWaitingFor(output));
                    helper.assertEquals(cpuPos, 1,
                            cpu.executeCrafting(5, craftingService, energyService, helper.getLevel()));
                    helper.assertEquals(targetPos, 3L, helper.countContainerContentAt(targetPos).get(input));
                    helper.assertEquals(cpuPos, 0L, cpu.getInventory().extract(input, 5, Actionable.SIMULATE));
                    helper.assertEquals(cpuPos, 10L, cpu.getWaitingFor(output));

                    var provider = helper.getBlockEntity(providerPos, PatternProviderBlockEntity.class).getLogic();
                    helper.assertEquals(providerPos, 10L,
                            provider.getReturnInv().insert(output, 10, Actionable.MODULATE, source));
                })
                .thenWaitUntil(() -> {
                    var network = helper.getGrid(cpuPos).getStorageService().getInventory();
                    helper.assertEquals(cpuPos, 10L, network.getAvailableStacks().get(output));
                })
                .thenSucceed());
    }

    @TestPlot("pattern_provider_batch_reports_partial_success_and_lock")
    public static void providerReportsPartialSuccessAndLock(PlotBuilder plot) {
        var pos = BlockPos.ZERO;
        var input = AEItemKey.of(Items.OAK_LOG);
        var output = AEItemKey.of(Items.OAK_PLANKS);
        var pattern = PatternDetailsHelper.encodeProcessingPattern(
                List.of(new GenericStack(input, 1)), List.of(new GenericStack(output, 2)));
        plot.blockEntity(pos, AEBlocks.PATTERN_PROVIDER, provider -> {
            var logic = provider.getLogic();
            logic.getConfigManager().putSetting(Settings.LOCK_CRAFTING_MODE, LockCraftingMode.LOCK_UNTIL_RESULT);
            logic.getPatternInv().addItems(pattern);
        });
        plot.creativeEnergyCell(pos.below());
        plot.chest(pos.above());

        plot.test(helper -> helper.startSequence()
                .thenWaitUntil(() -> helper.assertGridOnline(pos))
                .thenExecute(() -> {
                    var details = PatternDetailsHelper.decodePattern(pattern, helper.getLevel());
                    var provider = helper.getBlockEntity(pos, PatternProviderBlockEntity.class).getLogic();
                    var inputs = new KeyCounter();
                    inputs.add(input, 1);
                    var batch = new CraftingBatch() {
                        int accepted;
                        final KeyCounter[] offered = { inputs };

                        @Override
                        public KeyCounter[] inputs() {
                            return accepted < 5 ? offered : null;
                        }

                        @Override
                        public void accept() {
                            accepted++;
                        }
                    };

                    helper.assertEquals(pos, PatternPushResult.SUCCESS, provider.pushPatternBatch(details, batch));
                    helper.assertEquals(pos, 1, batch.accepted);
                    helper.assertEquals(pos, PatternPushResult.PATTERN_PROVIDER_LOCKED,
                            provider.pushPatternBatch(details, batch));
                    helper.assertEquals(pos, 1, batch.accepted);
                    helper.assertEquals(pos.above(), 1L, helper.countContainerContentAt(pos.above()).get(input));
                })
                .thenSucceed());
    }
}
