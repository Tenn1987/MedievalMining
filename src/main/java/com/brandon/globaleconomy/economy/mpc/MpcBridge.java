package com.brandon.globaleconomy.economy.mpc;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Field;

public final class MpcBridge {

    private final Plugin mpcPlugin;
    private final Object walletService; // com.brandon.multipolarcurrency.economy.WalletService

    private MpcBridge(Plugin mpcPlugin, Object walletService) {
        this.mpcPlugin = mpcPlugin;
        this.walletService = walletService;
    }

    public static MpcBridge tryHook() {
        Plugin p = Bukkit.getPluginManager().getPlugin("MultiPolarCurrency");
        if (p == null || !p.isEnabled()) return null;

        try {
            Field ws = p.getClass().getDeclaredField("walletService");
            ws.setAccessible(true);
            Object walletService = ws.get(p);
            if (walletService == null) return null;

            return new MpcBridge(p, walletService);
        } catch (Throwable t) {
            Bukkit.getLogger().warning("[MedievalMining] MPC hook failed: " + t.getMessage());
            return null;
        }
    }

    public Plugin plugin() { return mpcPlugin; }
    public Object walletService() { return walletService; }
}
