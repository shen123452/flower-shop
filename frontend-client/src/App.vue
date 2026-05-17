<script setup>
import { computed, onMounted, reactive, ref } from "vue";
import { HttpError, request } from "./api/http";

function createSummary() {
  return { flowerCount: 0, totalStock: 0, todayOrderCount: 0, bestSellerName: "暂无" };
}

function createHero() {
  return {
    title: "节日花礼，让心意先抵达",
    subtitle: "围绕生日、纪念日、告白与日常惊喜，为你准备更有仪式感的花艺选择。",
    badge: "今日推荐",
    primaryActionText: "去选花",
    secondaryActionText: "查看花语"
  };
}

function createHome() {
  return {
    summary: createSummary(),
    featuredFlowers: [],
    newArrivalFlowers: [],
    categories: [],
    categoryPreview: [],
    hero: createHero(),
    sceneRecommendations: [],
    flowerMeanings: [],
    serviceHighlights: []
  };
}

function createOrderItem(flowerId = "") {
  return { flowerId, quantity: 1 };
}

const auth = reactive({
  ready: false,
  authenticated: false,
  mode: "login",
  submitting: false,
  user: null
});

const loginForm = reactive({ username: "", password: "" });
const registerForm = reactive({ username: "", password: "", displayName: "", phone: "" });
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
const toasts = ref([]);
const confirmDialog = reactive({
  visible: false,
  title: "",
  message: "",
  variant: "warning",
  confirmText: "确认",
  onConfirm: null
});
const previewDialog = reactive({
  visible: false,
  flower: null
});
const cancellingOrderId = ref(null);
const orderForm = reactive({
  customerName: "",
  phone: "",
  deliveryAddress: "",
  deliveryTime: "",
  note: "",
  items: [createOrderItem()]
});
const uiState = reactive({
  likedFlowerIds: [],
  bagCount: 0
});
const agent = reactive({
  open: false,
  sending: false,
  input: "",
  messages: [
    {
      role: "assistant",
      text: "你好，我是购花助手。你可以问我送礼场景、花语搭配、花材推荐，或者让我帮你缩小选择范围。"
    }
  ]
});
let toastId = 0;

const summaryCards = computed(() => [
  { label: "可售花材", value: home.summary.flowerCount, tone: "rose", hint: "当季在售" },
  { label: "热销单品", value: home.summary.bestSellerName || "暂无", tone: "gold", hint: "本周关注" },
  { label: "今日订单", value: home.summary.todayOrderCount, tone: "peach", hint: "当天新下单" },
  { label: "我的订单", value: myOrders.value.length, tone: "plum", hint: "当前账号" }
]);

const featuredFlowers = computed(() => home.featuredFlowers.slice(0, 8));
const newArrivalFlowers = computed(() => home.newArrivalFlowers.slice(0, 6));
const meaningHighlights = computed(() => home.flowerMeanings.slice(0, 4));
const sceneRecommendations = computed(() => home.sceneRecommendations.slice(0, 4));
const serviceHighlights = computed(() => home.serviceHighlights.slice(0, 4));
const categoryQuickLinks = computed(() => {
  const preview = home.categoryPreview?.length ? home.categoryPreview : home.featuredFlowers;
  return preview.slice(0, 4);
});
const accountLabel = computed(() => auth.user?.displayName || auth.user?.username || "花店会员");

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
    if (!handleUnauthorized(error)) showMessage(error.message, "error");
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
  home.hero = { ...createHero(), ...(data.hero || {}) };
  home.sceneRecommendations = data.sceneRecommendations || [];
  home.flowerMeanings = data.flowerMeanings || [];
  home.serviceHighlights = data.serviceHighlights || [];
}

async function loadCatalog() {
  const params = new URLSearchParams();
  if (keyword.value.trim()) params.set("keyword", keyword.value.trim());
  if (selectedCategory.value) params.set("category", selectedCategory.value);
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
    if (!handleUnauthorized(error)) showMessage(error.message, "error");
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
      body: { username: loginForm.username.trim(), password: loginForm.password }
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
    if (!handleUnauthorized(error)) showMessage(error.message, "error");
  }
}

