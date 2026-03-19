<script setup>
import { computed, onMounted, reactive, ref } from "vue";
import { HttpError, request } from "./api/http";

const navItems = [
  { key: "overview", label: "首页概览", desc: "花店推荐与经营摘要" },
  { key: "catalog", label: "花材目录", desc: "浏览与筛选当前花材" },
  { key: "order", label: "在线下单", desc: "填写收货信息并提交订单" },
  { key: "mine", label: "我的订单", desc: "查看当前账号的订单记录" }
];

function createSummary() {
  return {
    flowerCount: 0,
    totalStock: 0,
    todayOrderCount: 0,
    bestSellerName: "暂无"
  };
}

function createOrderItem() {
  return {
    flowerId: "",
    quantity: 1
  };
}

function createHome() {
  return {
    summary: createSummary(),
    featuredFlowers: [],
    newArrivalFlowers: [],
    categories: [],
    categoryPreview: []
  };
}

const auth = reactive({
  ready: false,
  authenticated: false,
  mode: "login",
  submitting: false,
  user: null
});

const loginForm = reactive({
  username: "",
  password: ""
});

const registerForm = reactive({
  username: "",
  password: "",
  displayName: "",
  phone: ""
});

const home = reactive(createHome());
const flowers = ref([]);
const categories = ref([]);
const myOrders = ref([]);
const selectedCategory = ref("");
const keyword = ref("");
const activeView = ref("overview");
const loading = ref(false);
const loadingOrders = ref(false);
const submittingOrder = ref(false);
const confirmation = ref(null);
const orderForm = reactive({
  customerName: "",
  phone: "",
  deliveryAddress: "",
  deliveryTime: "",
  note: "",
  items: [createOrderItem()]
});
const message = reactive({
  text: "",
  type: "success"
});

let messageTimer = null;

const summaryCards = computed(() => [
  { label: "可售花材", value: home.summary.flowerCount, tone: "amber" },
  { label: "当前库存", value: home.summary.totalStock, tone: "leaf" },
  { label: "今日订单", value: home.summary.todayOrderCount, tone: "ink" },
  { label: "我的订单", value: myOrders.value.length, tone: "rose" }
]);

const accountLabel = computed(() => auth.user?.displayName || auth.user?.username || "花店会员");

const activeViewMeta = computed(() => {
  return navItems.find((item) => item.key === activeView.value) || navItems[0];
});

const featuredFlowers = computed(() => home.featuredFlowers.slice(0, 4));
const newArrivalFlowers = computed(() => home.newArrivalFlowers.slice(0, 6));

onMounted(() => {
  setDefaultDeliveryTime();
  bootstrapAuth();
});

async function bootstrapAuth() {
  try {
    const data = await request("/api/client/auth/session");
    auth.authenticated = Boolean(data?.authenticated);
    auth.user = data?.user || null;
    if (auth.authenticated) {
      syncOrderFormFromUser(true);
      await loadWorkspace();
    }
  } catch (error) {
    showMessage(error.message, "error");
  } finally {
    auth.ready = true;
  }
}

async function loadWorkspace() {
  loading.value = true;
  try {
    await Promise.all([loadHome(), loadCatalog(), loadMyOrders()]);
  } catch (error) {
    if (!handleUnauthorized(error)) {
      showMessage(error.message, "error");
    }
  } finally {
    loading.value = false;
  }
}

async function loadHome() {
  const data = await request("/api/client/home");
  home.summary = data.summary || createSummary();
  home.featuredFlowers = data.featuredFlowers || [];
  home.newArrivalFlowers = data.newArrivalFlowers || [];
  home.categories = data.categories || [];
  home.categoryPreview = data.categoryPreview || [];
}

async function loadCatalog() {
  const params = new URLSearchParams();
  if (keyword.value.trim()) {
    params.set("keyword", keyword.value.trim());
  }
  if (selectedCategory.value) {
    params.set("category", selectedCategory.value);
  }
  const query = params.toString() ? `?${params.toString()}` : "";
  const data = await request(`/api/client/flowers${query}`);
  flowers.value = data.flowers || [];
  categories.value = data.categories || [];
}

