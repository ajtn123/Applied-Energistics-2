package appeng.server.testplots;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;

import appeng.api.AECapabilities;
import appeng.api.config.Actionable;
import appeng.api.config.Settings;
import appeng.api.config.YesNo;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.crafting.MolecularAssemblerBlockEntity;
import appeng.blockentity.misc.InscriberBlockEntity;
import appeng.blockentity.misc.InterfaceBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.helpers.externalstorage.GenericStackInv;
import appeng.me.helpers.BaseActionSource;
import appeng.parts.automation.ExportBusPart;
import appeng.parts.automation.StorageExportStrategy;
import appeng.parts.misc.InterfacePart;
import appeng.server.testworld.PlotBuilder;

@TestPlotClass
public class InterfaceTestPlots {

    /**
     * Test that configured slots of interfaces are filtered and prevent insertion.
     */
    @TestPlot("interface_slot_filtering")
    public static void interfaceSlotFiltering(PlotBuilder builder) {
        var o = BlockPos.ZERO;
        builder.blockEntity(o, AEBlocks.INTERFACE, iface -> {
            // Set slot 0 to sticks
            iface.getInterfaceLogic().getConfig().setStack(0, new GenericStack(AEItemKey.of(Items.STICK), 1));
        });
        builder.hopper(o.above(), Direction.DOWN, Items.BRICK);
        builder.test(helper -> {
            helper.startSequence()
                    .thenExecute(() -> {
                        var itemCap = helper.getCapability(o, Capabilities.Item.BLOCK, Direction.UP);
                        helper.check(itemCap.isValid(0, ItemResource.of(Items.STICK)),
                                "stick should be valid in slot 0");
                        helper.check(itemCap.isValid(1, ItemResource.of(Items.STICK)),
                                "stick should be valid in slot 1");
                        helper.check(!itemCap.isValid(0, ItemResource.of(Blocks.BRICKS)),
                                "bricks should not be valid in slot 0");
                        helper.check(itemCap.isValid(1, ItemResource.of(Blocks.BRICKS)),
                                "bricks should be valid in slot 1");

                        var fluidCap = helper.getCapability(o, Capabilities.Fluid.BLOCK, Direction.UP);
                        helper.check(!fluidCap.isValid(0, FluidResource.of(Fluids.WATER)),
                                "fluid should not be valid in slot 0");
                        helper.check(fluidCap.isValid(1, FluidResource.of(Fluids.WATER)),
                                "fluid should be valid in slot 1");
                    })
                    .thenWaitUntil(() -> {
                        var iface = helper.getBlockEntity(o, InterfaceBlockEntity.class);
                        helper.assertEquals(o, null, iface.getStorage().getKey(0));
                        helper.assertEquals(o, AEItemKey.of(Items.BRICK), iface.getStorage().getKey(1));
                    })
                    .thenExecute(() -> {
                        var hopper = helper.getBlockEntity(o.above(), HopperBlockEntity.class);
                        hopper.setItem(0, Items.STICK.getDefaultInstance());
                    })
                    .thenWaitUntil(() -> {
                        var iface = helper.getBlockEntity(o, InterfaceBlockEntity.class);
                        helper.assertEquals(o, AEItemKey.of(Items.STICK), iface.getStorage().getKey(0));
                        helper.assertEquals(o, AEItemKey.of(Items.BRICK), iface.getStorage().getKey(1));
                    })
                    .thenSucceed();
        });
    }