async function chooseCategory(category) {
  selectedCategory.value = category;
  keyword.value = "";
  activeView.value = "catalog";
  await submitSearch();
}

async function applyScene(scene) {
  selectedCategory.value = scene.category || "";
  keyword.value = scene.keyword || "";
  activeView.value = "catalog";
  await submitSearch();
}

function jumpToOrderWithFlower(flower) {
  activeView.value = "order";
  uiState.bagCount += 1;
  orderForm.items = [createOrderItem(flower?.id ? String(flower.id) : "")];
  closePreview();
}

function toggleLikeFlower(flowerId) {
  const idx = uiState.likedFlowerIds.indexOf(flowerId);
  if (idx >= 0) {
    uiState.likedFlowerIds.splice(idx, 1);
  } else {
    uiState.likedFlowerIds.push(flowerId);
  }
}

function isFlowerLiked(flowerId) {
  return uiState.likedFlowerIds.includes(flowerId);
}

function flowerMeaningText(flowerName) {
  const match = home.flowerMeanings.find((item) => item.flowerName === flowerName);
  return match?.meaning || "适合节日表达与日常惊喜。";
}

function flowerOccasionText(flower) {
  const match = home.flowerMeanings.find((item) => item.flowerName === flower.name);
  if (match?.occasion) return match.occasion;
  const scene = home.sceneRecommendations.find((item) => item.category && item.category === flower.category);
  return scene?.title || "送礼推荐";
}

function flowerBadgeText(flower) {
  if (flower.soldCount > 20) return "热销";
  if (flower.stock <= 10) return "库存紧张";
  return "推荐";
}

function flowerSecondaryBadgeText(flower) {
  if (flower.createdAt) return "上新";
  return flower.color || "精选";
}

function flowerPriceHint(flower) {
  if (flower.stock <= 10) return "适合尽快下单";
  if (flower.soldCount > 20) return "很多人都在选";
  return "支持同城配送";
}

function openPreview(flower) {
  previewDialog.visible = true;
  previewDialog.flower = flower;
}

function closePreview() {
  previewDialog.visible = false;
  previewDialog.flower = null;
}

async function clearFilters() {
  keyword.value = "";
  selectedCategory.value = "";
  await submitSearch();
}

function toggleAgent() {
  agent.open = !agent.open;
}

function appendAgentMessage(role, text) {
  agent.messages.push({ role, text });
}

async function sendAgentMessage() {
  const message = agent.input.trim();
  if (!message || agent.sending) return;
  appendAgentMessage("user", message);
  agent.input = "";
  agent.sending = true;
  try {
    const data = await request("/api/client/agent/chat", {
      method: "POST",
      body: { message }
    });
    appendAgentMessage("assistant", data.reply || "我暂时没有整理出合适建议，你可以换个说法再问我。");
  } catch (error) {
    if (handleUnauthorized(error)) {
      appendAgentMessage("assistant", "你的登录状态已失效，请重新登录后再继续使用购花助手。");
    } else {
      appendAgentMessage("assistant", error.message || "智能助手暂时不可用，请稍后再试。");
    }
  } finally {
    agent.sending = false;
  }
}

function switchToMeanings() {
  const section = document.getElementById("meaning-section");
  if (!section) return;
  section.scrollIntoView({ behavior: "smooth", block: "start" });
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
    const data = await request("/api/client/orders", { method: "POST", body: payload });
    confirmation.value = data.order;
    showMessage(`订单 #${data.orderId} 已提交`);
    resetOrderForm();
    await Promise.all([loadHome(), loadCatalog(), loadMyOrders()]);
    activeView.value = "mine";
  } catch (error) {
    if (!handleUnauthorized(error)) showMessage(error.message, "error");
  } finally {
    submittingOrder.value = false;
  }
}

