package com.brandon.globaleconomy.economy.currencies;

import org.bukkit.Material;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * v60 policy:
 * - CurrencyManager is metadata + value model access.
 * - Player/city balances live in MPC (hooked via WalletManager/bridge elsewhere).
 */
public class CurrencyManager {

    private static CurrencyManager instance;

    public static CurrencyManager getInstance() {
        if (instance == null) {
            instance = new CurrencyManager();
        }
        return instance;
    }

    private final Map<String, NationalCurrency> currencies = new HashMap<>();
    private final MetalPool metalPool = new MetalPool();

    public boolean createCurrency(String name, boolean metalBacked, String backingMaterial, double backingRatio) {
        String code = (name == null ? "UNK" : name.toUpperCase());
        if (currencies.containsKey(code)) return false;
        currencies.put(code, new NationalCurrency(code, metalBacked, backingMaterial, backingRatio));
        return true;
    }

    public NationalCurrency getCurrency(String name) {
        if (name == null) return null;
        return currencies.get(name.toUpperCase());
    }

    public NationalCurrency getOrCreateCurrency(String name) {
        if (name == null) return null;
        String code = name.toUpperCase();
        return currencies.computeIfAbsent(code, k -> new NationalCurrency(k, false, null, 0.0));
    }

    public Set<String> getCurrencyCodes() {
        return currencies.keySet();
    }

    public boolean hasCurrency(String name) {
        if (name == null) return false;
        return currencies.containsKey(name.toUpperCase());
    }

    /**
     * Legacy helper: creates a default fiat currency definition if missing.
     */
    public void addCurrency(String name) {
        getOrCreateCurrency(name);
    }

    public MetalPool getMetalPool() {
        return metalPool;
    }

    public Map<String, NationalCurrency> getCurrencies() {
        return currencies;
    }

    /**
     * Value derived from MetalPool backing model (metadata/math only).
     */
    public double getValue(String code) {
        NationalCurrency currency = getCurrency(code);
        if (currency == null) return 1.0;
        return currency.getValue(metalPool);
    }

    public double getExchangeRate(String from, String to) {
        double fromVal = getValue(from);
        double toVal = getValue(to);
        if (toVal <= 0) return 1.0;
        return fromVal / toVal;
    }

    public String formatExchange(String from, String to) {
        double rate = getExchangeRate(from, to);
        return String.format("1 %s = %.2f %s", (from == null ? "UNK" : from), rate, (to == null ? "UNK" : to));
    }

    public Map<String, Double> getAllRates(String base) {
        Map<String, Double> result = new HashMap<>();
        double baseVal = getValue(base);
        for (Map.Entry<String, NationalCurrency> entry : currencies.entrySet()) {
            double v = entry.getValue().getValue(metalPool);
            result.put(entry.getKey(), v <= 0 ? 1.0 : (baseVal / v));
        }
        return result;
    }

    /**
     * Optional refresh hook if you maintain global backing snapshots somewhere.
     * Still metadata/math only.
     */
    public void refreshCurrencyValues(Map<String, Integer> globalBackings) {
        if (globalBackings == null) return;
        for (NationalCurrency currency : currencies.values()) {
            if (currency.isMetalBacked()) {
                int backingAmount = globalBackings.getOrDefault(currency.getBackingMaterial(), 0);
                currency.adjustValueFromBacking(backingAmount);
            }
        }
    }

    /**
     * Used for physical item look/feel (coin material).
     */
    public Material getCurrencyMaterial(String currencyCode) {
        NationalCurrency currency = getCurrency(currencyCode);
        if (currency == null) return Material.IRON_INGOT;

        String backing = currency.getBackingMaterial();
        if (backing == null) return Material.IRON_INGOT;

        try {
            return Material.valueOf(backing.toUpperCase());
        } catch (IllegalArgumentException e) {
            return Material.IRON_INGOT;
        }
    }
}
