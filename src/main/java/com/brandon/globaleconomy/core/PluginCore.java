package com.brandon.globaleconomy.core;

import com.brandon.globaleconomy.city.City;
import com.brandon.globaleconomy.city.CityManager;
import com.brandon.globaleconomy.city.CityYamlLoader;
import com.brandon.globaleconomy.city.claims.ClaimManager;
import com.brandon.globaleconomy.city.impl.commands.CityCommand;
import com.brandon.globaleconomy.city.impl.commands.CityTreasuryCommand;
import com.brandon.globaleconomy.commands.CityReloadCommand;
import com.brandon.globaleconomy.commands.CitySaveCommand;
import com.brandon.globaleconomy.commands.MerchantDebugCommand;
import com.brandon.globaleconomy.commands.WorkerDebugCommand;
import com.brandon.globaleconomy.config.NameLoader;
import com.brandon.globaleconomy.dynmap.DynmapManager;
import com.brandon.globaleconomy.economy.WalletManager;
import com.brandon.globaleconomy.economy.api.EconomyAPI;
import com.brandon.globaleconomy.economy.currencies.CurrencyManager;
import com.brandon.globaleconomy.economy.currencies.ExchangeEngine;
import com.brandon.globaleconomy.economy.impl.workers.WorkerFactory;
import com.brandon.globaleconomy.economy.impl.workers.WorkerManager;
import com.brandon.globaleconomy.economy.mpc.MpcBridge;
import com.brandon.globaleconomy.economy.mpc.MpcWalletManager;
import com.brandon.globaleconomy.gui.MerchantTradeGUI;
import com.brandon.globaleconomy.gui.MoneyChangerGUI;
import com.brandon.globaleconomy.listeners.MayorJobAssigner;
import com.brandon.globaleconomy.listeners.MerchantGUIListener;
import com.brandon.globaleconomy.listeners.MoneyChangerListener;
import com.brandon.globaleconomy.listeners.NPCClickListener;
import com.brandon.globaleconomy.listeners.RegionBannerListener;
import com.brandon.globaleconomy.listeners.WorkerTradeListener;

import net.citizensnpcs.api.CitizensAPI;
import net.citizensnpcs.api.trait.TraitInfo;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;
import org.dynmap.DynmapAPI;

import java.io.File;
import java.util.Map;

public class PluginCore extends JavaPlugin {

    private static PluginCore instance;

    private CityManager cityManager;
    private ClaimManager claimManager;
    private DynmapManager dynmapManager;
    private WorkerManager workerManager;
    private CityYamlLoader cityYamlLoader;
    private WorkerFactory workerFactory;

    // Economy components
    private WalletManager walletManager;
    private CurrencyManager currencyManager;
    private ExchangeEngine exchangeEngine;
    private EconomyAPI economyAPI;

    @Override
    public void onEnable() {
        instance = this;

        // (0) Register Citizens traits
        registerTraits();

        File dataFolder = getDataFolder();
        cityYamlLoader = new CityYamlLoader(dataFolder);

        claimManager = new ClaimManager(1);
        cityManager = new CityManager();

        workerManager = WorkerManager.getInstance();
        workerFactory = new WorkerFactory();

        NameLoader nameLoader = new NameLoader(dataFolder);

        // (1) Initialize economy: WalletManager (hook to MPC if present)
        walletManager = new WalletManager();

        MpcBridge hook = MpcBridge.tryHook();
        if (hook != null) {
            getLogger().info("[MedievalMining] Hooked into MultiPolarCurrency. Using MPC-backed wallets.");
            walletManager = new MpcWalletManager(hook.walletService());
        } else {
            getLogger().info("[MedievalMining] MPC not found; using internal MM wallets.");
        }

        // Optional: keep static instance aligned with whatever we chose
        WalletManager.setInstance(walletManager);

        currencyManager = new CurrencyManager();
        exchangeEngine = new ExchangeEngine();

        // GUI managers
        MerchantTradeGUI.setCurrencyManager(currencyManager);
        MoneyChangerGUI.setManagers(currencyManager, walletManager);

        // Economy API
        economyAPI = new EconomyAPI(walletManager, currencyManager, exchangeEngine, cityManager);

        // (2) Dynmap init
        initDynmap();

        // (3) Load cities and claim chunks
        loadCities();

        // (4) Update Dynmap polygons
        updateDynmapPolygons();

        // (5) Register commands safely (NO NPE if missing from plugin.yml)
        registerCommands(nameLoader);

        // (6) Register listeners
        registerListeners();

        // (7) Schedule dynamic currency exchange updates
        scheduleExchangeUpdates();
    }

    @Override
    public void onDisable() {
        if (cityYamlLoader != null && cityManager != null) {
            cityYamlLoader.saveCities(cityManager.getCities());
        }
    }

