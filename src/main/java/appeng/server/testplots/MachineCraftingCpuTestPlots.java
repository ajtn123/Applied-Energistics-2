package appeng.server.testplots;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

import appeng.api.config.Actionable;
import appeng.api.config.CpuSelectionMode;
import appeng.api.config.PatternProviderBlockingMode;
import appeng.api.config.Settings;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.crafting.ICraftingCpuProvider;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.me.helpers.BaseActionSource;
import appeng.server.testworld.PlotBuilder;
import appeng.server.testworld.PlotTestHelper;
import appeng.server.testworld.TestCraftingJob;

@TestPlotClass
public final class MachineCraftingCpuTestPlots {
    private static final BlockPos PROVIDER = BlockPos.ZERO;
    private static final BlockPos CHEST = PROVIDER.east();

    private MachineCraftingCpuTestPlots() {
    }

    private static final class Machine implements ICraftingCpuProvider {
        private final PlotTestHelper helper;
        private final int coProcessors;
        private final LinkedHashSet<ManagedCpu> cpus = new LinkedHashSet<>();
        private IManagedGridNode node;
        private int changes;

        Machine(PlotTestHelper helper) {
            this(helper, 1);
        }

        Machine(PlotTestHelper helper, int coProcessors) {
            this.helper = helper;
            this.coProcessors = coProcessors;
        }

        void connect() {
            node = GridHelper.createManagedNode(this, (owner, gridNode) -> {
            })
                    .setInWorldNode(false)
                    .addService(ICraftingCpuProvider.class, this);
            node.create(helper.getLevel(), null);
            GridHelper.createConnection(node.getNode(), helper.getGridNode(PROVIDER));
        }

        void restoreJob() {
            var registries = helper.getLevel().registryAccess();
            var saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
            cpus.getFirst().writeToNBT(saved);
            node.destroy();
            cpus.clear();
            var restored = createCpu(4096, 3, Component.literal("Processor"));
            restored.readFromNBT(TagValueInput.create(ProblemReporter.DISCARDING, registries, saved.buildResult()));
            cpus.add(restored);
            connect();
        }

        @Override
        public BlockEntity getCpuHost() {
            return helper.getBlockEntity(PROVIDER, PatternProviderBlockEntity.class);
        }

        @Override
        public Set<ManagedCpu> getCraftingCpus() {
            return cpus;
        }

        @Override
        public boolean canOfferCpu(long bytes, IActionSource source) {
            return bytes <= 4096;
        }

        @Override
        public int getOfferedCoProcessors() {
            return coProcessors;
        }

        @Override
        public ManagedCpu offerCpu(ICraftingPlan plan, IActionSource source) {
            if (!canOfferCpu(plan.bytes(), source)) {
                return null;
            }
            var cpu = createCpu(plan.bytes(), coProcessors, Component.literal("On demand"));
            cpus.add(cpu);
            return cpu;
        }

        @Override
        public IGridNode getActionableNode() {
            return node == null ? null : node.getNode();
        }

        @Override
        public void saveCpuChanges() {
            changes++;
        }
    }

    private static void setup(PlotBuilder plot) {
        plot.creativeEnergyCell(PROVIDER.below());
        plot.drive(PROVIDER.west()).addItemCell64k().add(Items.OAK_LOG, 1);
        plot.blockEntity(PROVIDER, AEBlocks.PATTERN_PROVIDER, be -> {
            var pattern = PatternDetailsHelper.encodeProcessingPattern(
                    List.of(new GenericStack(AEItemKey.of(Items.OAK_LOG), 1)),
                    List.of(new GenericStack(AEItemKey.of(Items.OAK_PLANKS), 4)));
            be.getLogic().getPatternInv().addItems(pattern);
            be.getLogic().setBlockingPolicy(PatternProviderBlockingMode.ANY_CONTENT);
        });
    }

