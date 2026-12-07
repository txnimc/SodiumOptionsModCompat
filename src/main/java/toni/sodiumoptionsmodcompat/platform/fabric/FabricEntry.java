package toni.sodiumoptionsmodcompat.platform.fabric;

//? fabric {
import toni.sodiumoptionsmodcompat.SodiumOptionsModCompat;
import toni.sodiumoptionsmodcompat.platform.Platform;
import java.nio.file.Path;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;

public final class FabricEntry implements ModInitializer, Platform {
    @Override
    public void onInitialize() {
        SodiumOptionsModCompat.init(this);
    }

    @Override
    public String loader() {
        return "fabric";
    }

    @Override
    public boolean isClient() {
        return FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT;
    }

    @Override
    public Path gameDir() {
        return FabricLoader.getInstance().getGameDir();
    }

    @Override
    public Path configDir() {
        return FabricLoader.getInstance().getConfigDir();
    }

    @Override
    public boolean isModLoaded(String modId) {
        return FabricLoader.getInstance().isModLoaded(modId);
    }

    @Override
    public boolean hasOwnSodiumSettings(String modId) {
        try {
            var mod = FabricLoader.getInstance().getModContainer(modId);
            if (mod.isEmpty()) return false;
            var metadata = mod.get().findPath("fabric.mod.json");
            return metadata.isPresent() && java.nio.file.Files.readString(metadata.get()).contains("\"sodium:config_api_user\"");
        } catch (Exception e) {
            return false;
        }
    }
}
//?}
