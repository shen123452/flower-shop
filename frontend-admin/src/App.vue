<script setup>
import { computed, onMounted, reactive, ref } from "vue";
import { request } from "./api/http";

const orderStatuses = [
  { value: "PREPARING", label: "待配送" },
  { value: "DELIVERING", label: "配送中" },
  { value: "COMPLETED", label: "已完成" },
  { value: "CANCELLED", label: "已取消" }
];

const navItems = [
  { key: "overview", label: "数据仪表盘", desc: "经营概览与预警", icon: "dashboard" },
  { key: "inventory", label: "商品管理", desc: "花材录入与库存调整", icon: "inventory" },
  { key: "orders", label: "订单管理", desc: "订单状态与处理进度", icon: "orders" }
];

function createSummary() {
  return {
    flowerCount: 0,
    totalStock: 0,
    activeOrderCount: 0,
    lowStockCount: 0,
    totalRevenue: 0,
    todayRevenue: 0,
    todayOrderCount: 0,
    bestSellerName: "暂无"
  };
}

function createFlowerForm() {
  return { name: "", category: "", color: "", price: "", stock: "", description: "" };
}

const auth = reactive({ ready: false, authenticated: false, submitting: false, user: null });
const loginForm = reactive({ username: "admin", password: "" });
const dashboard = reactive({
  summary: createSummary(),
  hotFlowers: [],
  lowStockFlowers: [],
  recentOrders: []
});
const flowers = ref([]);
const orders = ref([]);
const flowerKeyword = ref("");
const loading = ref(false);
const activeView = ref("overview");
const stockDeltaMap = reactive({});
const flowerForm = reactive(createFlowerForm());
const editingFlowerId = ref(null);
const toasts = ref([]);
const confirmDialog = reactive({ visible: false, title: "", message: "", variant: "warning", confirmText: "确认", onConfirm: null });
const orderStatusFilter = ref("");
let toastId = 0;

const summaryCards = computed(() => [
  { label: "今日订单", value: dashboard.summary.todayOrderCount, tone: "amber" },
  { label: "待处理订单", value: dashboard.summary.activeOrderCount, tone: "blue" },
  { label: "当前库存", value: dashboard.summary.totalStock, tone: "green" },
  { label: "库存预警", value: dashboard.summary.lowStockCount, tone: "red" },
  { label: "累计营业额", value: formatMoney(dashboard.summary.totalRevenue), tone: "green" },
  { label: "今日营业额", value: formatMoney(dashboard.summary.todayRevenue), tone: "pink" }
]);

const activeViewMeta = computed(() => navItems.find((item) => item.key === activeView.value) || navItems[0]);
const recentOrders = computed(() => dashboard.recentOrders?.length ? dashboard.recentOrders : orders.value.slice(0, 5));
const quickInventory = computed(() => flowers.value.slice(0, 8));
const filteredOrders = computed(() => {
  if (!orderStatusFilter.value) return orders.value;
  return orders.value.filter((order) => order.status === orderStatusFilter.value);
});
const orderStatusCounts = computed(() => {
  const counts = { "": orders.value.length };
  for (const status of orderStatuses) counts[status.value] = 0;
  for (const order of orders.value) {
    if (counts[order.status] !== undefined) counts[order.status] += 1;
  }
  return counts;
});
const isEditingFlower = computed(() => editingFlowerId.value !== null);
const flowerFormTitle = computed(() => (isEditingFlower.value ? "编辑花材" : "新增花材"));
const flowerFormLabel = computed(() => (isEditingFlower.value ? "商品编辑" : "商品录入"));
const flowerSubmitText = computed(() => (isEditingFlower.value ? "保存修改" : "保存商品"));

onMounted(() => bootstrapAuth());

async function bootstrapAuth() {
  try {
    const data = await request("/api/admin/auth/session");
    auth.authenticated = Boolean(data?.authenticated);
    auth.user = data?.user || null;
    if (auth.authenticated) await refreshAll();
  } catch (error) {
    showMessage(error.message, "error");
  } finally {
    auth.ready = true;
  }
}

async function handleLogin() {
  auth.submitting = true;
  try {
    const data = await request("/api/admin/auth/login", {
      method: "POST",
      body: { username: loginForm.username.trim(), password: loginForm.password }
    });
    auth.authenticated = Boolean(data?.authenticated);
    auth.user = data?.user || null;
    loginForm.password = "";
    activeView.value = "overview";
    showMessage(`欢迎回来，${auth.user?.displayName || auth.user?.username || "管理员"}`);
    await refreshAll();
  } catch (error) {
    showMessage(error.message, "error");
  } finally {
    auth.submitting = false;
    auth.ready = true;
  }
}

