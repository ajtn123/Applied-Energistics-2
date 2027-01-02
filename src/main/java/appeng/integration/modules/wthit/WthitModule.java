package appeng.integration.modules.wthit;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntity;

import mcp.mobius.waila.api.IDataWriter;
import mcp.mobius.waila.api.IPluginConfig;
import mcp.mobius.waila.api.ICommonRegistrar;
import mcp.mobius.waila.api.IServerAccessor;
import mcp.mobius.waila.api.IWailaCommonPlugin;

import appeng.api.integrations.igtooltip.CommonRegistration;
import appeng.api.integrations.igtooltip.providers.ServerDataProvider;
import appeng.integration.modules.igtooltip.TooltipProviders;

public class WthitModule implements IWailaCommonPlugin {
    @Override
    public void register(ICommonRegistrar registrar) {
        TooltipProviders.loadCommon(new CommonRegistration() {
            @Override
            public <T extends BlockEntity> void addBlockEntityData(Identifier id, Class<T> blockEntityClass,
                    ServerDataProvider<? super T> provider) {
                registrar.blockData((IDataWriter data, IServerAccessor<T> accessor, IPluginConfig config) -> {
                    var obj = blockEntityClass.cast(accessor.getTarget());
                    provider.provideServerData(accessor.getPlayer(), obj, data.raw());
                }, blockEntityClass);
            }
        });
    }
}
