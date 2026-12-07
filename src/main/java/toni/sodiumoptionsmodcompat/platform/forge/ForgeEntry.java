package toni.sodiumoptionsmodcompat.platform.forge;

// Forge 1.20.1 (ModDevGradle Legacy). Later versions are NeoForge only.
//? forge {
/*import toni.sodiumoptionsmodcompat.SodiumOptionsModCompat;
import toni.sodiumoptionsmodcompat.SodiumOptionsModCompatClient;
import toni.sodiumoptionsmodcompat.platform.Platform;
import java.nio.file.Path;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;

@Mod(SodiumOptionsModCompat.MOD_ID)
public final class ForgeEntry implements Platform {
    public ForgeEntry() {
        SodiumOptionsModCompat.init(this);
        if (isClient()) SodiumOptionsModCompatClient.init();
    }

    @Override
    public String loader() {
        return "forge";
    }

    @Override
    public boolean isClient() {
        return FMLEnvironment.dist == Dist.CLIENT;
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
        return false;
    }
}
*///?}