async function handleLogout() {
  try {
    await request("/api/admin/auth/logout", { method: "POST" });
  } catch (error) {
    if (!handleUnauthorized(error)) showMessage(error.message, "error");
  }
  resetAuthState();
  showMessage("已退出登录");
}

async function refreshAll() {
  loading.value = true;
  try {
    await Promise.all([loadDashboard(), loadFlowers(), loadOrders()]);
  } catch (error) {
    if (!handleUnauthorized(error)) showMessage(error.message, "error");
  } finally {
    loading.value = false;
  }
}

async function loadDashboard() {
  const data = await request("/api/admin/dashboard");
  dashboard.summary = data.summary || createSummary();
  dashboard.hotFlowers = data.hotFlowers || [];
  dashboard.lowStockFlowers = data.lowStockFlowers || [];
  dashboard.recentOrders = data.recentOrders || [];
}

async function loadFlowers() {
  const query = flowerKeyword.value.trim() ? `?keyword=${encodeURIComponent(flowerKeyword.value.trim())}` : "";
  flowers.value = await request(`/api/admin/flowers${query}`);
}

async function loadOrders() {
  orders.value = await request("/api/admin/orders");
}

function buildFlowerPayload() {
  return {
    name: flowerForm.name.trim(),
    category: flowerForm.category.trim(),
    color: flowerForm.color.trim(),
    price: Number(flowerForm.price),
    stock: Number(flowerForm.stock),
    description: flowerForm.description.trim()
  };
}

function resetFlowerForm() {
  editingFlowerId.value = null;
  Object.assign(flowerForm, createFlowerForm());
}

function startEditFlower(flower) {
  editingFlowerId.value = flower.id;
  Object.assign(flowerForm, {
    name: flower.name || "",
    category: flower.category || "",
    color: flower.color || "",
    price: flower.price ?? "",
    stock: flower.stock ?? "",
    description: flower.description || ""
  });
}

async function submitFlower() {
  const payload = buildFlowerPayload();
  try {
    if (isEditingFlower.value) {
      await request(`/api/admin/flowers/${editingFlowerId.value}`, { method: "PUT", body: payload });
      showMessage("商品信息已更新");
    } else {
      await request("/api/admin/flowers", { method: "POST", body: payload });
      showMessage("商品已加入库存台账");
    }
    resetFlowerForm();
    await Promise.all([loadDashboard(), loadFlowers()]);
  } catch (error) {
    if (!handleUnauthorized(error)) showMessage(error.message, "error");
  }
}

function confirmDeleteFlower(flower) {
  showConfirm({
    title: "删除商品",
    message: `确定要删除“${flower.name}”吗？删除后无法恢复。`,
    variant: "danger",
    confirmText: "确认删除",
    onConfirm: () => deleteFlower(flower.id)
  });
}

async function deleteFlower(id) {
  try {
    await request(`/api/admin/flowers/${id}`, { method: "DELETE" });
    if (editingFlowerId.value === id) {
      resetFlowerForm();
    }
    showMessage("商品已删除");
    await Promise.all([loadDashboard(), loadFlowers()]);
  } catch (error) {
    if (!handleUnauthorized(error)) showMessage(error.message, "error");
  }
}

async function submitFlowerSearch() {
  try {
    await loadFlowers();
  } catch (error) {
    if (!handleUnauthorized(error)) showMessage(error.message, "error");
  }
}

async function resetFlowerSearch() {
  flowerKeyword.value = "";
  await submitFlowerSearch();
}

async function adjustStock(id) {
  const delta = Number(stockDeltaMap[id]);
  if (!Number.isInteger(delta) || delta === 0) {
    showMessage("请输入非 0 的整数库存调整值", "error");
    return;
  }
  try {
    await request(`/api/admin/flowers/${id}/stock`, { method: "POST", body: { delta } });
    stockDeltaMap[id] = "";
    showMessage("库存已更新");
    await Promise.all([loadDashboard(), loadFlowers()]);
  } catch (error) {
    if (!handleUnauthorized(error)) showMessage(error.message, "error");
  }
}

