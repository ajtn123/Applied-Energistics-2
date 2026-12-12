package appeng.server.testplots;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

import appeng.api.config.PatternProviderBlockingMode;
import appeng.api.config.Settings;
import appeng.api.config.YesNo;
import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.helpers.patternprovider.PatternProviderLogic;
import appeng.server.testworld.PlotBuilder;
import appeng.server.testworld.SavedBlockEntity;

@TestPlotClass
public final class PatternProviderBlockingTestPlots {
    private PatternProviderBlockingTestPlots() {
    }

    @TestPlot("pattern_provider_same_pattern_blocking")
    public static void samePatternBlocking(PlotBuilder plot) {
        var target = BlockPos.ZERO;
        var providerPos = target.east();
        var planks = encode(1, AEItemKey.of(Items.OAK_PLANKS));
        var charcoal = encode(1, AEItemKey.of(Items.CHARCOAL));
        plot.chest(target);
        plot.creativeEnergyCell(providerPos.below());
        plot.blockEntity(providerPos, AEBlocks.PATTERN_PROVIDER, be -> {
            be.getLogic().getPatternInv().addItems(planks);
            be.getLogic().getPatternInv().addItems(charcoal);
        });

        plot.test(helper -> {
            var savedTarget = new SavedBlockEntity(helper);
            var level = helper.getLevel();
            var plankPattern = PatternDetailsHelper.decodePattern(planks, level);
            var charcoalPattern = PatternDetailsHelper.decodePattern(charcoal, level);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertGridOnline(providerPos))
                    .thenExecute(() -> {
                        var provider = helper.getBlockEntity(providerPos, PatternProviderBlockEntity.class).getLogic();
                        provider.getConfigManager().putSetting(Settings.BLOCKING_MODE, YesNo.YES);
                        helper.assertEquals(providerPos, PatternProviderBlockingMode.PATTERN_INPUTS,
                                provider.getBlockingPolicy());
                        provider.setBlockingPolicy(PatternProviderBlockingMode.ANY_CONTENT);
                        var chest = helper.getBlockEntity(target, ChestBlockEntity.class);
                        chest.setItem(0, new ItemStack(Items.DIRT));
                        helper.check(!push(provider, plankPattern, 1), "Occupied destination should block any pattern");

                        provider.setBlockingPolicy(PatternProviderBlockingMode.SAME_PATTERN);
                        helper.check(!push(provider, plankPattern, 1), "Occupied destination has no known pattern");
                        chest.clearContent();
                        helper.check(push(provider, plankPattern, 1), "Empty destination should accept a pattern");
                        helper.check(!push(provider, charcoalPattern, 1), "Different output means a different pattern");
                        helper.check(push(provider, plankPattern, 1), "Destination should accept the same pattern");
                        savedTarget.saveAndRemove(target);
                    })
                    .thenExecuteAfter(1, savedTarget::restore)
                    .thenExecuteAfter(1, () -> {
                        var provider = helper.getBlockEntity(providerPos, PatternProviderBlockEntity.class).getLogic();
                        helper.check(!push(provider, charcoalPattern, 1),
                                "Reloaded destination must remember its pattern");
                        helper.check(push(provider, plankPattern, 1), "Reload must preserve same-pattern delivery");
                        var chest = helper.getBlockEntity(target, ChestBlockEntity.class);
                        chest.clearContent();
                        helper.check(push(provider, charcoalPattern, 1), "Draining a destination allows a new pattern");
                        helper.check(!push(provider, plankPattern, 1), "The new pattern should own the destination");
                        provider.setBlockingPolicy(PatternProviderBlockingMode.OFF);
                        helper.assertEquals(providerPos, PatternProviderBlockingMode.OFF, provider.getBlockingPolicy());
                        provider.getConfigManager().putSetting(Settings.BLOCKING_MODE, YesNo.YES);
                        helper.assertEquals(providerPos, PatternProviderBlockingMode.PATTERN_INPUTS,
                                provider.getBlockingPolicy());
                    })
                    .thenSucceed();
        });
    }

    @TestPlot(value = "pattern_provider_same_pattern_rechecks_buffered_destination", maxTicks = 300)
    public static void checksBufferedDestination(PlotBuilder plot) {
        var providerPos = BlockPos.ZERO;
        var target = providerPos.above();
        var planks = encode(2, AEItemKey.of(Items.OAK_PLANKS));
        plot.chest(target);
        plot.creativeEnergyCell(providerPos.below());
        plot.blockEntity(providerPos, AEBlocks.PATTERN_PROVIDER, be -> {
            be.getLogic().setBlockingPolicy(PatternProviderBlockingMode.SAME_PATTERN);
            be.getLogic().getPatternInv().addItems(planks);
        });

        plot.test(helper -> {
            var detail = PatternDetailsHelper.decodePattern(planks, helper.getLevel());
            var savedProvider = new SavedBlockEntity(helper);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertGridOnline(providerPos))
                    .thenExecute(() -> {
                        var provider = helper.getBlockEntity(providerPos, PatternProviderBlockEntity.class).getLogic();
                        helper.check(push(provider, detail, 2), "Empty destination should accept the first craft");
                        var chest = helper.getBlockEntity(target, ChestBlockEntity.class);
                        chest.setItem(0, new ItemStack(Items.OAK_LOG, 63));
                        for (int slot = 1; slot < chest.getContainerSize(); slot++) {
                            chest.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
                        }
                        helper.check(push(provider, detail, 2), "Provider should buffer a partial dispatch");
                        helper.check(provider.isBusy(), "Expected one input to be buffered");
                        savedProvider.saveAndRemove(providerPos);
                        helper.destroyBlock(target);
                        helper.setBlock(target, Blocks.CHEST);
                        helper.getBlockEntity(target, ChestBlockEntity.class).setItem(0, new ItemStack(Items.DIRT));
                        savedProvider.restore();
                    })
                    .thenIdle(60)
                    .thenExecute(() -> {
                        var provider = helper.getBlockEntity(providerPos, PatternProviderBlockEntity.class).getLogic();
                        helper.check(provider.isBusy(), "An occupied replacement has no matching pattern identity");
                        int dirt = helper.getBlockEntity(target, ChestBlockEntity.class).getItem(0).getCount();
                        helper.assertEquals(target, 1, dirt);
                        helper.assertEquals(target, 0L,
                                helper.countContainerContentAt(target).get(AEItemKey.of(Items.OAK_LOG)));
                        helper.getBlockEntity(target, ChestBlockEntity.class).clearContent();
                    })
                    .thenWaitUntil(() -> {
                        var provider = helper.getBlockEntity(providerPos, PatternProviderBlockEntity.class).getLogic();
                        helper.check(!provider.isBusy(), "Buffered input should reach the emptied destination");
                        helper.assertEquals(target, 1L,
                                helper.countContainerContentAt(target).get(AEItemKey.of(Items.OAK_LOG)));
                    })
                    .thenSucceed();
        });
    }

    @TestPlot("pattern_provider_forgets_other_patterns_on_shared_destination")
    public static void forgetsOtherPatternsOnSharedDestination(PlotBuilder plot) {
        var target = BlockPos.ZERO;
        var east = target.east();
        var west = target.west();
        var planks = encode(1, AEItemKey.of(Items.OAK_PLANKS));
        var charcoal = encode(1, AEItemKey.of(Items.CHARCOAL));
        plot.chest(target);
        plot.creativeEnergyCell(east.below());
        plot.creativeEnergyCell(west.below());
        plot.blockEntity(east, AEBlocks.PATTERN_PROVIDER, be -> be.getLogic().getPatternInv().addItems(planks));
        plot.blockEntity(west, AEBlocks.PATTERN_PROVIDER, be -> be.getLogic().getPatternInv().addItems(charcoal));

        plot.test(helper -> helper.startSequence()
                .thenWaitUntil(() -> {
                    helper.assertGridOnline(east);
                    helper.assertGridOnline(west);
                })
                .thenExecute(() -> {
                    var level = helper.getLevel();
                    var eastProvider = helper.getBlockEntity(east, PatternProviderBlockEntity.class).getLogic();
                    var westProvider = helper.getBlockEntity(west, PatternProviderBlockEntity.class).getLogic();
                    eastProvider.setBlockingPolicy(PatternProviderBlockingMode.SAME_PATTERN);
                    westProvider.setBlockingPolicy(PatternProviderBlockingMode.SAME_PATTERN);
                    var first = PatternDetailsHelper.decodePattern(planks, level);
                    var second = PatternDetailsHelper.decodePattern(charcoal, level);
                    helper.check(push(eastProvider, first, 1), "First face should start on an empty destination");
                    helper.getBlockEntity(target, ChestBlockEntity.class).clearContent();
                    helper.check(push(westProvider, second, 1), "Other face should be able to start after draining");
                    helper.check(!push(eastProvider, first, 1), "Old face must not mix in the previous pattern");
                })
                .thenSucceed());
    }

    private static ItemStack encode(long logCount, AEItemKey output) {
        return PatternDetailsHelper.encodeProcessingPattern(
                List.of(new GenericStack(AEItemKey.of(Items.OAK_LOG), logCount)),
                List.of(new GenericStack(output, 1)));
    }

    private static boolean push(PatternProviderLogic provider, IPatternDetails pattern, long logCount) {
        var keys = new KeyCounter();
        keys.add(AEItemKey.of(Items.OAK_LOG), logCount);
        return provider.pushPattern(pattern, new KeyCounter[] { keys });
    }
}
