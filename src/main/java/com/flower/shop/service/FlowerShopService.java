package com.flower.shop.service;

import com.flower.shop.exception.UnauthorizedException;
import com.flower.shop.mapper.FlowerMapper;
import com.flower.shop.mapper.OrderItemMapper;
import com.flower.shop.mapper.OrderMapper;
import com.flower.shop.model.DashboardSummary;
import com.flower.shop.model.Flower;
import com.flower.shop.model.FlowerForm;
import com.flower.shop.model.OrderForm;
import com.flower.shop.model.OrderItem;
import com.flower.shop.model.OrderItemForm;
import com.flower.shop.model.OrderStatus;
import com.flower.shop.model.SaleOrder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class FlowerShopService {

    private final FlowerMapper flowerMapper;
    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;

    public FlowerShopService(FlowerMapper flowerMapper, OrderMapper orderMapper, OrderItemMapper orderItemMapper) {
        this.flowerMapper = flowerMapper;
        this.orderMapper = orderMapper;
        this.orderItemMapper = orderItemMapper;
    }

    public List<Flower> listAdminFlowers(String keyword) {
        return flowerMapper.findAll(trim(keyword));
    }

    public List<SaleOrder> listAdminOrders() {
        List<SaleOrder> orders = orderMapper.findAll();
        attachItems(orders);
        return orders;
    }

    public Map<String, Object> getAdminDashboard() {
        List<Flower> flowers = flowerMapper.findAll(null);
        List<SaleOrder> allOrders = orderMapper.findAll();
        List<SaleOrder> recentOrders = orderMapper.findRecent(6);
        attachItems(recentOrders);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("summary", buildSummary(flowers, allOrders));
        payload.put("lowStockFlowers", flowers.stream()
                .filter(Flower::isLowStock)
                .sorted(Comparator.comparingInt(Flower::getStock).thenComparing(Flower::getId))
                .toList());
        payload.put("hotFlowers", flowerMapper.findHotFlowers(4));
        payload.put("recentOrders", recentOrders);
        return payload;
    }

    public Map<String, Object> getClientHomeData() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("summary", buildSummary(flowerMapper.findAll(null), orderMapper.findAll()));
        payload.put("featuredFlowers", flowerMapper.findHotFlowers(6));
        payload.put("newArrivalFlowers", flowerMapper.findNewestFlowers(6));
        payload.put("categories", flowerMapper.findCategories());
        payload.put("categoryPreview", flowerMapper.findCategoriesPreview(4));
        return payload;
    }

    public Map<String, Object> getClientCatalog(String keyword, String category) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("flowers", flowerMapper.findClientCatalog(trim(keyword), trim(category)));
        payload.put("categories", flowerMapper.findCategories());
        payload.put("selectedCategory", trim(category));
        return payload;
    }

    @Transactional
    public Flower addFlower(FlowerForm form) {
        String name = requireText(form.getName(), "花卉名称不能为空");
        String category = requireText(form.getCategory(), "花卉分类不能为空");
        String color = requireText(form.getColor(), "花卉颜色不能为空");
        BigDecimal price = requirePrice(form.getPrice());
        int stock = requireStock(form.getStock());

        Flower flower = new Flower();
        flower.setName(name);
        flower.setCategory(category);
        flower.setColor(color);
        flower.setPrice(price);
        flower.setStock(stock);
        flower.setSoldCount(0);
        flower.setDescription(trim(form.getDescription()));
        flower.setCreatedAt(LocalDateTime.now());
        flowerMapper.insert(flower);
        return flower;
    }

    @Transactional
    public void adjustStock(Long flowerId, int delta) {
        Flower flower = requireFlower(flowerId);
        int updatedStock = flower.getStock() + delta;
        if (updatedStock < 0) {
            throw new IllegalArgumentException("库存不足，不能调整为负数");
        }
        flowerMapper.updateInventory(flowerId, updatedStock, flower.getSoldCount());
    }

    @Transactional
    public Long createClientOrder(OrderForm form, Long customerUserId, String defaultCustomerName, String defaultPhone) {
        String customerName = trim(form.getCustomerName());
        if (customerName.isBlank()) {
            customerName = requireText(defaultCustomerName, "当前账号缺少昵称，请先完善账号信息");
        }
        String deliveryAddress = requireText(form.getDeliveryAddress(), "配送地址不能为空");
        String phone = trim(form.getPhone());
        if (phone.isBlank()) {
            phone = trim(defaultPhone);
        }
        LocalDateTime deliveryTime = form.getDeliveryTime() == null ? LocalDateTime.now().plusHours(2) : form.getDeliveryTime();

        Map<Long, Integer> requestedItems = collectRequestedItems(form.getItems());
        if (requestedItems.isEmpty()) {
            throw new IllegalArgumentException("请至少选择一种花卉并填写数量");
        }

        Map<Long, Flower> flowerMap = flowerMapper.findByIds(new ArrayList<>(requestedItems.keySet())).stream()
                .collect(Collectors.toMap(Flower::getId, flower -> flower, (left, right) -> left, LinkedHashMap::new));

        List<OrderItem> orderItems = new ArrayList<>();
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (Map.Entry<Long, Integer> entry : requestedItems.entrySet()) {
            Flower flower = flowerMap.get(entry.getKey());
            if (flower == null) {
                throw new IllegalArgumentException("花卉不存在，ID=" + entry.getKey());
            }
            int quantity = entry.getValue();
            if (flower.getStock() < quantity) {
                throw new IllegalArgumentException(flower.getName() + " 库存不足，当前剩余 " + flower.getStock());
            }

            BigDecimal subtotal = flower.getPrice()
                    .multiply(BigDecimal.valueOf(quantity))
                    .setScale(2, RoundingMode.HALF_UP);
            OrderItem item = new OrderItem(flower.getId(), flower.getName(), quantity, flower.getPrice(), subtotal);
            orderItems.add(item);
            totalAmount = totalAmount.add(subtotal);
        }

        SaleOrder order = new SaleOrder();
        order.setCustomerUserId(customerUserId);
        order.setCustomerName(customerName);
        order.setPhone(phone);
        order.setDeliveryAddress(deliveryAddress);
        order.setDeliveryTime(deliveryTime);
        order.setNote(trim(form.getNote()));
        order.setStatus(OrderStatus.PREPARING);
        order.setTotalAmount(totalAmount.setScale(2, RoundingMode.HALF_UP));
        order.setCreatedAt(LocalDateTime.now());
        orderMapper.insert(order);

        for (OrderItem item : orderItems) {
            item.setOrderId(order.getId());
            Flower flower = flowerMap.get(item.getFlowerId());
            flowerMapper.updateInventory(
                    flower.getId(),
                    flower.getStock() - item.getQuantity(),
                    flower.getSoldCount() + item.getQuantity()
            );
            flower.setStock(flower.getStock() - item.getQuantity());
            flower.setSoldCount(flower.getSoldCount() + item.getQuantity());
        }
        orderItemMapper.batchInsert(orderItems);
        return order.getId();
    }

    public SaleOrder getOrderDetail(Long orderId) {
        SaleOrder order = requireOrder(orderId);
        attachItems(List.of(order));
        return order;
    }

    public SaleOrder getClientOrderDetail(Long orderId, Long customerUserId) {
        SaleOrder order = getOrderDetail(orderId);
        if (!customerUserId.equals(order.getCustomerUserId())) {
            throw new UnauthorizedException("不能查看其他用户的订单");
        }
        return order;
    }

    public List<SaleOrder> listClientOrders(Long customerUserId) {
        List<SaleOrder> orders = orderMapper.findByCustomerUserId(customerUserId);
        attachItems(orders);
        return orders;
    }

    @Transactional
    public void updateOrderStatus(Long orderId, OrderStatus newStatus) {
        if (newStatus == null) {
            throw new IllegalArgumentException("订单状态不能为空");
        }

        SaleOrder order = getOrderDetail(orderId);
        OrderStatus currentStatus = order.getStatus();
        if (currentStatus == newStatus) {
            return;
        }
        if (currentStatus == OrderStatus.CANCELLED) {
            throw new IllegalArgumentException("已取消订单不能再次修改状态");
        }
        if (currentStatus == OrderStatus.COMPLETED && newStatus != OrderStatus.COMPLETED) {
            throw new IllegalArgumentException("已完成订单不能回退状态");
        }

        if (newStatus == OrderStatus.CANCELLED) {
            for (OrderItem item : order.getItems()) {
                Flower flower = requireFlower(item.getFlowerId());
                flowerMapper.updateInventory(
                        flower.getId(),
                        flower.getStock() + item.getQuantity(),
                        Math.max(0, flower.getSoldCount() - item.getQuantity())
                );
            }
        }

        orderMapper.updateStatus(orderId, newStatus);
    }

    private DashboardSummary buildSummary(List<Flower> flowers, List<SaleOrder> orders) {
        int flowerCount = flowers.size();
        int totalStock = flowers.stream().mapToInt(Flower::getStock).sum();
        int lowStockCount = (int) flowers.stream().filter(Flower::isLowStock).count();
        int activeOrderCount = (int) orders.stream()
                .filter(order -> order.getStatus() != OrderStatus.COMPLETED && order.getStatus() != OrderStatus.CANCELLED)
                .count();

        LocalDate today = LocalDate.now();
        int todayOrderCount = (int) orders.stream()
                .filter(order -> order.getCreatedAt() != null && order.getCreatedAt().toLocalDate().equals(today))
                .count();

        BigDecimal totalRevenue = orders.stream()
                .filter(order -> order.getStatus() != OrderStatus.CANCELLED)
                .map(SaleOrder::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal todayRevenue = orders.stream()
                .filter(order -> order.getStatus() != OrderStatus.CANCELLED)
                .filter(order -> order.getCreatedAt() != null && order.getCreatedAt().toLocalDate().equals(today))
                .map(SaleOrder::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        String bestSellerName = flowers.stream()
                .max(Comparator.comparingInt(Flower::getSoldCount))
                .filter(flower -> flower.getSoldCount() > 0)
                .map(Flower::getName)
                .orElse("暂无");

        return new DashboardSummary(
                flowerCount,
                totalStock,
                lowStockCount,
                activeOrderCount,
                todayOrderCount,
                totalRevenue,
                todayRevenue,
                bestSellerName
        );
    }

    private void attachItems(List<SaleOrder> orders) {
        if (orders.isEmpty()) {
            return;
        }
        List<Long> orderIds = orders.stream().map(SaleOrder::getId).toList();
        Map<Long, List<OrderItem>> itemsByOrder = orderItemMapper.findByOrderIds(orderIds).stream()
                .collect(Collectors.groupingBy(OrderItem::getOrderId, LinkedHashMap::new, Collectors.toList()));
        for (SaleOrder order : orders) {
            order.setItems(new ArrayList<>(itemsByOrder.getOrDefault(order.getId(), List.of())));
        }
    }

    private Map<Long, Integer> collectRequestedItems(List<OrderItemForm> itemForms) {
        Map<Long, Integer> requestedItems = new LinkedHashMap<>();
        List<OrderItemForm> safeItems = itemForms == null ? List.of() : itemForms;
        for (OrderItemForm itemForm : safeItems) {
            if (itemForm == null || itemForm.getFlowerId() == null || itemForm.getQuantity() == null || itemForm.getQuantity() <= 0) {
                continue;
            }
            requestedItems.merge(itemForm.getFlowerId(), itemForm.getQuantity(), Integer::sum);
        }
        return requestedItems;
    }

    private Flower requireFlower(Long id) {
        Flower flower = flowerMapper.findById(id);
        if (flower == null) {
            throw new IllegalArgumentException("花卉不存在，ID=" + id);
        }
        return flower;
    }

    private SaleOrder requireOrder(Long id) {
        SaleOrder order = orderMapper.findById(id);
        if (order == null) {
            throw new IllegalArgumentException("订单不存在，ID=" + id);
        }
        return order;
    }

    private String requireText(String value, String message) {
        String trimmed = trim(value);
        if (trimmed.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return trimmed;
    }

    private BigDecimal requirePrice(BigDecimal price) {
        if (price == null || price.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("售价必须大于 0");
        }
        return price.setScale(2, RoundingMode.HALF_UP);
    }

    private int requireStock(Integer stock) {
        if (stock == null || stock < 0) {
            throw new IllegalArgumentException("库存必须大于等于 0");
        }
        return stock;
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
