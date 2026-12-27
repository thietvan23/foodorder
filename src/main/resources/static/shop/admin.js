const workspace = $("#workspace");
const pages = {
  overview: ["Tổng quan", "layout-grid"],
  orders: ["Đơn hàng", "shopping-bag"],
  menu: ["Món ăn", "utensils"],
  categories: ["Danh mục", "cooking-pot"],
  users: ["Người dùng", "user-round"],
  roles: ["Vai trò", "check"],
  payments: ["Giao dịch", "arrow-up-down"],
};
let pageVersion = 0;
function hideAdmin() {
  pageVersion++;
  workspace.hidden = true;
  workspace.replaceChildren();
  document.body.classList.remove("managing");
  document.title = "Bếp Nhà • Đặt món online";
}
function switchPage() {
  if (!location.hash.startsWith("#admin")) {
    hideAdmin();
    return false;
  }
  if (!isAdmin) {
    hideAdmin();
    history.replaceState(null, "", "#home");
    toast("Bạn cần quyền quản trị để mở trang này.");
    return false;
  }
  const section = location.hash.split("/")[1];
  adminPage(Object.hasOwn(pages, section) ? section : "overview");
  return true;
}
async function adminPage(section, page = 0, status = "") {
  if (!isAdmin) return;
  const version = ++pageVersion;
  const title = pages[section][0];
  workspace.hidden = false;
  document.body.classList.add("managing");
  document.title = title + " • Quản trị Bếp Nhà";
  workspace.innerHTML = `<div class="console wrap"><aside><strong>Quản trị</strong>
 ${Object.entries(pages)
   .map(
     ([id, [name, symbol]]) =>
       `<a ${section === id ? 'aria-current="page"' : ""} href="#admin/${id}">${icon(symbol)}${name}</a>`,
   )
   .join("")}
 <a href="#home">${icon("arrow-right")} Về cửa hàng</a></aside>
 <div class="panel"><div class="row"><h1>${title}</h1><button id="reload">Làm mới</button></div>
 <div id="panelBody" aria-live="polite">Đang tải…</div></div></div>`;
  $("#reload").onclick = () => adminPage(section, page, status);
  const panel = $("#panelBody");
  const query = section === "overview" ? "orders" : section;
  const endpoints = {
    orders:
      "orders/all?page=" +
      page +
      "&size=" +
      (section === "overview" ? 5 : 10) +
      (status ? "&orderStatus=" + status : ""),
    menu: "menu",
    categories: "categories",
    roles: "roles",
    payments: "payment/all",
    users: "users/all",
  };
  try {
    const [result, count, dishes, types] = await Promise.all([
      api(endpoints[query]),
      ...(section === "overview"
        ? [api("orders/unique-customers"), api("menu"), api("categories")]
        : []),
    ]);
    if (pageVersion !== version) return;
    const rows = query === "orders" ? result.content : result;
    const editable = ["roles", "categories", "menu"].includes(query);
    const summary = section === "overview";
    panel.innerHTML =
      (summary
        ? `<div class="metrics">${[
            [result.totalElements, "Tổng đơn hàng", "orders"],
            [count, "Khách đã đặt", "users"],
            [dishes.length, "Món ăn", "menu"],
            [types.length, "Danh mục", "categories"],
          ]
            .map(
              ([n, label, target]) =>
                `<a href="#admin/${target}">${label}<b>${n}</b></a>`,
            )
            .join(
              "",
            )}</div><div class="row"><h2>Đơn gần đây</h2><a href="#admin/orders">Tất cả đơn</a></div>`
        : `<div class="tools">${
            query === "orders"
              ? `<select aria-label="Trạng thái đơn" id="filter"><option value="">Tất cả trạng thái</option>${Object.entries(
                  orderStates,
                )
                  .map(
                    ([k, label]) =>
                      `<option value="${k}" ${status === k ? "selected" : ""}>${label}</option>`,
                  )
                  .join("")}</select>`
              : '<input type="search" id="find" aria-label="Tìm trong danh sách" placeholder="Tìm trong danh sách…">'
          }
 ${editable ? `<button class="primary" id="create">${icon("plus")}Thêm ${title.toLowerCase()}</button>` : ""}
 ${query === "payments" ? '<button class="primary" id="lookupId">Tra cứu ID</button>' : ""}</div>`) +
      (query === "payments" ? "<p>Giao dịch thanh toán mô phỏng</p>" : "") +
      (query === "roles"
        ? "<p>USER và ADMIN là hai vai trò hệ thống. Tạo tên vai trò mới không cấp thêm quyền.</p>"
        : "") +
      '<div id="records"></div>' +
      (!summary && result.totalPages > 1
        ? `<div class="row pager"><button id="prevPage" ${page === 0 ? "disabled" : ""}>Trang trước</button>${page + 1} / ${result.totalPages}<button id="nextPage" ${page + 1 === result.totalPages ? "disabled" : ""}>Trang sau</button></div>`
        : "");
    const draw = (needle = "") => {
      const filtered = rows.filter(
        (r) =>
          !needle ||
          fold(
            [
              r.name,
              r.email,
              r.role,
              r.description,
              r.phoneNumber,
              r.transactionId,
              r.orderId,
              r.id,
              r.roles?.join(" "),
            ].join(" "),
          ).includes(fold(needle)),
      );
      $("#records").innerHTML = filtered.length
        ? tableFor(query, filtered, summary)
        : '<div class="empty">Không có dữ liệu phù hợp.</div>';
    };
    draw();
    if ($("#find")) $("#find").oninput = (e) => draw(e.target.value);
    if ($("#filter"))
      $("#filter").onchange = (e) => adminPage(section, 0, e.target.value);
    if ($("#prevPage")) {
      $("#prevPage").onclick = () => adminPage(section, page - 1, status);
      $("#nextPage").onclick = () => adminPage(section, page + 1, status);
    }
    if (editable) $("#create").onclick = () => run(() => editor(query));
    if ($("#lookupId")) $("#lookupId").onclick = lookupPayment;
    $("#records").onclick = (e) => {
      const button = e.target.closest("button");
      if (!button) return;
      const { op, id } = button.dataset;
      const row = rows.find((r) => (r.id ?? r.orderId) === Number(id));
      run(async () => {
        if (op === "view")
          return orderDetail(await api("orders/" + row.id), true);
        if (op === "receipt")
          return receipt(
            row.paymentId ? await api("payment/" + row.paymentId) : row,
          );
        if (op === "edit") return editor(query, row);
        if (op === "remove") {
          if (
            !confirm(
              "Xóa " +
                (row.name || row.role) +
                "? Thao tác này không thể hoàn tác.",
            )
          )
            return;
          await api(query + "/" + row.id, "DELETE");
          await loadCatalog();
        } else {
          if (
            !confirm("Đổi đơn #" + row.id + " sang “" + orderStates[op] + "”?")
          )
            return;
          await api("orders/update", "PUT", { id: row.id, orderStatus: op });
        }
        if (pageVersion === version)
          await adminPage(
            section,
            page && rows.length === 1 && status ? page - 1 : page,
            status,
          );
        toast("Đã cập nhật");
      });
    };
  } catch (error) {
    if (version === pageVersion)
      panel.textContent = error.message || "Không tải được dữ liệu.";
  }
}
function tableFor(kind, rows, summary) {
  const columns = {
    orders: ["Đơn hàng", "Khách hàng", "Tổng tiền", "Trạng thái", "Thao tác"],
    users: ["Tài khoản", "Liên hệ", "Quyền", "Trạng thái"],
    categories: ["Tên danh mục", "Mô tả", "Thao tác"],
    menu: ["Món ăn", "Danh mục", "Đơn giá", "Thao tác"],
    roles: ["Vai trò", "Thao tác"],
    payments: ["Mã giao dịch", "Đơn", "Số tiền", "Kết quả", "Chi tiết"],
  };
  const headers = columns[kind];
  function cells(r) {
    const btn = (op, text) =>
      `<button data-op="${op}" data-id="${r.id ?? r.orderId}">${text}</button>`;
    const actions = btn("edit", "Sửa") + btn("remove", "Xóa");
    switch (kind) {
      case "orders": {
        const next = {
          INITIALIZED: ["CONFIRMED", "Xác nhận"],
          CONFIRMED: ["ON_THE_WAY", "Giao hàng"],
          ON_THE_WAY: ["DELIVERED", "Hoàn tất"],
        }[r.orderStatus];
        const change =
          next && !summary
            ? btn(...next) +
              (["INITIALIZED", "CONFIRMED"].includes(r.orderStatus)
                ? btn("CANCELLED", "Hủy")
                : "")
            : "";
        return [
          "#" + r.id + "<small>" + dateText(r.orderDate) + "</small>",
          esc(r.user?.name || "—"),
          money(r.totalAmount) +
            "<small>" +
            payStates[r.paymentStatus] +
            "</small>",
          badge(r.orderStatus, orderStates),
          btn("view", "Xem") + change,
        ];
      }
      case "users":
        return [
          esc(r.name) + "<small>" + esc(r.email) + "</small>",
          esc(r.phoneNumber || "—") +
            "<small>" +
            esc(r.address || "") +
            "</small>",
          esc(r.roles?.join(", ") || "—"),
          r.isActive ? "Hoạt động" : "Đã khóa",
        ];
      case "menu":
        return [
          `<span class="thumb">${image(r)}${esc(r.name)}</span>`,
          esc(catalog.find((c) => c.id === r.categoryId)?.name || "—"),
          money(r.price),
          actions,
        ];
      case "categories":
        return [esc(r.name), esc(r.description || "—"), actions];
      case "roles":
        return [
          esc(r.role),
          ["USER", "ADMIN"].includes(r.role) ? "Mặc định" : actions,
        ];
      case "payments":
        return [
          esc(r.transactionId),
          "#" + r.orderId,
          money(r.amount),
          badge(r.paymentStatus, payStates),
          btn("receipt", "Xem"),
        ];
    }
  }
  return `<table><thead><tr>${headers.map((h) => `<th>${h}</th>`).join("")}</tr></thead><tbody>${rows
    .map(
      (r) =>
        `<tr>${cells(r)
          .map(
            (cell, i) =>
              `<td data-label="${headers[i]}"><div>${cell}</div></td>`,
          )
          .join("")}</tr>`,
    )
    .join("")}</tbody></table>`;
}
async function editor(kind, row) {
  const dish = kind === "menu";
  const record =
    row && kind !== "roles" ? await api(kind + "/" + row.id) : row || {};
  if (dish) catalog = await api("categories");
  if (dish && !catalog.length)
    throw Error("Hãy tạo danh mục trước khi thêm món.");
  const fields =
    kind === "roles"
      ? field("role", "Tên vai trò", record.role)
      : field("name", "Tên", record.name) +
        `<label>Mô tả<textarea name="description" maxlength="255">${esc(record.description || "")}</textarea></label>` +
        (dish
          ? field(
              "price",
              "Giá bán (đồng)",
              record.price,
              'type="number" min="0.01" step="0.01" required',
            ) +
            `<label>Danh mục<select required name="categoryId">${catalog.map((c) => `<option value="${c.id}" ${record.categoryId === c.id ? "selected" : ""}>${esc(c.name)}</option>`).join("")}</select></label>` +
            `<label>Ảnh món ăn (JPEG, PNG, WebP · tối đa 5 MB)<input id="menuImageFile" type="file" accept="image/jpeg,image/png,image/webp"></label><img id="menuImagePreview" class="photo" alt="Xem trước ảnh" src="${esc(record.imageUrl || "shop/placeholder.svg")}">` +
            field(
              "imageUrl",
              "Đường dẫn ảnh",
              record.imageUrl,
              'type="url" placeholder="https://…"',
            )
          : "");
  show(
    (row ? "Sửa " : "Thêm ") + pages[kind][0].toLowerCase(),
    `<form id="editor">${fields}<button class="primary">Lưu</button></form>`,
  );
  if (dish) {
    const picker = $("#menuImageFile");
    const previewImage = $("#menuImagePreview");
    picker.onchange = () => {
      const file = picker.files[0];
      if (!file) return;
      if (file.size > 5242880) {
        picker.value = "";
        toast("Ảnh không được vượt quá 5 MB.");
        return;
      }
      previewImage.src = URL.createObjectURL(file);
    };
  }
  onSubmit("#editor", async (data) => {
    const body = Object.fromEntries(data);
    if (dish) {
      body.categoryId = Number(body.categoryId);
      body.price = Number(body.price);
      const imageFile = data.get("menuImageFile");
      if (imageFile?.size) {
        const upload = new FormData();
        upload.append("imageFile", imageFile);
        body.imageUrl = await api("menu/image", "POST", upload);
      }
      delete body.menuImageFile;
    }
    if (row && !dish) body.id = row.id;
    await api(
      kind + (row && dish ? "/" + row.id : ""),
      row ? "PUT" : "POST",
      body,
    );
    dialog.close();
    await loadCatalog();
    if (!workspace.hidden) await adminPage(kind);
    toast("Đã lưu");
  });
}
init();