async function loadMyOrders() {
  loadingOrders.value = true;
  try {
    myOrders.value = await request("/api/client/orders");
  } catch (error) {
    if (!handleUnauthorized(error)) {
      showMessage(error.message, "error");
    }
  } finally {
    loadingOrders.value = false;
  }
}

async function handleRegister() {
  auth.submitting = true;
  try {
    await request("/api/client/auth/register", {
      method: "POST",
      body: {
        username: registerForm.username.trim(),
        password: registerForm.password,
        displayName: registerForm.displayName.trim(),
        phone: registerForm.phone.trim()
      }
    });
    loginForm.username = registerForm.username.trim();
    loginForm.password = "";
    registerForm.password = "";
    auth.mode = "login";
    showMessage("注册成功，请登录后进入客户端");
  } catch (error) {
    showMessage(error.message, "error");
  } finally {
    auth.submitting = false;
  }
}

async function handleLogin() {
  auth.submitting = true;
  try {
    const data = await request("/api/client/auth/login", {
      method: "POST",
      body: {
        username: loginForm.username.trim(),
        password: loginForm.password
      }
    });
    auth.authenticated = Boolean(data?.authenticated);
    auth.user = data?.user || null;
    activeView.value = "overview";
    confirmation.value = null;
    loginForm.password = "";
    syncOrderFormFromUser(true);
    await loadWorkspace();
    showMessage(`欢迎回来，${accountLabel.value}`);
  } catch (error) {
    showMessage(error.message, "error");
  } finally {
    auth.submitting = false;
  }
}

async function handleLogout() {
  try {
    await request("/api/client/auth/logout", { method: "POST" });
  } catch (error) {
    if (!handleUnauthorized(error)) {
      showMessage(error.message, "error");
      return;
    }
  }
  resetAuthState();
  showMessage("已退出登录");
}

async function submitSearch() {
  try {
    await loadCatalog();
  } catch (error) {
    if (!handleUnauthorized(error)) {
      showMessage(error.message, "error");
    }
  }
}

async function chooseCategory(category) {
  selectedCategory.value = category;
  await submitSearch();
}

async function clearFilters() {
  keyword.value = "";
  selectedCategory.value = "";
  await submitSearch();
}

function addOrderItem() {
  orderForm.items.push(createOrderItem());
}

function removeOrderItem(index) {
  if (orderForm.items.length === 1) {
    orderForm.items.splice(0, 1, createOrderItem());
    return;
  }
  orderForm.items.splice(index, 1);
}

async function submitOrder() {
  const payload = {
    customerName: orderForm.customerName.trim(),
    phone: orderForm.phone.trim(),
    deliveryAddress: orderForm.deliveryAddress.trim(),
    deliveryTime: orderForm.deliveryTime || null,
    note: orderForm.note.trim(),
    items: orderForm.items.map((item) => ({
      flowerId: item.flowerId ? Number(item.flowerId) : null,
      quantity: item.quantity ? Number(item.quantity) : null
    }))
  };

  submittingOrder.value = true;
  try {
    const data = await request("/api/client/orders", {
      method: "POST",
      body: payload
    });
    confirmation.value = data.order;
    showMessage(`订单 #${data.orderId} 已提交`);
    resetOrderForm();
    await Promise.all([loadHome(), loadCatalog(), loadMyOrders()]);
    activeView.value = "mine";
  } catch (error) {
    if (!handleUnauthorized(error)) {
      showMessage(error.message, "error");
    }
  } finally {
    submittingOrder.value = false;
  }
}

function syncOrderFormFromUser(force = false) {
  if (!auth.user) {
    return;
  }
  if (force || !orderForm.customerName.trim()) {
    orderForm.customerName = auth.user.displayName || "";
  }
  if (force || !orderForm.phone.trim()) {
    orderForm.phone = auth.user.phone || "";
  }
}

