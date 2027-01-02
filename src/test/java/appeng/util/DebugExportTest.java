package appeng.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.StringWriter;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonParser;
import com.google.gson.stream.JsonWriter;
import com.mojang.serialization.JsonOps;
import it.unimi.dsi.fastutil.objects.Reference2IntMaps;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.blockentity.misc.CondenserBlockEntity;
import appeng.core.definitions.AEBlockEntities;
import appeng.core.definitions.AEBlocks;
import appeng.me.service.StorageService;

@BootstrapMinecraft
class DebugExportTest {
    @Test
    void includesBlockEntityData(MinecraftServer server) throws IOException {
        var level = mock(Level.class);
        when(level.dimension()).thenReturn(Level.OVERWORLD);
        var condenser = new CondenserBlockEntity(AEBlockEntities.CONDENSER.get(), BlockPos.ZERO,
                AEBlocks.CONDENSER.block().defaultBlockState());
        condenser.setLevel(level);
        condenser.setName("Exported condenser");

        var json = new StringWriter();
        try (var writer = new JsonWriter(json)) {
            writer.beginObject();
            condenser.debugExport(writer, server.registryAccess(), Reference2IntMaps.emptyMap(),
                    Reference2IntMaps.emptyMap());
            writer.endObject();
        }

        var result = JsonParser.parseString(json.toString()).getAsJsonObject();
        assertEquals("Exported condenser", result.getAsJsonObject("data").get("customName").getAsString());
    }

    @Test
    void includesReadableStorageKeys(MinecraftServer server) throws IOException {
        var key = AEItemKey.of(Items.DIAMOND);
        var service = new StorageService();
        service.addGlobalStorageProvider(mounts -> mounts.mount(new MEStorage() {
            @Override
            public void getAvailableStacks(KeyCounter out) {
                out.add(key, 73);
            }

            @Override
            public Component getDescription() {
                return Component.empty();
            }
        }));
        service.getCachedInventory();

        var json = new StringWriter();
        try (var writer = new JsonWriter(json)) {
            writer.beginObject();
            service.debugDump(writer, server.registryAccess());
            writer.endObject();
        }

        var result = JsonParser.parseString(json.toString()).getAsJsonObject();
        var entry = result.getAsJsonArray("cachedAvailableStacks").get(0).getAsJsonObject();
        var ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        assertEquals(key, AEKey.CODEC.parse(ops, entry.get("key")).getOrThrow());
        assertEquals(73, entry.get("amount").getAsLong());
    }
}
