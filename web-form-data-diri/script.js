const DB_STORAGE_KEY = "biodata_sqlite_b64_v1";
const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

let db = null;
let editingId = null;

const form = document.getElementById("biodataForm");
const formTitle = document.getElementById("formTitle");
const editModeBadge = document.getElementById("editModeBadge");
const btnSubmit = document.getElementById("btnSubmit");
const btnCancelEdit = document.getElementById("btnCancelEdit");
const banner = document.getElementById("statusBanner");
const tableBody = document.getElementById("dataTableBody");
const recordCount = document.getElementById("recordCount");
const searchInput = document.getElementById("searchInput");
const detailDialog = document.getElementById("detailDialog");
const detailList = document.getElementById("detailList");

function setBanner(msg, type = "ok") {
  banner.textContent = msg;
  banner.className = `banner ${type}`;
}

function switchTab(tabName) {
  document.querySelectorAll(".tab-btn").forEach((btn) => {
    const active = btn.dataset.tab === tabName;
    btn.classList.toggle("active", active);
    btn.setAttribute("aria-selected", String(active));
  });
  document
    .getElementById("panel-form")
    .classList.toggle("active", tabName === "form");
  document
    .getElementById("panel-directory")
    .classList.toggle("active", tabName === "directory");
  if (tabName === "directory") runSearch(searchInput.value);
}

function bytesToBase64(bytes) {
  let bin = "";
  for (let i = 0; i < bytes.length; i += 1)
    bin += String.fromCharCode(bytes[i]);
  return btoa(bin);
}

function base64ToBytes(b64) {
  const bin = atob(b64);
  const out = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i += 1) out[i] = bin.charCodeAt(i);
  return out;
}

function persistSqlite() {
  if (!db) return;
  localStorage.setItem(DB_STORAGE_KEY, bytesToBase64(db.export()));
}

async function initSqlite() {
  const SQL = await initSqlJs({
    locateFile: (file) =>
      `https://cdnjs.cloudflare.com/ajax/libs/sql.js/1.10.3/${file}`,
  });

  const savedB64 = localStorage.getItem(DB_STORAGE_KEY);
  db = savedB64
    ? new SQL.Database(base64ToBytes(savedB64))
    : new SQL.Database();

  db.run(`
    CREATE TABLE IF NOT EXISTS mahasiswa (
      id INTEGER PRIMARY KEY AUTOINCREMENT,
      nama_lengkap TEXT NOT NULL,
      nim TEXT NOT NULL,
      tempat_lahir TEXT NOT NULL,
      tanggal_lahir TEXT NOT NULL,
      jenis_kelamin TEXT NOT NULL,
      alamat TEXT NOT NULL,
      email TEXT NOT NULL,
      telepon TEXT NOT NULL,
      program_studi TEXT NOT NULL,
      hobi TEXT,
      created_at TEXT DEFAULT CURRENT_TIMESTAMP
    );
  `);
  persistSqlite();
  runSearch("");
}

function clearErrors() {
  form
    .querySelectorAll(".invalid")
    .forEach((el) => el.classList.remove("invalid"));
  form.querySelectorAll(".err").forEach((el) => {
    el.textContent = "";
  });
}

function showFieldError(name, msg) {
  const errEl = form.querySelector(`.err[data-for="${name}"]`);
  if (errEl) errEl.textContent = msg;
  const el = form.elements[name];
  if (el && el.classList) el.classList.add("invalid");
}

function setEditMode(active) {
  form.classList.toggle("is-editing", active);
  editModeBadge.classList.toggle("hidden", !active);
  btnCancelEdit.classList.toggle("hidden", !active);
  formTitle.textContent = active
    ? "Edit Data Mahasiswa"
    : "Formulir Pendaftaran";
  btnSubmit.textContent = active ? "Update Data" : "Simpan ke SQLite";
}

function exitEditMode() {
  editingId = null;
  setEditMode(false);
  form.reset();
  clearErrors();
}

function populateFormForEdit(record) {
  editingId = Number(record.id);
  form.namaLengkap.value = record.nama_lengkap ?? "";
  form.nim.value = record.nim ?? "";
  form.tempatLahir.value = record.tempat_lahir ?? "";
  form.tanggalLahir.value = record.tanggal_lahir ?? "";
  form.jenisKelamin.value = record.jenis_kelamin ?? "";
  form.programStudi.value = record.program_studi ?? "";
  form.email.value = record.email ?? "";
  form.telepon.value = record.telepon ?? "";
  form.hobi.value = record.hobi && record.hobi !== "-" ? record.hobi : "";
  form.alamat.value = record.alamat ?? "";

  clearErrors();
  setEditMode(true);
  switchTab("form");
  setBanner(
    `Mode edit aktif untuk ${record.nama_lengkap} (${record.nim}). Ubah data lalu klik Update Data.`,
    "ok",
  );
}