    @TestPlot(value = "machine_crafting_cpu_previews_capacity", maxTicks = 400)
    public static void previewCapacity(PlotBuilder plot) {
        setup(plot);
        plot.chest(CHEST);
        plot.test(helper -> {
            var machine = new Machine(helper);
            var source = new BaseActionSource();
            var job = new TestCraftingJob(helper, PROVIDER, AEItemKey.of(Items.OAK_PLANKS), 4);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertGridOnline(PROVIDER))
                    .thenExecute(machine::connect)
                    .thenWaitUntil(() -> {
                        var service = helper.getGrid(PROVIDER).getCraftingService();
                        helper.check(service.canOfferCpu(4096, source), "On-demand capacity missing");
                        helper.check(!service.canOfferCpu(4097, source), "Oversized job should be rejected");
                        helper.check(machine.cpus.isEmpty(), "Preview allocated a CPU");
                    })
                    .thenWaitUntil(job::tickUntilStarted)
                    .thenExecute(() -> {
                        helper.assertEquals(PROVIDER, 1, machine.cpus.size());
                        helper.check(machine.cpus.getFirst().isBusy(), "Submission should create a CPU");
                        machine.node.destroy();
                    })
                    .thenWaitUntil(() -> helper.check(!helper.getGrid(PROVIDER).getCraftingService()
                            .canOfferCpu(4096, source), "Disconnected machine still offering capacity"))
                    .thenSucceed();
        });
    }

    @TestPlot(value = "machine_crafting_cpu_prefers_co_processors", maxTicks = 400)
    public static void preferCoProcessors(PlotBuilder plot) {
        setup(plot);
        plot.chest(CHEST);
        plot.test(helper -> {
            var machines = List.of(new Machine(helper, 2), new Machine(helper, 64), new Machine(helper, 8));
            var job = new TestCraftingJob(helper, PROVIDER, AEItemKey.of(Items.OAK_PLANKS), 4);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertGridOnline(PROVIDER))
                    .thenExecute(() -> machines.forEach(Machine::connect))
                    .thenWaitUntil(job::tickUntilStarted)
                    .thenExecute(() -> {
                        for (var machine : machines) {
                            helper.assertEquals(PROVIDER, machine.coProcessors == 64 ? 1 : 0, machine.cpus.size());
                            machine.node.destroy();
                        }
                    })
                    .thenSucceed();
        });
    }

    @TestPlot(value = "machine_crafting_cpu_restores_pending_output", maxTicks = 400)
    public static void pendingOutput(PlotBuilder plot) {
        setup(plot);
        plot.chest(CHEST);
        plot.test(helper -> {
            var machine = new Machine(helper);
            var output = AEItemKey.of(Items.OAK_PLANKS);
            var job = new TestCraftingJob(helper, PROVIDER, output, 4);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertGridOnline(PROVIDER))
                    .thenExecute(() -> {
                        var cpu = machine.createCpu(4096, 3, Component.literal("Processor"));
                        cpu.getConfigManager().putSetting(Settings.CPU_SELECTION_MODE, CpuSelectionMode.MACHINE_ONLY);
                        machine.cpus.add(cpu);
                        machine.connect();
                        machine.changes = 0;
                    })
                    .thenWaitUntil(job::tickUntilStarted)
                    .thenWaitUntil(() -> {
                        var service = helper.getGrid(PROVIDER).getCraftingService();
                        helper.assertEquals(PROVIDER, 4L, service.getRequestedAmount(output));
                        helper.assertEquals(PROVIDER, 1, machine.cpus.size());
                        helper.assertEquals(CHEST, 1L,
                                helper.countContainerContentAt(CHEST).get(AEItemKey.of(Items.OAK_LOG)));
                        helper.check(machine.changes > 0, "Dispatch must dirty the machine");
                    })
                    .thenExecute(machine::restoreJob)
                    .thenWaitUntil(() -> {
                        helper.assertGridOnline(PROVIDER);
                        var service = helper.getGrid(PROVIDER).getCraftingService();
                        var cpu = machine.cpus.getFirst();
                        helper.check(service.getCpus().contains(cpu), "Restored CPU missing");
                        helper.assertEquals(PROVIDER, CpuSelectionMode.MACHINE_ONLY, cpu.getSelectionMode());
                        helper.assertEquals(PROVIDER, 4L, service.getRequestedAmount(output));
                    })
                    .thenExecute(() -> {
                        var storage = helper.getGrid(PROVIDER).getStorageService().getInventory();
                        helper.assertEquals(PROVIDER, 4L,
                                storage.insert(output, 4, Actionable.MODULATE, new BaseActionSource()));
                    })
                    .thenWaitUntil(() -> {
                        helper.check(!machine.cpus.getFirst().isBusy(), "Restored job should finish");
                        var grid = helper.getGrid(PROVIDER);
                        helper.assertEquals(PROVIDER, 4L,
                                grid.getStorageService().getInventory().getAvailableStacks().get(output));
                        helper.assertEquals(CHEST, 1L,
                                helper.countContainerContentAt(CHEST).get(AEItemKey.of(Items.OAK_LOG)));
                    })
                    .thenExecute(() -> machine.node.destroy())
                    .thenWaitUntil(() -> helper.check(helper.getGrid(PROVIDER).getCraftingService().getCpus().isEmpty(),
                            "Detached CPU should leave the crafting service"))
                    .thenSucceed();
        });
    }

    @TestPlot(value = "machine_crafting_cpu_selects_and_refunds", maxTicks = 300)
    public static void selectionAndCancellation(PlotBuilder plot) {
        setup(plot);
        plot.chest(CHEST, new ItemStack(Items.STONE));
        plot.test(helper -> {
            var machine = new Machine(helper);
            var job = new TestCraftingJob(helper, PROVIDER, AEItemKey.of(Items.OAK_PLANKS), 4);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertGridOnline(PROVIDER))
                    .thenExecute(() -> {
                        var playerCpu = machine.createCpu(4096, 8, Component.literal("Players"));
                        playerCpu.getConfigManager().putSetting(Settings.CPU_SELECTION_MODE,
                                CpuSelectionMode.PLAYER_ONLY);
                        machine.cpus.add(playerCpu);
                        machine.connect();
                    })
                    .thenWaitUntil(() -> {
                        helper.assertGridOnline(PROVIDER);
                        helper.assertEquals(PROVIDER, 1,
                                helper.getGrid(PROVIDER).getCraftingService().getCpus().size());
                    })
                    .thenExecute(() -> {
                        machine.cpus.add(machine.createCpu(0, 1, Component.literal("Too small")));
                        machine.requestCpuUpdate();
                    })
                    .thenWaitUntil(() -> helper.assertEquals(PROVIDER, 2,
                            helper.getGrid(PROVIDER).getCraftingService().getCpus().size()))
                    .thenWaitUntil(job::tickUntilStarted)
                    .thenExecute(() -> {
                        helper.check(!machine.cpus.getFirst().isBusy(), "Automation must skip player-only CPUs");
                        helper.assertEquals(PROVIDER, 3, machine.cpus.size());
                        helper.check(machine.cpus.getLast().isBusy(), "On-demand CPU should receive the job");
                        helper.assertNetworkContainsNot(PROVIDER, AEItemKey.of(Items.OAK_LOG));
                    })
                    .thenWaitUntil(() -> helper.assertEquals(PROVIDER, 3,
                            helper.getGrid(PROVIDER).getCraftingService().getCpus().size()))
                    .thenExecute(() -> {
                        machine.cpus.getLast().cancelJob();
                    })
                    .thenWaitUntil(() -> {
                        var storage = helper.getGrid(PROVIDER).getStorageService().getInventory();
                        helper.assertEquals(PROVIDER, 1L,
                                storage.getAvailableStacks().get(AEItemKey.of(Items.OAK_LOG)));
                        helper.assertEquals(CHEST, 0L,
                                helper.countContainerContentAt(CHEST).get(AEItemKey.of(Items.OAK_LOG)));
                    })
                    .thenExecute(() -> machine.node.destroy())
                    .thenSucceed();
        });
    }
}
