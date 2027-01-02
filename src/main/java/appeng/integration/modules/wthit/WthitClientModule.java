package appeng.integration.modules.wthit;

import org.jetbrains.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;

import mcp.mobius.waila.api.IBlockAccessor;
import mcp.mobius.waila.api.IBlockComponentProvider;
import mcp.mobius.waila.api.IPluginConfig;
import mcp.mobius.waila.api.IClientRegistrar;
import mcp.mobius.waila.api.ITooltip;
import mcp.mobius.waila.api.ITooltipComponent;
import mcp.mobius.waila.api.IWailaClientPlugin;
import mcp.mobius.waila.api.WailaConstants;
import mcp.mobius.waila.api.component.ItemComponent;

import appeng.api.integrations.igtooltip.ClientRegistration;
import appeng.api.integrations.igtooltip.TooltipContext;
import appeng.api.integrations.igtooltip.providers.BodyProvider;
import appeng.api.integrations.igtooltip.providers.IconProvider;
import appeng.api.integrations.igtooltip.providers.ModNameProvider;
import appeng.api.integrations.igtooltip.providers.NameProvider;
import appeng.integration.modules.igtooltip.TooltipProviders;

public class WthitClientModule implements IWailaClientPlugin {
    @Override
    public void register(IClientRegistrar registrar) {
        TooltipProviders.loadClient(new ClientRegistration() {
            @Override
            public <T extends BlockEntity> void addBlockEntityBody(Class<T> blockEntityClass,
                    Class<? extends Block> blockClass, Identifier id, BodyProvider<? super T> provider,
                    int priority) {
                registrar.body(new IBlockComponentProvider() {
                    @Override
                    public void appendBody(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
                        var be = blockEntityClass.cast(accessor.getBlockEntity());
                        var context = getContext(accessor);
                        provider.buildTooltip(be, context, new WthitTooltipBuilder(tooltip));
                    }
                }, blockEntityClass, priority);
            }

            @Override
            public <T extends BlockEntity> void addBlockEntityIcon(Class<T> blockEntityClass,
                    Class<? extends Block> blockClass, Identifier id, IconProvider<? super T> provider,
                    int priority) {
                registrar.icon(new IBlockComponentProvider() {
                    @Override
                    public @Nullable ITooltipComponent getIcon(IBlockAccessor accessor, IPluginConfig config) {
                        var be = blockEntityClass.cast(accessor.getBlockEntity());
                        var context = getContext(accessor);
                        var icon = provider.getIcon(be, context);
                        return icon != null ? new ItemComponent(icon) : null;
                    }
                }, blockClass, priority);
            }

            @Override
            public <T extends BlockEntity> void addBlockEntityName(Class<T> blockEntityClass,
                    Class<? extends Block> blockClass, Identifier id, NameProvider<? super T> provider,
                    int priority) {
                registrar.head(new IBlockComponentProvider() {
                    public void appendHead(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
                        var obj = blockEntityClass.cast(accessor.getBlockEntity());
                        var context = getContext(accessor);

                        var name = provider.getName(obj, context);

                        // Replace the object name
                        if (name != null) {
                            tooltip.setLine(WailaConstants.OBJECT_NAME_TAG, name.copy().withStyle(style -> {
                                // Don't overwrite a text color if one is present
                                if (style.getColor() == null) {
                                    return style.withColor(ChatFormatting.WHITE);
                                } else {
                                    return style;
                                }
                            }));
                        }
                    }
                }, blockEntityClass, priority);
            }

            @Override
            public <T extends BlockEntity> void addBlockEntityModName(Class<T> blockEntityClass,
                    Class<? extends Block> blockClass, Identifier id, ModNameProvider<? super T> provider,
                    int priority) {
                registrar.tail(new IBlockComponentProvider() {
                    @Override
                    public void appendTail(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
                        var obj = blockEntityClass.cast(accessor.getBlockEntity());
                        var context = getContext(accessor);

                        var modName = provider.getModName(obj, context);
                        if (modName != null) {
                            // Only add the mod name if it's already there
                            if (tooltip.getLine(WailaConstants.MOD_NAME_TAG) != null) {
                                tooltip.setLine(WailaConstants.MOD_NAME_TAG, Component.literal(modName).withStyle(
                                        ChatFormatting.BLUE, ChatFormatting.ITALIC));
                            }
                        }
                    }
                }, blockEntityClass, priority);
            }
        });
    }

    private static TooltipContext getContext(IBlockAccessor accessor) {
        return new TooltipContext(
                accessor.getData().raw(),
                accessor.getBlockHitResult().getLocation(),
                accessor.getPlayer());
    }
}
