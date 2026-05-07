const API_BASE = "/api/user";
const token = localStorage.getItem("jwtToken") || sessionStorage.getItem("jwtToken");
const articleId = new URLSearchParams(window.location.search).get("id");

const state = {
  article: null,
  progress: null,
  sessionSeconds: 0,
  totalSeconds: 0,
  pendingSeconds: 0,
  timerId: null,
  flushId: null,
  active: false
};

const elements = {
  articleCover: document.getElementById("articleCover"),
  articleSentiment: document.getElementById("articleSentiment"),
  articleTopic: document.getElementById("articleTopic"),
  articleTitle: document.getElementById("articleTitle"),
  articleMeta: document.getElementById("articleMeta"),
  articleSummary: document.getElementById("articleSummary"),
  openSourceBtn: document.getElementById("openSourceBtn"),
  sessionTime: document.getElementById("sessionTime"),
  totalTime: document.getElementById("totalTime"),
  lastReadAt: document.getElementById("lastReadAt"),
  readerStatus: document.getElementById("readerStatus"),
  toastWrap: document.getElementById("toastWrap")
};

function showToast(message) {
  const toast = document.createElement("div");
  toast.className = "toast";
  toast.textContent = message;
  elements.toastWrap.appendChild(toast);
  setTimeout(() => toast.remove(), 2600);
}

async function apiRequest(method, path, body, keepalive = false) {
  if (!token) {
    throw new Error("Please log in to read articles.");
  }

  const response = await fetch(`${API_BASE}${path}`, {
    method,
    headers: {
      "Content-Type": "application/json",
      Authorization: `Bearer ${token}`
    },
    body: body ? JSON.stringify(body) : null,
    keepalive
  });

  const data = await response.json().catch(() => ({}));
  if (!response.ok) {
    throw new Error(data.message || "Request failed");
  }
  return data;
}

function normalizeSentiment(value) {
  return (value || "NEUTRAL").toUpperCase();
}

function sentimentLabel(value) {
  const key = normalizeSentiment(value);
  if (key === "POSITIVE") return "Positive";
  if (key === "NEGATIVE") return "Negative";
  return "Neutral";
}

function sentimentClass(value) {
  const key = normalizeSentiment(value);
  if (key === "POSITIVE") return "positive";
  if (key === "NEGATIVE") return "negative";
  return "neutral";
}

function humanizeTopic(value) {
  if (!value) return "General";
  return value.charAt(0).toUpperCase() + value.slice(1);
}

function buildImageStyle(article) {
  const fallbackBySentiment = {
    POSITIVE: "/news-sample-1.svg",
    NEGATIVE: "/news-sample-2.svg",
    NEUTRAL: "/news-sample-3.svg"
  };
  const fallbackImage = fallbackBySentiment[normalizeSentiment(article?.sentiment)] || "/news-sample-3.svg";
  const image = article?.imageUrl || fallbackImage;
  return `background-image:url('${image}'); background-size:cover; background-position:center;`;
}

function formatMeta(article) {
  const parts = [];
  if (article?.source) parts.push(article.source);
  if (article?.author) parts.push(article.author);
  if (article?.publishedAt) parts.push(new Date(article.publishedAt).toLocaleString());
  return parts.join(" | ");
}

function formatDuration(totalSeconds) {
  const seconds = Math.max(0, Number(totalSeconds) || 0);
  const hours = Math.floor(seconds / 3600);
  const minutes = Math.floor((seconds % 3600) / 60);
  const remainder = seconds % 60;
  if (hours > 0) return `${hours}h ${minutes}m ${remainder}s`;
  if (minutes > 0) return `${minutes}m ${remainder}s`;
  return `${remainder}s`;
}

function renderArticle() {
  const article = state.article;
  if (!article) return;
  document.title = `${article.title} | Sentinews`;
  elements.articleCover.style = buildImageStyle(article);
  elements.articleSentiment.textContent = sentimentLabel(article.sentiment);
  elements.articleSentiment.className = `badge ${sentimentClass(article.sentiment)}`;
  elements.articleTopic.textContent = humanizeTopic(article.topic);
  elements.articleTitle.textContent = article.title;
  elements.articleMeta.textContent = formatMeta(article);
  elements.articleSummary.textContent = article.summary || "Summary unavailable.";
  elements.openSourceBtn.href = article.url || "#";
  elements.openSourceBtn.classList.toggle("hidden", !article.url);
}

function renderProgress() {
  elements.sessionTime.textContent = formatDuration(state.sessionSeconds);
  elements.totalTime.textContent = formatDuration(state.totalSeconds);
  elements.lastReadAt.textContent = state.progress?.lastReadAt
    ? new Date(state.progress.lastReadAt).toLocaleString()
    : "Not yet";
}

function startTimer() {
  if (state.active) return;
  state.active = true;
  elements.readerStatus.textContent = "Reading time is being tracked on this page.";

  state.timerId = window.setInterval(() => {
    state.sessionSeconds += 1;
    state.totalSeconds += 1;
    state.pendingSeconds += 1;
    renderProgress();
  }, 1000);

  state.flushId = window.setInterval(() => {
    flushPendingSeconds(false);
  }, 15000);
}

function stopTimer() {
  state.active = false;
  if (state.timerId) {
    clearInterval(state.timerId);
    state.timerId = null;
  }
  if (state.flushId) {
    clearInterval(state.flushId);
    state.flushId = null;
  }
}

async function flushPendingSeconds(useKeepalive) {
  const durationSeconds = state.pendingSeconds;
  if (!articleId || durationSeconds <= 0) {
    state.pendingSeconds = 0;
    return;
  }

  state.pendingSeconds = 0;
  try {
    const progress = await apiRequest(
      "POST",
      `/articles/${articleId}/reading-progress`,
      { durationSeconds },
      useKeepalive
    );
    state.progress = progress;
    state.totalSeconds = progress.totalReadingSeconds;
    renderProgress();
  } catch (error) {
    state.pendingSeconds += durationSeconds;
  }
}

function handleVisibilityChange() {
  if (document.visibilityState === "hidden") {
    stopTimer();
    flushPendingSeconds(true);
    elements.readerStatus.textContent = "Tracking paused while the page is hidden.";
    return;
  }
  startTimer();
}

async function loadArticle() {
  if (!token) {
    window.location.href = "/login.html";
    return;
  }
  if (!articleId) {
    throw new Error("Article ID is missing.");
  }

  const [article, progress] = await Promise.all([
    apiRequest("GET", `/articles/${articleId}`),
    apiRequest("GET", `/articles/${articleId}/reading-progress`)
  ]);

  state.article = article;
  state.progress = progress;
  state.totalSeconds = progress.totalReadingSeconds || 0;

  renderArticle();
  renderProgress();
  startTimer();
}

document.addEventListener("visibilitychange", handleVisibilityChange);
window.addEventListener("pagehide", () => {
  stopTimer();
  flushPendingSeconds(true);
});
window.addEventListener("beforeunload", () => {
  stopTimer();
  flushPendingSeconds(true);
});

loadArticle().catch((error) => {
  elements.articleTitle.textContent = "Unable to load article";
  elements.articleSummary.textContent = error.message || "Something went wrong.";
  elements.readerStatus.textContent = "Reading time tracking is unavailable.";
  showToast(error.message || "Failed to load article");
});
