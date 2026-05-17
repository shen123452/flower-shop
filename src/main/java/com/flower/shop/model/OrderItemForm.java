package com.flower.shop.model;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class OrderItemForm {

    @NotNull(message = "花材 ID 不能为空")
    private Long flowerId;

    @NotNull(message = "购买数量不能为空")
    @Min(value = 1, message = "购买数量必须大于等于 1")
    private Integer quantity;

    public Long getFlowerId() {
        return flowerId;
    }

    public void setFlowerId(Long flowerId) {
        this.flowerId = flowerId;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }
}
