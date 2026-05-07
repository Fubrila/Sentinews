const API_BASE = "/api/user";
const token = localStorage.getItem("jwtToken") || sessionStorage.getItem("jwtToken");
const hasLiveSession = Boolean(token);

const state = {
  page: 0,
  size: 12,
  topic: "technology",
  search: "",
  hasNext: true,
  loading: false,
  useMock: !token,
  articles: [],
  topics: {},
  preferredTopic: "technology",
  reader: {
    article: null,
    progress: null,
    sessionSeconds: 0,
    totalSeconds: 0,
    pendingSeconds: 0,
    active: false,
    timerId: null,
    flushId: null
  }
};

const availableCategories = [
  "technology",
  "business",
  "sports",
  "health",
  "science",
  "politics",
  "entertainment",
  "world",
  "education",
  "culture"
];

const mockArticles = [
  {
    id: 1,
    title: "AI copilots reshape newsroom workflows",
    summary: "Editors are adopting lightweight AI copilots to accelerate drafting while keeping human oversight.",
    url: "https://example.com/ai-newsroom",
    imageUrl: "",
    source: "Sentinews",
    author: "Aisha Bello",
    topic: "technology",
    sentiment: "POSITIVE",
    publishedAt: new Date().toISOString(),
    viewCount: 120
  },
  {
    id: 2,
    title: "Global markets mixed ahead of inflation data",
    summary: "Investors remain cautious as new inflation prints and rate guidance approach.",
    url: "https://example.com/markets",
    imageUrl: "",
    source: "Sentinews",
    author: "Marco Hill",
    topic: "business",
    sentiment: "NEUTRAL",
    publishedAt: new Date().toISOString(),
    viewCount: 75
  },
  {
    id: 3,
    title: "Heatwave strains energy grids across regions",
    summary: "Utilities are issuing conservation alerts as demand surges.",
    url: "https://example.com/energy",
    imageUrl: "",
    source: "Sentinews",
    author: "Priya Thomas",
    topic: "world",
    sentiment: "NEGATIVE",
    publishedAt: new Date().toISOString(),
    viewCount: 54
  },
  {
    id: 4,
    title: "Sports federations invest in fan analytics",
    summary: "New tools help clubs personalize content and ticket bundles.",
    url: "https://example.com/sports",
    imageUrl: "",
    source: "Sentinews",
    author: "Liam Gray",
    topic: "sports",
    sentiment: "POSITIVE",
    publishedAt: new Date().toISOString(),
    viewCount: 65
  },
  {
    id: 5,
    title: "Healthcare startups focus on preventive care",
    summary: "Remote monitoring and AI triage tools are expanding in clinics.",
    url: "https://example.com/healthcare",
    imageUrl: "",
    source: "Sentinews",
    author: "Nina Park",
    topic: "health",
    sentiment: "POSITIVE",
    publishedAt: new Date().toISOString(),
    viewCount: 88
  },
  {
    id: 6,
    title: "Supply chain disruption impacts retail inventory",
    summary: "Logistics bottlenecks are pushing delivery windows into next quarter.",
    url: "https://example.com/supply-chain",
    imageUrl: "",
    source: "Sentinews",
    author: "Omar Reed",
    topic: "business",
    sentiment: "NEGATIVE",
    publishedAt: new Date().toISOString(),
    viewCount: 49
  },
  {
    id: 7,
    title: "New climate policy targets green infrastructure",
    summary: "Government incentives aim to accelerate renewable project adoption.",
    url: "https://example.com/climate",
    imageUrl: "",
    source: "Sentinews",
    author: "Sofia Kent",
    topic: "world",
    sentiment: "NEUTRAL",
    publishedAt: new Date().toISOString(),
    viewCount: 90
  },
  {
    id: 8,
    title: "Creators explore new monetization models",
    summary: "Memberships and micro-subscriptions continue to rise.",
    url: "https://example.com/creators",
    imageUrl: "",
    source: "Sentinews",
    author: "John Doe",
    topic: "culture",
    sentiment: "POSITIVE",
    publishedAt: new Date().toISOString(),
    viewCount: 32
  },
  {
    id: 9,
    title: "Cybersecurity teams brace for holiday threats",
    summary: "Attack volumes tend to climb during major shopping periods.",
    url: "https://example.com/security",
    imageUrl: "",
    source: "Sentinews",
    author: "Aisha Bello",
    topic: "technology",
    sentiment: "NEGATIVE",
    publishedAt: new Date().toISOString(),
    viewCount: 43
  },
  {
    id: 10,
    title: "Education leaders expand digital classrooms",
    summary: "Hybrid learning models show improved engagement metrics.",
    url: "https://example.com/education",
    imageUrl: "",
    source: "Sentinews",
    author: "Marco Hill",
    topic: "education",
    sentiment: "POSITIVE",
    publishedAt: new Date().toISOString(),
    viewCount: 29
  },
  {
    id: 11,
    title: "Regulators weigh new fintech compliance rules",
    summary: "Proposed frameworks aim to reduce risk without slowing innovation.",
    url: "https://example.com/fintech",
    imageUrl: "",
    source: "Sentinews",
    author: "Priya Thomas",
    topic: "business",
    sentiment: "NEUTRAL",
    publishedAt: new Date().toISOString(),
    viewCount: 38
  },
  {
    id: 12,
    title: "Streaming services adjust global pricing",
    summary: "Regional offers and bundles are aimed at reducing churn.",
    url: "https://example.com/streaming",
    imageUrl: "",
    source: "Sentinews",
    author: "Nina Park",
    topic: "culture",
    sentiment: "NEUTRAL",
    publishedAt: new Date().toISOString(),
    viewCount: 58
  }
];

