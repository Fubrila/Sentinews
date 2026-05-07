async function fetchJson(url, options = {}) {
  const token = localStorage.getItem("jwtToken") || sessionStorage.getItem("jwtToken");
  const headers = { ...(options.headers || {}), "Content-Type": "application/json" };
  if (token) headers.Authorization = `Bearer ${token}`;

  const response = await fetch(url, { ...options, headers });
  if (!response.ok) {
    if (response.status === 401 || response.status === 403) {
      window.location.href = "/admin/forbidden";
    }
    const data = await response.json().catch(() => ({}));
    throw new Error(data.message || "Request failed");
  }
  return response.json();
}

function formatDate(isoDate) {
  if (!isoDate) return "-";
  return new Date(isoDate).toLocaleString();
}

function formatDuration(ms) {
  if (!ms && ms !== 0) return "-";
  if (ms < 1000) return `${ms} ms`;
  return `${(ms / 1000).toFixed(1)} s`;
}

function formatSeconds(totalSeconds) {
  const seconds = Math.max(0, Number(totalSeconds) || 0);
  const hours = Math.floor(seconds / 3600);
  const minutes = Math.floor((seconds % 3600) / 60);
  const remainder = seconds % 60;
  if (hours > 0) return `${hours}h ${minutes}m ${remainder}s`;
  if (minutes > 0) return `${minutes}m ${remainder}s`;
  return `${remainder}s`;
}

function humanizeTopic(topic) {
  if (!topic) return "-";
  return topic.charAt(0).toUpperCase() + topic.slice(1);
}

function sentimentBadge(sentiment) {
  const key = (sentiment || "NEUTRAL").toUpperCase();
  const badgeClass = key === "POSITIVE" ? "positive" : key === "NEGATIVE" ? "negative" : "neutral";
  const label = key.charAt(0) + key.slice(1).toLowerCase();
  return `<span class="badge ${badgeClass}">${label}</span>`;
}

function setImportMessage(message, type) {
  const box = document.getElementById("importMessage");
  if (!box) return;
  if (!message) {
    box.textContent = "";
    box.className = "inline-message hidden";
    return;
  }
  box.textContent = message;
  box.className = `inline-message ${type}`;
}

function setSyncMessage(message, type) {
  const box = document.getElementById("syncMessage");
  if (!box) return;
  if (!message) {
    box.textContent = "";
    box.className = "inline-message hidden";
    return;
  }
  box.textContent = message;
  box.className = `inline-message ${type}`;
}

function statusBadge(status) {
  const key = (status || "IDLE").toUpperCase();
  if (key === "SUCCESS") return `<span class="badge ok">Success</span>`;
  if (key === "FAILED") return `<span class="badge off">Failed</span>`;
  return `<span class="badge neutral">${key.charAt(0) + key.slice(1).toLowerCase()}</span>`;
}

async function loadImportedArticles() {
  const articles = await fetchJson("/api/admin/articles?limit=12");
  const tbody = document.getElementById("importedArticlesBody");
  tbody.innerHTML = (articles || []).map((article) => `
    <tr>
      <td>${formatDate(article.publishedAt)}</td>
      <td><a href="${article.url}" target="_blank" rel="noreferrer">${article.title}</a></td>
      <td>${humanizeTopic(article.topic)}</td>
      <td>${sentimentBadge(article.sentiment)}</td>
      <td>${article.source || "-"}</td>
    </tr>
  `).join("") || "<tr><td colspan='5'>No imported articles yet.</td></tr>";
}

async function loadNewsSources() {
  const sources = await fetchJson("/api/admin/news-sources");
  const tbody = document.getElementById("newsSourcesBody");
  tbody.innerHTML = (sources || []).map((source) => `
    <tr>
      <td>
        <strong>${source.name || "-"}</strong>
        <div class="meta">${source.sourceLabel || source.url || "-"}</div>
      </td>
      <td>${humanizeTopic(source.category)}</td>
      <td>${statusBadge(source.lastStatus)}</td>
      <td>${formatDate(source.lastSyncAt)}</td>
      <td>${source.lastMessage || "-"}</td>
    </tr>
  `).join("") || "<tr><td colspan='5'>No news sources configured.</td></tr>";
}

async function loadReadingAnalytics() {
  const rows = await fetchJson("/api/admin/reading-analytics?limit=20");
  const tbody = document.getElementById("readingAnalyticsBody");
  tbody.innerHTML = (rows || []).map((row) => `
    <tr>
      <td>
        <strong>${row.userName || "-"}</strong>
        <div class="meta">${row.userEmail || "-"}</div>
      </td>
      <td>${row.articleTitle || "-"}</td>
      <td>${humanizeTopic(row.articleTopic)}</td>
      <td>${formatSeconds(row.totalReadingSeconds)}</td>
      <td>${row.sessionCount ?? 0}</td>
      <td>${formatDate(row.lastReadAt)}</td>
    </tr>
  `).join("") || "<tr><td colspan='6'>No reading activity yet.</td></tr>";
}

