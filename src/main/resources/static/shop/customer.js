let current = null,
  catalog = [];
const esc = escapeHTML;
function selectFavorites() {
  key = current ? "favorites-" + current.id : "favorites";
  favorites = new Set(JSON.parse(localStorage.getItem(key) || "[]"));
}
function setUser(user) {
  current = user;
  isAdmin = user.roles?.includes("ADMIN") ?? false;
  selectFavorites();
  update();
  render();
}
const canBuy = () => preview || !current || current.roles?.includes("USER");
async function loadCatalog() {
  [menu, catalog] = await Promise.all([api("menu"), api("categories")]);
  const categories = [{ id: 0, name: "Tất cả" }, ...catalog];
  $("#categories").innerHTML = categories
    .map((c) => {
      const symbol = c.id === 0 ? "layout-grid" : groups[group(c.name)]?.[1];
      return `<button data-group="${c.id}">${icon(symbol === "layout-grid" && c.id ? "utensils" : symbol)}${esc(c.name)}</button>`;
    })
    .join("");
  if (!categories.some((c) => c.id === category)) category = 0;
  render();
}
function accountMenu() {
  show(
    isAdmin ? "Quản trị viên" : "Tài khoản",
    `
 <p><strong>${esc(current.name)}</strong><br>${esc(current.email)}</p>
 ${isAdmin ? '<a id="manage" class="primary" href="#admin">Trang quản trị</a>' : ""}
 <button class="option" id="profile">${icon("user-round")} Hồ sơ cá nhân</button>
 <button class="option" id="liveOrders">${icon("shopping-bag")} Đơn của tôi</button>
 <button class="option" id="receipt">${icon("search")} Tra cứu giao dịch</button>
 <button class="link" id="logout">Đăng xuất</button>`,
  );
  if (isAdmin) $("#manage").onclick = () => dialog.close();
  $("#profile").onclick = () => profile();
  $("#liveOrders").onclick = () => run(myOrders);
  $("#receipt").onclick = () => lookupPayment();
  $("#logout").onclick = () => {
    dialog.close();
    logout();
    window.scrollTo(0, 0);
  };
}
function field(name, label, value = "", attrs = "required") {
  return `<label>${label}<input name="${name}" maxlength="255" value="${esc(value ?? "")}" ${attrs}></label>`;
}
function onSubmit(id, callback) {
  $(id).onsubmit = (e) => {
    e.preventDefault();
    const data = new FormData(e.currentTarget);
    run(() => callback(data));
  };
}
function profile(backToCart = false) {
  const u = current;
  show(
    "Hồ sơ cá nhân",
    `<form id="profileForm">
 ${/^https?:\/\//.test(u.profileUrl) ? `<img class="avatar" alt="Ảnh đại diện" src="${esc(u.profileUrl)}">` : ""}
 ${field("name", "Họ tên", u.name)}${field("email", "Email", u.email, 'type="email" required')}
 ${field("phoneNumber", "Điện thoại", u.phoneNumber, 'type="tel" required')}${field("address", "Địa chỉ giao hàng", u.address)}
 <label>Ảnh đại diện (JPEG, PNG, WebP · tối đa 5 MB)<input id="profileImageFile" type="file" name="imageFile" accept="image/jpeg,image/png,image/webp"></label><img id="profileImagePreview" class="avatar" alt="Xem trước ảnh" src="${esc(u.profileUrl || "shop/placeholder.svg")}">
 <label>Mật khẩu mới (nếu muốn đổi)<input type="password" name="password" minlength="8" maxlength="72" autocomplete="new-password"></label>
 <label>Mật khẩu hiện tại khi đổi email hoặc mật khẩu<input type="password" name="currentPassword" maxlength="72" autocomplete="current-password"></label>
 <button class="primary">Lưu thay đổi</button></form>
 <button class="link" id="disable">Vô hiệu hóa tài khoản</button>`,
  );
  $("#profileImageFile").onchange = (event) => {
    const file = event.target.files[0];
    if (file && file.size <= 5242880) $("#profileImagePreview").src = URL.createObjectURL(file);
  };
  onSubmit("#profileForm", async (data) => {
    const emailChanged = data.get("email").trim().toLowerCase() !== u.email;
    if ((emailChanged || data.get("password")) && !data.get("currentPassword"))
      throw Error("Hãy nhập mật khẩu hiện tại.");
    if (data.get("imageFile").size > 5242880) throw Error("Ảnh vượt quá 5 MB.");
    if (!data.get("imageFile").size) data.delete("imageFile");
    for (const name of ["password", "currentPassword"])
      if (!data.get(name)) data.delete(name);
    const user = await api("users/update", "PUT", data);
    if (emailChanged) {
      logout();
      login();
      $("[role=alert]").textContent = "Đã đổi email. Hãy đăng nhập lại.";
      return;
    }
    setUser(user);
    if (backToCart) showCart();
    else {
      dialog.close();
      toast("Đã cập nhật hồ sơ");
    }
  });
  $("#disable").onclick = () =>
    run(async () => {
      if (!confirm("Vô hiệu hóa tài khoản? Bạn sẽ không thể đăng nhập lại."))
        return;
      await api("users/deactivate", "DELETE");
      dialog.close();
      logout();
      toast("Tài khoản đã được vô hiệu hóa");
    });
}
const score = (value) =>
  `<span class="score">${icon("star")}${Number(value).toLocaleString("vi-VN", { maximumFractionDigits: 1 })}/10</span>`;
