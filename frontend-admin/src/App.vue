<script setup>
import { computed, onMounted, reactive, ref } from "vue";
import { request } from "./api/http";

const orderStatuses = [
  { value: "PREPARING", label: "备货中" },
  { value: "DELIVERING", label: "配送中" },
  { value: "COMPLETED", label: "已完成" },
  { value: "CANCELLED", label: "已取消" }
];

const navItems = [
  { key: "overview", label: "工作台", desc: "经营概览与预警" },
  { key: "inventory", label: "花材库存", desc: "商品录入与库存调整" },
  { key: "orders", label: "订单中心", desc: "订单状态与处理进度" }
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

const auth = reactive({
  ready: false,
  authenticated: false,
  submitting: false,
  user: null
});

const loginForm = reactive({
  username: "admin",
  password: ""
});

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
const orderStatusMap = reactive({});
const flowerForm = reactive({
  name: "",
  category: "",
  color: "",
  price: "",
  stock: "",
  description: ""
});
const message = reactive({
  text: "",
  type: "success"
});

let messageTimer = null;

const summaryCards = computed(() => [
  { label: "今日订单", value: dashboard.summary.todayOrderCount, tone: "amber" },
  { label: "进行中订单", value: dashboard.summary.activeOrderCount, tone: "slate" },
  { label: "当前库存", value: dashboard.summary.totalStock, tone: "leaf" },
  { label: "低库存提醒", value: dashboard.summary.lowStockCount, tone: "danger" },
  { label: "累计营业额", value: formatMoney(dashboard.summary.totalRevenue), tone: "ink" },
  { label: "今日营业额", value: formatMoney(dashboard.summary.todayRevenue), tone: "amber" }
]);

const activeViewMeta = computed(() => {
  return navItems.find((item) => item.key === activeView.value) || navItems[0];
});

const recentOrders = computed(() => {
  return dashboard.recentOrders?.length ? dashboard.recentOrders : orders.value.slice(0, 4);
});

const quickInventory = computed(() => flowers.value.slice(0, 8));

onMounted(() => {
  bootstrapAuth();
});

async function bootstrapAuth() {
  try {
    const data = await request("/api/admin/auth/session");
    auth.authenticated = Boolean(data?.authenticated);
    auth.user = data?.user || null;
    if (auth.authenticated) {
      await refreshAll();
    }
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
      body: {
        username: loginForm.username.trim(),
        password: loginForm.password
      }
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
    if (!handleUnauthorized(error)) {
      showMessage(error.message, "error");
    }
  }
  resetAuthState();
  showMessage("已退出登录");
}

async function refreshAll() {
  loading.value = true;
  try {
    await Promise.all([loadDashboard(), loadFlowers(), loadOrders()]);
  } catch (error) {
    if (!handleUnauthorized(error)) {
      showMessage(error.message, "error");
    }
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
  const query = flowerKeyword.value.trim()
    ? `?keyword=${encodeURIComponent(flowerKeyword.value.trim())}`
    : "";
  flowers.value = await request(`/api/admin/flowers${query}`);
}

async function loadOrders() {
  orders.value = await request("/api/admin/orders");
  for (const order of orders.value) {
    orderStatusMap[order.id] = order.status;
  }
}

async function submitFlower() {
  const payload = {
    name: flowerForm.name.trim(),
    category: flowerForm.category.trim(),
    color: flowerForm.color.trim(),
    price: Number(flowerForm.price),
    stock: Number(flowerForm.stock),
    description: flowerForm.description.trim()
  };

  try {
    await request("/api/admin/flowers", { method: "POST", body: payload });
    Object.assign(flowerForm, {
      name: "",
      category: "",
      color: "",
      price: "",
      stock: "",
      description: ""
    });
    showMessage("商品已加入库存台账");
    await Promise.all([loadDashboard(), loadFlowers()]);
  } catch (error) {
    if (!handleUnauthorized(error)) {
      showMessage(error.message, "error");
    }
  }
}

async function submitFlowerSearch() {
  try {
    await loadFlowers();
  } catch (error) {
    if (!handleUnauthorized(error)) {
      showMessage(error.message, "error");
    }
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
    await request(`/api/admin/flowers/${id}/stock`, {
      method: "POST",
      body: { delta }
    });
    stockDeltaMap[id] = "";
    showMessage("库存已更新");
    await Promise.all([loadDashboard(), loadFlowers()]);
  } catch (error) {
    if (!handleUnauthorized(error)) {
      showMessage(error.message, "error");
    }
  }
}

async function updateOrderStatus(id) {
  const status = orderStatusMap[id];
  try {
    await request(`/api/admin/orders/${id}/status`, {
      method: "POST",
      body: { status }
    });
    showMessage("订单状态已同步");
    await Promise.all([loadDashboard(), loadOrders()]);
  } catch (error) {
    if (!handleUnauthorized(error)) {
      showMessage(error.message, "error");
    }
  }
}

function handleUnauthorized(error) {
  if (error?.status !== 401) {
    return false;
  }
  resetAuthState();
  showMessage("登录已失效，请重新登录", "error");
  return true;
}

function resetAuthState() {
  auth.authenticated = false;
  auth.user = null;
  loginForm.password = "";
  activeView.value = "overview";
  resetDataState();
}

function resetDataState() {
  dashboard.summary = createSummary();
  dashboard.hotFlowers = [];
  dashboard.lowStockFlowers = [];
  dashboard.recentOrders = [];
  flowers.value = [];
  orders.value = [];
  flowerKeyword.value = "";
  for (const key of Object.keys(stockDeltaMap)) {
    delete stockDeltaMap[key];
  }
  for (const key of Object.keys(orderStatusMap)) {
    delete orderStatusMap[key];
  }
}

function showMessage(text, type = "success") {
  message.text = text;
  message.type = type;
  clearTimeout(messageTimer);
  messageTimer = setTimeout(() => {
    message.text = "";
  }, 2600);
}

function formatMoney(value) {
  return `￥${Number(value || 0).toFixed(2)}`;
}

function formatDateTime(value) {
  if (!value) {
    return "-";
  }
  return value.replace("T", " ").slice(0, 16);
}

function statusLabel(status) {
  return orderStatuses.find((item) => item.value === status)?.label || status;
}

function statusClass(status) {
  if (status === "PREPARING") {
    return "status-chip warn";
  }
  if (status === "DELIVERING") {
    return "status-chip info";
  }
  if (status === "COMPLETED") {
    return "status-chip success";
  }
  return "status-chip danger";
}
</script>

<template>
  <div class="admin-app">
    <template v-if="!auth.ready">
      <main class="auth-shell">
        <section class="login-layout loading-layout">
          <div class="login-panel compact-panel">
            <div class="login-logo">
              <span class="logo-mark">花</span>
              <div class="logo-copy">
                <strong>花店管理端</strong>
              </div>
            </div>
          </div>
        </section>
      </main>
    </template>

    <template v-else-if="!auth.authenticated">
      <main class="auth-shell">
        <section class="login-layout">
          <aside class="login-visual admin-visual"></aside>

          <section class="login-panel compact-panel">
            <div class="login-logo">
              <span class="logo-mark">花</span>
              <div class="logo-copy">
                <strong>花店管理端</strong>
              </div>
            </div>

            <div v-if="message.text" class="message-strip" :class="message.type">
              {{ message.text }}
            </div>

            <form class="login-form compact-form" @submit.prevent="handleLogin">
              <input
                v-model="loginForm.username"
                type="text"
                autocomplete="username"
                placeholder="请输入管理员账号"
              />
              <input
                v-model="loginForm.password"
                type="password"
                autocomplete="current-password"
                placeholder="请输入登录密码"
              />
              <button class="primary-button" type="submit" :disabled="auth.submitting">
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
            <p class="eyebrow light">花店售卖系统</p>
            <h2>管理后台</h2>
            <span>{{ loading ? "数据同步中" : "已连接后端接口" }}</span>
          </div>

          <div class="sidebar-user">
            <strong>{{ auth.user?.displayName || auth.user?.username }}</strong>
            <small>{{ auth.user?.username }}</small>
          </div>

          <nav class="sidebar-nav">
            <button
              v-for="item in navItems"
              :key="item.key"
              type="button"
              class="nav-item"
              :class="{ active: activeView === item.key }"
              @click="activeView = item.key"
            >
              <span class="nav-dot"></span>
              <span class="nav-copy">
                <strong>{{ item.label }}</strong>
                <small>{{ item.desc }}</small>
              </span>
            </button>
          </nav>

          <div class="sidebar-actions">
            <a class="ghost-button sidebar-link" href="/client/">查看客户端</a>
            <button class="ghost-button sidebar-link" type="button" @click="refreshAll">刷新数据</button>
            <button class="ghost-button sidebar-link" type="button" @click="handleLogout">退出登录</button>
          </div>
        </aside>

        <main class="workspace-main">
          <header class="main-header">
            <div>
              <p class="eyebrow">竖向导航工作区</p>
              <h1>{{ activeViewMeta.label }}</h1>
              <p class="header-tip">{{ activeViewMeta.desc }}</p>
            </div>

            <div class="header-status">
              <span class="online-pill">{{ loading ? "同步中" : "已就绪" }}</span>
              <span class="date-chip">销量冠军：{{ dashboard.summary.bestSellerName || "暂无" }}</span>
            </div>
          </header>

          <div v-if="message.text" class="message-strip" :class="message.type">
            {{ message.text }}
          </div>

          <template v-if="activeView === 'overview'">
            <section class="metric-grid">
              <article
                v-for="card in summaryCards"
                :key="card.label"
                class="metric-card"
                :class="card.tone"
              >
                <span>{{ card.label }}</span>
                <strong>{{ card.value }}</strong>
              </article>
            </section>

            <section class="content-grid two-columns">
              <article class="panel">
                <div class="panel-head">
                  <div>
                    <p class="eyebrow">热销排行</p>
                    <h3>热销花材</h3>
                  </div>
                </div>

                <div v-if="!dashboard.hotFlowers.length" class="empty-state">暂无热销花材数据。</div>

                <div v-else class="rank-list">
                  <div v-for="(flower, index) in dashboard.hotFlowers" :key="flower.id" class="rank-row">
                    <span class="rank-index">{{ String(index + 1).padStart(2, "0") }}</span>
                    <div class="rank-main">
                      <strong>{{ flower.name }}</strong>
                      <p>{{ flower.category }} / {{ flower.color }}</p>
                    </div>
                    <div class="rank-side">
                      <span>销量 {{ flower.soldCount }}</span>
                      <span>库存 {{ flower.stock }}</span>
                    </div>
                  </div>
                </div>
              </article>

              <article class="panel">
                <div class="panel-head">
                  <div>
                    <p class="eyebrow">库存预警</p>
                    <h3>低库存提醒</h3>
                  </div>
                </div>

                <div v-if="!dashboard.lowStockFlowers.length" class="empty-state">当前没有低库存商品。</div>

                <div v-else class="warn-list">
                  <div v-for="flower in dashboard.lowStockFlowers" :key="flower.id" class="warn-row">
                    <div>
                      <strong>{{ flower.name }}</strong>
                      <p>{{ flower.category }} / {{ flower.color }}</p>
                    </div>
                    <div class="warn-meta">
                      <span>库存 {{ flower.stock }}</span>
                      <span>{{ formatMoney(flower.price) }}</span>
                    </div>
                  </div>
                </div>
              </article>
            </section>

            <section class="panel">
              <div class="panel-head">
                <div>
                  <p class="eyebrow">最新订单</p>
                  <h3>最近订单</h3>
                </div>
              </div>

              <div v-if="!recentOrders.length" class="empty-state">当前还没有订单数据。</div>

              <div v-else class="order-list">
                <article v-for="order in recentOrders" :key="order.id" class="order-card">
                  <div class="order-head">
                    <div>
                      <strong>订单 #{{ order.id }}</strong>
                      <p>{{ order.customerName }} · {{ order.phone || "未留电话" }}</p>
                    </div>
                    <span :class="statusClass(order.status)">{{ statusLabel(order.status) }}</span>
                  </div>
                  <div class="order-meta">
                    <span>配送 {{ formatDateTime(order.deliveryTime) }}</span>
                    <span>金额 {{ formatMoney(order.totalAmount) }}</span>
                  </div>
                </article>
              </div>
            </section>
          </template>

          <template v-else-if="activeView === 'inventory'">
            <section class="content-grid two-columns">
              <article class="panel">
                <div class="panel-head">
                  <div>
                    <p class="eyebrow">商品录入</p>
                    <h3>新增花材</h3>
                  </div>
                </div>

                <form class="form-grid" @submit.prevent="submitFlower">
                  <label>
                    花卉名称
                    <input v-model="flowerForm.name" type="text" placeholder="例如：厄瓜多尔玫瑰" />
                  </label>
                  <label>
                    分类
                    <input v-model="flowerForm.category" type="text" placeholder="例如：玫瑰" />
                  </label>
                  <label>
                    颜色
                    <input v-model="flowerForm.color" type="text" placeholder="例如：香槟色" />
                  </label>
                  <label>
                    售价
                    <input v-model="flowerForm.price" type="number" min="0.01" step="0.01" />
                  </label>
                  <label>
                    初始库存
                    <input v-model="flowerForm.stock" type="number" min="0" step="1" />
                  </label>
                  <label class="full-span">
                    商品描述
                    <textarea
                      v-model="flowerForm.description"
                      rows="4"
                      placeholder="补充花语、适合场景与搭配建议"
                    ></textarea>
                  </label>
                  <button class="primary-button" type="submit">保存商品</button>
                </form>
              </article>

              <article class="panel">
                <div class="panel-head">
                  <div>
                    <p class="eyebrow">库存概览</p>
                    <h3>当前花材</h3>
                  </div>
                  <span>{{ flowers.length }} 件商品</span>
                </div>

                <div v-if="!quickInventory.length" class="empty-state">当前没有花材数据。</div>

                <div v-else class="quick-grid">
                  <article v-for="flower in quickInventory" :key="flower.id" class="quick-card">
                    <strong>{{ flower.name }}</strong>
                    <p>{{ flower.category }} / {{ flower.color }}</p>
                    <span>库存 {{ flower.stock }}</span>
                  </article>
                </div>
              </article>
            </section>

            <section class="panel">
              <div class="panel-head">
                <div>
                  <p class="eyebrow">库存台账</p>
                  <h3>搜索与调整</h3>
                </div>
                <span>{{ flowers.length }} 件商品</span>
              </div>

              <form class="search-bar" @submit.prevent="submitFlowerSearch">
                <input v-model="flowerKeyword" type="text" placeholder="按名称、分类、颜色搜索" />
                <button class="secondary-button" type="submit">查询</button>
                <button class="ghost-button" type="button" @click="resetFlowerSearch">重置</button>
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
                    </tr>
                  </thead>
                  <tbody>
                    <tr v-for="flower in flowers" :key="flower.id">
                      <td>#{{ flower.id }}</td>
                      <td>
                        <strong>{{ flower.name }}</strong>
                        <p class="muted-line">
                          {{ flower.category }} / {{ flower.color }}
                          <span v-if="flower.description">· {{ flower.description }}</span>
                        </p>
                      </td>
                      <td>{{ formatMoney(flower.price) }}</td>
                      <td>
                        <span class="stock-pill" :class="flower.lowStock ? 'danger' : 'success'">
                          {{ flower.stock }}
                        </span>
                      </td>
                      <td>{{ flower.soldCount }}</td>
                      <td>
                        <div class="inline-editor">
                          <input
                            v-model="stockDeltaMap[flower.id]"
                            type="number"
                            step="1"
                            placeholder="如 8 或 -3"
                          />
                          <button class="ghost-button" type="button" @click="adjustStock(flower.id)">
                            更新
                          </button>
                        </div>
                      </td>
                    </tr>
                  </tbody>
                </table>
              </div>
            </section>
          </template>

          <template v-else>
            <section class="panel">
              <div class="panel-head">
                <div>
                  <p class="eyebrow">订单管理</p>
                  <h3>订单中心</h3>
                </div>
                <span>{{ orders.length }} 笔订单</span>
              </div>

              <div v-if="!orders.length" class="empty-state">当前还没有订单数据。</div>

              <div v-else class="order-list">
                <article v-for="order in orders" :key="order.id" class="order-card detail">
                  <div class="order-head">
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

                  <div class="address-block">地址：{{ order.deliveryAddress }}</div>
                  <div v-if="order.note" class="address-block">备注：{{ order.note }}</div>

                  <div class="chip-row">
                    <span v-for="item in order.items" :key="`${order.id}-${item.id || item.flowerId}`">
                      {{ item.flowerName }} × {{ item.quantity }}
                    </span>
                  </div>

                  <div class="status-editor">
                    <select v-model="orderStatusMap[order.id]">
                      <option
                        v-for="status in orderStatuses"
                        :key="status.value"
                        :value="status.value"
                      >
                        {{ status.label }}
                      </option>
                    </select>
                    <button class="secondary-button" type="button" @click="updateOrderStatus(order.id)">
                      同步状态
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
