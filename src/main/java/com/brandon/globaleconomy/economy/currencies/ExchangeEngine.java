package com.brandon.globaleconomy.economy.currencies;

import com.brandon.globaleconomy.core.PluginCore;

/**
 * v60 policy:
 * - ExchangeEngine does conversion math & ensures currencies exist in rate tables.
 * - It does NOT execute deposits/withdraws (MPC hook handles that elsewhere).
 */
public class ExchangeEngine {

    private final ExchangeRateManager exchangeRateManager = ExchangeRateManager.getInstance();

    public ExchangeRateManager getExchangeRateManager() {
        return exchangeRateManager;
    }

    public double getRate(String from, String to) {
        return exchangeRateManager.getExchangeRate(from, to);
    }

    public double convert(String from, String to, double amount) {
        return amount * getRate(from, to);
    }

    /**
     * Ensures this currency exists in ExchangeRateManager's local rate table.
     * This is rate-state only, not a ledger.
     */
    public void addCurrency(String currency) {
        if (currency == null) return;

        NationalCurrency nationalCurrency = PluginCore.getInstance()
                .getCurrencyManager()
                .getCurrency(currency);

        if (nationalCurrency == null) return;

        String code = nationalCurrency.getName();

        // initialValue is just a seed; rates can be recalculated later
        double initialValue = nationalCurrency.isMetalBacked()
                ? Math.max(0.0001, nationalCurrency.getBackingRatio())
                : 1.0;

        String backingMaterial = nationalCurrency.getBackingMaterial() != null
                ? nationalCurrency.getBackingMaterial()
                : "FIAT";

        if (!exchangeRateManager.hasCurrency(code)) {
            exchangeRateManager.registerCurrency(code, initialValue, backingMaterial);
        }
    }
}
