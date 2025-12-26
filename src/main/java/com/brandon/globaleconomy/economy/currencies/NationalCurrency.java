package com.brandon.globaleconomy.economy.currencies;

/**
 * v60 policy:
 * - NationalCurrency defines backing and value behavior.
 * - It does NOT store balances or mint directly.
 */
public class NationalCurrency {
    private final String name;
    private final boolean metalBacked;
    private final String backingMaterial; // e.g. "gold", "silver", or "GOLD_INGOT" depending on your scheme
    private final double backingRatio;

    // informational only (not a ledger)
    private double supply;

    // cached value for smoothing
    private double cachedValue = 1.0;
    private double stability = 5.0; // higher = slower change

    public NationalCurrency(String name, boolean metalBacked, String backingMaterial, double backingRatio) {
        this.name = name == null ? "UNK" : name.toUpperCase();
        this.metalBacked = metalBacked;
        this.backingMaterial = backingMaterial == null ? null : backingMaterial;
        this.backingRatio = Math.max(0.0, backingRatio);
    }

    public double getValue(MetalPool metalPool) {
        if (metalBacked && backingMaterial != null && backingRatio > 0 && metalPool != null) {
            double metalPrice = metalPool.getValueOf(backingMaterial);
            return Math.max(0.0001, metalPrice * backingRatio);
        }
        return 1.0; // fiat baseline
    }

    public String getName() {
        return name;
    }

    public boolean isMetalBacked() {
        return metalBacked;
    }

    public String getBackingMaterial() {
        return backingMaterial;
    }

    public double getBackingRatio() {
        return backingRatio;
    }

    public double getSupply() {
        return supply;
    }

    public void setSupply(double supply) {
        this.supply = Math.max(0.0, supply);
    }

    public double getCachedValue() {
        return cachedValue;
    }

    public void setStability(double stability) {
        this.stability = Math.max(0.0, stability);
    }

    /**
     * Optional “city/backing-based” nudging hook.
     * v60 keeps it as a NO-OP unless you want to drive cachedValue from inventories.
     */
    public void adjustValueFromBacking(int backingAmount) {
        if (!metalBacked) return;
        if (backingAmount < 0) backingAmount = 0;

        // simple target; you can replace later
        double target = Math.max(0.0001, backingAmount * 0.01);

        double denom = stability + 1.0;
        cachedValue = (cachedValue * stability + target) / denom;
    }
}