const reviewCard = (r) =>
  `<div class="review"><div class="row"><strong>${esc(r.username || "Khách hàng")}</strong>${score(r.rating)}</div><small>${dateText(r.createdAt)}</small>${r.comment ? `<p>${esc(r.comment)}</p>` : ""}</div>`;
async function loadReviews(id, box) {
  const draw = (html) => {
    if (box.isConnected) box.innerHTML = "<h3>Đánh giá</h3>" + html;
  };
  draw("<p>Đang tải đánh giá…</p>");
  try {
    const [average, reviews] = await Promise.all([
      api("reviews/menu-item/rating/" + id),
      api("reviews/menu-item/" + id),
    ]);
    if (!reviews.length) return draw("<p>Chưa có đánh giá nào.</p>");
    const more = reviews.length - 5;
    draw(
      `<p>${score(average)} · ${reviews.length} đánh giá</p>${reviews.slice(0, 5).map(reviewCard).join("")}${more > 0 ? `<button class="link" data-more>Xem thêm ${more} đánh giá</button>` : ""}`,
    );
    const button = box.querySelector("[data-more]");
    if (button)
      button.onclick = () => {
        button.insertAdjacentHTML(
          "beforebegin",
          reviews.slice(5).map(reviewCard).join(""),
        );
        // Giữ vị trí bàn phím ở đánh giá đầu tiên vừa mở.
        const next = box.querySelectorAll(".review")[5];
        button.remove();
        next.tabIndex = -1;
        next.focus();
      };
  } catch {
    // Đánh giá lỗi không chặn việc xem hoặc đặt món.
    draw(
      '<p>Chưa tải được đánh giá.</p><button class="link" data-retry>Thử lại</button>',
    );
    const retry = box.querySelector("[data-retry]");
    if (retry) retry.onclick = () => loadReviews(id, box);
  }
}
async function dishDetail(id) {
  const m = preview ? menu.find((x) => x.id === id) : await api("menu/" + id);
  show(
    esc(m.name),
    `${image(m)}<p>${esc(m.description || catalog.find((c) => c.id === m.categoryId)?.name || "")}</p>
 <b class="price">${money(m.price)}</b>
 ${canBuy() ? '<button class="primary" id="buy">Thêm vào giỏ</button>' : ""}
 ${preview ? "" : '<section id="reviews" aria-live="polite"></section>'}`,
  );
  if ($("#buy")) $("#buy").onclick = () => run(() => buyFromDialog(id));
  if (!preview) loadReviews(id, $("#reviews"));
}
async function buyFromDialog(id) {
  if (!token && !preview) {
    pending = id;
    login();
    return;
  }
  await add(id);
  dialog.close();
}
$("#askAI").onclick = () => {
  if (!token) {
    pending = "ai";
    login();
    return;
  }
  recommend();
};
function recommendationMessage(meta) {
  if (meta?.source === "RANDOM") return "Bếp đã chọn ngẫu nhiên từ thực đơn.";
  if (meta?.source === "AI") return "Gemini đã chọn các món sau cho bạn.";
  if (meta?.source !== "BEST_SELLERS") return "Chưa có món phù hợp. Hãy thử mô tả khác.";
  const reasons = {
    MISSING_KEY: "Máy chủ chưa được cấp khóa Gemini.",
    NO_TAGS: "Hãy thử nêu tên món hoặc cho phép Gemini đọc cả câu.",
    BAD_REQUEST: "Gemini từ chối yêu cầu. Cần kiểm tra khóa và cấu hình.",
    ACCESS_DENIED: "Gemini từ chối quyền truy cập.",
    MODEL_NOT_FOUND: "Không tìm thấy mô hình Gemini đã cấu hình.",
    RATE_LIMIT: "Gemini đã chạm giới hạn sử dụng. Vui lòng thử lại sau.",
    CONNECTION_ERROR: "Kết nối đến Gemini bị gián đoạn hoặc quá thời gian chờ.",
    INVALID_RESPONSE: "Gemini chưa trả về danh sách món hợp lệ.",
  };
  return (reasons[meta.reason] || "Gemini tạm thời chưa khả dụng.") + " Bếp gợi ý các món bán chạy.";
}
function recommend() {
  show(
    "Gợi ý món với AI",
    `<form id="suggest">
 <label>Hôm nay bạn muốn ăn gì?<textarea name="prompt" required maxlength="300" rows="3" placeholder="Ví dụ: Thích cơm gà, ít cay, ít dầu"></textarea></label>
 <div class="chips">${["Chọn ngẫu nhiên 1 món", "Món ăn nhẹ", "Cơm ít cay", "Bún bò"].map((q) => `<button type="button">${q}</button>`).join("")}</div>
 <label class="share-prompt"><input type="checkbox" name="sharePrompt" checked>Gửi toàn bộ câu hỏi cho Gemini</label>
 <small>Không nhập thông tin cá nhân. “Chọn ngẫu nhiên 1 món” không cần Gemini.</small>
 <button class="primary">Gợi ý cho tôi</button></form>
 <div id="suggestions" aria-live="polite"></div>`,
  );
  const box = $("#suggestions"),
    input = $("#suggest textarea");
  const share = $("#suggest [name=sharePrompt]");
  const shareKey = "share-prompt-" + current.id;
  share.checked = localStorage.getItem(shareKey) !== "false";
  share.onchange = () => localStorage.setItem(shareKey, String(share.checked));
  input.focus();
  dialog.querySelectorAll(".chips button").forEach(
    (b) =>
      (b.onclick = () => {
        input.value = b.textContent;
        input.focus();
      }),
  );
  onSubmit("#suggest", async (data) => {
    const prompt = data.get("prompt").trim();
    if (!prompt) throw Error("Hãy mô tả món bạn muốn ăn.");
    box.textContent = "Đang tìm món phù hợp…";
    $("[role=alert]").textContent = "";
    let result;
    try {
      const sharePrompt = data.has("sharePrompt");
      // Chọn nhanh ngay trên thực đơn đã tải, kể cả khi backend chưa bật AI.
      const quickPick = /^(?:chon |lay )?(?:ngau nhien|random)(?: cho (?:toi|minh))?(?: (?:1|mot) mon)?$/.test(
        fold(prompt).replace(/[^a-z0-9]+/g, " ").trim(),
      );
      if (quickPick && menu.length) {
        const last = box.dataset.last;
        const pool = menu.length > 1 ? menu.filter((m) => String(m.id) !== last) : menu;
        const dish = pool[Math.floor(Math.random() * pool.length)];
        box.dataset.last = dish.id;
        result = { meta: { source: "RANDOM" }, data: [dish] };
      } else {
        result = await api("menu/recommendations", "POST", { prompt, sharePrompt }, true);
      }
    } finally {
      box.textContent = "";
    }
    if (!box.isConnected) return;
    box.innerHTML =
      `<p>${esc(recommendationMessage(result.meta))}</p>` +
      (result.meta?.source === "RANDOM" ? '<button type="submit" form="suggest" class="link">Chọn lại</button>' : "") +
      result.data
        .map(
          (m) =>
            `<div class="row item">${image(m)}<div><strong>${esc(m.name)}</strong><br>${money(m.price)}</div>${canBuy() ? `<button class="add" aria-label="Thêm ${esc(m.name)}" data-buy="${m.id}">${icon("plus")}</button>` : ""}</div>`,
        )
        .join("");
    box
      .querySelectorAll("[data-buy]")
      .forEach(
        (b) =>
          (b.onclick = () => run(() => buyFromDialog(Number(b.dataset.buy)))),
      );
  });
}
function cartOptions() {
  return `<button class="link" id="clearCart">Xóa tất cả</button>
 <p>Giao tới <b>${esc(current?.address || "Chưa nhập địa chỉ")}</b><br>${esc(current?.phoneNumber || "")}</p>
 <button class="link" id="editAddress">Đổi địa chỉ giao hàng</button>`;
}
function bindCart() {
  $("#editAddress").onclick = () => profile(true);
  $("#clearCart").onclick = () =>
    run(async () => {
      if (!confirm("Xóa tất cả món trong giỏ?")) return;
      await api("cart", "DELETE");
      cart = [];
      update();
      showCart();
    });
  if (!canBuy()) $("#checkout").hidden = true;
}
const orderStates = {
  INITIALIZED: "Chờ xác nhận",
  CONFIRMED: "Đã xác nhận",
  ON_THE_WAY: "Đang giao",
  DELIVERED: "Đã giao",
  CANCELLED: "Đã hủy",
  FAILED: "Thất bại",
};
const payStates = {
  PENDING: "Chưa thanh toán",
  PROCESSING: "Đang xử lý",
  COMPLETED: "Đã thanh toán",
  FAILED: "Thất bại",
  REFUNDED: "Đã hoàn tiền",
};
const dateText = (s) => (s ? new Date(s).toLocaleString("vi-VN") : "");
const badge = (code, states) =>
  `<span class="badge ${esc(code)}">${states[code] || "Chưa rõ"}</span>`;
