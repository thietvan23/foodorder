const $ = (s) => document.querySelector(s);
const icon = (name) =>
  `<svg class="icon" aria-hidden="true"><use href="shop/icons.svg#${name}"/></svg>`;
document
  .querySelectorAll("[data-icon]")
  .forEach((el) => (el.outerHTML = icon(el.dataset.icon)));
const escapeHTML = (value) =>
  String(value)
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;");
const money = (value) => Number(value).toLocaleString("vi-VN") + " đ";
const fold = (text) =>
  text
    .toLowerCase()
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .replaceAll("đ", "d")
    .trim();
const preview = new URLSearchParams(location.search).has("demo");
const demoRole = new URLSearchParams(location.search).get("demo");
const adminDemo = demoRole === "admin";
const customerDemo = demoRole === "customer";
const samples = [
  ["Cơm gà xối mỡ", 45000],
  ["Phở bò tái", 55000],
  ["Bánh mì thịt", 30000],
  ["Trà đào", 25000],
  ["Cơm tấm sườn trứng", 59000],
  ["Gỏi cuốn tôm thịt", 35000],
  ["Bún chả Hà Nội", 50000],
  ["Chả giò chiên", 39000],
  ["Cà phê sữa đá", 28000],
].map(([name, price], id) => ({ name, price, id }));
const groups = [
  ["Tất cả", "layout-grid"],
  ["Cơm", "cooking-pot", /^com\b/],
  ["Bún & Phở", "soup", /^(bun|pho|mi|hu tieu)\b/],
  ["Bánh mì", "sandwich", /^banh mi/],
  ["Ăn vặt", "salad", /^(goi|cha|nem|khoai|banh|snack|an vat)\b/],
  ["Đồ uống", "cup-soda", /^(tra|ca phe|nuoc|sinh to|sua|do uong|cafe)\b/],
];
function group(name) {
  const index = groups.findIndex(([, , pattern]) => pattern?.test(fold(name)));
  return index < 0 ? 0 : index;
}
function image(dish) {
  const name = fold(dish.name);
  const match = samples.find((sample) => fold(sample.name) === name);
  const index =
    match?.id ??
    { "com ga": 0, "pho bo": 1, "banh mi": 2, "com tam": 4, "bun cha": 6 }[
      name
    ];
  const fallback =
    index == null ? "shop/placeholder.svg" : "shop/" + index + ".webp";
  const url = /^(https?:\/\/|\/)/i.test(dish.imageUrl)
    ? dish.imageUrl
    : fallback;
  return `<img class="photo" loading="lazy" alt="" src="${escapeHTML(url)}" data-fallback="${fallback}">`;
}
document.addEventListener(
  "error",
  (event) => {
    const img = event.target;
    if (img.dataset?.fallback) {
      const url = img.dataset.fallback;
      delete img.dataset.fallback;
      img.src = url;
    }
  },
  true,
);
const dialog = $("dialog"),
  grid = $("#grid"),
  search = $("#search input"),
  sort = $("#sort");
let key = preview ? "demo-favorites" : "favorites";
let favorites = new Set(JSON.parse(localStorage.getItem(key) || "[]"));
let menu = [],
  category = 0,
  cart = preview ? JSON.parse(localStorage.getItem("demo-cart") || "[]") : [],
  token = preview ? null : sessionStorage.getItem("token");
let pending,
  busy = false,
  timer,
  ready = false;
