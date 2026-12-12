package appeng.server.testplots;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

import appeng.api.AECapabilities;
import appeng.api.config.PatternProviderBlockingMode;
import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.implementations.blockentities.PatternProviderTargetSource.Destination;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.helpers.patternprovider.PatternProviderLogic;
import appeng.parts.automation.StackWorldBehaviors;
import appeng.server.testworld.PlotBuilder;
import appeng.server.testworld.PlotTestHelper;
import appeng.server.testworld.SavedBlockEntity;
import appeng.util.Platform;

@TestPlotClass
public final class PatternProviderRoutingTestPlots {
    private static final BlockPos PROVIDER = BlockPos.ZERO;
    private static final BlockPos ROUTER = PROVIDER.north();
    private static final BlockPos FIRST = ROUTER.west();
    private static final BlockPos SECOND = ROUTER.east();

    private PatternProviderRoutingTestPlots() {
    }

    // A compass switches the test barrel to routing mode. Each card selects a chest and an input face.
    public static void registerRouter(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(AECapabilities.PATTERN_PROVIDER_TARGETS, BlockEntityType.BARREL,
                (barrel, side) -> source -> {
                    if (side != Direction.SOUTH || !barrel.getItem(0).is(Items.COMPASS)) {
                        return null;
                    }
                    var result = new ArrayList<Destination>();
                    addRoute(result, barrel, 1, Direction.WEST);
                    addRoute(result, barrel, 2, Direction.EAST);
                    return result;
                });
    }

    private static void addRoute(List<Destination> result, BarrelBlockEntity barrel, int slot, Direction direction) {
        var card = barrel.getItem(slot);
        if (card.isEmpty()) {
            return;
        }
        var level = (ServerLevel) barrel.getLevel();
        var pos = barrel.getBlockPos().relative(direction);
        var face = card.is(Items.PAPER) ? Direction.UP : Direction.DOWN;
        var entity = Platform.getTickingBlockEntity(level, pos);
        if (entity instanceof ChestBlockEntity) {
            var strategy = StackWorldBehaviors.createExternalStorageStrategies(level, pos, face).get(AEKeyType.items());
            var inventory = strategy.createWrapper(false, () -> {
            });
            if (inventory != null) {
                result.add(new Destination(entity, face, inventory));
            }
        }
    }

    private static ItemStack buildRouter(PlotBuilder plot) {
        var pattern = PatternDetailsHelper.encodeProcessingPattern(
                List.of(new GenericStack(AEItemKey.of(Items.OAK_LOG), 2)),
                List.of(new GenericStack(AEItemKey.of(Items.OAK_PLANKS), 8)));
        plot.creativeEnergyCell(PROVIDER.below());
        plot.blockEntity(PROVIDER, AEBlocks.PATTERN_PROVIDER, be -> be.getLogic().getPatternInv().addItems(pattern));
        plot.block(ROUTER, Blocks.BARREL);
        plot.chest(FIRST);
        plot.chest(SECOND);
        return pattern;
    }

    private static PatternProviderLogic provider(PlotTestHelper helper) {
        return helper.getBlockEntity(PROVIDER, PatternProviderBlockEntity.class).getLogic();
    }

    private static boolean push(PlotTestHelper helper, IPatternDetails pattern) {
        var keys = new KeyCounter();
        keys.add(AEItemKey.of(Items.OAK_LOG), 2);
        return provider(helper).pushPattern(pattern, new KeyCounter[] { keys });
    }

    private static void checkLogs(PlotTestHelper helper, BlockPos pos, long count) {
        helper.assertEquals(pos, count, helper.countContainerContentAt(pos).get(AEItemKey.of(Items.OAK_LOG)));
    }

