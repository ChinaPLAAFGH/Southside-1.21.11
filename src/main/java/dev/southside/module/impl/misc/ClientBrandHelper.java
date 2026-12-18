package dev.southside.module.impl.misc;

import dev.southside.Southside;

public final class ClientBrandHelper {
    private ClientBrandHelper() {
    }

    public static String passthroughBrand(String brand) {
        return brand;
    }

    public static String applyClientBrand(String originalBrand) {
        ClientSpoof spoof = Southside.INSTANCE.getModuleManager().getModuleByClass(ClientSpoof.class);
        return spoof.isEnabled() ? spoof.getClientBrand() : originalBrand;
    }
}