function toast(message) {
  clearTimeout(timer);
  $("#toast").textContent = message;
  timer = setTimeout(() => ($("#toast").textContent = ""), 2600);
}
function render() {
  const saved = location.hash === "#saved";
  document.querySelectorAll("nav a").forEach((a) => {
    if (a.hash === (location.hash || "#home"))
      a.setAttribute("aria-current", "page");
    else a.removeAttribute("aria-current");
  });
  if (!ready) return;
  const q = fold(search.value);
  const items = menu.filter(
    (m) =>
      (!saved || favorites.has(m.id)) &&
      (!category || (preview ? group(m.name) : m.categoryId) === category) &&
      fold(m.name).includes(q),
  );
  if (sort.value === "az")
    items.sort((a, b) => a.name.localeCompare(b.name, "vi"));
  else if (sort.value)
    items.sort((a, b) => Number(sort.value) * (a.price - b.price));
  $(".sort span").textContent = sort.value
    ? sort.selectedOptions[0].text
    : "Sắp xếp";
  $("#heading").textContent = saved
    ? "Món yêu thích"
    : q
      ? "Kết quả tìm kiếm"
      : category
        ? preview
          ? groups[category][0]
          : catalog.find((c) => c.id === category)?.name
        : "Hôm nay ăn gì?";
  document
    .querySelectorAll("[data-group]")
    .forEach((b) =>
      b.setAttribute("aria-pressed", b.dataset.group == category),
    );
  grid.innerHTML =
    items
      .map(
        (
          m,
        ) => `<article><button class="dish" data-dish="${m.id}" aria-label="Xem ${escapeHTML(m.name)}">${image(m)}</button>
 <button class="heart" data-like="${m.id}" aria-pressed="${favorites.has(m.id)}" aria-label="Yêu thích ${escapeHTML(m.name)}">${icon("heart")}</button>
 <div><h3>${escapeHTML(m.name)}</h3>
 <div class="row"><span class="price">${money(m.price)}</span>
 <button class="add" ${canBuy() ? "" : "hidden"} data-add="${m.id}" aria-label="Thêm ${escapeHTML(m.name)} vào giỏ">${icon("plus")}</button></div></div></article>`,
      )
      .join("") ||
    `<div class="empty">${!menu.length ? "Bếp chưa có món nào." : saved && !favorites.size ? "Nhấn vào trái tim trên món bạn thích để lưu tại đây." : "Không tìm thấy món phù hợp."}<button class="primary" id="reset">Xem thực đơn</button></div>`;
}
function route() {
  if (!preview && switchPage()) return;
  category = 0;
  search.value = "";
  render();
  if (["#saved", "#menu"].includes(location.hash)) $("#menu").scrollIntoView();
  else window.scrollTo(0, 0);
}
window.onhashchange = route;
document.querySelectorAll("a").forEach(
  (a) =>
    (a.onclick = () => {
      if (location.hash === a.hash) route();
    }),
);
$("#categories").onclick = (e) => {
  const b = e.target.closest("button");
  if (b) {
    category = Number(b.dataset.group);
    search.value = "";
    render();
  }
};
search.oninput = render;
$("#search").onsubmit = (e) => {
  e.preventDefault();
  search.blur();
  $("#menu").scrollIntoView();
};
sort.onchange = render;
function show(title, content) {
  dialog.innerHTML = `<div class="row"><h2 id="title">${title}</h2><button class="round" id="close" aria-label="Đóng">${icon("x")}</button></div>${content}<div role="alert"></div>`;
  $("#close").onclick = () => dialog.close();
  if (!dialog.open) dialog.showModal();
  dialog.scrollTop = 0;
  $("#close").focus({ preventScroll: true });
}
async function api(path, method = "GET", body, envelope = false) {
  const headers = {};
  if (token) headers.Authorization = "Bearer " + token;
  const multipart = body instanceof FormData;
  if (body && !multipart) headers["Content-Type"] = "application/json";
  const res = await fetch("/api/" + path, {
    method,
    headers,
    body: multipart ? body : JSON.stringify(body),
    signal: AbortSignal.timeout(15000),
  });
  if (res.status === 404 && path === "payment/mock")
    throw Error("Máy chủ chưa bật thanh toán mô phỏng.");
  if (res.status === 404 && path === "cart" && method === "GET") return {};
  const result = await res.json().catch(() => null);
  if (!res.ok || !result) {
    if (res.status === 401 && token) {
      logout();
      dialog.close();
      throw Error("Phiên đăng nhập đã hết. Vui lòng đăng nhập lại.");
    }
    throw Error(
      result?.message || "Không thể kết nối với Bếp. Vui lòng thử lại.",
    );
  }
  return envelope ? result : result.data;
}
async function run(action) {
  if (busy) return;
  busy = true;
  document.body.setAttribute("aria-busy", "true");
  try {
    await action();
  } catch (error) {
    const message =
      error instanceof TypeError || error.name === "TimeoutError"
        ? "Kết nối bị gián đoạn. Hãy kiểm tra lại trước khi thử tiếp."
        : error.message;
    if (dialog.open) {
      const alert = $("[role=alert]");
      alert.textContent = message;
      alert.scrollIntoView({ block: "nearest" });
    } else toast(message);
  } finally {
    busy = false;
    document.body.removeAttribute("aria-busy");
  }
}
let isAdmin = false;
function update() {
  if (adminDemo) {
    $("#account span").textContent = "Quản trị";
    return;
  }
  const count = cart.reduce((sum, item) => sum + item.quantity, 0);
  $("#cart").hidden = !canBuy();
  $("#count").textContent = count;
  $("#viewCart").hidden = !count || !canBuy();
  $("#viewCart span").textContent = "Xem giỏ hàng (" + count + ")";
  $("#cart").setAttribute("aria-label", "Giỏ hàng, " + count + " món");
  $("#account span").textContent = customerDemo
    ? "Khách hàng"
    : token
      ? isAdmin
        ? "Quản trị"
        : "Tài khoản"
      : "Đăng nhập";
  if (preview) localStorage.setItem("demo-cart", JSON.stringify(cart));
}
function logout() {
  isAdmin = false;
  current = null;
  selectFavorites();
  hideAdmin();
  history.replaceState(null, "", "#home");
  render();
  sessionStorage.removeItem("token");
  token = null;
  cart = [];
  update();
}
async function refresh() {
  if (token) cart = (await api("cart")).cartItems || [];
  update();
}
function login(register = false) {
  if (preview) return demoAccount();
  if (token && current) return accountMenu();
  const field = (label, name, type, auto) =>
    `<label>${label}<input required name="${name}" type="${type}" autocomplete="${auto}" maxlength="${type === "password" ? 72 : 255}" ${register && type === "password" ? 'minlength="8"' : ""}></label>`;
  const title = register ? "Đăng ký" : "Đăng nhập";
  show(
    title,
    `<form id="auth">
 ${register ? field("Họ tên", "name", "text", "name") + field("Số điện thoại", "phoneNumber", "tel", "tel") + field("Địa chỉ", "address", "text", "street-address") : ""}
 ${field("Email", "email", "email", "email")}
 ${field(register ? "Mật khẩu (ít nhất 8 ký tự)" : "Mật khẩu", "password", "password", register ? "new-password" : "current-password")}
 <button class="primary">${title}</button></form><button class="link" id="switch">${register ? "Đã có tài khoản? Đăng nhập" : "Chưa có tài khoản? Đăng ký"}</button>`,
  );
  $("#switch").onclick = () => login(!register);
  $("#auth").onsubmit = (e) => {
    e.preventDefault();
    const data = Object.fromEntries(new FormData(e.target));
    run(async () => {
      if (register) await api("auth/register", "POST", data);
      const result = await api("auth/login", "POST", {
        email: data.email,
        password: data.password,
      });
      token = result.token;
      setUser(result.user);
      sessionStorage.setItem("token", token);
      dialog.close();
      update();
      if (isAdmin && pending == null) {
        location.hash = "#admin";
        await refresh();
        return;
      }
      if (pending === "ai") {
        pending = null;
        recommend();
        await refresh();
        return;
      }
      if (pending != null) {
        const id = pending;
        pending = null;
        await add(id);
      } else await refresh();
    });
  };
}
dialog.addEventListener("close", () => (pending = null));
$("#account").onclick = () => login();
async function add(id) {
  if (!canBuy()) throw Error("Tài khoản cần quyền USER để đặt món.");
  if (!preview && !token) {
    pending = id;
    login();
    return;
  }
  if (preview) {
    const item = cart.find((i) => i.id === id);
    if (item) item.quantity++;
    else cart.push({ id, menu: menu.find((m) => m.id === id), quantity: 1 });
  } else await api("cart/items", "POST", { menuId: id, quantity: 1 });
  await refresh();
  toast("Đã thêm vào giỏ • " + $("#count").textContent + " món");
}
grid.onclick = (e) => {
  const b = e.target.closest("button");
  if (!b) return;
  if (b.id === "reset") {
    location.hash = "#menu";
    route();
    return;
  }
  if (b.dataset.dish) return run(() => dishDetail(Number(b.dataset.dish)));
  if (b.hasAttribute("data-add")) return run(() => add(Number(b.dataset.add)));
  const id = Number(b.dataset.like);
  if (favorites.has(id)) favorites.delete(id);
  else favorites.add(id);
  localStorage.setItem(key, JSON.stringify([...favorites]));
  if (location.hash === "#saved") {
    render();
    (grid.querySelector("button") || search).focus({ preventScroll: true });
  } else b.setAttribute("aria-pressed", favorites.has(id));
};
function showCart() {
  let total = 0;
  const rows = cart
    .map(({ menu: m, quantity, pricePerUnit }, i) => {
      const cost = (pricePerUnit ?? m.price) * quantity;
      total += cost;
      return `<div class="row item">${image(m)}<div><b>${escapeHTML(m.name)}</b><br>${money(cost)}</div>
 <button class="round" aria-label="Giảm ${escapeHTML(m.name)}" data-change="-1" data-index="${i}">${icon("minus")}</button>${quantity}
 <button class="round" aria-label="Tăng ${escapeHTML(m.name)}" data-change="1" data-index="${i}">${icon("plus")}</button></div>`;
    })
    .join("");
  show(
    "Giỏ hàng",
    rows
      ? rows +
          (preview ? "" : cartOptions()) +
          `<div class="row total"><b>Tổng cộng</b><b>${money(total)}</b></div>
 ${preview ? "<p>Bản xem trước · Đơn hàng sẽ không được gửi.</p>" : ""}
 <button class="primary" id="checkout">${preview ? "Đặt thử" : "Xác nhận đặt món"}</button>`
      : '<p>Giỏ hàng đang trống.</p><button class="primary" id="browse">Chọn món</button>',
  );
  if (!rows) {
    $("#browse").onclick = () => {
      dialog.close();
      location.hash = "#menu";
      route();
    };
    return;
  }
  if (!preview) bindCart();
  dialog.querySelectorAll("[data-change]").forEach(
    (button) =>
      (button.onclick = () =>
        run(async () => {
          const { index, change } = button.dataset,
            item = cart[index];
          if (preview) {
            item.quantity += Number(change);
            cart = cart.filter((i) => i.quantity);
          } else if (change === "-1" && item.quantity === 1)
            await api("cart/items/" + item.id, "DELETE");
          else
            await api(
              "cart/items/" +
                (change === "1" ? "increment/" : "decrement/") +
                item.menu.id,
              "PUT",
            );
          await refresh();
          if (dialog.open) {
            showCart();
            (
              dialog.querySelector(
                `[data-change="${change}"][data-index="${index}"]`,
              ) || $("#close")
            ).focus({ preventScroll: true });
          }
        })),
  );
  $("#checkout").onclick = () =>
    run(async () => {
      const order = preview ? null : await api("orders/checkout", "POST");
      if (preview) {
        const orders = demoOrders();
        orders.unshift({
          id: orders[0].id + 1,
          items: cart.map((i) => i.menu.name + " × " + i.quantity).join(", "),
          total,
          step: 0,
          mine: true,
        });
        saveDemoOrders(orders);
      }
      cart = [];
      update();
      if (!preview) return orderDetail(order, false, true);
      show("Đã đặt thử", "<p>Đây là đơn mẫu. Bếp chưa nhận đơn thật.</p>");
    });
}
$("#cart").onclick = () =>
  run(async () => {
    await refresh();
    showCart();
  });