function validateAndCollect() {
  clearErrors();
  let ok = true;

  const data = {
    nama_lengkap: form.namaLengkap.value.trim(),
    nim: form.nim.value.trim(),
    tempat_lahir: form.tempatLahir.value.trim(),
    tanggal_lahir: form.tanggalLahir.value,
    jenis_kelamin: form.jenisKelamin.value,
    alamat: form.alamat.value.trim(),
    email: form.email.value.trim(),
    telepon: form.telepon.value.trim(),
    program_studi: form.programStudi.value,
    hobi: form.hobi.value.trim(),
  };

  const checks = [
    ["nama_lengkap", "namaLengkap", "Nama lengkap wajib diisi."],
    ["nim", "nim", "NIM wajib diisi."],
    ["tempat_lahir", "tempatLahir", "Tempat lahir wajib diisi."],
    ["tanggal_lahir", "tanggalLahir", "Tanggal lahir wajib dipilih."],
    ["jenis_kelamin", "jenisKelamin", "Pilih salah satu jenis kelamin."],
    ["program_studi", "programStudi", "Pilih program studi."],
    ["email", "email", "Email wajib diisi."],
    ["telepon", "telepon", "Nomor telepon wajib diisi."],
    ["alamat", "alamat", "Alamat wajib diisi."],
  ];

  checks.forEach(([key, field, msg]) => {
    if (!data[key]) {
      showFieldError(field, msg);
      ok = false;
    }
  });

  if (data.email && !EMAIL_RE.test(data.email)) {
    showFieldError(
      "email",
      "Format email tidak valid (contoh: nama@kampus.ac.id).",
    );
    ok = false;
  }

  return ok ? data : null;
}

function queryRows(keyword = "") {
  if (!db) return [];
  const q = `%${keyword.trim()}%`;
  const stmt = db.prepare(`
    SELECT * FROM mahasiswa
    WHERE (? = '%%')
       OR nama_lengkap LIKE ?
       OR nim LIKE ?
       OR email LIKE ?
       OR program_studi LIKE ?
       OR tempat_lahir LIKE ?
    ORDER BY id DESC
  `);
  stmt.bind([q, q, q, q, q, q]);

  const rows = [];
  while (stmt.step()) rows.push(stmt.getAsObject());
  stmt.free();
  return rows;
}

function updateCount() {
  const res = db.exec("SELECT COUNT(*) AS total FROM mahasiswa");
  const total = res.length ? res[0].values[0][0] : 0;
  recordCount.textContent = String(total);
}

function renderTable(rows) {
  updateCount();
  if (!rows.length) {
    tableBody.innerHTML = `<tr><td colspan="6">Belum ada data yang cocok dengan pencarian.</td></tr>`;
    return;
  }

  tableBody.innerHTML = rows
    .map(
      (r) => `
    <tr>
      <td>${escapeHtml(r.nim)}</td>
      <td>${escapeHtml(r.nama_lengkap)}</td>
      <td>${escapeHtml(r.program_studi)}</td>
      <td>${escapeHtml(r.email)}</td>
      <td>${escapeHtml(r.telepon)}</td>
      <td class="row-actions">
        <button type="button" class="btn btn-ghost btn-sm" data-action="detail" data-id="${r.id}">Detail</button>
        <button type="button" class="btn btn-secondary btn-sm" data-action="edit" data-id="${r.id}">Edit</button>
        <button type="button" class="btn btn-danger btn-sm" data-action="delete" data-id="${r.id}">Hapus</button>
      </td>
    </tr>
  `,
    )
    .join("");
}

function escapeHtml(s) {
  return String(s ?? "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;");
}

function runSearch(keyword) {
  renderTable(queryRows(keyword));
}

