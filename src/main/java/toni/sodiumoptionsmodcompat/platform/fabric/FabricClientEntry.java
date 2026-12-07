package toni.sodiumoptionsmodcompat.platform.fabric;

//? fabric {
import toni.sodiumoptionsmodcompat.SodiumOptionsModCompatClient;
import net.fabricmc.api.ClientModInitializer;

public final class FabricClientEntry implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        SodiumOptionsModCompatClient.init();
    }
}
//?}
