package com.brandon.globaleconomy.economy.currencies;

import com.brandon.globaleconomy.city.City;
import org.bukkit.Material;

import java.util.HashMap;
import java.util.Map;

/**
 * v60 policy:
 * - ExchangeRateManager is math/state for rates only.
 * - It does NOT touch wallets/balances.
 */
public class ExchangeRateManager {
    private static final ExchangeRateManager instance = new ExchangeRateManager();

    // e.g., {"GBP": 1.0, "FRF": 1.25}
    private final Map<String, Double> currencyValues = new HashMap<>();

    // e.g., "GBP" -> "GOLD_INGOT"
    private final Map<String, String> currencyBacking = new HashMap<>();

    public static ExchangeRateManager getInstance() {
        return instance;
    }

    public void registerCurrency(String code, double initialValue, String backingMaterial) {
        if (code == null) return;
        String c = code.toUpperCase();
        currencyValues.put(c, Math.max(0.0001, initialValue));
        if (backingMaterial != null) {
            currencyBacking.put(c, backingMaterial.toUpperCase());
        }
    }

    /**
     * Optional hook: derive values from a City's inventory (logarithmic).
     * If backing material is invalid, it skips safely.
     */
    public void recalculateCurrencyFromBacking(City city) {
        if (city == null || city.getCityInventory() == null) return;

        for (String currency : currencyValues.keySet()) {
            String backing = currencyBacking.get(currency);
            if (backing == null) continue;

            Material mat;
            try {
                mat = Material.valueOf(backing);
            } catch (IllegalArgumentException e) {
                continue;
            }

            int backingAmount = city.getCityInventory().getOrDefault(mat, 0);
            double newValue = Math.max(0.1, Math.log1p(Math.max(0, backingAmount)));
            currencyValues.put(currency, newValue);
        }
    }

    public boolean hasCurrency(String currencyName) {
        if (currencyName == null) return false;
        return currencyValues.containsKey(currencyName.toUpperCase());
    }

    public void updateValue(String code, double newValue) {
        if (code == null) return;
        currencyValues.put(code.toUpperCase(), Math.max(0.0001, newValue));
    }

    public double getValue(String code) {
        if (code == null) return 1.0;
        return currencyValues.getOrDefault(code.toUpperCase(), 1.0);
    }

    public double getExchangeRate(String from, String to) {
        double fromVal = getValue(from);
        double toVal = getValue(to);
        if (toVal <= 0) return 1.0;
        return fromVal / toVal;
    }

    public String formatExchange(String from, String to) {
        double rate = getExchangeRate(from, to);
        return String.format("1 %s = %.2f %s",
                (from == null ? "UNK" : from.toUpperCase()),
                rate,
                (to == null ? "UNK" : to.toUpperCase()));
    }

    public Map<String, Double> getAllRates(String base) {
        Map<String, Double> result = new HashMap<>();
        double baseVal = getValue(base);
        for (Map.Entry<String, Double> entry : currencyValues.entrySet()) {
            double v = Math.max(0.0001, entry.getValue());
            result.put(entry.getKey(), baseVal / v);
        }
        return result;
    }
}