function nextStatus(order) {
  if (order.status === "PREPARING") return "DELIVERING";
  if (order.status === "DELIVERING") return "COMPLETED";
  return null;
}

function actionLabel(order) {
  if (order.status === "PREPARING") return "去配送";
  if (order.status === "DELIVERING") return "完成订单";
  return "";
}

function canAdvance(order) {
  return Boolean(nextStatus(order));
}

async function updateOrderStatus(id, status) {
  try {
    await request(`/api/admin/orders/${id}/status`, { method: "POST", body: { status } });
    showMessage("订单状态已同步");
    await Promise.all([loadDashboard(), loadOrders()]);
  } catch (error) {
    if (!handleUnauthorized(error)) showMessage(error.message, "error");
  }
}

function confirmAdvanceOrder(order) {
  const status = nextStatus(order);
  if (!status) return;
  showConfirm({
    title: "修改订单状态",
    message: `确定将订单 #${order.id} 更新为“${statusLabel(status)}”吗？`,
    variant: "warning",
    confirmText: "确认修改",
    onConfirm: () => updateOrderStatus(order.id, status)
  });
}

function handleUnauthorized(error) {
  if (error?.status !== 401) return false;
  resetAuthState();
  showMessage("登录已失效，请重新登录", "error");
  return true;
}

function resetAuthState() {
  auth.authenticated = false;
  auth.user = null;
  loginForm.password = "";
  activeView.value = "overview";
  dashboard.summary = createSummary();
  dashboard.hotFlowers = [];
  dashboard.lowStockFlowers = [];
  dashboard.recentOrders = [];
  flowers.value = [];
  orders.value = [];
  flowerKeyword.value = "";
  resetFlowerForm();
  for (const key of Object.keys(stockDeltaMap)) delete stockDeltaMap[key];
}

function showMessage(text, type = "success") {
  const id = ++toastId;
  toasts.value.push({ id, text, type, leaving: false });
  setTimeout(() => {
    const toast = toasts.value.find((item) => item.id === id);
    if (toast) toast.leaving = true;
    setTimeout(() => {
      toasts.value = toasts.value.filter((item) => item.id !== id);
    }, 300);
  }, 2600);
}

function removeToast(id) {
  const toast = toasts.value.find((item) => item.id === id);
  if (toast) toast.leaving = true;
  setTimeout(() => {
    toasts.value = toasts.value.filter((item) => item.id !== id);
  }, 300);
}

function showConfirm({ title, message, variant = "warning", confirmText = "确认", onConfirm }) {
  Object.assign(confirmDialog, { visible: true, title, message, variant, confirmText, onConfirm });
}

function closeConfirm() {
  confirmDialog.visible = false;
  confirmDialog.onConfirm = null;
}

async function handleConfirm() {
  if (confirmDialog.onConfirm) await confirmDialog.onConfirm();
  closeConfirm();
}

function formatMoney(value) {
  return `¥${Number(value || 0).toFixed(2)}`;
}

function formatDateTime(value) {
  return value ? value.replace("T", " ").slice(0, 16) : "-";
}

function statusLabel(status) {
  return orderStatuses.find((item) => item.value === status)?.label || status;
}

function statusClass(status) {
  if (status === "PREPARING") return "status-chip preparing";
  if (status === "DELIVERING") return "status-chip delivering";
  if (status === "COMPLETED") return "status-chip completed";
  return "status-chip cancelled";
}

function userInitial(user) {
  return (user?.displayName || user?.username || "A").charAt(0);
}
</script>

