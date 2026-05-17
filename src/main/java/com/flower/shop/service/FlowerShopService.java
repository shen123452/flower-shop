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
        List<SaleOrder> recentOrders = orderMapper.findRecent(5);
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
        List<Flower> featuredFlowers = flowerMapper.findHotFlowers(6);
        List<Flower> newestFlowers = flowerMapper.findNewestFlowers(6);
        List<String> categories = flowerMapper.findCategories();

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("summary", buildSummary(flowerMapper.findAll(null), orderMapper.findAll()));
        payload.put("featuredFlowers", featuredFlowers);
        payload.put("newArrivalFlowers", newestFlowers);
        payload.put("categories", categories);
        payload.put("categoryPreview", flowerMapper.findCategoriesPreview(4));
        payload.put("hero", buildClientHero(featuredFlowers));
        payload.put("sceneRecommendations", buildSceneRecommendations(categories));
        payload.put("flowerMeanings", buildFlowerMeanings(featuredFlowers, newestFlowers));
        payload.put("serviceHighlights", buildServiceHighlights());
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
        Flower flower = new Flower();
        fillFlowerFromForm(flower, form);
        flower.setSoldCount(0);
        flower.setCreatedAt(LocalDateTime.now());
        flowerMapper.insert(flower);
        return flower;
    }

    @Transactional
    public Flower updateFlower(Long flowerId, FlowerForm form) {
        Flower flower = requireFlower(flowerId);
        fillFlowerFromForm(flower, form);
        flowerMapper.update(flower);
        return requireFlower(flowerId);
    }

    @Transactional
    public void deleteFlower(Long flowerId) {
        requireFlower(flowerId);
        if (orderItemMapper.countByFlowerId(flowerId) > 0) {
            throw new IllegalArgumentException("该商品已有订单记录，不能直接删除");
        }
        flowerMapper.deleteById(flowerId);
    }

    @Transactional
    public void adjustStock(Long flowerId, int delta) {
        if (delta == 0) {
            throw new IllegalArgumentException("请输入非 0 的库存调整值");
        }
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
            throw new IllegalArgumentException("请至少选择一种花材并填写数量");
        }

        Map<Long, Flower> flowerMap = flowerMapper.findByIds(new ArrayList<>(requestedItems.keySet())).stream()
                .collect(Collectors.toMap(Flower::getId, flower -> flower, (left, right) -> left, LinkedHashMap::new));

        List<OrderItem> orderItems = new ArrayList<>();
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (Map.Entry<Long, Integer> entry : requestedItems.entrySet()) {
            Flower flower = flowerMap.get(entry.getKey());
            if (flower == null) {
                throw new IllegalArgumentException("花材不存在，ID=" + entry.getKey());
            }

            int quantity = entry.getValue();
            BigDecimal subtotal = flower.getPrice()
                    .multiply(BigDecimal.valueOf(quantity))
                    .setScale(2, RoundingMode.HALF_UP);
            OrderItem item = new OrderItem(flower.getId(), flower.getName(), quantity, flower.getPrice(), subtotal);
            orderItems.add(item);
            totalAmount = totalAmount.add(subtotal);
        }

        for (OrderItem item : orderItems) {
            int affectedRows = flowerMapper.decreaseStock(item.getFlowerId(), item.getQuantity());
            if (affectedRows == 0) {
                Flower latest = requireFlower(item.getFlowerId());
                throw new IllegalArgumentException(latest.getName() + " 库存不足，当前剩余 " + latest.getStock());
            }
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
    public void cancelClientOrder(Long orderId, Long customerUserId) {
        SaleOrder order = getOrderDetail(orderId);
        if (!customerUserId.equals(order.getCustomerUserId())) {
            throw new UnauthorizedException("不能取消其他用户的订单");
        }
        if (order.getStatus() != OrderStatus.PREPARING) {
            throw new IllegalArgumentException("只有备货中的订单才能取消");
        }
        updateOrderStatus(orderId, OrderStatus.CANCELLED);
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
        if (!isAllowedTransition(currentStatus, newStatus)) {
            throw new IllegalArgumentException("当前订单状态不支持该操作");
        }

        if (newStatus == OrderStatus.CANCELLED) {
            for (OrderItem item : order.getItems()) {
                flowerMapper.restoreStock(item.getFlowerId(), item.getQuantity());
            }
        }

        orderMapper.updateStatus(orderId, newStatus);
    }

    private void fillFlowerFromForm(Flower flower, FlowerForm form) {
        flower.setName(requireText(form.getName(), "花材名称不能为空"));
        flower.setCategory(requireText(form.getCategory(), "花材分类不能为空"));
        flower.setColor(requireText(form.getColor(), "花材颜色不能为空"));
        flower.setPrice(requirePrice(form.getPrice()));
        flower.setStock(requireStock(form.getStock()));
        flower.setDescription(trim(form.getDescription()));
    }

    private boolean isAllowedTransition(OrderStatus currentStatus, OrderStatus newStatus) {
        if (currentStatus == newStatus) {
            return true;
        }
        return switch (currentStatus) {
            case PREPARING -> newStatus == OrderStatus.DELIVERING || newStatus == OrderStatus.CANCELLED;
            case DELIVERING -> newStatus == OrderStatus.COMPLETED;
            case COMPLETED, CANCELLED -> false;
        };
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

    private Map<String, Object> buildClientHero(List<Flower> featuredFlowers) {
        String hotFlowerName = featuredFlowers.stream()
                .findFirst()
                .map(Flower::getName)
                .orElse("精选花礼");

        Map<String, Object> hero = new LinkedHashMap<>();
        hero.put("badge", "今日推荐");
        hero.put("title", "节日花礼，让心意先抵达");
        hero.put("subtitle", "围绕生日、纪念日、告白与日常惊喜，为你准备更有仪式感的花艺选择。本周值得关注的是 " + hotFlowerName + "。");
        hero.put("primaryActionText", "去选花");
        hero.put("secondaryActionText", "查看花语");
        return hero;
    }

    private List<Map<String, Object>> buildSceneRecommendations(List<String> categories) {
        List<Map<String, Object>> scenes = new ArrayList<>();
        scenes.add(scene("birthday", "生日送花", "用颜色更明亮的花束传递祝福和惊喜。", findMatchingCategory(categories, "玫瑰", "向日葵", "康乃馨"), "", "#f59aaf"));
        scenes.add(scene("anniversary", "纪念日告白", "适合表达爱意和纪念情绪，氛围更浓。", findMatchingCategory(categories, "玫瑰", "郁金香"), "", "#e7798f"));
        scenes.add(scene("opening", "开业祝福", "挑选更有气场和祝福寓意的花材组合。", findMatchingCategory(categories, "百合", "向日葵", "绣球"), "", "#f2a26f"));
        scenes.add(scene("daily", "日常治愈", "给生活留一点柔软和轻松，适合日常点缀。", findMatchingCategory(categories, "洋桔梗", "郁金香", "满天星"), "", "#9160b8"));
        return scenes;
    }

    private Map<String, Object> scene(String key, String title, String description, String category, String keyword, String accent) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("key", key);
        item.put("title", title);
        item.put("description", description);
        item.put("category", category);
        item.put("keyword", keyword);
        item.put("accent", accent);
        return item;
    }

    private List<Map<String, Object>> buildFlowerMeanings(List<Flower> featuredFlowers, List<Flower> newestFlowers) {
        List<Map<String, Object>> meanings = new ArrayList<>();
        meanings.add(flowerMeaning(findFirstFlowerName(featuredFlowers, newestFlowers, "玫瑰"), "热烈、坚定，适合重要表达。", "告白和纪念日"));
        meanings.add(flowerMeaning(findFirstFlowerName(featuredFlowers, newestFlowers, "郁金香"), "温柔、浪漫，适合送给在意的人。", "生日与约会"));
        meanings.add(flowerMeaning(findFirstFlowerName(featuredFlowers, newestFlowers, "百合"), "真诚、祝福，适合表达体面和心意。", "祝贺与探望"));
        meanings.add(flowerMeaning(findFirstFlowerName(featuredFlowers, newestFlowers, "向日葵"), "阳光、鼓励，带来积极情绪。", "朋友与成长时刻"));
        return meanings;
    }

    private Map<String, Object> flowerMeaning(String flowerName, String meaning, String occasion) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("flowerName", flowerName);
        item.put("meaning", meaning);
        item.put("occasion", occasion);
        return item;
    }

    private List<Map<String, Object>> buildServiceHighlights() {
        List<Map<String, Object>> highlights = new ArrayList<>();
        highlights.add(serviceHighlight("同城配送", "适合节日、约会和临时惊喜场景，尽量让花束更快抵达。"));
        highlights.add(serviceHighlight("贺卡备注", "下单时可填写心意文案，让送花表达更完整。"));
        highlights.add(serviceHighlight("当季推荐", "结合热销花材和上新花材，帮你更快选到不出错的花礼。"));
        return highlights;
    }

    private Map<String, Object> serviceHighlight(String title, String description) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("title", title);
        item.put("description", description);
        return item;
    }

    private String findMatchingCategory(List<String> categories, String... keywords) {
        for (String keyword : keywords) {
            for (String category : categories) {
                if (category != null && category.contains(keyword)) {
                    return category;
                }
            }
        }
        return categories.isEmpty() ? "" : categories.get(0);
    }

    private String findFirstFlowerName(List<Flower> featuredFlowers, List<Flower> newestFlowers, String fallback) {
        return featuredFlowers.stream()
                .map(Flower::getName)
                .findFirst()
                .or(() -> newestFlowers.stream().map(Flower::getName).findFirst())
                .orElse(fallback);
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
            throw new IllegalArgumentException("花材不存在，ID=" + id);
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
