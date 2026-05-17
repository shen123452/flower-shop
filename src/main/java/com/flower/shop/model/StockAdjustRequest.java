package com.flower.shop.model;

import jakarta.validation.constraints.NotNull;

public class StockAdjustRequest {

    @NotNull(message = "库存调整值不能为空")
    private Integer delta;

    public Integer getDelta() {
        return delta;
    }

    public void setDelta(Integer delta) {
        this.delta = delta;
    }
}