<template>
  <div class="admin-app">
    <div class="toast-container">
      <div v-for="toast in toasts" :key="toast.id" class="toast" :class="[toast.type, { leaving: toast.leaving }]">
        <svg v-if="toast.type === 'success'" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
          <path d="M22 11.08V12a10 10 0 11-5.93-9.14" />
          <polyline points="22 4 12 14.01 9 11.01" />
        </svg>
        <svg v-else width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
          <circle cx="12" cy="12" r="10" />
          <line x1="12" y1="8" x2="12" y2="12" />
          <line x1="12" y1="16" x2="12.01" y2="16" />
        </svg>
        <span>{{ toast.text }}</span>
        <button class="toast-close" @click="removeToast(toast.id)">
          <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <line x1="18" y1="6" x2="6" y2="18" />
            <line x1="6" y1="6" x2="18" y2="18" />
          </svg>
        </button>
      </div>
    </div>

    <div v-if="confirmDialog.visible" class="modal-overlay" @click.self="closeConfirm">
      <div class="modal-card">
        <div class="modal-header">
          <span class="modal-icon" :class="confirmDialog.variant">
            <svg v-if="confirmDialog.variant === 'danger'" width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
              <path d="M10.29 3.86L1.82 18a2 2 0 001.71 3h16.94a2 2 0 001.71-3L13.71 3.86a2 2 0 00-3.42 0z" />
              <line x1="12" y1="9" x2="12" y2="13" />
              <line x1="12" y1="17" x2="12.01" y2="17" />
            </svg>
            <svg v-else width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
              <circle cx="12" cy="12" r="10" />
              <line x1="12" y1="8" x2="12" y2="12" />
              <line x1="12" y1="16" x2="12.01" y2="16" />
            </svg>
          </span>
          <h3>{{ confirmDialog.title }}</h3>
        </div>
        <div class="modal-body">{{ confirmDialog.message }}</div>
        <div class="modal-footer">
          <button class="btn btn-ghost" type="button" @click="closeConfirm">取消</button>
          <button class="btn" :class="confirmDialog.variant === 'danger' ? 'btn-danger' : 'btn-primary'" type="button" @click="handleConfirm">
            {{ confirmDialog.confirmText }}
          </button>
        </div>
      </div>
    </div>

    <template v-if="!auth.ready">
      <main class="auth-shell">
        <section class="login-layout loading-layout">
          <div class="login-panel">
            <div class="login-logo">
              <span class="logo-icon">✿</span>
              <div class="logo-text">
                <strong>花店管理端</strong>
                <span>加载中...</span>
              </div>
            </div>
          </div>
        </section>
      </main>
    </template>

    <template v-else-if="!auth.authenticated">
      <main class="auth-shell">
        <section class="login-layout">
          <aside class="login-visual">
            <div class="visual-content">
              <h2>花店管理后台</h2>
              <p>管理花材库存、处理订单、查看经营数据，一站式花店运营解决方案。</p>
            </div>
          </aside>
          <section class="login-panel">
            <div class="login-logo">
              <span class="logo-icon">✿</span>
              <div class="logo-text">
                <strong>花店管理端</strong>
                <span>请登录以继续操作</span>
              </div>
            </div>

            <form class="login-form" @submit.prevent="handleLogin">
              <div class="form-group">
                <label>管理员账号</label>
                <input v-model="loginForm.username" class="input-field" type="text" autocomplete="username" placeholder="请输入管理员账号" />
              </div>
              <div class="form-group">
                <label>登录密码</label>
                <input v-model="loginForm.password" class="input-field" type="password" autocomplete="current-password" placeholder="请输入登录密码" />
              </div>
              <button class="btn btn-primary btn-lg" type="submit" :disabled="auth.submitting" style="width: 100%">
                {{ auth.submitting ? "登录中..." : "登录" }}
              </button>
            </form>
          </section>
        </section>
      </main>
    </template>

    <template v-else>
      <div class="workspace-shell">
        <aside class="sidebar">
          <div class="sidebar-brand">
            <div class="brand-label">花店销售系统</div>
            <h2>管理后台</h2>
            <div class="brand-status">{{ loading ? "数据同步中" : "已连接后端接口" }}</div>
          </div>

          <div class="sidebar-user">
            <span class="user-avatar">{{ userInitial(auth.user) }}</span>
            <div class="user-info">
              <strong>{{ auth.user?.displayName || auth.user?.username }}</strong>
              <small>{{ auth.user?.username }}</small>
            </div>
          </div>

          <nav class="sidebar-nav">
            <button v-for="item in navItems" :key="item.key" type="button" class="nav-item" :class="{ active: activeView === item.key }" @click="activeView = item.key">
              <span class="nav-icon">
                <svg v-if="item.icon === 'dashboard'" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                  <rect x="3" y="3" width="7" height="7" rx="1" />
                  <rect x="14" y="3" width="7" height="7" rx="1" />
                  <rect x="3" y="14" width="7" height="7" rx="1" />
                  <rect x="14" y="14" width="7" height="7" rx="1" />
                </svg>
                <svg v-else-if="item.icon === 'inventory'" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                  <path d="M20 7l-8-4-8 4m16 0l-8 4m8-4v10l-8 4m0-10L4 7m8 4v10M4 7v10l8 4" />
                </svg>
                <svg v-else width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                  <path d="M9 5H7a2 2 0 00-2 2v12a2 2 0 002 2h10a2 2 0 002-2V7a2 2 0 00-2-2h-2" />
                  <path d="M9 5a2 2 0 002 2h2a2 2 0 002-2" />
                  <path d="M9 5a2 2 0 012-2h2a2 2 0 012 2" />
                </svg>
              </span>
              <span class="nav-label">
                <strong>{{ item.label }}</strong>
                <small>{{ item.desc }}</small>
              </span>
            </button>
          </nav>

          <div class="sidebar-footer">
            <a class="btn" href="/client/">
              <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M18 13v6a2 2 0 01-2 2H5a2 2 0 01-2-2V8a2 2 0 012-2h6" />
                <polyline points="15 3 21 3 21 9" />
                <line x1="10" y1="14" x2="21" y2="3" />
              </svg>
              查看客户端
            </a>
            <button class="btn" type="button" @click="refreshAll">
              <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <polyline points="23 4 23 10 17 10" />
                <path d="M20.49 15a9 9 0 11-2.12-9.36L23 10" />
              </svg>
              刷新数据
            </button>
            <button class="btn btn-logout" type="button" @click="handleLogout">
              <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M9 21H5a2 2 0 01-2-2V5a2 2 0 012-2h4" />
                <polyline points="16 17 21 12 16 7" />
                <line x1="21" y1="12" x2="9" y2="12" />
              </svg>
              退出登录
            </button>
          </div>
        </aside>

        <main class="workspace-main">
          <header class="main-header">
            <div class="header-info">
              <div class="page-label">管理后台</div>
              <h1>{{ activeViewMeta.label }}</h1>
              <p class="page-desc">{{ activeViewMeta.desc }}</p>
            </div>
            <div class="header-actions">
              <span class="status-badge online">
                <span class="status-dot"></span>
                {{ loading ? "同步中" : "已就绪" }}
              </span>
              <span class="status-badge info">销量冠军：{{ dashboard.summary.bestSellerName || "暂无" }}</span>
            </div>
          </header>

          <template v-if="activeView === 'overview'">
            <section class="metric-grid">
              <article v-for="card in summaryCards" :key="card.label" class="metric-card" :class="card.tone">
                <div class="metric-label">{{ card.label }}</div>
                <div class="metric-value">{{ card.value }}</div>
              </article>
            </section>

            <section class="content-grid two-cols">
              <article class="panel">
                <div class="panel-header">
                  <div>
                    <div class="panel-label">热销排行</div>
                    <h3>热销花材</h3>
                  </div>
                </div>
                <div v-if="!dashboard.hotFlowers.length" class="empty-state">暂无热销花材数据。</div>
                <div v-else class="rank-list">
                  <div v-for="(flower, index) in dashboard.hotFlowers" :key="flower.id" class="rank-item">
                    <span class="rank-badge" :class="index < 3 ? 'top' : 'normal'">{{ String(index + 1).padStart(2, "0") }}</span>
                    <div class="rank-info">
                      <strong>{{ flower.name }}</strong>
                      <span>{{ flower.category }} / {{ flower.color }}</span>
                    </div>
                    <div class="rank-stats">
                      <div>销量 <strong>{{ flower.soldCount }}</strong></div>
                      <div>库存 {{ flower.stock }}</div>
                    </div>
                  </div>
                </div>
              </article>

              <article class="panel">
                <div class="panel-header">
                  <div>
                    <div class="panel-label">库存预警</div>
                    <h3>低库存提醒</h3>
                  </div>
                </div>
                <div v-if="!dashboard.lowStockFlowers.length" class="empty-state">当前没有低库存商品。</div>
                <div v-else class="warn-list">
                  <div v-for="flower in dashboard.lowStockFlowers" :key="flower.id" class="warn-item">
                    <div class="warn-info">
                      <strong>{{ flower.name }}</strong>
                      <span>{{ flower.category }} / {{ flower.color }}</span>
                    </div>
                    <div class="warn-meta">
                      <div class="stock-count">库存 {{ flower.stock }}</div>
                      <div class="price">{{ formatMoney(flower.price) }}</div>
                    </div>
                  </div>
                </div>
              </article>
            </section>

            <section class="panel">
              <div class="panel-header">
                <div>
                  <div class="panel-label">实时订单流</div>
                  <h3>最新订单动态</h3>
                </div>
              </div>
              <div v-if="!recentOrders.length" class="empty-state">当前还没有订单数据。</div>
              <div v-else class="table-wrap">
                <table class="data-table">
                  <thead>
                    <tr>
                      <th>订单编号</th>
                      <th>下单时间</th>
                      <th>客户信息</th>
                      <th>订单内容</th>
                      <th>金额</th>
                      <th>状态</th>
                      <th>操作</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr v-for="order in recentOrders" :key="order.id">
                      <td>#{{ order.id }}</td>
                      <td>{{ formatDateTime(order.createdAt) }}</td>
                      <td class="flower-info">
                        <strong>{{ order.customerName }}</strong>
                        <span>{{ order.phone || "未留电话" }}</span>
                      </td>
                      <td class="flower-info">
                        <strong>{{ order.items.map((item) => item.flowerName).join("、") || "暂无明细" }}</strong>
                        <span>{{ order.items.map((item) => `x${item.quantity}`).join(" / ") }}</span>
                      </td>
                      <td>{{ formatMoney(order.totalAmount) }}</td>
                      <td><span :class="statusClass(order.status)">{{ statusLabel(order.status) }}</span></td>
                      <td>
                        <button v-if="canAdvance(order)" class="btn btn-sm btn-secondary" type="button" @click="confirmAdvanceOrder(order)">
                          {{ actionLabel(order) }}
                        </button>
                      </td>
                    </tr>
                  </tbody>
                </table>
              </div>
            </section>
          </template>

          <template v-if="activeView === 'inventory'">
            <section class="content-grid two-cols">
              <article class="panel">
                <div class="panel-header">
                  <div>
                    <div class="panel-label">{{ flowerFormLabel }}</div>
                    <h3>{{ flowerFormTitle }}</h3>
                  </div>
                  <button v-if="isEditingFlower" class="btn btn-ghost btn-sm" type="button" @click="resetFlowerForm">取消编辑</button>
                </div>
                <form class="form-grid" @submit.prevent="submitFlower">
                  <div class="form-group">
                    <label>花材名称</label>
                    <input v-model="flowerForm.name" class="input-field" type="text" placeholder="例如：厄瓜多尔玫瑰" />
                  </div>
                  <div class="form-group">
                    <label>分类</label>
                    <input v-model="flowerForm.category" class="input-field" type="text" placeholder="例如：玫瑰" />
                  </div>
                  <div class="form-group">
                    <label>颜色</label>
                    <input v-model="flowerForm.color" class="input-field" type="text" placeholder="例如：香槟色" />
                  </div>
                  <div class="form-group">
                    <label>售价</label>
                    <input v-model="flowerForm.price" class="input-field" type="number" min="0.01" step="0.01" />
                  </div>
                  <div class="form-group">
                    <label>{{ isEditingFlower ? "当前库存" : "初始库存" }}</label>
                    <input v-model="flowerForm.stock" class="input-field" type="number" min="0" step="1" />
                  </div>
                  <div class="form-group full-span">
                    <label>商品描述</label>
                    <textarea v-model="flowerForm.description" class="input-field" rows="3" placeholder="补充花语、适合场景与搭配建议"></textarea>
                  </div>
                  <div class="form-actions">
                    <button v-if="isEditingFlower" class="btn btn-ghost" type="button" @click="resetFlowerForm">取消</button>
                    <button class="btn btn-primary" type="submit">{{ flowerSubmitText }}</button>
                  </div>
                </form>
              </article>

              <article class="panel">
                <div class="panel-header">
                  <div>
                    <div class="panel-label">库存概览</div>
                    <h3>当前花材</h3>
                  </div>
                  <span class="panel-meta">{{ flowers.length }} 件商品</span>
                </div>
                <div v-if="!quickInventory.length" class="empty-state">当前没有花材数据。</div>
                <div v-else class="quick-grid">
                  <article v-for="flower in quickInventory" :key="flower.id" class="quick-card">
                    <strong>{{ flower.name }}</strong>
                    <p>{{ flower.category }} / {{ flower.color }}</p>
                    <span class="stock-label">库存 {{ flower.stock }}</span>
                  </article>
                </div>
              </article>
            </section>

            <section class="panel">
              <div class="panel-header">
                <div>
                  <div class="panel-label">库存台账</div>
                  <h3>搜索与调整</h3>
                </div>
                <span class="panel-meta">{{ flowers.length }} 件商品</span>
              </div>
              <form class="search-bar" @submit.prevent="submitFlowerSearch">
                <input v-model="flowerKeyword" class="input-field" type="text" placeholder="按名称、分类、颜色搜索" />
                <button class="btn btn-secondary" type="submit">查询</button>
                <button class="btn btn-ghost" type="button" @click="resetFlowerSearch">重置</button>
              </form>
              <div class="table-wrap">
                <table class="data-table">
                  <thead>
                    <tr>
                      <th>ID</th>
                      <th>花材信息</th>
                      <th>售价</th>
                      <th>库存</th>
                      <th>销量</th>
                      <th>库存调整</th>
                      <th>商品操作</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr v-for="flower in flowers" :key="flower.id">
                      <td>#{{ flower.id }}</td>
                      <td class="flower-info">
                        <strong>{{ flower.name }}</strong>
                        <span>{{ flower.category }} / {{ flower.color }}<template v-if="flower.description"> · {{ flower.description }}</template></span>
                      </td>
                      <td>{{ formatMoney(flower.price) }}</td>
                      <td><span class="stock-badge" :class="flower.lowStock ? 'low' : 'ok'">{{ flower.stock }}</span></td>
                      <td>{{ flower.soldCount }}</td>
                      <td>
                        <div class="inline-actions">
                          <input v-model="stockDeltaMap[flower.id]" class="input-field" type="number" step="1" placeholder="如 8 或 -3" />
                          <button class="btn btn-sm btn-secondary" type="button" @click="adjustStock(flower.id)">更新</button>
                        </div>
                      </td>
                      <td>
                        <div class="inline-actions wrap-actions">
                          <button class="btn btn-sm btn-ghost" type="button" @click="startEditFlower(flower)">编辑</button>
                          <button class="btn btn-sm btn-danger" type="button" @click="confirmDeleteFlower(flower)">删除</button>
                        </div>
                      </td>
                    </tr>
                  </tbody>
                </table>
              </div>
            </section>
          </template>

          <template v-if="activeView === 'orders'">
            <section class="panel">
              <div class="panel-header">
                <div>
                  <div class="panel-label">订单管理</div>
                  <h3>订单中心</h3>
                </div>
                <span class="panel-meta">{{ orders.length }} 笔订单</span>
              </div>

              <div class="filter-tabs">
                <button type="button" class="filter-tab" :class="{ active: orderStatusFilter === '' }" @click="orderStatusFilter = ''">
                  全部<span class="tab-count">{{ orderStatusCounts[""] }}</span>
                </button>
                <button v-for="status in orderStatuses" :key="status.value" type="button" class="filter-tab" :class="{ active: orderStatusFilter === status.value }" @click="orderStatusFilter = status.value">
                  {{ status.label }}<span class="tab-count">{{ orderStatusCounts[status.value] }}</span>
                </button>
              </div>

              <div v-if="!filteredOrders.length" class="empty-state">没有符合条件的订单。</div>
              <div v-else class="order-grid">
                <article v-for="order in filteredOrders" :key="order.id" class="order-card">
                  <div class="order-header">
                    <div>
                      <strong>订单 #{{ order.id }}</strong>
                      <p>{{ order.customerName }} · {{ order.phone || "未留电话" }}</p>
                    </div>
                    <span :class="statusClass(order.status)">{{ statusLabel(order.status) }}</span>
                  </div>
                  <div class="order-meta">
                    <span>配送 {{ formatDateTime(order.deliveryTime) }}</span>
                    <span>下单 {{ formatDateTime(order.createdAt) }}</span>
                    <span>金额 {{ formatMoney(order.totalAmount) }}</span>
                  </div>
                  <div class="order-address">地址：{{ order.deliveryAddress }}</div>
                  <div v-if="order.note" class="order-address">备注：{{ order.note }}</div>
                  <div class="order-items">
                    <span v-for="item in order.items" :key="`${order.id}-${item.id || item.flowerId}`" class="item-tag">
                      {{ item.flowerName }} x{{ item.quantity }}
                    </span>
                  </div>
                  <div v-if="canAdvance(order)" class="status-editor">
                    <button class="btn btn-sm btn-secondary" type="button" @click="confirmAdvanceOrder(order)">
                      {{ actionLabel(order) }}
                    </button>
                  </div>
                </article>
              </div>
            </section>
          </template>
        </main>
      </div>
    </template>
  </div>
</template>
