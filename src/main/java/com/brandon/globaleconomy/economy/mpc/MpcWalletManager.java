package com.brandon.globaleconomy.economy.mpc;

import com.brandon.globaleconomy.economy.WalletManager;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Bridges MM WalletManager calls into MPC's WalletService.
 * MM uses doubles; MPC uses long. We store "cents" with SCALE=100.
 */
public final class MpcWalletManager extends WalletManager {

    private static final long SCALE = 100L;

    private final Object walletService;

    private final Method deposit;
    private final Method withdraw;
    private final Method balance;
    private final Method allBalances;

    public MpcWalletManager(Object walletService) {
        this.walletService = walletService;

        try {
            Class<?> wsClass = Class.forName("com.brandon.multipolarcurrency.economy.WalletService");
            deposit = wsClass.getMethod("deposit", UUID.class, String.class, long.class);
            withdraw = wsClass.getMethod("withdraw", UUID.class, String.class, long.class);
            balance = wsClass.getMethod("balance", UUID.class, String.class);
            allBalances = wsClass.getMethod("allBalances", UUID.class);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to bind MPC WalletService via reflection.", e);
        }
    }

    private static long toUnits(double amount) {
        if (amount <= 0) return 0L;
        return Math.round(amount * SCALE);
    }

    private static double fromUnits(long units) {
        return units / (double) SCALE;
    }

    @Override
    public void deposit(UUID playerId, String currency, double amount) {
        try {
            deposit.invoke(walletService, playerId, currency, toUnits(amount));
        } catch (Exception ignored) {
        }
    }

    @Override
    public boolean withdraw(UUID playerId, String currency, double amount) {
        try {
            Object ok = withdraw.invoke(walletService, playerId, currency, toUnits(amount));
            return ok instanceof Boolean b && b;
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public double getBalance(UUID playerId, String currency) {
        try {
            Object v = balance.invoke(walletService, playerId, currency);
            return fromUnits((Long) v);
        } catch (Exception e) {
            return 0.0;
        }
    }

    @SuppressWarnings("unchecked")
    @Override
    public Map<String, Double> getAllBalances(UUID playerId) {
        try {
            Map<String, Long> raw = (Map<String, Long>) allBalances.invoke(walletService, playerId);
            Map<String, Double> out = new HashMap<>();
            for (Map.Entry<String, Long> e : raw.entrySet()) {
                out.put(e.getKey(), fromUnits(e.getValue()));
            }
            return out;
        } catch (Exception e) {
            return Collections.emptyMap();
        }
    }
}