const elements = {
  demoBanner: document.getElementById("demoBanner"),
  newsGrid: document.getElementById("newsGrid"),
  loadMoreBtn: document.getElementById("loadMoreBtn"),
  topicChips: document.getElementById("topicChips"),
  feedMeta: document.getElementById("feedMeta"),
  feedStatus: document.getElementById("feedStatus"),
  heroTitle: document.getElementById("heroTitle"),
  heroSummary: document.getElementById("heroSummary"),
  heroSentiment: document.getElementById("heroSentiment"),
  heroTopic: document.getElementById("heroTopic"),
  heroMeta: document.getElementById("heroMeta"),
  heroMedia: document.getElementById("heroMedia"),
  heroRead: document.getElementById("heroRead"),
  heroSave: document.getElementById("heroSave"),
  positiveCount: document.getElementById("positiveCount"),
  negativeCount: document.getElementById("negativeCount"),
  neutralCount: document.getElementById("neutralCount"),
  totalCount: document.getElementById("totalCount"),
  savedList: document.getElementById("savedList"),
  savedCount: document.getElementById("savedCount"),
  trendingList: document.getElementById("trendingList"),
  searchInput: document.getElementById("searchInput"),
  toastWrap: document.getElementById("toastWrap"),
  refreshFeed: document.getElementById("refreshFeed"),
  openSaved: document.getElementById("openSaved"),
  savedShortcut: document.getElementById("savedShortcut"),
  preferencesShortcut: document.getElementById("preferencesShortcut"),
  currentCategory: document.getElementById("currentCategory"),
  currentCategoryHint: document.getElementById("currentCategoryHint"),
  preferenceCategory: document.getElementById("preferenceCategory"),
  savePreferenceBtn: document.getElementById("savePreferenceBtn"),
  readerModal: document.getElementById("readerModal"),
  closeReaderBtn: document.getElementById("closeReaderBtn"),
  readerCover: document.getElementById("readerCover"),
  readerSentiment: document.getElementById("readerSentiment"),
  readerTopic: document.getElementById("readerTopic"),
  readerTitle: document.getElementById("readerTitle"),
  readerMeta: document.getElementById("readerMeta"),
  readerContent: document.getElementById("readerContent"),
  readerSourceBtn: document.getElementById("readerSourceBtn"),
  themeToggle: document.getElementById("themeToggle"),
  userMenu: document.getElementById("userMenu"),
  userChip: document.getElementById("userChip"),
  logoutBtn: document.getElementById("logoutBtn"),
  menuToggle: document.getElementById("menuToggle"),
  mainMenu: document.getElementById("mainMenu")
};

const demoSavedKey = "demoSavedArticles";

function showToast(message) {
  const toast = document.createElement("div");
  toast.className = "toast";
  toast.textContent = message;
  elements.toastWrap.appendChild(toast);
  setTimeout(() => toast.remove(), 2400);
}