    private void registerTraits() {
        try {
            TraitInfo workerTraitInfo =
                    TraitInfo.create(com.brandon.globaleconomy.npc.traits.WorkerTrait.class)
                            .withName("workertrait");
            CitizensAPI.getTraitFactory().registerTrait(workerTraitInfo);
            getLogger().info("WorkerTrait registered successfully.");
        } catch (Exception e) {
            getLogger().warning("Failed to register WorkerTrait with Citizens.");
            e.printStackTrace();
        }

        try {
            TraitInfo builderTraitInfo =
                    TraitInfo.create(com.brandon.globaleconomy.npc.traits.BuilderTrait.class)
                            .withName("buildertrait");
            CitizensAPI.getTraitFactory().registerTrait(builderTraitInfo);
            getLogger().info("BuilderTrait registered successfully.");
        } catch (Exception e) {
            getLogger().warning("Failed to register BuilderTrait with Citizens.");
            e.printStackTrace();
        }
    }

    private void initDynmap() {
        DynmapAPI dynmapAPI = null;
        if (getServer().getPluginManager().getPlugin("dynmap") != null &&
                getServer().getPluginManager().getPlugin("dynmap").isEnabled()) {
            dynmapAPI = (DynmapAPI) getServer().getPluginManager().getPlugin("dynmap");
            dynmapManager = new DynmapManager(this, dynmapAPI);
            getLogger().info("DynmapManager initialized successfully.");
        } else {
            dynmapManager = null;
            getLogger().info("Dynmap not present/enabled; DynmapManager disabled.");
        }
    }

    private void loadCities() {
        Map<String, City> loadedCities = cityYamlLoader.loadCities();
        for (City city : loadedCities.values()) {
            claimManager.claimChunksForCity(city);
            getLogger().info("[DEBUG] " + city.getName() + " now owns " +
                    claimManager.getChunksForCity(city).size() + " chunks.");
            cityManager.addCity(city);
        }
    }

    private void updateDynmapPolygons() {
        if (dynmapManager == null) return;
        for (City city : cityManager.getCities().values()) {
            getLogger().info("DEBUG: addOrUpdateCityAreaPolygon for " + city.getName());
            dynmapManager.addOrUpdateCityAreaPolygon(city, claimManager.getChunksForCity(city));
        }
    }

    private void registerCommands(NameLoader nameLoader) {
        // Core city commands
        bindCommand("city", new CityCommand(cityManager, claimManager, dynmapManager, cityYamlLoader, currencyManager));
        bindCommand("citysave", new CitySaveCommand(cityManager, cityYamlLoader));
        bindCommand("cityreload", new CityReloadCommand(cityManager, cityYamlLoader, nameLoader, workerFactory));

        // MM-specific
        bindCommand("citytreasury", new CityTreasuryCommand(cityManager));
        bindCommand("debugworkers", new WorkerDebugCommand());
        bindCommand("merchantdebug", new MerchantDebugCommand());

        // Intentionally NOT binding: money/balance/currency/pay/wallet (owned by MPC now)
    }

    private void registerListeners() {
        getServer().getPluginManager().registerEvents(new RegionBannerListener(cityManager), this);
        getServer().getPluginManager().registerEvents(new WorkerTradeListener(cityManager, currencyManager), this);
        getServer().getPluginManager().registerEvents(new MayorJobAssigner(), this);

        getServer().getPluginManager().registerEvents(new NPCClickListener(getCityManager()), this);
        getServer().getPluginManager().registerEvents(new MerchantGUIListener(getCityManager()), this);
        getServer().getPluginManager().registerEvents(new MoneyChangerListener(), this);
    }

    private void scheduleExchangeUpdates() {
        new org.bukkit.scheduler.BukkitRunnable() {
            @Override
            public void run() {
                for (var currency : currencyManager.getCurrencies().values()) {
                    double newValue = currency.getValue(currencyManager.getMetalPool());
                    exchangeEngine.getExchangeRateManager().updateValue(currency.getName(), newValue);
                }
            }
        }.runTaskTimer(this, 0L, 1200L);
    }

    private void bindCommand(String name, CommandExecutor executor) {
        PluginCommand cmd = getCommand(name);
        if (cmd == null) {
            getLogger().warning("[MedievalMining] Command '" + name + "' not found in plugin.yml (skipping bind).");
            return;
        }
        cmd.setExecutor(executor);
    }

    public EconomyAPI getEconomyAPI() {
        return economyAPI;
    }

    public static PluginCore getInstance() {
        return instance;
    }

    public CityManager getCityManager() {
        return cityManager;
    }

    public WorkerManager getWorkerManager() {
        return workerManager;
    }

    public WorkerFactory getWorkerFactory() {
        return workerFactory;
    }

    public CurrencyManager getCurrencyManager() {
        return currencyManager;
    }

    public WalletManager getWalletManager() {
        return walletManager;
    }

    public ExchangeEngine getExchangeEngine() {
        return exchangeEngine;
    }
}