function initImportForm() {
  const form = document.getElementById("articleImportForm");
  if (!form) return;

  form.addEventListener("submit", async (event) => {
    event.preventDefault();
    setImportMessage("", "");

    const payload = {
      url: document.getElementById("articleUrl").value.trim(),
      category: document.getElementById("articleCategory").value,
      sentiment: document.getElementById("articleSentiment").value
    };

    try {
      await fetchJson("/api/admin/articles/import", {
        method: "POST",
        body: JSON.stringify(payload)
      });
      setImportMessage("Article imported and published to the user feed.", "success");
      form.reset();
      document.getElementById("articleCategory").value = "technology";
      document.getElementById("articleSentiment").value = "AUTO";
      await initDashboard();
    } catch (error) {
      setImportMessage(error.message || "Failed to import article.", "error");
    }
  });
}

function initSourceSync() {
  const button = document.getElementById("syncSourcesBtn");
  if (!button) return;

  button.addEventListener("click", async () => {
    setSyncMessage("", "");
    button.disabled = true;
    button.textContent = "Syncing...";

    try {
      const result = await fetchJson("/api/admin/news-sources/sync", { method: "POST" });
      setSyncMessage(
        `Sync complete. ${result.importedCount || 0} new and ${result.updatedCount || 0} updated across ${result.successfulSources || 0}/${result.totalSources || 0} sources.`,
        "success"
      );
      await initDashboard();
    } catch (error) {
      setSyncMessage(error.message || "Failed to sync sources.", "error");
    } finally {
      button.disabled = false;
      button.textContent = "Sync all sources now";
    }
  });
}

async function initDashboard() {
  const stats = await fetchJson("/api/admin/stats");
  document.getElementById("totalUsers").textContent = stats.totalUsers;
  document.getElementById("totalArticles").textContent = stats.totalArticles;
  document.getElementById("activeSources").textContent = stats.activeNewsSources;
  document.getElementById("pendingIssues").textContent = stats.pendingIssues;
  document.getElementById("loginAttempts").textContent = stats.loginAttempts ?? "-";

  const avgMs = stats.avgLoginTimeMs;
  const avgLabel = avgMs ? `${(avgMs / 1000).toFixed(1)}s` : "-";
  document.getElementById("avgLoginTime").textContent = avgLabel;

  const windowHours = stats.loginWindowHours || 24;
  const windowLabel = `(${windowHours}h)`;
  document.getElementById("loginAttemptsWindow").textContent = windowLabel;
  document.getElementById("avgLoginWindow").textContent = windowLabel;

  const tbody = document.getElementById("recentActivityBody");
  tbody.innerHTML = (stats.recentActivity || []).map((row) => `
    <tr>
      <td>${formatDate(row.createdAt)}</td>
      <td>${row.adminEmail || "SYSTEM"}</td>
      <td>${row.action}</td>
      <td>${row.details || "-"}</td>
      <td>${row.ipAddress || "-"}</td>
    </tr>
  `).join("");

  const attempts = await fetchJson("/api/admin/login-attempts?limit=50");
  const attemptsBody = document.getElementById("loginAttemptsBody");
  attemptsBody.innerHTML = (attempts || []).map((row) => `
    <tr>
      <td>${formatDate(row.createdAt)}</td>
      <td>${row.email || "-"}</td>
      <td>${row.role || "-"}</td>
      <td>${row.source || "-"}</td>
      <td>${row.success ? "Success" : "Failed"}</td>
      <td>${formatDuration(row.durationMs)}</td>
      <td>${row.ipAddress || "-"}</td>
    </tr>
  `).join("") || "<tr><td colspan='7'>No login attempts yet.</td></tr>";

  await loadImportedArticles();
  await loadNewsSources();
  await loadReadingAnalytics();
}

initImportForm();
initSourceSync();
initDashboard().catch(() => {
  document.getElementById("recentActivityBody").innerHTML = "<tr><td colspan='5'>Failed to load dashboard data.</td></tr>";
  const attemptsBody = document.getElementById("loginAttemptsBody");
  if (attemptsBody) {
    attemptsBody.innerHTML = "<tr><td colspan='7'>Failed to load login attempts.</td></tr>";
  }
  const importedBody = document.getElementById("importedArticlesBody");
  if (importedBody) {
    importedBody.innerHTML = "<tr><td colspan='5'>Failed to load imported articles.</td></tr>";
  }
  const newsSourcesBody = document.getElementById("newsSourcesBody");
  if (newsSourcesBody) {
    newsSourcesBody.innerHTML = "<tr><td colspan='5'>Failed to load news sources.</td></tr>";
  }
  const readingAnalyticsBody = document.getElementById("readingAnalyticsBody");
  if (readingAnalyticsBody) {
    readingAnalyticsBody.innerHTML = "<tr><td colspan='6'>Failed to load reading analytics.</td></tr>";
  }
});