    /**
     * Similar to {@link TestPlots#exportBusDupeRegression(PlotBuilder)}, but tests that interface restocking will not
     * make the same mistake.
     */
    @TestPlot("interface_restock_dupe_test")
    public static void interfaceRestockDupeTest(PlotBuilder plot) {
        var o = BlockPos.ZERO;
        // Set up a double chest with 64 sticks which will report as 128 sticks
        // and allow simulated extractions of 128 sticks to succeed.
        plot.chest(o.north(), new ItemStack(Items.STICK, 64));
        plot.blockState(o.north(), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.TYPE, ChestType.RIGHT));
        plot.cable(o).part(Direction.NORTH, AEParts.STORAGE_BUS);
        plot.blockState(o.north().west(), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.TYPE, ChestType.LEFT));
        plot.cable(o.west()).part(Direction.NORTH, AEParts.STORAGE_BUS);

        // Set up an interface that tries to stock 128 sticks
        plot.blockEntity(o.above(), AEBlocks.INTERFACE, iface -> {
            iface.getConfig().setStack(0, GenericStack.fromItemStack(new ItemStack(Items.STICK, 64)));
            iface.getConfig().setStack(1, GenericStack.fromItemStack(new ItemStack(Items.STICK, 64)));
        });
        plot.creativeEnergyCell(o.below());

        plot.test(helper -> {
            helper.succeedWhen(() -> {
                // Both double chests should be empty
                helper.assertContainerEmpty(o.north());
                helper.assertContainerEmpty(o.north().west());

                // The output interface should have 64 sticks
                var iface = helper.getBlockEntity(o.above(), InterfaceBlockEntity.class);
                var counter = new KeyCounter();
                iface.getInterfaceLogic().getStorage().getAvailableStacks(counter);
                var stickCount = counter.get(AEItemKey.of(Items.STICK));
                helper.check(stickCount == 64,
                        "Expected 64 sticks total, but found: " + stickCount);
            });
        });
    }

    /**
     * Tests that the priority checks for interface -> interface restocking don't apply when the source interface is on
     * another network. Regression test for https://github.com/AppliedEnergistics/Applied-Energistics-2/issues/6847.
     */
    @TestPlot("interface_to_interface_different_networks")
    public static void interfaceToInterfaceDifferentNetworks(PlotBuilder plot) {
        var o = BlockPos.ZERO;
        plot.cable(o)
                .part(Direction.NORTH, AEParts.STORAGE_BUS);
        plot.blockEntity(o.north(), AEBlocks.INTERFACE, iface -> {
            // Need something in the config to not expose the full network...
            iface.getConfig().setStack(0, GenericStack.fromItemStack(new ItemStack(Items.APPLE)));
            iface.getStorage().setStack(0, GenericStack.fromItemStack(new ItemStack(Items.APPLE, 64)));
        });
        plot.block(o.north().north(), AEBlocks.CREATIVE_ENERGY_CELL);
        plot.block(o.east(), AEBlocks.CREATIVE_ENERGY_CELL);
        plot.blockEntity(o.south(), AEBlocks.INTERFACE, iface -> {
            iface.getConfig().setStack(0, GenericStack.fromItemStack(new ItemStack(Items.APPLE)));
        });

        plot.test(helper -> helper.startSequence()
                // Test interface restock
                .thenWaitUntil(() -> {
                    var iface = helper.getBlockEntity(o.south(), InterfaceBlockEntity.class);
                    var apples = iface.getStorage().getStack(0);
                    helper.check(apples != null && apples.amount() == 1, "Expected 1 apple", o.south());
                })
                // Test interface pushing items away to subnet
                .thenExecute(() -> {
                    var iface = helper.getBlockEntity(o.south(), InterfaceBlockEntity.class);
                    iface.getStorage().setStack(1, GenericStack.fromItemStack(new ItemStack(Items.DIAMOND)));
                })
                .thenWaitUntil(() -> {
                    var iface = helper.getBlockEntity(o.north(), InterfaceBlockEntity.class);
                    var diamonds = iface.getStorage().getStack(1);
                    helper.check(diamonds != null && diamonds.amount() == 1, "Expected 1 diamond", o.north());
                })
                .thenSucceed());
    }

    @TestPlot("interface_part_caps")
    public static void interfacePartCaps(PlotBuilder plot) {
        plot.cable(BlockPos.ZERO).part(Direction.UP, AEParts.INTERFACE);
        plot.hopper(BlockPos.ZERO.above(), Direction.DOWN, Items.DIRT);

        plot.test(helper -> {
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        var interfacePart = helper.getPart(BlockPos.ZERO, Direction.UP, InterfacePart.class);
                        var storage = interfacePart.getInterfaceLogic().getStorage();
                        helper.assertEquals(BlockPos.ZERO, AEItemKey.of(Items.DIRT), storage.getKey(0));
                    })
                    .thenSucceed();
        });
    }

    @TestPlot("interface_block_export_ingress")
    public static void interfaceBlockExportIngress(PlotBuilder plot) {
        var pos = BlockPos.ZERO;
        plot.block(pos, AEBlocks.INTERFACE);
        testExportIngress(plot, false);
    }

    @TestPlot("interface_part_export_ingress")
    public static void interfacePartExportIngress(PlotBuilder plot) {
        plot.cable(BlockPos.ZERO).part(Direction.UP, AEParts.INTERFACE);
        testExportIngress(plot, true);
    }

    private static void testExportIngress(PlotBuilder plot, boolean part) {
        var pos = BlockPos.ZERO;
        plot.creativeEnergyCell(pos.below());
        plot.test(helper -> helper.startSequence()
                .thenWaitUntil(() -> helper.check(helper.getGridNode(pos).isActive(), "Interface must be online"))
                .thenExecute(() -> {
                    var logic = part
                            ? helper.getPart(pos, Direction.UP, InterfacePart.class).getInterfaceLogic()
                            : helper.getBlockEntity(pos, InterfaceBlockEntity.class).getInterfaceLogic();
                    var iron = AEItemKey.of(Items.IRON_INGOT);
                    var gold = AEItemKey.of(Items.GOLD_INGOT);
                    var cell = new GenericStackInv(null, 1);
                    cell.setCapacity(iron.getType(), 5);
                    var grid = helper.getGrid(pos);
                    grid.getStorageService().addGlobalStorageProvider(mounts -> mounts.mount(cell));
                    var export = StorageExportStrategy.createItem(helper.getLevel(), helper.absolutePos(pos),
                            Direction.UP);

                    helper.assertEquals(pos, 8L, export.push(iron, 8, Actionable.SIMULATE));
                    helper.check(cell.isEmpty() && logic.getStorage().isEmpty(), "Simulation changed storage");
                    helper.assertEquals(pos, 8L, export.push(iron, 8, Actionable.MODULATE));
                    helper.assertEquals(pos, 5L, cell.getAvailableStacks().get(iron));
                    helper.assertEquals(pos, 3L, logic.getStorage().getAvailableStacks().get(iron));

                    var sink = helper.getCapability(pos, AECapabilities.ME_STORAGE_INSERT, Direction.UP);
                    helper.assertEquals(pos, 0L, sink.extract(iron, 8, Actionable.MODULATE, IActionSource.empty()));
                    cell.clear();
                    var sameGrid = IActionSource.ofMachine(() -> helper.getGridNode(pos));
                    helper.assertEquals(pos, 1L, sink.insert(gold, 1, Actionable.MODULATE, sameGrid));
                    helper.assertEquals(pos, 0L, cell.getAvailableStacks().get(gold));

                    logic.getConfig().setStack(1, new GenericStack(gold, 2));
                    helper.assertEquals(pos, 1L, export.push(gold, 1, Actionable.MODULATE));
                    helper.assertEquals(pos, 2L, logic.getStorage().getAvailableStacks().get(gold));
                    helper.assertEquals(pos, 0L, cell.getAvailableStacks().get(gold));
                })
                .thenSucceed());
    }

    @TestPlot("interface_offline_export_ingress")
    public static void interfaceOfflineExportIngress(PlotBuilder plot) {
        var pos = BlockPos.ZERO;
        plot.block(pos, AEBlocks.INTERFACE);
        plot.test(helper -> helper.startSequence()
                .thenExecute(() -> {
                    helper.check(!helper.getGridNode(pos).isActive(), "Interface must be offline");
                    var logic = helper.getBlockEntity(pos, InterfaceBlockEntity.class).getInterfaceLogic();
                    var export = StorageExportStrategy.createFluid(helper.getLevel(), helper.absolutePos(pos),
                            Direction.UP);
                    var water = AEFluidKey.of(Fluids.WATER);
                    helper.assertEquals(pos, 1_000L, export.push(water, 1_000, Actionable.MODULATE));
                    helper.assertEquals(pos, 1_000L, logic.getStorage().getAvailableStacks().get(water));
                })
                .thenSucceed());
    }

    @TestPlot(value = "interface_export_bus_network_delivery", maxTicks = 300)
    public static void interfaceExportBusNetworkDelivery(PlotBuilder plot) {
        var pos = BlockPos.ZERO;
        var busPos = pos.above();
        var iron = AEItemKey.of(Items.IRON_INGOT);
        plot.cable(busPos).part(Direction.DOWN, AEParts.EXPORT_BUS,
                part -> part.getUpgrades().addItems(AEItems.SPEED_CARD.stack(2)));
        plot.drive(busPos.north()).addItemCell64k().add(iron, 8);
        plot.creativeEnergyCell(busPos.east());
        plot.block(pos, AEBlocks.INTERFACE);
        plot.storageDrive(pos.south(), Direction.SOUTH);
        plot.creativeEnergyCell(pos.below());

        plot.test(helper -> helper.startSequence()
                .thenWaitUntil(() -> {
                    helper.check(helper.getGridNode(pos).isActive(), "Interface must be online");
                    var sender = helper.getGrid(busPos).getStorageService().getInventory();
                    helper.assertEquals(busPos, 8L, sender.getAvailableStacks().get(iron));
                })
                .thenExecute(() -> {
                    helper.check(helper.getGrid(pos) != helper.getGrid(busPos), "Expected two separate grids");
                    helper.check(helper.getGrid(pos) == helper.getGrid(pos.south()), "Drive must be on receiver grid");
                    var iface = helper.getBlockEntity(pos, InterfaceBlockEntity.class);
                    iface.getStorage().setCapacity(iron.getType(), 0);
                    var exportBus = helper.getPart(busPos, Direction.DOWN, ExportBusPart.class);
                    exportBus.getConfig().setStack(0, new GenericStack(iron, 1));
                })
                .thenWaitUntil(() -> {
                    var receiver = helper.getGrid(pos).getStorageService().getInventory();
                    helper.assertEquals(pos, 8L, receiver.getAvailableStacks().get(iron));
                    var sender = helper.getGrid(busPos).getStorageService().getInventory();
                    helper.assertEquals(busPos, 0L, sender.getAvailableStacks().get(iron));
                })
                .thenSucceed());
    }

    @TestPlot("interface_large_fluid_quantities")
    public static void interfaceLargeFluidQuantities(PlotBuilder plot) {
        var pos = BlockPos.ZERO;
        var water = AEFluidKey.of(Fluids.WATER);
        var amount = 1L + Integer.MAX_VALUE;
        plot.block(pos, AEBlocks.INTERFACE);
        plot.creativeEnergyCell(pos.below());
        plot.test(helper -> {
            var iface = helper.getBlockEntity(pos, InterfaceBlockEntity.class);
            var cell = new GenericStackInv(null, 1);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.check(helper.getGridNode(pos).isActive(), "Interface must be online"))
                    .thenExecute(() -> {
                        var grid = helper.getGrid(pos);
                        grid.getStorageService().addGlobalStorageProvider(mounts -> mounts.mount(cell));
                        iface.getStorage().setCapacity(water.getType(), amount);
                        iface.getInterfaceLogic().getConfig().setCapacity(water.getType(), amount);
                        iface.getStorage().setStack(0, new GenericStack(water, amount));
                    })
                    .thenWaitUntil(() -> helper.assertEquals(pos, amount, cell.getAmount(0)))
                    .thenExecute(() -> {
                        helper.assertEquals(pos, 0L, iface.getStorage().getAmount(0));
                        iface.getInterfaceLogic().getConfig().setStack(0, new GenericStack(water, amount));
                    })
                    .thenWaitUntil(() -> helper.assertEquals(pos, amount, iface.getStorage().getAmount(0)))
                    .thenExecute(() -> helper.assertEquals(pos, 0L, cell.getAmount(0)))
                    .thenSucceed();
        });
    }

    @TestPlot("interface_inscriber_auto_export")
    public static void inscriberAutoExport(PlotBuilder plot) {
        var origin = BlockPos.ZERO;
        var receiver = origin.east();
        var output = AEItems.SILICON_PRINT;
        var key = AEItemKey.of(output);
        plot.blockEntity(origin, AEBlocks.INSCRIBER,
                be -> be.getConfigManager().putSetting(Settings.AUTO_EXPORT, YesNo.YES));
        plot.creativeEnergyCell(origin.below());
        plot.block(receiver, AEBlocks.INTERFACE);
        plot.storageDrive(receiver.east(), Direction.EAST);

        plot.test(helper -> helper.startSequence()
                .thenWaitUntil(() -> helper.check(helper.getGridNode(receiver).isActive(), "Interface must be online"))
                .thenExecute(() -> {
                    var iface = helper.getBlockEntity(receiver, InterfaceBlockEntity.class);
                    iface.getStorage().setCapacity(key.getType(), 0);
                    var inscriber = helper.getBlockEntity(origin, InscriberBlockEntity.class);
                    inscriber.getInternalInventory().setItemDirect(3, output.stack(2));
                })
                .thenWaitUntil(() -> {
                    var storage = helper.getGrid(receiver).getStorageService().getInventory();
                    helper.assertEquals(receiver, 2L, storage.getAvailableStacks().get(key));
                    var inscriber = helper.getBlockEntity(origin, InscriberBlockEntity.class);
                    helper.check(inscriber.getInternalInventory().getStackInSlot(3).isEmpty(), "Output did not clear");
                })
                .thenSucceed());
    }

    @TestPlot("interface_assembler_returns_wrapped_fluid")
    public static void assemblerReturnsWrappedFluid(PlotBuilder plot) {
        var origin = BlockPos.ZERO;
        var receiver = origin.east();
        var water = AEFluidKey.of(Fluids.WATER);
        long amount = AEFluidKey.AMOUNT_BUCKET;
        plot.block(origin, AEBlocks.MOLECULAR_ASSEMBLER);
        plot.creativeEnergyCell(origin.below());
        plot.block(receiver, AEBlocks.INTERFACE);
        plot.storageDrive(receiver.east(), Direction.EAST);

        plot.test(helper -> helper.startSequence()
                .thenWaitUntil(() -> helper.check(helper.getGridNode(receiver).isActive(), "Interface must be online"))
                .thenExecute(() -> {
                    var iface = helper.getBlockEntity(receiver, InterfaceBlockEntity.class);
                    iface.getStorage().setCapacity(water.getType(), 0);
                    var assembler = helper.getBlockEntity(origin, MolecularAssemblerBlockEntity.class);
                    assembler.getInternalInventory().setItemDirect(9, GenericStack.wrapInItemStack(water, amount));
                })
                .thenWaitUntil(() -> {
                    var storage = helper.getGrid(receiver).getStorageService().getInventory();
                    helper.assertEquals(receiver, amount, storage.getAvailableStacks().get(water));
                    var assembler = helper.getBlockEntity(origin, MolecularAssemblerBlockEntity.class);
                    helper.check(assembler.getInternalInventory().getStackInSlot(9).isEmpty(), "Output did not clear");
                })
                .thenSucceed());
    }

    /**
     * Regression test for https://github.com/AppliedEnergistics/Applied-Energistics-2/issues/5919
     */
    @TestPlot(value = "canceling_jobs_from_interfacecrash", maxTicks = 300 /* interface takes a while to request */)
    public static void cancelingJobsFromInterfaceCrash(PlotBuilder plot) {
        var origin = BlockPos.ZERO;

        plot.creativeEnergyCell(origin);
        // Stock 1 oak_plank via crafting
        plot.blockEntity(origin.above(), AEBlocks.INTERFACE, iface -> {
            iface.getUpgrades().addItems(AEItems.CRAFTING_CARD.stack());
            iface.getConfig().setStack(0, new GenericStack(AEItemKey.of(Items.OAK_PLANKS), 1));
        });
        plot.block(origin.east(), AEBlocks.CRAFTING_STORAGE_1K);
        // Set up a level emitter for oak_planks
        plot.cable(origin.west()).craftingEmitter(Direction.WEST, Items.OAK_PLANKS);

        plot.test(helper -> {
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        var grid = helper.getGrid(origin);
                        helper.check(
                                grid.getCraftingService().isRequesting(AEItemKey.of(Items.OAK_PLANKS)),
                                "Interface is not crafting oak planks");
                    })
                    .thenExecute(() -> {
                        // Cancel the job by removing the upgrade card
                        var iface = helper.getBlockEntity(origin.above(), InterfaceBlockEntity.class);
                        iface.getUpgrades().removeItems(1, ItemStack.EMPTY, null);

                        // and immediately insert a craft result into the network storage
                        // this would crash because the crafting job was not cleaned up properly before
                        // the crafting service ticks
                        var grid = helper.getGrid(origin);
                        var inserted = grid.getStorageService().getInventory().insert(
                                AEItemKey.of(Items.OAK_PLANKS), 1, Actionable.MODULATE, new BaseActionSource());
                        helper.check(inserted == 0,
                                "Nothing should have been inserted into the network");
                        helper.check(iface.getInterfaceLogic().getStorage().isEmpty(),
                                "Nothing should have been inserted into the interface");
                    })
                    .thenSucceed();
        });
    }

}
