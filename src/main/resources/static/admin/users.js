let users = [];
let page = 1;
const pageSize = 10;

async function fetchJson(url, options = {}) {
  const token = localStorage.getItem("jwtToken") || sessionStorage.getItem("jwtToken");
  const headers = { ...(options.headers || {}), "Content-Type": "application/json" };
  if (token) headers.Authorization = `Bearer ${token}`;

  const response = await fetch(url, { ...options, headers });
  if (!response.ok) {
    if (response.status === 401 || response.status === 403) {
      window.location.href = "/admin/forbidden";
    }
    throw new Error("Request failed");
  }

  if (response.status === 204) return null;
  return response.json().catch(() => null);
}

function roleBadge(role) {
  if (role === "SUPER_ADMIN") return "super";
  if (role === "ADMIN") return "admin";
  return "user";
}

function applyFilters() {
  const query = document.getElementById("searchInput").value.toLowerCase().trim();
  const role = document.getElementById("roleFilter").value;

  return users.filter((user) => {
    const text = `${user.email} ${user.firstName} ${user.lastName}`.toLowerCase();
    const queryOk = !query || text.includes(query);
    const roleOk = role === "ALL" || user.role === role;
    return queryOk && roleOk;
  });
}

function renderTable() {
  const filtered = applyFilters();
  const totalPages = Math.max(1, Math.ceil(filtered.length / pageSize));
  if (page > totalPages) page = totalPages;

  const start = (page - 1) * pageSize;
  const pageRows = filtered.slice(start, start + pageSize);

  const tbody = document.getElementById("usersTableBody");
  tbody.innerHTML = pageRows.map((user) => `
    <tr>
      <td>${user.id}</td>
      <td>${user.email}</td>
      <td>${user.firstName} ${user.lastName}</td>
      <td><span class="badge ${roleBadge(user.role)}">${user.role}</span></td>
      <td><span class="badge ${user.verified ? "ok" : "off"}">${user.verified ? "Active" : "Pending"}</span></td>
      <td>${new Date(user.createdAt).toLocaleDateString()}</td>
      <td>
        <div class="actions">
          <button onclick="changeRole(${user.id}, '${user.role}')">Edit Role</button>
          <button class="warn" onclick="disableUser(${user.id})">Disable</button>
          <button class="danger" onclick="deleteUser(${user.id})">Delete</button>
        </div>
      </td>
    </tr>
  `).join("");

  document.getElementById("pageLabel").textContent = `Page ${page} of ${totalPages}`;
}

async function loadUsers() {
  users = await fetchJson("/api/admin/users");
  renderTable();
}

async function changeRole(userId, currentRole) {
  const next = prompt("Enter role (USER, ADMIN, SUPER_ADMIN)", currentRole);
  if (!next) return;

  await fetchJson(`/api/admin/users/${userId}/role`, {
    method: "PUT",
    body: JSON.stringify({ role: next })
  });
  await loadUsers();
}

async function disableUser(userId) {
  if (!confirm("Disable this user?")) return;
  await fetchJson(`/api/admin/users/${userId}/disable`, { method: "PUT" });
  await loadUsers();
}

async function deleteUser(userId) {
  if (!confirm("Delete this user permanently?")) return;
  await fetchJson(`/api/admin/users/${userId}`, { method: "DELETE" });
  await loadUsers();
}

async function addAdmin() {
  const firstName = prompt("Admin first name:");
  if (!firstName) return;
  const lastName = prompt("Admin last name:");
  if (!lastName) return;
  const email = prompt("Admin email:");
  if (!email) return;
  const role = prompt("Role (ADMIN or SUPER_ADMIN):", "ADMIN");
  if (!role) return;

  await fetchJson("/api/admin/users/create-admin", {
    method: "POST",
    body: JSON.stringify({ firstName, lastName, email, role })
  });

  alert("Admin created and invitation workflow triggered.");
  await loadUsers();
}

document.getElementById("searchInput").addEventListener("input", () => {
  page = 1;
  renderTable();
});

document.getElementById("roleFilter").addEventListener("change", () => {
  page = 1;
  renderTable();
});

document.getElementById("prevPage").addEventListener("click", () => {
  page = Math.max(1, page - 1);
  renderTable();
});

document.getElementById("nextPage").addEventListener("click", () => {
  const filtered = applyFilters();
  const totalPages = Math.max(1, Math.ceil(filtered.length / pageSize));
  page = Math.min(totalPages, page + 1);
  renderTable();
});

document.getElementById("addAdminBtn").addEventListener("click", addAdmin);

window.changeRole = changeRole;
window.disableUser = disableUser;
window.deleteUser = deleteUser;

loadUsers().catch(() => {
  document.getElementById("usersTableBody").innerHTML = "<tr><td colspan='7'>Failed to load users.</td></tr>";
});