    @TestPlot("pattern_provider_routes_and_checks_each_destination")
    public static void routing(PlotBuilder plot) {
        var pattern = buildRouter(plot);
        plot.test(helper -> helper.startSequence()
                .thenWaitUntil(() -> helper.assertGridOnline(PROVIDER))
                .thenExecute(() -> {
                    var details = PatternDetailsHelper.decodePattern(pattern, helper.getLevel());
                    var router = helper.getBlockEntity(ROUTER, BarrelBlockEntity.class);
                    router.setItem(0, new ItemStack(Items.COMPASS));
                    helper.check(!push(helper, details), "No routes should prevent delivery to the router itself");
                    router.setItem(1, new ItemStack(Items.PAPER));
                    router.setItem(2, new ItemStack(Items.PAPER));
                    helper.check(push(helper, details), "First route should accept a craft");
                    helper.check(push(helper, details), "Second route should accept the next craft");
                    checkLogs(helper, FIRST, 2);
                    checkLogs(helper, SECOND, 2);
                    provider(helper).setBlockingPolicy(PatternProviderBlockingMode.ANY_CONTENT);
                    helper.check(!push(helper, details), "Both destinations are occupied");
                    helper.getBlockEntity(SECOND, ChestBlockEntity.class).clearContent();
                    helper.check(push(helper, details), "Skip the blocked route");
                    checkLogs(helper, FIRST, 2);
                    checkLogs(helper, SECOND, 2);
                    checkLogs(helper, ROUTER, 0);
                    router.clearContent();
                    helper.check(push(helper, details), "Ordinary storage should work when routing is off");
                    checkLogs(helper, ROUTER, 2);
                })
                .thenSucceed());
    }

    @TestPlot(value = "pattern_provider_keeps_buffered_route_across_reload", maxTicks = 400)
    public static void bufferedRoute(PlotBuilder plot) {
        var pattern = buildRouter(plot);
        plot.test(helper -> {
            var saved = new SavedBlockEntity(helper);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertGridOnline(PROVIDER))
                    .thenExecute(() -> {
                        var router = helper.getBlockEntity(ROUTER, BarrelBlockEntity.class);
                        router.setItem(0, new ItemStack(Items.COMPASS));
                        router.setItem(1, new ItemStack(Items.PAPER));
                        router.setItem(2, new ItemStack(Items.PAPER));
                        var chest = helper.getBlockEntity(FIRST, ChestBlockEntity.class);
                        chest.setItem(0, new ItemStack(Items.OAK_LOG, 63));
                        for (int slot = 1; slot < chest.getContainerSize(); slot++) {
                            chest.setItem(slot, new ItemStack(Items.STONE, 64));
                        }
                        var details = PatternDetailsHelper.decodePattern(pattern, helper.getLevel());
                        helper.check(push(helper, details), "First route should receive one input");
                        checkLogs(helper, FIRST, 64);
                        helper.check(provider(helper).isBusy(), "One input should be buffered");
                        saved.saveAndRemove(PROVIDER);
                        router.setItem(1, ItemStack.EMPTY);
                        chest.clearContent();
                        saved.restore();
                    })
                    .thenWaitUntil(() -> helper.assertGridOnline(PROVIDER))
                    .thenIdle(50)
                    .thenExecute(() -> {
                        helper.check(provider(helper).isBusy(), "A different destination cannot take the remainder");
                        checkLogs(helper, SECOND, 0);
                        helper.getBlockEntity(ROUTER, BarrelBlockEntity.class).setItem(1, new ItemStack(Items.MAP));
                    })
                    .thenIdle(50)
                    .thenExecute(() -> {
                        helper.check(provider(helper).isBusy(), "A different input face cannot take the remainder");
                        checkLogs(helper, FIRST, 0);
                        helper.getBlockEntity(ROUTER, BarrelBlockEntity.class).setItem(1, new ItemStack(Items.PAPER));
                    })
                    .thenWaitUntil(() -> {
                        helper.check(!provider(helper).isBusy(),
                                "Reconnecting the original route should finish delivery");
                        checkLogs(helper, FIRST, 1);
                        checkLogs(helper, SECOND, 0);
                        checkLogs(helper, ROUTER, 0);
                    })
                    .thenSucceed();
        });
    }
}
