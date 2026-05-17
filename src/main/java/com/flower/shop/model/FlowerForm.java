package com.flower.shop.model;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public class FlowerForm {

    @NotBlank(message = "花材名称不能为空")
    @Size(max = 50, message = "花材名称不能超过 50 个字")
    private String name;

    @NotBlank(message = "花材分类不能为空")
    @Size(max = 30, message = "花材分类不能超过 30 个字")
    private String category;

    @NotBlank(message = "花材颜色不能为空")
    @Size(max = 30, message = "花材颜色不能超过 30 个字")
    private String color;

    @NotNull(message = "售价不能为空")
    @DecimalMin(value = "0.01", message = "售价必须大于 0")
    private BigDecimal price;

    @NotNull(message = "库存不能为空")
    @Min(value = 0, message = "库存必须大于等于 0")
    private Integer stock;

    @Size(max = 500, message = "商品描述不能超过 500 个字")
    private String description;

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

    public Integer getStock() {
        return stock;
    }

    public void setStock(Integer stock) {
        this.stock = stock;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
