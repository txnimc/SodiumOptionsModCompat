package toni.sodiumoptionsmodcompat.platform.neoforge;

//? neoforge {
/*import toni.sodiumoptionsmodcompat.SodiumOptionsModCompat;
import toni.sodiumoptionsmodcompat.platform.Platform;
import java.nio.file.Path;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;

@Mod(SodiumOptionsModCompat.MOD_ID)
public final class NeoForgeEntry implements Platform {
    private final Dist dist;

    public NeoForgeEntry(IEventBus modBus, Dist dist) {
        this.dist = dist;
        SodiumOptionsModCompat.init(this);
    }

    @Override
    public String loader() {
        return "neoforge";
    }

    @Override
    public boolean isClient() {
        return dist.isClient();
    }

    @Override
    public Path gameDir() {
        return FMLPaths.GAMEDIR.get();
    }

    @Override
    public Path configDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public boolean isModLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }

    @Override
    public boolean hasOwnSodiumSettings(String modId) {
        try {
            return ModList.get().getModContainerById(modId)
                .map(mod -> mod.getModInfo().getModProperties().containsKey("sodium:config_api_user")).orElse(false);
        } catch (Exception e) {
            return false;
        }
    }
}
*///?}