$("#viewCart").onclick = $("#cart").onclick;
async function init() {
  update();
  if (adminDemo) return openDemoAdmin();
  try {
    if (preview) {
      menu = samples;
      $("#categories").innerHTML = groups
        .map(
          ([label, name], i) =>
            `<button data-group="${i}">${icon(name)}${label}</button>`,
        )
        .join("");
      $("footer").textContent = "Bản xem trước • Thực đơn và giá minh họa";
    } else {
      $("#askAI").hidden = false;
      if (token)
        await run(async () => {
          setUser(await api("users/account"));
          await refresh();
        });
      await loadCatalog();
    }
    ready = true;
    render();
    if (isAdmin && !location.hash) location.hash = "#admin";
    else if (location.hash) route();
  } catch {
    grid.innerHTML =
      '<div class="empty">Chưa tải được thực đơn.<button class="primary" id="retry">Thử lại</button></div>';
    $("#retry").onclick = (e) => {
      e.stopPropagation();
      grid.textContent = "Đang tải…";
      init();
    };
  }
}
// Only local sample data is shared between the two preview roles.
function demoOrders() {
  return (
    JSON.parse(localStorage.getItem("demo-orders") || "null") ?? [
      {
        id: 102,
        items: "Cơm gà xối mỡ × 1, Trà đào × 1",
        total: 70000,
        step: 0,
        mine: true,
      },
      { id: 101, items: "Phở bò tái × 2", total: 110000, step: 1, mine: false },
    ]
  );
}
function saveDemoOrders(orders) {
  localStorage.setItem("demo-orders", JSON.stringify(orders));
}
function orderCards() {
  const states = ["Chờ xác nhận", "Đã xác nhận", "Đang giao", "Đã giao"];
  const actions = ["Xác nhận đơn", "Giao hàng", "Hoàn tất"];
  return demoOrders()
    .filter((o) => adminDemo || o.mine)
    .map(
      (o) =>
        `<article class="demo-order">
      <div class="row"><b>Đơn #${escapeHTML(o.id)}</b><span>${states[o.step]}</span></div>
      <p>${escapeHTML(o.items)}</p><b>${money(o.total)}</b>
      ${adminDemo && o.step < 3 ? `<button class="primary" data-advance="${Number(o.id)}">${actions[o.step]}</button>` : ""}
    </article>`,
    )
    .join("");
}
function demoAccount() {
  show(
    customerDemo ? "Đơn của tôi" : "Tài khoản dùng thử",
    `<p>Dữ liệu mẫu chỉ lưu trên trình duyệt này.</p>
    ${customerDemo ? orderCards() : ""}
    ${customerDemo ? "" : '<a class="primary" href="?demo=customer">Khách hàng</a>'}
    ${adminDemo ? "" : '<a class="primary" href="?demo=admin">Quản trị viên</a>'}
    ${customerDemo || adminDemo ? '<a href="?demo">Đăng xuất</a>' : ""}`,
  );
}
function openDemoAdmin() {
  document.body.classList.add("demo-admin");
  document.title = "Quản lý đơn hàng • Bếp Nhà";
  $(".logo").href = "?demo=admin";
  $("main").innerHTML = `<div class="toolbar"><h2>Quản lý đơn hàng</h2>
    <a class="primary" href="?demo=customer">Thử làm khách hàng</a></div>
    <p>Bản dùng thử · Chỉ cập nhật đơn mẫu trên trình duyệt này.</p>
    <section id="orders"></section>`;
  const list = $("#orders");
  const draw = () => (list.innerHTML = orderCards());
  draw();
  list.onclick = (e) => {
    const button = e.target.closest("[data-advance]");
    if (!button) return;
    const orders = demoOrders();
    const order = orders.find((o) => o.id === Number(button.dataset.advance));
    if (!order || order.step >= 3) return;
    order.step++;
    saveDemoOrders(orders);
    draw();
    toast("Đã cập nhật đơn #" + order.id);
  };
  window.onhashchange = null;
}
window.addEventListener("storage", (event) => {
  if (event.key !== "demo-orders") return;
  if (adminDemo) $("#orders").innerHTML = orderCards();
  if (customerDemo && dialog.open && $("#title").textContent === "Đơn của tôi")
    demoAccount();
});