function setDefaultDeliveryTime() {
  const date = new Date();
  date.setHours(date.getHours() + 4, 0, 0, 0);
  orderForm.deliveryTime = `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

function resetOrderForm() {
  orderForm.customerName = auth.user?.displayName || "";
  orderForm.phone = auth.user?.phone || "";
  orderForm.deliveryAddress = "";
  orderForm.note = "";
  orderForm.items = [createOrderItem()];
  setDefaultDeliveryTime();
}

function resetAuthState() {
  auth.authenticated = false;
  auth.user = null;
  auth.mode = "login";
  activeView.value = "overview";
  confirmation.value = null;
  loginForm.password = "";
  resetWorkspaceState();
}

function resetWorkspaceState() {
  home.summary = createSummary();
  home.featuredFlowers = [];
  home.newArrivalFlowers = [];
  home.categories = [];
  home.categoryPreview = [];
  flowers.value = [];
  categories.value = [];
  myOrders.value = [];
  selectedCategory.value = "";
  keyword.value = "";
  orderForm.customerName = "";
  orderForm.phone = "";
  orderForm.deliveryAddress = "";
  orderForm.note = "";
  orderForm.items = [createOrderItem()];
  setDefaultDeliveryTime();
}

function handleUnauthorized(error) {
  if (!(error instanceof HttpError) || error.status !== 401) {
    return false;
  }
  resetAuthState();
  showMessage("请先登录后查看客户端信息", "error");
  return true;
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
  if (status === "PREPARING") {
    return "备货中";
  }
  if (status === "DELIVERING") {
    return "配送中";
  }
  if (status === "COMPLETED") {
    return "已完成";
  }
  if (status === "CANCELLED") {
    return "已取消";
  }
  return status;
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

function pad(value) {
  return String(value).padStart(2, "0");
}
</script>

<template>
  <div class="client-app">
    <template v-if="!auth.ready">
      <main class="auth-shell">
        <section class="login-layout loading-layout">
          <div class="login-panel compact-panel">
            <div class="login-logo">
              <span class="logo-mark">花</span>
              <div class="logo-copy">
                <strong>花店客户端</strong>
              </div>
            </div>
          </div>
        </section>
      </main>
    </template>

    <template v-else-if="!auth.authenticated">
      <main class="auth-shell">
        <section class="login-layout">
          <aside class="login-visual client-visual"></aside>

          <section class="login-panel compact-panel">
            <div class="login-logo">
              <span class="logo-mark">花</span>
              <div class="logo-copy">
                <strong>花店客户端</strong>
              </div>
            </div>

            <div class="auth-switch">
              <button
                type="button"
                class="switch-button"
                :class="{ active: auth.mode === 'login' }"
                @click="auth.mode = 'login'"
              >
                登录
              </button>
              <button
                type="button"
                class="switch-button"
                :class="{ active: auth.mode === 'register' }"
                @click="auth.mode = 'register'"
              >
                注册
              </button>
            </div>

            <div v-if="message.text" class="message-strip" :class="message.type">
              {{ message.text }}
            </div>

            <form v-if="auth.mode === 'login'" class="login-form compact-form" @submit.prevent="handleLogin">
              <input
                v-model="loginForm.username"
                type="text"
                autocomplete="username"
                placeholder="请输入用户名"
              />
              <input
                v-model="loginForm.password"
                type="password"
                autocomplete="current-password"
                placeholder="请输入密码"
              />
              <button class="primary-button" type="submit" :disabled="auth.submitting">
                {{ auth.submitting ? "登录中..." : "登录" }}
              </button>
            </form>

            <form v-else class="login-form compact-form" @submit.prevent="handleRegister">
              <input
                v-model="registerForm.username"
                type="text"
                autocomplete="username"
                placeholder="请输入用户名"
              />
              <input
                v-model="registerForm.displayName"
                type="text"
                autocomplete="nickname"
                placeholder="请输入昵称"
              />
              <input
                v-model="registerForm.phone"
                type="text"
                autocomplete="tel"
                placeholder="请输入手机号"
              />
              <input
                v-model="registerForm.password"
                type="password"
                autocomplete="new-password"
                placeholder="请输入密码"
              />
              <button class="primary-button" type="submit" :disabled="auth.submitting">
                {{ auth.submitting ? "注册中..." : "注册并保存" }}
              </button>
            </form>
          </section>
        </section>
      </main>
    </template>

    <template v-else>
      <div class="workspace-shell">
        <aside class="sidebar client-sidebar">
          <div class="sidebar-brand">
            <p class="eyebrow light">花店会员中心</p>
            <h2>客户端</h2>
            <span>{{ loading ? "数据同步中" : "已登录，可查看信息" }}</span>
          </div>

          <div class="sidebar-user">
            <strong>{{ accountLabel }}</strong>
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
            <button class="ghost-button sidebar-link" type="button" @click="loadWorkspace">刷新数据</button>
            <a class="ghost-button sidebar-link" href="/admin/">管理端入口</a>
            <button class="ghost-button sidebar-link" type="button" @click="handleLogout">退出登录</button>
          </div>
        </aside>

        <main class="workspace-main">
          <header class="main-header">
            <div>
              <p class="eyebrow">会员工作区</p>
              <h1>{{ activeViewMeta.label }}</h1>
              <p class="header-tip">{{ activeViewMeta.desc }}</p>
            </div>

            <div class="header-status">
              <span class="online-pill">{{ loading ? "同步中" : "会话有效" }}</span>
              <span class="date-chip">热销花材：{{ home.summary.bestSellerName || "暂无" }}</span>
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
                    <p class="eyebrow">精选推荐</p>
                    <h3>热门花材</h3>
                  </div>
                </div>

                <div v-if="!featuredFlowers.length" class="empty-state">当前没有推荐花材。</div>

                <div v-else class="flower-grid">
                  <article v-for="flower in featuredFlowers" :key="flower.id" class="flower-card">
                    <span class="flower-tag">{{ flower.category }}</span>
                    <strong>{{ flower.name }}</strong>
                    <p>{{ flower.color }} · {{ flower.description || "适合当前季节花束" }}</p>
                    <div class="flower-meta">
                      <span>{{ formatMoney(flower.price) }}</span>
                      <small>库存 {{ flower.stock }}</small>
                    </div>
                  </article>
                </div>
              </article>

              <article class="panel">
                <div class="panel-head">
                  <div>
                    <p class="eyebrow">新品花材</p>
                    <h3>最近上新</h3>
                  </div>
                </div>

                <div v-if="!newArrivalFlowers.length" class="empty-state">暂无新品花材。</div>

                <div v-else class="flower-stack">
                  <article v-for="flower in newArrivalFlowers" :key="flower.id" class="stack-row">
                    <div>
                      <strong>{{ flower.name }}</strong>
                      <p>{{ flower.category }} / {{ flower.color }}</p>
                    </div>
                    <span>{{ formatMoney(flower.price) }}</span>
                  </article>
                </div>
              </article>
            </section>
          </template>

          <template v-else-if="activeView === 'catalog'">
            <section class="panel">
              <div class="panel-head">
                <div>
                  <p class="eyebrow">商品筛选</p>
                  <h3>花材目录</h3>
                </div>
                <span>{{ flowers.length }} 件商品</span>
              </div>

              <form class="search-bar" @submit.prevent="submitSearch">
                <input v-model="keyword" type="text" placeholder="按名称、分类、颜色搜索" />
                <button class="secondary-button" type="submit">查询</button>
                <button class="ghost-button" type="button" @click="clearFilters">清空</button>
              </form>

              <div class="category-row">
                <button
                  type="button"
                  class="category-chip"
                  :class="{ active: selectedCategory === '' }"
                  @click="chooseCategory('')"
                >
                  全部
                </button>
                <button
                  v-for="category in categories"
                  :key="category"
                  type="button"
                  class="category-chip"
                  :class="{ active: selectedCategory === category }"
                  @click="chooseCategory(category)"
                >
                  {{ category }}
                </button>
              </div>

              <div class="flower-grid">
                <article v-for="flower in flowers" :key="flower.id" class="flower-card">
                  <span class="flower-tag">{{ flower.category }}</span>
                  <strong>{{ flower.name }}</strong>
                  <p>{{ flower.color }} · {{ flower.description || "适合即买即送" }}</p>
                  <div class="flower-meta">
                    <span>{{ formatMoney(flower.price) }}</span>
                    <small :class="{ warning: flower.lowStock }">库存 {{ flower.stock }}</small>
                  </div>
                </article>
              </div>
            </section>
          </template>

          <template v-else-if="activeView === 'order'">
            <section class="content-grid two-columns">
              <article class="panel">
                <div class="panel-head">
                  <div>
                    <p class="eyebrow">提交订单</p>
                    <h3>在线下单</h3>
                  </div>
                </div>

                <form class="form-grid" @submit.prevent="submitOrder">
                  <label>
                    收件人姓名
                    <input v-model="orderForm.customerName" type="text" />
                  </label>
                  <label>
                    联系电话
                    <input v-model="orderForm.phone" type="text" />
                  </label>
                  <label class="full-span">
                    配送地址
                    <input v-model="orderForm.deliveryAddress" type="text" placeholder="请输入详细收货地址" />
                  </label>
                  <label>
                    配送时间
                    <input v-model="orderForm.deliveryTime" type="datetime-local" />
                  </label>
                  <label class="full-span">
                    订单备注
                    <textarea v-model="orderForm.note" rows="3" placeholder="如贺卡内容、包装偏好等"></textarea>
                  </label>
                </form>

                <div class="line-items">
                  <div class="panel-head compact-head">
                    <strong>花材明细</strong>
                    <button class="ghost-button" type="button" @click="addOrderItem">增加一行</button>
                  </div>

                  <div v-for="(item, index) in orderForm.items" :key="index" class="line-row">
                    <label>
                      花材
                      <select v-model="item.flowerId">
                        <option value="">请选择花材</option>
                        <option v-for="flower in flowers" :key="flower.id" :value="flower.id">
                          {{ flower.name }}（库存 {{ flower.stock }}，{{ formatMoney(flower.price) }}）
                        </option>
                      </select>
                    </label>
                    <label>
                      数量
                      <input v-model="item.quantity" type="number" min="1" step="1" />
                    </label>
                    <button class="ghost-button remove-button" type="button" @click="removeOrderItem(index)">
                      删除
                    </button>
                  </div>
                </div>

                <button class="primary-button submit-button" type="button" :disabled="submittingOrder" @click="submitOrder">
                  {{ submittingOrder ? "提交中..." : "提交订单" }}
                </button>
              </article>

              <article class="panel">
                <div class="panel-head">
                  <div>
                    <p class="eyebrow">订单回执</p>
                    <h3>最近提交</h3>
                  </div>
                </div>

                <div v-if="!confirmation" class="empty-state">
                  提交订单后，这里会显示本次订单的金额、状态和花材明细。
                </div>

                <div v-else class="order-card detail">
                  <div class="order-head">
                    <div>
                      <strong>订单 #{{ confirmation.id }}</strong>
                      <p>{{ confirmation.customerName }} · {{ confirmation.phone || "未留电话" }}</p>
                    </div>
                    <span :class="statusClass(confirmation.status)">{{ statusLabel(confirmation.status) }}</span>
                  </div>
                  <div class="order-meta">
                    <span>配送 {{ formatDateTime(confirmation.deliveryTime) }}</span>
                    <span>金额 {{ formatMoney(confirmation.totalAmount) }}</span>
                  </div>
                  <div class="chip-row">
                    <span v-for="item in confirmation.items" :key="`${confirmation.id}-${item.id || item.flowerId}`">
                      {{ item.flowerName }} × {{ item.quantity }}
                    </span>
                  </div>
                </div>
              </article>
            </section>
          </template>

          <template v-else>
            <section class="panel">
              <div class="panel-head">
                <div>
                  <p class="eyebrow">订单记录</p>
                  <h3>我的订单</h3>
                </div>
                <span>{{ myOrders.length }} 笔订单</span>
              </div>

              <div v-if="loadingOrders" class="empty-state">正在加载订单记录...</div>
              <div v-else-if="!myOrders.length" class="empty-state">当前账号还没有订单记录。</div>

              <div v-else class="order-list">
                <article v-for="order in myOrders" :key="order.id" class="order-card detail">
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
                </article>
              </div>
            </section>
          </template>
        </main>
      </div>
    </template>
  </div>
</template>