form.addEventListener("submit", (e) => {
  e.preventDefault();
  const data = validateAndCollect();
  if (!data) {
    setBanner(
      "Periksa kembali field yang masih kosong atau format email.",
      "err",
    );
    return;
  }

  if (editingId !== null) {
    db.run(
      `UPDATE mahasiswa SET
        nama_lengkap = ?, nim = ?, tempat_lahir = ?, tanggal_lahir = ?,
        jenis_kelamin = ?, alamat = ?, email = ?, telepon = ?,
        program_studi = ?, hobi = ?
       WHERE id = ?`,
      [
        data.nama_lengkap,
        data.nim,
        data.tempat_lahir,
        data.tanggal_lahir,
        data.jenis_kelamin,
        data.alamat,
        data.email,
        data.telepon,
        data.program_studi,
        data.hobi || "-",
        editingId,
      ],
    );
    persistSqlite();
    exitEditMode();
    runSearch(searchInput.value);
    setBanner(
      "Data berhasil diperbarui di SQLite. Buka tab 'Cari & Direktori' untuk melihat hasil terbaru.",
      "ok",
    );
    return;
  }

  db.run(
    `INSERT INTO mahasiswa (
      nama_lengkap, nim, tempat_lahir, tanggal_lahir, jenis_kelamin,
      alamat, email, telepon, program_studi, hobi
    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
    [
      data.nama_lengkap,
      data.nim,
      data.tempat_lahir,
      data.tanggal_lahir,
      data.jenis_kelamin,
      data.alamat,
      data.email,
      data.telepon,
      data.program_studi,
      data.hobi || "-",
    ],
  );
  persistSqlite();
  form.reset();
  clearErrors();
  updateCount();
  setBanner(
    "Data tersimpan ke SQLite. Buka tab 'Cari & Direktori' untuk mencari atau melihat daftar.",
    "ok",
  );
});

btnCancelEdit.addEventListener("click", () => {
  exitEditMode();
  setBanner("Mode edit dibatalkan.", "ok");
});

document.getElementById("btnReset").addEventListener("click", () => {
  form.reset();
  clearErrors();
  if (editingId === null) {
    banner.classList.add("hidden");
  }
});

document
  .getElementById("btnGoSearch")
  .addEventListener("click", () => switchTab("directory"));
document
  .querySelectorAll(".tab-btn")
  .forEach((btn) =>
    btn.addEventListener("click", () => switchTab(btn.dataset.tab)),
  );

document
  .getElementById("btnSearch")
  .addEventListener("click", () => runSearch(searchInput.value));
document.getElementById("btnClearSearch").addEventListener("click", () => {
  searchInput.value = "";
  runSearch("");
});
searchInput.addEventListener("input", () => runSearch(searchInput.value));

tableBody.addEventListener("click", (e) => {
  const btn = e.target.closest("button[data-action]");
  if (!btn) return;
  const id = Number(btn.dataset.id);

  if (btn.dataset.action === "delete") {
    db.run("DELETE FROM mahasiswa WHERE id = ?", [id]);
    if (editingId === id) exitEditMode();
    persistSqlite();
    runSearch(searchInput.value);
    setBanner("Data dihapus dari SQLite.", "ok");
    return;
  }

  if (btn.dataset.action === "edit") {
    const stmt = db.prepare("SELECT * FROM mahasiswa WHERE id = ?");
    stmt.bind([id]);
    if (stmt.step()) {
      populateFormForEdit(stmt.getAsObject());
    }
    stmt.free();
    return;
  }

  if (btn.dataset.action === "detail") {
    const stmt = db.prepare("SELECT * FROM mahasiswa WHERE id = ?");
    stmt.bind([id]);
    if (stmt.step()) {
      const r = stmt.getAsObject();
      const pairs = [
        ["Nama Lengkap", r.nama_lengkap],
        ["NIM", r.nim],
        ["Tempat, Tanggal Lahir", `${r.tempat_lahir}, ${r.tanggal_lahir}`],
        ["Jenis Kelamin", r.jenis_kelamin],
        ["Program Studi", r.program_studi],
        ["Email", r.email],
        ["Nomor Telepon", r.telepon],
        ["Hobi", r.hobi],
        ["Alamat", r.alamat],
      ];
      detailList.innerHTML = pairs
        .map(([k, v]) => `<dt>${escapeHtml(k)}</dt><dd>${escapeHtml(v)}</dd>`)
        .join("");
      detailDialog.showModal();
    }
    stmt.free();
  }
});

document
  .getElementById("closeDialog")
  .addEventListener("click", () => detailDialog.close());

document.getElementById("btnExportDb").addEventListener("click", () => {
  if (!db) return;
  const blob = new Blob([db.export()], { type: "application/x-sqlite3" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = "biodata.sqlite";
  a.click();
  URL.revokeObjectURL(url);
});

initSqlite().catch(() =>
  setBanner(
    "Gagal memuat mesin SQLite (sql.js). Periksa koneksi internet.",
    "err",
  ),
);
