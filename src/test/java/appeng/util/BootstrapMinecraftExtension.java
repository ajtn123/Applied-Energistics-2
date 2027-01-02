package appeng.util;

import java.nio.file.Files;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;

public class BootstrapMinecraftExtension implements BeforeAllCallback {
    private static final ExtensionContext.Namespace NAMESPACE = ExtensionContext.Namespace
            .create(BootstrapMinecraftExtension.class);

    @Override
    public void beforeAll(ExtensionContext context) throws Exception {
        var store = context.getRoot().getStore(NAMESPACE);
        if (store.get(MinecraftServer.class) == null) {
            startServer(store);
        }
    }

    private static void startServer(ExtensionContext.Store store) throws Exception {
        // The provider's loader-close callback frees the level while its thread can still tick.
        // Let JUnit own the same test server and join its thread before FML unloads the game.
        var root = Files.createTempDirectory("ae2-test-server-");
        var levels = LevelStorageSource.createDefault(root.resolve("world"));
        var level = levels.validateAndCreateAccess("main");
        MinecraftServer server;
        try {
            var packs = ServerPacksSource.createPackRepository(level);
            server = MinecraftServer.spin(
                    thread -> EphemeralTestServerProvider.JUnitServer.create(thread, root, level, packs));
        } catch (Throwable failure) {
            level.close();
            throw failure;
        }

        store.put(MinecraftServer.class, (ExtensionContext.Store.CloseableResource) () -> server.halt(true));
        // Wait for the game thread before the provider resolves MinecraftServer parameters.
        server.submit(() -> {}).get(60, TimeUnit.SECONDS);
    }
}
