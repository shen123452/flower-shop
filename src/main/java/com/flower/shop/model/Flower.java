package com.flower.shop.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Flower {

    private Long id;
    private String name;
    private String category;
    private String color;
    private BigDecimal price;
    private int stock;
    private int soldCount;
    private String description;
    private LocalDateTime createdAt;

    public Flower() {
    }

    public Flower(Long id, String name, String category, String color, BigDecimal price, int stock,
                  int soldCount, String description, LocalDateTime createdAt) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.color = color;
        this.price = price;
        this.stock = stock;
        this.soldCount = soldCount;
        this.description = description;
        this.createdAt = createdAt;
    }

    public boolean isLowStock() {
        return stock <= 10;
    }

    public BigDecimal getInventoryValue() {
        if (price == null) {
            return BigDecimal.ZERO;
        }
        return price.multiply(BigDecimal.valueOf(stock));
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        this.color = color;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public int getStock() {
        return stock;
    }

    public void setStock(int stock) {
        this.stock = stock;
    }

    public int getSoldCount() {
        return soldCount;
    }

    public void setSoldCount(int soldCount) {
        this.soldCount = soldCount;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