function syncOrderFormFromUser(force = false) {
  if (!auth.user) return;
  if (force || !orderForm.customerName.trim()) orderForm.customerName = auth.user.displayName || "";
  if (force || !orderForm.phone.trim()) orderForm.phone = auth.user.phone || "";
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
  Object.assign(home, createHome());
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
  uiState.likedFlowerIds = [];
  uiState.bagCount = 0;
  agent.open = false;
  agent.sending = false;
  agent.input = "";
  agent.messages = [
    {
      role: "assistant",
      text: "你好，我是购花助手。你可以问我送礼场景、花语搭配、花材推荐，或者让我帮你缩小选择范围。"
    }
  ];
  closePreview();
  setDefaultDeliveryTime();
}

function handleUnauthorized(error) {
  if (!(error instanceof HttpError) || error.status !== 401) return false;
  resetAuthState();
  showMessage("请先登录后查看客户端信息", "error");
  return true;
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

async function cancelOrder(orderId) {
  cancellingOrderId.value = orderId;
  try {
    await request(`/api/client/orders/${orderId}/cancel`, { method: "POST" });
    showMessage(`订单 #${orderId} 已取消`);
    await Promise.all([loadHome(), loadCatalog(), loadMyOrders()]);
  } catch (error) {
    if (!handleUnauthorized(error)) showMessage(error.message, "error");
  } finally {
    cancellingOrderId.value = null;
  }
}

function confirmCancelOrder(order) {
  showConfirm({
    title: "取消订单",
    message: `确定要取消订单 #${order.id} 吗？取消后库存会自动恢复。`,
    variant: "danger",
    confirmText: "确认取消",
    onConfirm: () => cancelOrder(order.id)
  });
}

function formatMoney(value) {
  return `¥${Number(value || 0).toFixed(2)}`;
}

function formatDateTime(value) {
  return value ? value.replace("T", " ").slice(0, 16) : "-";
}

function statusLabel(status) {
  if (status === "PREPARING") return "备货中";
  if (status === "DELIVERING") return "配送中";
  if (status === "COMPLETED") return "已完成";
  if (status === "CANCELLED") return "已取消";
  return status;
}

function statusClass(status) {
  if (status === "PREPARING") return "status-chip preparing";
  if (status === "DELIVERING") return "status-chip delivering";
  if (status === "COMPLETED") return "status-chip completed";
  return "status-chip cancelled";
}

function pad(value) {
  return String(value).padStart(2, "0");
}

function userInitial(user) {
  return (user?.displayName || user?.username || "U").charAt(0);
}
</script>

<template>
  <div class="client-app">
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

    <div v-if="previewDialog.visible && previewDialog.flower" class="modal-overlay" @click.self="closePreview">
      <div class="modal-card preview-card">
        <div class="modal-header">
          <span class="modal-icon warning">✿</span>
          <div>
            <h3>{{ previewDialog.flower.name }}</h3>
            <p class="preview-subtitle">{{ previewDialog.flower.category }} · {{ previewDialog.flower.color }}</p>
          </div>
        </div>
        <div class="modal-body preview-body">
          <div class="preview-badges">
            <span class="flower-tag">{{ previewDialog.flower.category }}</span>
            <span class="flower-subtag">{{ flowerBadgeText(previewDialog.flower) }}</span>
            <span class="flower-detail-chip">{{ flowerOccasionText(previewDialog.flower) }}</span>
          </div>
          <p class="preview-description">{{ previewDialog.flower.description || "这款花材适合节日祝福、告白和日常惊喜。" }}</p>
          <div class="preview-copy">
            <strong>花语</strong>
            <p>{{ flowerMeaningText(previewDialog.flower.name) }}</p>
          </div>
          <div class="preview-copy">
            <strong>购买建议</strong>
            <p>{{ flowerPriceHint(previewDialog.flower) }}，当前库存 {{ previewDialog.flower.stock }} 件。</p>
          </div>
          <div class="preview-price-row">
            <div>
              <span class="price">{{ formatMoney(previewDialog.flower.price) }}</span>
              <span class="price-hint">支持同城配送与订单备注</span>
            </div>
            <span class="stock" :class="{ low: previewDialog.flower.lowStock }">库存 {{ previewDialog.flower.stock }}</span>
          </div>
        </div>
        <div class="modal-footer">
          <button class="btn btn-ghost" type="button" @click="closePreview">稍后再看</button>
          <button class="btn btn-primary" type="button" @click="jumpToOrderWithFlower(previewDialog.flower)">立即选购</button>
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
                <strong>花店客户端</strong>
                <span>正在为你准备今日花礼...</span>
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
            <div class="visual-badge">Festival Picks</div>
            <div class="visual-copy">
              <h2>把节日浪漫，提前送到她的手里</h2>
              <p>精选玫瑰、郁金香、洋桔梗与节庆花礼，让生日、告白、纪念日和日常惊喜都更有仪式感。</p>
            </div>
            <div class="visual-quote">
              <span>本周热推</span>
              <strong>适合送礼的花束，先选气氛，再选花材。</strong>
            </div>
            <div class="visual-stats-grid">
              <div class="stat-card">
                <span>精选花材</span>
                <strong>50+</strong>
              </div>
              <div class="stat-card accent">
                <span>满意客户</span>
                <strong>1000+</strong>
              </div>
              <div class="stat-card soft">
                <span>同城配送</span>
                <strong>更准时</strong>
              </div>
            </div>
          </aside>

          <section class="login-panel">
            <div class="login-logo">
              <span class="logo-icon">✿</span>
              <div class="logo-text">
                <strong>花店客户端</strong>
                <span>欢迎回来，挑一束会说话的花</span>
              </div>
            </div>

            <div class="auth-switch">
              <button type="button" class="switch-btn" :class="{ active: auth.mode === 'login' }" @click="auth.mode = 'login'">登录</button>
              <button type="button" class="switch-btn" :class="{ active: auth.mode === 'register' }" @click="auth.mode = 'register'">注册</button>
            </div>

            <form v-if="auth.mode === 'login'" class="login-form auth-card" @submit.prevent="handleLogin">
              <div class="form-group">
                <label>用户名</label>
                <input v-model="loginForm.username" class="input-field" type="text" autocomplete="username" placeholder="请输入用户名" />
              </div>
              <div class="form-group">
                <label>密码</label>
                <input v-model="loginForm.password" class="input-field" type="password" autocomplete="current-password" placeholder="请输入密码" />
              </div>
              <button class="btn btn-primary btn-lg" type="submit" :disabled="auth.submitting" style="width: 100%">
                {{ auth.submitting ? "登录中..." : "登录" }}
              </button>
            </form>

            <form v-else class="login-form auth-card" @submit.prevent="handleRegister">
              <div class="form-group">
                <label>用户名</label>
                <input v-model="registerForm.username" class="input-field" type="text" autocomplete="username" placeholder="请输入用户名" />
              </div>
              <div class="form-group">
                <label>昵称</label>
                <input v-model="registerForm.displayName" class="input-field" type="text" autocomplete="nickname" placeholder="请输入昵称" />
              </div>
              <div class="form-group">
                <label>手机号</label>
                <input v-model="registerForm.phone" class="input-field" type="text" autocomplete="tel" placeholder="请输入手机号" />
              </div>
              <div class="form-group">
                <label>密码</label>
                <input v-model="registerForm.password" class="input-field" type="password" autocomplete="new-password" placeholder="请输入密码" />
              </div>
              <button class="btn btn-primary btn-lg" type="submit" :disabled="auth.submitting" style="width: 100%">
                {{ auth.submitting ? "注册中..." : "注册并保存" }}
              </button>
            </form>
          </section>
        </section>
      </main>
    </template>

    <template v-else>
      <div class="client-shell">
        <header class="client-topbar">
          <div class="client-topbar-inner">
            <button type="button" class="client-brand" @click="activeView = 'overview'">
              <span class="client-brand-icon">✿</span>
              <span class="client-brand-text">
                <strong>花语鲜花</strong>
                <small>FLOWER LANGUAGE</small>
              </span>
            </button>

            <nav class="client-nav">
              <button type="button" class="client-nav-link" :class="{ active: activeView === 'overview' }" @click="activeView = 'overview'">首页</button>
              <button type="button" class="client-nav-link" :class="{ active: activeView === 'catalog' }" @click="activeView = 'catalog'">全部鲜花</button>
              <button type="button" class="client-nav-link" :class="{ active: activeView === 'order' }" @click="activeView = 'order'">在线下单</button>
              <button type="button" class="client-nav-link" :class="{ active: activeView === 'mine' }" @click="activeView = 'mine'">我的订单</button>
            </nav>

            <div class="client-toolbar">
              <form class="client-search" @submit.prevent="submitSearch">
                <input v-model="keyword" class="input-field" type="text" placeholder="搜索花束、分类、颜色..." />
              </form>
              <button type="button" class="toolbar-icon" aria-label="收藏夹">
                <span class="toolbar-heart">❤</span>
                <span v-if="uiState.likedFlowerIds.length" class="toolbar-count">{{ uiState.likedFlowerIds.length }}</span>
              </button>
              <button type="button" class="toolbar-icon" aria-label="购物袋">
                <span class="toolbar-bag">袋</span>
                <span v-if="uiState.bagCount" class="toolbar-count">{{ uiState.bagCount }}</span>
              </button>
              <span class="status-badge online">
                <span class="status-dot"></span>
                {{ loading ? "同步中" : accountLabel }}
              </span>
              <button type="button" class="client-avatar" @click="handleLogout">{{ userInitial(auth.user) }}</button>
            </div>
          </div>
        </header>

        <main class="client-main">
          <template v-if="activeView === 'overview' || activeView === 'catalog'">
            <section class="hero-panel client-hero">
              <div class="hero-copy">
                <span class="hero-badge">{{ home.hero.badge }}</span>
                <h2>{{ home.hero.title }}</h2>
                <p>{{ home.hero.subtitle }}</p>
                <div class="hero-actions">
                  <button class="btn btn-primary" type="button" @click="activeView = 'catalog'">{{ home.hero.primaryActionText }}</button>
                  <button class="btn btn-ghost" type="button" @click="switchToMeanings">{{ home.hero.secondaryActionText }}</button>
                </div>
              </div>
              <div class="hero-insight">
                <div class="hero-mini-card">
                  <span>本周热卖</span>
                  <strong>{{ home.summary.bestSellerName || "暂无" }}</strong>
                  <small>适合节日送礼与表达心意</small>
                </div>
                <div class="hero-mini-card soft">
                  <span>库存充足</span>
                  <strong>{{ home.summary.totalStock }}</strong>
                  <small>支持当日拣花与配送安排</small>
                </div>
              </div>
            </section>

            <section class="client-category-strip">
              <button type="button" class="category-chip" :class="{ active: selectedCategory === '' }" @click="chooseCategory('')">全部鲜花</button>
              <button v-for="cat in categories" :key="cat" type="button" class="category-chip" :class="{ active: selectedCategory === cat }" @click="chooseCategory(cat)">
                {{ cat }}
              </button>
            </section>
          </template>

          <template v-if="activeView === 'overview'">
            <section class="metric-grid client-metrics">
              <article v-for="card in summaryCards" :key="card.label" class="metric-card" :class="card.tone">
                <div class="metric-label">{{ card.label }}</div>
                <div class="metric-value">{{ card.value }}</div>
                <div class="metric-hint">{{ card.hint }}</div>
              </article>
            </section>

            <section class="content-grid two-cols">
              <article class="panel">
                <div class="panel-header">
                  <div>
                    <div class="panel-label">场景推荐</div>
                    <h3>先按心意，再挑花礼</h3>
                  </div>
                </div>
                <div v-if="!sceneRecommendations.length" class="empty-state">当前暂无场景推荐。</div>
                <div v-else class="scene-grid">
                  <button
                    v-for="scene in sceneRecommendations"
                    :key="scene.key"
                    type="button"
                    class="scene-card"
                    :style="{ '--scene-accent': scene.accent || '#e85d75' }"
                    @click="applyScene(scene)"
                  >
                    <strong>{{ scene.title }}</strong>
                    <p>{{ scene.description }}</p>
                    <span>{{ scene.category || scene.keyword || "查看推荐" }}</span>
                  </button>
                </div>
              </article>

              <article class="panel">
                <div class="panel-header">
                  <div>
                    <div class="panel-label">服务亮点</div>
                    <h3>让送花更省心</h3>
                  </div>
                </div>
                <div class="service-stack">
                  <article v-for="item in serviceHighlights" :key="item.title" class="service-card">
                    <strong>{{ item.title }}</strong>
                    <p>{{ item.description }}</p>
                  </article>
                </div>
              </article>
            </section>

            <section class="panel client-product-panel">
              <div class="panel-header">
                <div>
                  <div class="panel-label">精选花材</div>
                  <h3>热销花束</h3>
                </div>
                <span class="panel-meta">{{ featuredFlowers.length }} 件推荐</span>
              </div>
              <div v-if="!featuredFlowers.length" class="empty-state">当前没有推荐花材。</div>
              <div v-else class="flower-grid">
                <article v-for="flower in featuredFlowers" :key="flower.id" class="flower-card interactive">
                  <button class="flower-like-btn" type="button" @click="toggleLikeFlower(flower.id)">
                    {{ isFlowerLiked(flower.id) ? "♥" : "♡" }}
                  </button>
                  <div class="flower-card-badges">
                    <span class="flower-tag">{{ flower.category }}</span>
                    <span class="flower-subtag">{{ flowerBadgeText(flower) }}</span>
                  </div>
                  <strong>{{ flower.name }}</strong>
                  <p>{{ flower.color }} · {{ flower.description || "适合作为节日心意和惊喜礼物" }}</p>
                  <div class="flower-detail-chip">{{ flowerOccasionText(flower) }}</div>
                  <div class="flower-copy">{{ flowerMeaningText(flower.name) }}</div>
                  <div class="flower-meta">
                    <div>
                      <span class="price">{{ formatMoney(flower.price) }}</span>
                      <span class="price-hint">{{ flowerPriceHint(flower) }}</span>
                    </div>
                    <span class="stock">库存 {{ flower.stock }}</span>
                  </div>
                  <div class="flower-actions">
                    <button class="btn btn-secondary btn-sm" type="button" @click="openPreview(flower)">快速预览</button>
                    <button class="btn btn-primary btn-sm" type="button" @click="jumpToOrderWithFlower(flower)">立即选购</button>
                  </div>
                </article>
              </div>
            </section>

            <section class="content-grid two-cols">
              <article id="meaning-section" class="panel">
                <div class="panel-header">
                  <div>
                    <div class="panel-label">花语灵感</div>
                    <h3>用花替你表达</h3>
                  </div>
                </div>
                <div v-if="!meaningHighlights.length" class="empty-state">当前暂无花语内容。</div>
                <div v-else class="meaning-grid">
                  <article v-for="item in meaningHighlights" :key="`${item.flowerName}-${item.occasion}`" class="meaning-card">
                    <span>{{ item.occasion }}</span>
                    <strong>{{ item.flowerName }}</strong>
                    <p>{{ item.meaning }}</p>
                  </article>
                </div>
              </article>

              <article class="panel">
                <div class="panel-header">
                  <div>
                    <div class="panel-label">新品花材</div>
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
                    <span class="price">{{ formatMoney(flower.price) }}</span>
                  </article>
                </div>
              </article>
            </section>

            <section class="panel">
              <div class="panel-header">
                <div>
                  <div class="panel-label">快捷分类</div>
                  <h3>快速进入选花</h3>
                </div>
              </div>
              <div v-if="!categoryQuickLinks.length" class="empty-state">当前暂无分类预览。</div>
              <div v-else class="quick-category-grid">
                <button
                  v-for="item in categoryQuickLinks"
                  :key="`${item.category}-${item.id}`"
                  type="button"
                  class="quick-category-card"
                  @click="chooseCategory(item.category)"
                >
                  <strong>{{ item.category }}</strong>
                  <p>{{ item.name }}</p>
                </button>
              </div>
            </section>
          </template>

          <template v-if="activeView === 'catalog'">
            <section class="panel client-product-panel">
              <div class="panel-header">
                <div>
                  <div class="panel-label">商品筛选</div>
                  <h3>全部鲜花</h3>
                </div>
                <span class="panel-meta">{{ flowers.length }} 件商品</span>
              </div>
              <form class="search-bar" @submit.prevent="submitSearch">
                <input v-model="keyword" class="input-field" type="text" placeholder="按名称、分类、颜色搜索" />
                <button class="btn btn-secondary" type="submit">查询</button>
                <button class="btn btn-ghost" type="button" @click="clearFilters">清空</button>
              </form>
              <div v-if="!flowers.length" class="empty-state">没有找到匹配的花材。</div>
              <div v-else class="flower-grid">
                <article v-for="flower in flowers" :key="flower.id" class="flower-card interactive">
                  <button class="flower-like-btn" type="button" @click="toggleLikeFlower(flower.id)">
                    {{ isFlowerLiked(flower.id) ? "♥" : "♡" }}
                  </button>
                  <div class="flower-card-badges">
                    <span class="flower-tag">{{ flower.category }}</span>
                    <span class="flower-subtag">{{ flowerSecondaryBadgeText(flower) }}</span>
                  </div>
                  <strong>{{ flower.name }}</strong>
                  <p>{{ flower.color }} · {{ flower.description || "适合即买即送，表达当下心意" }}</p>
                  <div class="flower-detail-chip">{{ flowerOccasionText(flower) }}</div>
                  <div class="flower-copy">{{ flowerMeaningText(flower.name) }}</div>
                  <div class="flower-meta">
                    <div>
                      <span class="price">{{ formatMoney(flower.price) }}</span>
                      <span class="price-hint">{{ flowerPriceHint(flower) }}</span>
                    </div>
                    <span class="stock" :class="{ low: flower.lowStock }">库存 {{ flower.stock }}</span>
                  </div>
                  <div class="flower-actions">
                    <button class="btn btn-secondary btn-sm" type="button" @click="openPreview(flower)">快速预览</button>
                    <button class="btn btn-primary btn-sm" type="button" @click="jumpToOrderWithFlower(flower)">立即选购</button>
                  </div>
                </article>
              </div>
            </section>
          </template>

          <template v-if="activeView === 'order'">
            <section class="content-grid two-cols">
              <article class="panel">
                <div class="panel-header">
                  <div>
                    <div class="panel-label">提交订单</div>
                    <h3>在线下单</h3>
                  </div>
                </div>
                <form class="form-grid" @submit.prevent="submitOrder">
                  <div class="form-group">
                    <label>收件人姓名</label>
                    <input v-model="orderForm.customerName" class="input-field" type="text" />
                  </div>
                  <div class="form-group">
                    <label>联系电话</label>
                    <input v-model="orderForm.phone" class="input-field" type="text" />
                  </div>
                  <div class="form-group full-span">
                    <label>配送地址</label>
                    <input v-model="orderForm.deliveryAddress" class="input-field" type="text" placeholder="请输入详细收货地址" />
                  </div>
                  <div class="form-group">
                    <label>配送时间</label>
                    <input v-model="orderForm.deliveryTime" class="input-field" type="datetime-local" />
                  </div>
                  <div class="form-group full-span">
                    <label>订单备注</label>
                    <textarea v-model="orderForm.note" class="input-field" rows="3" placeholder="如贺卡内容、包装偏好等"></textarea>
                  </div>
                </form>

                <div class="line-items">
                  <div class="line-items-header">
                    <strong>花材明细</strong>
                    <button class="btn btn-sm btn-ghost" type="button" @click="addOrderItem">增加一行</button>
                  </div>
                  <div v-for="(item, index) in orderForm.items" :key="index" class="line-row">
                    <div class="form-group">
                      <label>花材</label>
                      <select v-model="item.flowerId" class="input-field">
                        <option value="">请选择花材</option>
                        <option v-for="flower in flowers" :key="flower.id" :value="flower.id">
                          {{ flower.name }}（库存 {{ flower.stock }}，{{ formatMoney(flower.price) }}）
                        </option>
                      </select>
                    </div>
                    <div class="form-group">
                      <label>数量</label>
                      <input v-model="item.quantity" class="input-field" type="number" min="1" step="1" />
                    </div>
                    <button class="btn btn-sm btn-ghost" type="button" @click="removeOrderItem(index)" style="align-self: end; color: var(--danger)">删除</button>
                  </div>
                </div>

                <div class="submit-section">
                  <button class="btn btn-primary btn-lg" type="button" :disabled="submittingOrder" @click="submitOrder">
                    {{ submittingOrder ? "提交中..." : "提交订单" }}
                  </button>
                </div>
              </article>

              <article class="panel">
                <div class="panel-header">
                  <div>
                    <div class="panel-label">订单回执</div>
                    <h3>最近提交</h3>
                  </div>
                </div>
                <div v-if="!confirmation" class="empty-state">提交订单后，这里会显示本次订单的金额、状态和花材明细。</div>
                <div v-else class="order-card">
                  <div class="order-header">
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
                  <div class="order-items">
                    <span v-for="item in confirmation.items" :key="`${confirmation.id}-${item.id || item.flowerId}`" class="item-tag">
                      {{ item.flowerName }} x{{ item.quantity }}
                    </span>
                  </div>
                </div>
              </article>
            </section>
          </template>

          <template v-if="activeView === 'mine'">
            <section class="panel">
              <div class="panel-header">
                <div>
                  <div class="panel-label">订单记录</div>
                  <h3>我的订单</h3>
                </div>
                <span class="panel-meta">{{ myOrders.length }} 笔订单</span>
              </div>
              <div v-if="loadingOrders" class="empty-state">正在加载订单记录...</div>
              <div v-else-if="!myOrders.length" class="empty-state">当前账号还没有订单记录。</div>
              <div v-else class="order-grid">
                <article v-for="order in myOrders" :key="order.id" class="order-card">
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
                  <div v-if="order.status === 'PREPARING'" class="order-actions">
                    <button class="btn btn-sm btn-danger" type="button" :disabled="cancellingOrderId === order.id" @click="confirmCancelOrder(order)">
                      {{ cancellingOrderId === order.id ? "取消中..." : "取消订单" }}
                    </button>
                  </div>
                </article>
              </div>
            </section>
          </template>

          <footer v-if="activeView === 'overview' || activeView === 'catalog'" class="client-footer">
            <div class="client-footer-grid">
              <div>
                <div class="client-footer-brand">
                  <span class="client-brand-icon small">✿</span>
                  <strong>花语鲜花</strong>
                </div>
                <p>精选当季花材，围绕生日、纪念日、告白与日常惊喜提供稳定配送服务。</p>
              </div>
              <div>
                <strong>服务中心</strong>
                <p>配送政策</p>
                <p>退换说明</p>
                <p>常见问题</p>
              </div>
              <div>
                <strong>我的账户</strong>
                <p @click="activeView = 'mine'">订单记录</p>
                <p @click="activeView = 'order'">在线下单</p>
                <p @click="handleLogout">退出登录</p>
              </div>
            </div>
          </footer>
        </main>

        <div class="agent-widget" :class="{ open: agent.open }">
          <button class="agent-fab" type="button" @click="toggleAgent">
            {{ agent.open ? "收起助手" : "智能助手" }}
          </button>

          <section v-if="agent.open" class="agent-panel">
            <div class="agent-panel-header">
              <div>
                <strong>购花智能助手</strong>
                <p>帮你推荐花材、花语和送礼场景</p>
              </div>
            </div>

            <div class="agent-messages">
              <article
                v-for="(message, index) in agent.messages"
                :key="`${message.role}-${index}`"
                class="agent-message"
                :class="message.role"
              >
                <span class="agent-role">{{ message.role === "assistant" ? "助手" : "我" }}</span>
                <p>{{ message.text }}</p>
              </article>
            </div>

            <form class="agent-form" @submit.prevent="sendAgentMessage">
              <textarea
                v-model="agent.input"
                class="input-field agent-input"
                rows="3"
                placeholder="比如：送生日花礼该选什么？预算 200 左右，想温柔一点。"
              ></textarea>
              <button class="btn btn-primary" type="submit" :disabled="agent.sending">
                {{ agent.sending ? "思考中..." : "发送" }}
              </button>
            </form>
          </section>
        </div>
      </div>
    </template>
  </div>
</template>
