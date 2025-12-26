package com.brandon.globaleconomy.economy.currencies;

import org.bukkit.Material;

/**
 * v60 policy:
 * - Currency is metadata/value modeling only.
 * - No wallet/balance logic lives here.
 */
public class Currency {
    private final String code;
    private final Material backing;
    private double value;
    private final double stability;

    public Currency(String code, Material backing, double initialValue, double stability) {
        this.code = code == null ? "UNK" : code.toUpperCase();
        this.backing = backing == null ? Material.IRON_INGOT : backing;
        this.value = Math.max(0.0001, initialValue);
        this.stability = Math.max(0.0, stability);
    }

    public String getCode() {
        return code;
    }

    public Material getBacking() {
        return backing;
    }

    public double getValue() {
        return value;
    }

    public double getStability() {
        return stability;
    }

    /**
     * Smoothly nudges value toward a computed backing-based target.
     * Example scaling is intentionally simple and can be replaced later.
     */
    public void adjustValueFromBacking(int backingAmount) {
        if (backingAmount < 0) backingAmount = 0;

        // Target value based on backing (simple; your ExchangeRateManager can override anyway)
        double target = Math.max(0.0001, backingAmount * 0.01);

        // Stability acts like inertia: higher = slower to change
        double denom = (stability + 1.0);
        value = (value * stability + target) / denom;
    }

    public void setValue(double value) {
        this.value = Math.max(0.0001, value);
    }
}