async function apiRequest(method, path, body) {
  if (!token) {
    throw new Error("Not authenticated");
  }
  const response = await fetch(`${API_BASE}${path}`, {
    method,
    headers: {
      "Content-Type": "application/json",
      Authorization: `Bearer ${token}`
    },
    body: body ? JSON.stringify(body) : null
  });
  const data = await response.json().catch(() => ({}));
  if (!response.ok) {
    const message = data.message || "Request failed";
    throw new Error(message);
  }
  return data;
}

function setDemoBanner(show) {
  if (!elements.demoBanner) return;
  elements.demoBanner.classList.toggle("hidden", !show);
}

function normalizeSentiment(value) {
  if (!value) return "NEUTRAL";
  return value.toUpperCase();
}

function humanizeTopic(value) {
  if (!value) return "General";
  return value.charAt(0).toUpperCase() + value.slice(1);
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

function buildImageStyle(article) {
  const fallbackBySentiment = {
    POSITIVE: "/news-sample-1.svg",
    NEGATIVE: "/news-sample-2.svg",
    NEUTRAL: "/news-sample-3.svg"
  };
  const fallbackImage = fallbackBySentiment[normalizeSentiment(article?.sentiment)] || "/news-sample-3.svg";
  if (article.imageUrl) {
    return `background-image: url('${article.imageUrl}'); background-size: cover; background-position: center;`;
  }
  return `background-image: url('${fallbackImage}'); background-size: cover; background-position: center;`;
}

function formatMeta(article) {
  const parts = [];
  if (article.source) parts.push(article.source);
  if (article.author) parts.push(article.author);
  if (article.publishedAt) {
    const date = new Date(article.publishedAt);
    parts.push(date.toLocaleDateString());
  }
  return parts.join(" | ");
}

function escapeHtml(value) {
  return String(value ?? "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;")
    .replaceAll("'", "&#39;");
}

function updateHero(article) {
  if (!article) return;
  elements.heroTitle.textContent = article.title;
  elements.heroSummary.textContent = article.summary || "Summary unavailable";
  elements.heroTopic.textContent = humanizeTopic(article.topic);
  elements.heroSentiment.textContent = sentimentLabel(article.sentiment);
  elements.heroSentiment.className = `badge ${sentimentClass(article.sentiment)}`;
  elements.heroMeta.textContent = formatMeta(article);
  elements.heroMedia.style = buildImageStyle(article);
  elements.heroRead.onclick = () => openArticle(article);
  elements.heroSave.onclick = () => toggleSave(article);
  elements.heroSave.dataset.id = article.id;
  elements.heroSave.textContent = article.saved ? "Saved" : "Save";
}

function renderArticles(articles, append = false) {
  if (!append) {
    elements.newsGrid.innerHTML = "";
  }
  if (!articles || articles.length === 0) {
    elements.newsGrid.innerHTML = `<div class="meta">No articles match your filters yet.</div>`;
    return;
  }
  const fragment = document.createDocumentFragment();
  articles.forEach((article) => {
    const card = document.createElement("article");
    card.className = "news-card surface";
    card.innerHTML = `
      <div class="image" style="${buildImageStyle(article)}"></div>
      <button class="bookmark-btn ${article.saved ? "saved" : ""}" data-id="${article.id}" aria-label="Save article">Save</button>
      <div class="content">
        <span class="badge ${sentimentClass(article.sentiment)}">${sentimentLabel(article.sentiment)}</span>
        <h3>${article.title}</h3>
        <p>${article.summary || "Summary unavailable"}</p>
        <div class="meta">${formatMeta(article)}</div>
        <button class="btn btn-ghost read-btn" data-id="${article.id}">Read</button>
      </div>
    `;
    fragment.appendChild(card);
  });
  elements.newsGrid.appendChild(fragment);
}

function updateSentiment(summary) {
  if (!summary) return;
  elements.positiveCount.textContent = summary.positive ?? 0;
  elements.negativeCount.textContent = summary.negative ?? 0;
  elements.neutralCount.textContent = summary.neutral ?? 0;
  elements.totalCount.textContent = summary.total ?? 0;
}

function updateTopicChips(topics) {
  const items = Object.keys(topics || {});
  const preferred = state.preferredTopic && !items.includes(state.preferredTopic) ? [state.preferredTopic] : [];
  const allTopics = ["all", ...preferred, ...items.filter((topic) => topic !== state.preferredTopic)];
  elements.topicChips.innerHTML = "";
  allTopics.forEach((topic) => {
    const button = document.createElement("button");
    button.className = `topic-chip ${state.topic === topic || (!state.topic && topic === "all") ? "active" : ""}`;
    button.textContent = topic === "all" ? "All" : humanizeTopic(topic);
    button.dataset.topic = topic;
    elements.topicChips.appendChild(button);
  });
}

function updateTrending(topics) {
  elements.trendingList.innerHTML = "";
  const entries = Object.entries(topics || {}).slice(0, 6);
  entries.forEach(([topic, total], index) => {
    const item = document.createElement("div");
    item.className = "trend-item";
    item.innerHTML = `
      <span class="trend-rank">${index + 1}</span>
      <div>
        <strong>${topic}</strong>
        <div class="meta">${total} stories</div>
      </div>
      <span class="badge neutral">Trend</span>
    `;
    elements.trendingList.appendChild(item);
  });
}

function updateFeedMeta(result) {
  const total = result.totalElements ?? state.articles.length;
  const activeTopic = state.topic && state.topic !== "all" ? humanizeTopic(state.topic) : humanizeTopic(state.preferredTopic);
  elements.feedMeta.textContent = `${total} stories available in ${activeTopic}`;
  if (result.fallbackApplied) {
    elements.feedStatus.textContent = `No stories yet in ${humanizeTopic(state.preferredTopic)}. Showing the latest from all categories.`;
    return;
  }
  elements.feedStatus.textContent = result.hasNext ? `Showing ${activeTopic} headlines for you` : `You are all caught up in ${activeTopic}`;
}

async function openArticle(article) {
  if (state.useMock) {
    showToast("This is demo content. Log in and load live news to open the real article.");
    return;
  }
  if (!article?.id) {
    showToast("This article is unavailable.");
    return;
  }
  closeReader(false);
  try {
    const [fullArticle, progress] = await Promise.all([
      apiRequest("GET", `/articles/${article.id}`),
      apiRequest("GET", `/articles/${article.id}/reading-progress`)
    ]);
    state.reader.article = fullArticle;
    state.reader.progress = progress;
    state.reader.sessionSeconds = 0;
    state.reader.totalSeconds = progress.totalReadingSeconds || 0;
    state.reader.pendingSeconds = 0;
    renderReader();
    elements.readerModal.classList.add("open");
    elements.readerModal.setAttribute("aria-hidden", "false");
    startReaderTracking();
    recordView(article.id);
  } catch (error) {
    showToast(error.message);
  }
}

function renderReader() {
  const article = state.reader.article;
  if (!article) return;
  elements.readerCover.style = buildImageStyle(article);
  elements.readerSentiment.textContent = sentimentLabel(article.sentiment);
  elements.readerSentiment.className = `badge ${sentimentClass(article.sentiment)}`;
  elements.readerTopic.textContent = humanizeTopic(article.topic);
  elements.readerTitle.textContent = article.title;
  elements.readerMeta.textContent = formatMeta(article);
  const fullText = article.content || article.summary || "Full article text is not available for this story yet.";
  elements.readerContent.innerHTML = fullText
    .split(/\n{2,}/)
    .map((paragraph) => `<p>${escapeHtml(paragraph)}</p>`)
    .join("");
  elements.readerSourceBtn.href = article.url || "#";
  elements.readerSourceBtn.classList.toggle("hidden", !article.url);
}

function startReaderTracking() {
  if (state.reader.active || !state.reader.article?.id) return;
  state.reader.active = true;
  state.reader.timerId = window.setInterval(() => {
    state.reader.sessionSeconds += 1;
    state.reader.totalSeconds += 1;
    state.reader.pendingSeconds += 1;
  }, 1000);
  state.reader.flushId = window.setInterval(() => {
    flushReaderProgress(false);
  }, 15000);
}

function stopReaderTracking() {
  state.reader.active = false;
  if (state.reader.timerId) {
    clearInterval(state.reader.timerId);
    state.reader.timerId = null;
  }
  if (state.reader.flushId) {
    clearInterval(state.reader.flushId);
    state.reader.flushId = null;
  }
}

async function flushReaderProgress(useKeepalive) {
  const articleId = state.reader.article?.id;
  const durationSeconds = state.reader.pendingSeconds;
  if (!articleId || durationSeconds <= 0) {
    state.reader.pendingSeconds = 0;
    return;
  }
  state.reader.pendingSeconds = 0;
  try {
    const progress = await apiRequest(
      "POST",
      `/articles/${articleId}/reading-progress`,
      { durationSeconds }
    );
    state.reader.progress = progress;
    state.reader.totalSeconds = progress.totalReadingSeconds || state.reader.totalSeconds;
  } catch (error) {
    state.reader.pendingSeconds += durationSeconds;
    if (!useKeepalive) {
      showToast("Failed to save reading time");
    }
  }
}

function closeReader(flush = true) {
  if (flush) {
    flushReaderProgress(false);
  }
  stopReaderTracking();
  elements.readerModal.classList.remove("open");
  elements.readerModal.setAttribute("aria-hidden", "true");
}

async function recordView(articleId) {
  if (state.useMock) return;
  try {
    await apiRequest("POST", `/view/${articleId}`);
  } catch (error) {
    // best effort
  }
}

function getDemoSaved() {
  const raw = localStorage.getItem(demoSavedKey);
  if (!raw) return new Set();
  return new Set(JSON.parse(raw));
}

function setDemoSaved(set) {
  localStorage.setItem(demoSavedKey, JSON.stringify(Array.from(set)));
}

async function toggleSave(article) {
  if (!article) return;
  if (state.useMock) {
    const savedSet = getDemoSaved();
    if (savedSet.has(article.id)) {
      savedSet.delete(article.id);
      article.saved = false;
      showToast("Removed from saved");
    } else {
      savedSet.add(article.id);
      article.saved = true;
      showToast("Saved to your list");
    }
    setDemoSaved(savedSet);
    renderSavedList();
    renderArticles(state.articles, false);
    updateHero(state.articles[0]);
    return;
  }
  try {
    if (article.saved) {
      await apiRequest("DELETE", `/save/${article.id}`);
      article.saved = false;
      showToast("Removed from saved");
    } else {
      await apiRequest("POST", `/save/${article.id}`);
      article.saved = true;
      showToast("Saved to your list");
    }
    await loadSaved();
    renderArticles(state.articles, false);
    updateHero(state.articles[0]);
  } catch (error) {
    showToast(error.message);
  }
}

async function loadSaved() {
  if (state.useMock) {
    renderSavedList();
    return;
  }
  try {
    const saved = await apiRequest("GET", "/saved?page=0&size=6");
    renderSavedList(saved);
  } catch (error) {
    showToast(error.message);
  }
}

function renderSavedList(savedArticles) {
  let saved = savedArticles;
  if (!saved) {
    const savedSet = getDemoSaved();
    saved = mockArticles.filter((article) => savedSet.has(article.id));
  }
  elements.savedList.innerHTML = "";
  if (!saved || saved.length === 0) {
    elements.savedList.innerHTML = `<div class="meta">No saved articles yet.</div>`;
    elements.savedCount.textContent = "0";
    return;
  }
  elements.savedCount.textContent = saved.length;
  saved.forEach((article) => {
    const item = document.createElement("div");
    item.className = "saved-item";
    item.innerHTML = `
      <h4>${article.title}</h4>
      <span>${article.source || "Sentinews"} | ${humanizeTopic(article.topic)}</span>
    `;
    item.addEventListener("click", () => openArticle(article));
    elements.savedList.appendChild(item);
  });
}

function populatePreferenceCategories() {
  if (!elements.preferenceCategory) return;
  elements.preferenceCategory.innerHTML = availableCategories.map((category) => `
    <option value="${category}">${humanizeTopic(category)}</option>
  `).join("");
}

function syncPreferenceSummary() {
  if (elements.currentCategory) {
    elements.currentCategory.textContent = humanizeTopic(state.preferredTopic);
  }
  if (elements.currentCategoryHint) {
    elements.currentCategoryHint.textContent = `Your dashboard opens with ${humanizeTopic(state.preferredTopic)} news first.`;
  }
  if (elements.preferenceCategory) {
    elements.preferenceCategory.value = state.preferredTopic;
  }
}

async function loadPreferences() {
  populatePreferenceCategories();
  if (state.useMock) {
    state.preferredTopic = "technology";
    state.topic = state.preferredTopic;
    syncPreferenceSummary();
    return;
  }

  try {
    const preferences = await apiRequest("GET", "/preferences");
    const preferred = preferences.preferredGenre || (Array.isArray(preferences.topics) ? preferences.topics[0] : null) || "technology";
    state.preferredTopic = preferred;
    if (!state.topic || state.topic === "all" || state.page === 0) {
      state.topic = preferred;
    }
    syncPreferenceSummary();
  } catch (error) {
    state.preferredTopic = "technology";
    state.topic = state.preferredTopic;
    syncPreferenceSummary();
  }
}

async function savePreferences() {
  if (state.useMock) {
    state.preferredTopic = elements.preferenceCategory.value;
    state.topic = state.preferredTopic;
    syncPreferenceSummary();
    loadFeed(true);
    showToast("Demo category updated");
    return;
  }

  try {
    const selected = elements.preferenceCategory.value;
    await apiRequest("PUT", "/preferences", {
      preferredGenre: selected,
      topics: [selected],
      sentimentPreference: "all"
    });
    state.preferredTopic = selected;
    state.topic = selected;
    syncPreferenceSummary();
    await loadFeed(true);
    showToast("Category updated");
  } catch (error) {
    showToast(error.message);
  }
}

function computeMockFeed() {
  let filtered = [...mockArticles];
  if (state.topic && state.topic !== "all") {
    filtered = filtered.filter((item) => item.topic === state.topic);
  }
  if (state.search) {
    const query = state.search.toLowerCase();
    filtered = filtered.filter((item) => item.title.toLowerCase().includes(query)
      || item.summary.toLowerCase().includes(query));
  }
  const start = state.page * state.size;
  const pageItems = filtered.slice(start, start + state.size);

  const counts = { positive: 0, negative: 0, neutral: 0 };
  filtered.forEach((item) => {
    if (item.sentiment === "POSITIVE") counts.positive += 1;
    else if (item.sentiment === "NEGATIVE") counts.negative += 1;
    else counts.neutral += 1;
  });

  const topics = {};
  filtered.forEach((item) => {
    if (!item.topic) return;
    topics[item.topic] = (topics[item.topic] || 0) + 1;
  });

  return {
    articles: pageItems.map((item) => ({
      ...item,
      saved: getDemoSaved().has(item.id)
    })),
    sentiment: {
      positive: counts.positive,
      negative: counts.negative,
      neutral: counts.neutral,
      total: counts.positive + counts.negative + counts.neutral
    },
    page: state.page,
    size: state.size,
    totalElements: filtered.length,
    totalPages: Math.ceil(filtered.length / state.size),
    hasNext: start + state.size < filtered.length,
    topics
  };
}

function renderLiveFeedError(message) {
  state.articles = [];
  elements.newsGrid.innerHTML = `<div class="meta">${message}</div>`;
  elements.heroTitle.textContent = "Live news unavailable";
  elements.heroSummary.textContent = message;
  elements.heroTopic.textContent = humanizeTopic(state.preferredTopic);
  elements.heroSentiment.textContent = "Neutral";
  elements.heroSentiment.className = "badge neutral";
  elements.heroMeta.textContent = "";
  elements.heroMedia.style = buildImageStyle({ sentiment: "NEUTRAL" });
  elements.heroRead.onclick = null;
  elements.heroSave.onclick = null;
  elements.heroSave.textContent = "Save";
  updateSentiment({ positive: 0, negative: 0, neutral: 0, total: 0 });
  updateTrending({});
  updateFeedMeta({ totalElements: 0, hasNext: false });
  elements.loadMoreBtn.disabled = true;
  closeReader(false);
}

async function loadFeed(reset = false) {
  if (state.loading) return;
  state.loading = true;
  if (reset) {
    state.page = 0;
    state.articles = [];
  }

  try {
    let result;
    if (state.useMock) {
      result = computeMockFeed();
    } else {
      const params = new URLSearchParams({
        page: String(state.page),
        size: String(state.size)
      });
      if (state.topic && state.topic !== "all") params.set("topic", state.topic);
      if (state.search) params.set("search", state.search);
      result = await apiRequest("GET", `/feed?${params.toString()}`);
    }

    if (reset) {
      state.articles = result.articles;
    } else {
      state.articles = state.articles.concat(result.articles);
    }

    renderArticles(state.articles, false);
    updateHero(state.articles[0]);
    updateSentiment(result.sentiment);
    updateTopicChips(result.topics);
    updateTrending(result.topics);
    updateFeedMeta(result);

    state.hasNext = result.hasNext;
    elements.loadMoreBtn.disabled = !state.hasNext;
  } catch (error) {
    if (!state.useMock && !hasLiveSession) {
      state.useMock = true;
      state.topic = state.preferredTopic;
      setDemoBanner(true);
      const fallback = computeMockFeed();
      state.articles = fallback.articles;
      renderArticles(state.articles, false);
      updateHero(state.articles[0]);
      updateSentiment(fallback.sentiment);
      updateTopicChips(fallback.topics);
      updateTrending(fallback.topics);
      updateFeedMeta(fallback);
      state.hasNext = fallback.hasNext;
      elements.loadMoreBtn.disabled = !state.hasNext;
    } else {
      setDemoBanner(state.useMock);
      renderLiveFeedError(error.message || "Failed to load live news.");
      showToast(error.message);
    }
  } finally {
    state.loading = false;
  }
}

function initSearch() {
  let timer;
  elements.searchInput.addEventListener("input", () => {
    clearTimeout(timer);
    timer = setTimeout(() => {
      state.search = elements.searchInput.value.trim();
      loadFeed(true);
    }, 350);
  });
}

function initEvents() {
  elements.loadMoreBtn.addEventListener("click", () => {
    if (!state.hasNext) return;
    state.page += 1;
    loadFeed(false);
  });

  elements.topicChips.addEventListener("click", (event) => {
    const button = event.target.closest(".topic-chip");
    if (!button) return;
    state.topic = button.dataset.topic;
    loadFeed(true);
  });

  elements.newsGrid.addEventListener("click", (event) => {
    const saveBtn = event.target.closest(".bookmark-btn");
    if (saveBtn) {
      const id = Number(saveBtn.dataset.id);
      const article = state.articles.find((item) => item.id === id);
      toggleSave(article);
      return;
    }
    const readBtn = event.target.closest(".read-btn");
    if (readBtn) {
      const id = Number(readBtn.dataset.id);
      const article = state.articles.find((item) => item.id === id);
      if (article) openArticle(article);
    }
  });

  elements.refreshFeed.addEventListener("click", () => loadFeed(true));
  elements.openSaved.addEventListener("click", () => {
    elements.savedList.scrollIntoView({ behavior: "smooth" });
  });
  elements.savedShortcut.addEventListener("click", (event) => {
    event.preventDefault();
    elements.savedList.scrollIntoView({ behavior: "smooth" });
  });
  elements.preferencesShortcut.addEventListener("click", (event) => {
    event.preventDefault();
    elements.preferenceCategory.scrollIntoView({ behavior: "smooth", block: "center" });
  });

  elements.savePreferenceBtn.addEventListener("click", (event) => {
    event.preventDefault();
    savePreferences();
  });

  elements.closeReaderBtn.addEventListener("click", () => closeReader(true));
  elements.readerModal.addEventListener("click", (event) => {
    if (event.target === elements.readerModal) {
      closeReader(true);
    }
  });

  elements.themeToggle.addEventListener("click", () => {
    const root = document.documentElement;
    const next = root.getAttribute("data-theme") === "dark" ? "light" : "dark";
    root.setAttribute("data-theme", next);
    localStorage.setItem("theme", next);
  });

  elements.userChip.addEventListener("click", () => {
    elements.userMenu.classList.toggle("open");
  });

  elements.logoutBtn.addEventListener("click", (event) => {
    event.preventDefault();
    localStorage.removeItem("jwtToken");
    window.location.href = "/login.html";
  });

  elements.menuToggle.addEventListener("click", () => {
    elements.mainMenu.classList.toggle("open");
  });
}

document.addEventListener("visibilitychange", () => {
  if (!elements.readerModal.classList.contains("open")) {
    return;
  }
  if (document.visibilityState === "hidden") {
    stopReaderTracking();
    flushReaderProgress(true);
  } else {
    startReaderTracking();
  }
});

window.addEventListener("beforeunload", () => {
  stopReaderTracking();
});

function initTheme() {
  const saved = localStorage.getItem("theme");
  if (saved) {
    document.documentElement.setAttribute("data-theme", saved);
  }
}

async function init() {
  setDemoBanner(state.useMock);
  initTheme();
  await loadPreferences();
  initSearch();
  initEvents();
  await loadFeed(true);
  await loadSaved();
}

init().catch((error) => {
  showToast(error.message || "Failed to load dashboard");
});
