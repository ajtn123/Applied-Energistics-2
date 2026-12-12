package appeng.server.testplots;

import java.util.Set;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import org.apache.commons.lang3.mutable.MutableInt;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayer;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;
import appeng.core.definitions.AEParts;
import appeng.core.network.serverbound.FillCraftingGridFromRecipePacket;
import appeng.helpers.InventoryAction;
import appeng.helpers.externalstorage.GenericStackInv;
import appeng.menu.locator.MenuLocators;
import appeng.menu.me.common.MEStorageMenu;
import appeng.menu.me.items.CraftingTermMenu;
import appeng.parts.reporting.CraftingTerminalPart;
import appeng.parts.reporting.TerminalPart;
import appeng.server.testworld.PlotBuilder;

@TestPlotClass
public final class CraftingTerminalTestPlots {
    private CraftingTerminalTestPlots() {
    }

    @TestPlot("terminal_freeze_keeps_local_transfers_live")
    public static void terminalFreeze(PlotBuilder plot) {
        var pos = BlockPos.ZERO;
        plot.cable(pos).part(Direction.NORTH, AEParts.TERMINAL);
        plot.creativeEnergyCell(pos.below());

        plot.test(helper -> helper.startSequence()
                .thenWaitUntil(() -> helper.check(helper.getGridNode(pos).isActive(), "Terminal must be online"))
                .thenExecute(() -> {
                    var scans = new MutableInt();
                    var cell = new GenericStackInv(null, 1) {
                        @Override
                        public void getAvailableStacks(KeyCounter out) {
                            scans.increment();
                            super.getAvailableStacks(out);
                        }
                    };
                    helper.getGrid(pos).getStorageService().addGlobalStorageProvider(mounts -> mounts.mount(cell));
                    var part = helper.getPart(pos, Direction.NORTH, TerminalPart.class);
                    var player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "test-freeze"));
                    var menu = new MEStorageMenu(MEStorageMenu.TYPE, 1, player.getInventory(), part);
                    menu.setLocator(MenuLocators.forPart(part));
                    player.containerMenu = menu;
                    try {
                        menu.broadcastChanges();
                        menu.setViewFrozen(true);
                        menu.broadcastChanges();
                        var frozenScans = scans.intValue();
                        menu.broadcastChanges();
                        helper.assertEquals(pos, frozenScans, scans.intValue());

                        menu.setCarried(new ItemStack(Items.IRON_INGOT));
                        menu.handleInteraction(-1, InventoryAction.PICKUP_OR_SET_DOWN);
                        menu.broadcastChanges();
                        helper.assertEquals(pos, 1L, cell.getAmount(0));
                        helper.assertEquals(pos, frozenScans + 1, scans.intValue());
                        menu.broadcastChanges();
                        helper.assertEquals(pos, frozenScans + 1, scans.intValue());

                        menu.setViewFrozen(false);
                        menu.broadcastChanges();
                        helper.assertEquals(pos, frozenScans + 2, scans.intValue());
                    } finally {
                        player.closeContainer();
                    }
                })
                .thenSucceed());
    }

    /**
     * When filling the crafting grid from a recipe, items that are already in the grid but in the wrong slot should be
     * moved to a slot where they fit, instead of being pushed to network storage and then not being found again (since
     * the cached network inventory is only updated once per tick).
     */
    @TestPlot("crafting_terminal_fill_grid_moves_misplaced_items")
    public static void fillGridMovesMisplacedItems(PlotBuilder plot) {
        var origin = BlockPos.ZERO;
        plot.creativeEnergyCell(origin.below());
        plot.storageDrive(origin);
        plot.cable(origin.above()).part(Direction.NORTH, AEParts.CRAFTING_TERMINAL);

        plot.test(helper -> {
            helper.startSequence()
                    .thenExecute(() -> helper.getGrid(origin)) // Wait for grid init
                    .thenWaitUntil(() -> helper.check(
                            helper.getPart(origin.above(), Direction.NORTH, CraftingTerminalPart.class).isActive(),
                            "crafting terminal is not active"))
                    .thenExecute(() -> {
                        var part = helper.getPart(origin.above(), Direction.NORTH, CraftingTerminalPart.class);
                        var craftingGrid = part.getSubInventory(CraftingTerminalPart.INV_CRAFTING);

                        // Jungle stairs are shaped:
                        // # _ _
                        // # # _
                        // # # #
                        var recipeSlots = Set.of(0, 3, 4, 6, 7, 8);

                        // Fill the grid accordingly, but put the plank for slot 8 into slot 2 instead
                        for (var slot : Set.of(0, 3, 4, 6, 7, 2)) {
                            craftingGrid.setItemDirect(slot, new ItemStack(Items.JUNGLE_PLANKS));
                        }

                        // Use a separate fake player, so we don't interfere with the shared one
                        var player = new FakePlayer(helper.getLevel(),
                                new GameProfile(UUID.randomUUID(), "test-crafting-terminal"));
                        try {
                            // NeoForge's FakePlayer ignores openMenu, so we have to set the menu ourselves
                            var menu = new CraftingTermMenu(1, player.getInventory(), part);
                            menu.setLocator(MenuLocators.forPart(part));
                            player.containerMenu = menu;
                            // Opening the menu normally would do this, and it's required to update the link status
                            menu.broadcastChanges();
                            helper.check(menu.getLinkStatus().connected(), "crafting terminal is not connected");

                            // Simulates JEI/REI requesting the crafting grid to be filled for the recipe
                            var templates = NonNullList.withSize(9, ItemStack.EMPTY);
                            for (var slot : recipeSlots) {
                                templates.set(slot, new ItemStack(Items.JUNGLE_PLANKS));
                            }
                            new FillCraftingGridFromRecipePacket(
                                    ResourceKey.create(Registries.RECIPE, Identifier.parse("minecraft:jungle_stairs")),
                                    templates, false).handleOnServer(player);

                            for (var slot = 0; slot < craftingGrid.size(); slot++) {
                                var stack = craftingGrid.getStackInSlot(slot);
                                if (recipeSlots.contains(slot)) {
                                    helper.check(stack.is(Items.JUNGLE_PLANKS) && stack.getCount() == 1,
                                            "expected one jungle plank in slot " + slot + ", but got " + stack);
                                } else {
                                    helper.check(stack.isEmpty(),
                                            "expected slot " + slot + " to be empty, but got " + stack);
                                }
                            }

                            var storage = helper.getGrid(origin).getStorageService().getInventory();
                            helper.assertContainsNot(storage, AEItemKey.of(Items.JUNGLE_PLANKS));
                            helper.check(!player.getInventory().contains(new ItemStack(Items.JUNGLE_PLANKS)),
                                    "jungle plank should not have been moved to the player inventory");
                        } finally {
                            player.closeContainer();
                        }
                    })
                    .thenSucceed();
        });
    }
}