async function myOrders() {
  const list = await api("orders/my-orders");
  if (!dialog.open) return;
  show(
    "Đơn của tôi",
    list
      .map(
        (o) =>
          `<button class="option order" data-order="${o.id}"><span>#${o.id} · ${money(o.totalAmount)}<small>${dateText(o.orderDate)}</small></span>${badge(o.orderStatus, orderStates)}</button>`,
      )
      .join("") || "<p>Bạn chưa đặt món nào.</p>",
  );
  dialog
    .querySelectorAll("[data-order]")
    .forEach(
      (b) =>
        (b.onclick = () =>
          run(async () =>
            orderDetail(await api("orders/" + b.dataset.order), false),
          )),
    );
}
async function reviewDish(order, item) {
  // Mỗi món trong một đơn chỉ được đánh giá một lần.
  const reviews = await api("reviews/menu-item/" + item.menuId);
  const existing = reviews.find((r) => r.orderId === order.id);
  if (!dialog.open) return;
  if (existing) return showReview("Đánh giá của bạn", existing, order);
  show(
    "Đánh giá món ăn",
    `<p><strong>${esc(item.menu?.name || "Món #" + item.menuId)}</strong><br>Đơn #${order.id}</p>
 <form id="reviewForm">
 <fieldset class="rating"><legend>Điểm của bạn</legend>
 <div>${Array.from({ length: 10 }, (_, i) => `<label><input type="radio" name="rating" value="${i + 1}" required><span>${i + 1}</span></label>`).join("")}</div>
 <small>1 là rất tệ, 10 là tuyệt vời</small></fieldset>
 <label>Nhận xét (không bắt buộc)<textarea name="comment" maxlength="500" rows="4" aria-describedby="commentCount"></textarea></label>
 <small id="commentCount">0/500 ký tự</small>
 <button class="primary">Gửi đánh giá</button></form>
 <button class="link" id="return">Trở lại đơn</button>`,
  );
  $("#return").onclick = () => orderDetail(order);
  $("#reviewForm textarea").oninput = (e) =>
    ($("#commentCount").textContent = e.target.value.length + "/500 ký tự");
  onSubmit("#reviewForm", async (data) => {
    $("[role=alert]").textContent = "";
    const review = await api("reviews", "POST", {
      orderId: order.id,
      menuId: item.menuId,
      rating: Number(data.get("rating")),
      comment: data.get("comment").trim() || null,
    });
    if (dialog.open) showReview("Cảm ơn bạn đã đánh giá", review, order);
  });
}
function showReview(title, review, order) {
  show(
    title,
    `<p>${esc(review.menuName || "")} · Đơn #${order.id}</p>${reviewCard(review)}<button class="primary" id="return">Trở lại đơn</button>`,
  );
  $("#return").onclick = () => orderDetail(order);
}
function orderDetail(order, admin = false, placed = false) {
  const reviewable = !admin && order.orderStatus === "DELIVERED";
  const payable =
    !admin &&
    order.paymentStatus === "PENDING" &&
    !["FAILED", "CANCELLED"].includes(order.orderStatus);
  show(
    (placed ? "Đặt thành công · #" : "Đơn #") + order.id,
    `
 <p>${dateText(order.orderDate)}</p>${badge(order.orderStatus, orderStates)} ${badge(order.paymentStatus, payStates)}
 ${admin && order.user ? `<p>${esc(order.user.name)} · ${esc(order.user.phoneNumber || "")}<br>${esc(order.user.address || "")}</p>` : ""}
 ${(order.orderItems || []).map((i) => `<button class="option order" data-line="${i.id}">${esc(i.menu?.name || "Món #" + i.menuId)} × ${i.quantity}<b>${money(i.subtotal)}</b></button>${reviewable ? `<button class="link rate" data-rate="${i.id}" aria-label="Đánh giá ${esc(i.menu?.name || "món #" + i.menuId)}">${icon("star")}Đánh giá</button>` : ""}`).join("")}
 <div class="row total"><b>Tổng tiền</b><b class="price">${money(order.totalAmount)}</b></div>
 ${payable ? '<button id="pay" class="primary">Thanh toán mô phỏng</button>' : ""}
 ${admin ? "" : '<button class="link" id="history">Đơn của tôi</button>'}`,
  );
  if (!admin) $("#history").onclick = () => run(myOrders);
  dialog.querySelectorAll("[data-rate]").forEach(
    (b) =>
      (b.onclick = () =>
        run(() =>
          reviewDish(
            order,
            order.orderItems.find((i) => i.id === Number(b.dataset.rate)),
          ),
        )),
  );
  dialog.querySelectorAll("[data-line]").forEach(
    (b) =>
      (b.onclick = () =>
        run(async () => {
          const i = await api("orders/order-item/" + b.dataset.line);
          show(
            "Chi tiết món",
            `<p>${esc(i.menu?.name || "Món #" + i.menuId)}</p><p>${i.quantity} × ${money(i.pricePerUnit)} = ${money(i.subtotal)}</p><button class="primary" id="return">Trở lại đơn</button>`,
          );
          $("#return").onclick = () => orderDetail(order, admin);
        })),
  );
  if (payable)
    $("#pay").onclick = () => {
      show(
        "Thanh toán mô phỏng",
        `<p>Đơn #${order.id} · ${money(order.totalAmount)}</p><p>Không trừ tiền thật. Kết quả được lưu và không thể thay đổi.</p>
 <button class="primary" id="success">Mô phỏng thành công</button><button class="link" id="failure">Mô phỏng thất bại</button>`,
      );
      for (const success of [true, false])
        $(success ? "#success" : "#failure").onclick = () =>
          run(async () => {
            const result = await api("payment/mock", "POST", {
              orderId: order.id,
              success,
            });
            receipt(result);
          });
    };
}
function receipt(p) {
  show(
    "Giao dịch mô phỏng",
    `<p>Đơn #${p.orderId} · ${money(p.amount)}</p>${badge(p.paymentStatus, payStates)}<p>${p.paymentId ? "ID thanh toán #" + p.paymentId + "<br>" : ""}Mã giao dịch<br>${esc(p.transactionId)}</p>`,
  );
}
function lookupPayment() {
  show(
    "Tra cứu giao dịch",
    `<form id="lookup">${field("id", "ID thanh toán (số)", "", 'required type="number" min="1"')}<button class="primary">Tra cứu</button></form>`,
  );
  onSubmit("#lookup", async (data) =>
    receipt(await api("payment/" + Number(data.get("id")))),
  );
}
