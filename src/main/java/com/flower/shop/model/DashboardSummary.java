package com.flower.shop.model;

import java.math.BigDecimal;

public class DashboardSummary {

    private final int flowerCount;
    private final int totalStock;
    private final int lowStockCount;
    private final int activeOrderCount;
    private final int todayOrderCount;
    private final BigDecimal totalRevenue;
    private final BigDecimal todayRevenue;
    private final String bestSellerName;

    public DashboardSummary(int flowerCount, int totalStock, int lowStockCount, int activeOrderCount,
                            int todayOrderCount, BigDecimal totalRevenue, BigDecimal todayRevenue,
                            String bestSellerName) {
        this.flowerCount = flowerCount;
        this.totalStock = totalStock;
        this.lowStockCount = lowStockCount;
        this.activeOrderCount = activeOrderCount;
        this.todayOrderCount = todayOrderCount;
        this.totalRevenue = totalRevenue;
        this.todayRevenue = todayRevenue;
        this.bestSellerName = bestSellerName;
    }

    public int getFlowerCount() {
        return flowerCount;
    }

    public int getTotalStock() {
        return totalStock;
    }

    public int getLowStockCount() {
        return lowStockCount;
    }

    public int getActiveOrderCount() {
        return activeOrderCount;
    }

    public int getTodayOrderCount() {
        return todayOrderCount;
    }

    public BigDecimal getTotalRevenue() {
        return totalRevenue;
    }

    public BigDecimal getTodayRevenue() {
        return todayRevenue;
    }

    public String getBestSellerName() {
        return bestSellerName;
    }
}
