let auditLines = [];
let logMeta = { filePath: "", lastModified: null };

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
  return response.json();
}

function escapeHtml(value) {
  const div = document.createElement("div");
  div.textContent = value ?? "";
  return div.innerHTML;
}

function formatTimestamp(ts) {
  if (!ts || ts.length < 10) return "-";
  return ts;
}

function splitLine(line) {
  if (!line) return { ts: "-", rest: "-" };
  if (line.length < 24) return { ts: "-", rest: line };
  return { ts: line.slice(0, 23), rest: line.slice(24) };
}

function updateMeta() {
  const metaEl = document.getElementById("logMeta");
  const updated = logMeta.lastModified ? new Date(logMeta.lastModified).toLocaleString() : "Unknown";
  const filePath = logMeta.filePath || "logs/sentinews-audit.log";
  metaEl.innerHTML = `File: <code>${escapeHtml(filePath)}</code> | Updated: ${escapeHtml(updated)} | Showing ${auditLines.length}`;
}

function renderTable() {
  const query = document.getElementById("searchInput").value.toLowerCase().trim();
  const filtered = auditLines.filter((line) => !query || line.toLowerCase().includes(query));
  const tbody = document.getElementById("auditBody");

  if (!filtered.length) {
    tbody.innerHTML = "<tr><td colspan='2'>No audit entries found.</td></tr>";
    return;
  }

  tbody.innerHTML = filtered.map((line) => {
    const { ts, rest } = splitLine(line);
    return `
      <tr>
        <td>${escapeHtml(formatTimestamp(ts))}</td>
        <td><code>${escapeHtml(rest || "-")}</code></td>
      </tr>
    `;
  }).join("");
}

async function loadAuditLogs() {
  const limit = document.getElementById("limitSelect").value;
  const data = await fetchJson(`/api/admin/audit-logs?limit=${limit}`);
  auditLines = data.lines || [];
  logMeta = { filePath: data.filePath, lastModified: data.lastModified };
  updateMeta();
  renderTable();
}

document.getElementById("searchInput").addEventListener("input", renderTable);
document.getElementById("limitSelect").addEventListener("change", loadAuditLogs);
document.getElementById("refreshBtn").addEventListener("click", loadAuditLogs);

loadAuditLogs().catch(() => {
  document.getElementById("logMeta").textContent = "Failed to load audit log.";
  document.getElementById("auditBody").innerHTML = "<tr><td colspan='2'>Unable to load audit logs.</td></tr>";
});
