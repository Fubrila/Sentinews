const sampleNews = [
  {
    id: 1,
    title: "Tech Company Announces Breakthrough AI Chip",
    description: "New processor promises 10x faster performance for edge devices and enterprise workloads.",
    category: "Technology",
    sentiment: "positive",
    imageClass: "tech",
    author: "John Doe",
    time: "2 hours ago",
    reads: "1.2k"
  },
  {
    id: 2,
    title: "Global Markets Dip as Energy Costs Rise",
    description: "Analysts warn of short-term pressure on manufacturing and logistics sectors.",
    category: "Business",
    sentiment: "negative",
    imageClass: "business",
    author: "Aisha Bello",
    time: "1 hour ago",
    reads: "2.1k"
  },
  {
    id: 3,
    title: "National Team Clinches Dramatic Late Victory",
    description: "Fans celebrate after a final-minute strike seals a major tournament win.",
    category: "Sports",
    sentiment: "positive",
    imageClass: "sports",
    author: "Marco Hill",
    time: "35 mins ago",
    reads: "3.8k"
  },
  {
    id: 4,
    title: "Health Agency Publishes New Vaccination Guidelines",
    description: "Officials release updated recommendations ahead of next flu season.",
    category: "Health",
    sentiment: "neutral",
    imageClass: "health",
    author: "Priya Thomas",
    time: "4 hours ago",
    reads: "980"
  },
  {
    id: 5,
    title: "Film Festival Spotlights New Wave of African Cinema",
    description: "Independent directors earn global attention with award-winning premieres.",
    category: "Entertainment",
    sentiment: "positive",
    imageClass: "entertainment",
    author: "Liam Gray",
    time: "3 hours ago",
    reads: "1.9k"
  },
  {
    id: 6,
    title: "Severe Flooding Disrupts Transit Across Coastal Region",
    description: "Emergency teams mobilize as transport and schools face temporary shutdown.",
    category: "World",
    sentiment: "negative",
    imageClass: "world",
    author: "Nina Park",
    time: "50 mins ago",
    reads: "4.2k"
  },
  {
    id: 7,
    title: "Space Agency Confirms Timeline for Lunar Mission",
    description: "Officials share payload details and launch milestones for upcoming mission.",
    category: "Science",
    sentiment: "neutral",
    imageClass: "science",
    author: "Omar Reed",
    time: "5 hours ago",
    reads: "1.1k"
  },
  {
    id: 8,
    title: "Parliament Advances Digital Rights Bill",
    description: "The proposed framework targets data safety and platform accountability.",
    category: "Politics",
    sentiment: "neutral",
    imageClass: "politics",
    author: "Sofia Kent",
    time: "6 hours ago",
    reads: "1.5k"
  }
];

const sentimentEmoji = {
  positive: "??",
  negative: "??",
  neutral: "?"
};

let activeTopic = "All";
let carouselIndex = 0;
let carouselTimer;

function initTheme() {
  const root = document.documentElement;
  const saved = localStorage.getItem("theme");
  if (saved) root.setAttribute("data-theme", saved);

  const toggle = document.getElementById("themeToggle");
  toggle?.addEventListener("click", () => {
    const next = root.getAttribute("data-theme") === "dark" ? "light" : "dark";
    root.setAttribute("data-theme", next);
    localStorage.setItem("theme", next);
  });
}

function initMenu() {
  const menu = document.getElementById("mainMenu");
  document.getElementById("menuToggle")?.addEventListener("click", () => {
    menu?.classList.toggle("open");
  });

  const userMenu = document.getElementById("userMenu");
  userMenu?.addEventListener("click", () => userMenu.classList.toggle("open"));
}

function cardImageClass(type) {
  const map = {
    tech: "linear-gradient(130deg,#1e3a8a,#0ea5e9)",
    business: "linear-gradient(130deg,#334155,#0f766e)",
    sports: "linear-gradient(130deg,#0f766e,#22c55e)",
    health: "linear-gradient(130deg,#1d4ed8,#0ea5e9)",
    entertainment: "linear-gradient(130deg,#7c3aed,#ec4899)",
    world: "linear-gradient(130deg,#7f1d1d,#ef4444)",
    science: "linear-gradient(130deg,#4338ca,#06b6d4)",
    politics: "linear-gradient(130deg,#475569,#1e293b)"
  };
  return map[type] || "linear-gradient(130deg,#334155,#1e3a8a)";
}

function renderFeatured() {
  const featured = sampleNews[0];
  const block = document.getElementById("featuredArticle");
  if (!block) return;

  block.innerHTML = `
    <div class="featured-media" style="background:${cardImageClass(featured.imageClass)}"></div>
    <div class="featured-body">
      <span class="badge ${featured.sentiment} pulse">${sentimentEmoji[featured.sentiment]} ${featured.sentiment}</span>
      <h1 class="featured-title">${featured.title}</h1>
      <p style="color:var(--c-secondary);">${featured.description}</p>
      <div class="meta"><span>By ${featured.author}</span><span>${featured.time}</span><span>${featured.reads} reads</span></div>
      <div style="margin-top:14px;"><button class="btn btn-solid">Read More</button></div>
    </div>
  `;

  const miniOne = document.getElementById("miniOne");
  const miniTwo = document.getElementById("miniTwo");
  if (miniOne) {
    const one = sampleNews[1];
    miniOne.innerHTML = `<span class="badge ${one.sentiment}">${sentimentEmoji[one.sentiment]} ${one.category}</span><h3>${one.title}</h3><div class="meta"><span>${one.time}</span><span>${one.reads} reads</span></div>`;
  }
  if (miniTwo) {
    const two = sampleNews[2];
    miniTwo.innerHTML = `<span class="badge ${two.sentiment}">${sentimentEmoji[two.sentiment]} ${two.category}</span><h3>${two.title}</h3><div class="meta"><span>${two.time}</span><span>${two.reads} reads</span></div>`;
  }
}

function filteredNews() {
  if (activeTopic === "All") return sampleNews;
  return sampleNews.filter((article) => article.category === activeTopic);
}

function renderGrid() {
  const grid = document.getElementById("newsGrid");
  if (!grid) return;

  const news = filteredNews();
  grid.innerHTML = news.map((article) => `
    <article class="news-card surface">
      <div class="image" style="background:${cardImageClass(article.imageClass)}"></div>
      <button class="bookmark-btn" data-id="${article.id}" title="Save">?</button>
      <div class="content">
        <span class="badge ${article.sentiment}">${article.category}</span>
        <h3>${article.title}</h3>
        <p>${article.description}</p>
        <div class="meta">
          <span>${sentimentEmoji[article.sentiment]} ${article.sentiment}</span>
          <span>By ${article.author}</span>
          <span>${article.time}</span>
        </div>
      </div>
    </article>
  `).join("");

  grid.querySelectorAll(".bookmark-btn").forEach((button) => {
    button.addEventListener("click", () => {
      button.textContent = "?";
      showToast("Saved to your reading list.");
      openModal();
    });
  });
}

function renderTopics() {
  const wrap = document.getElementById("topicChips");
  if (!wrap) return;

  const allTopics = ["All", ...new Set(sampleNews.map((item) => item.category))];
  wrap.innerHTML = allTopics.map((topic) => {
    const count = topic === "All" ? sampleNews.length : sampleNews.filter((item) => item.category === topic).length;
    return `<button class="topic-chip ${topic === activeTopic ? "active" : ""}" data-topic="${topic}">${topic} (${count})</button>`;
  }).join("");

  wrap.querySelectorAll(".topic-chip").forEach((chip) => {
    chip.addEventListener("click", () => {
      activeTopic = chip.dataset.topic;
      renderTopics();
      renderGrid();
    });
  });
}

function renderTrending() {
  const list = document.getElementById("trendingList");
  if (!list) return;

  const trending = [...sampleNews].sort((a, b) => {
    const getReads = (value) => value.endsWith("k") ? parseFloat(value) * 1000 : parseFloat(value);
    return getReads(b.reads) - getReads(a.reads);
  }).slice(0, 6);

  list.innerHTML = trending.map((item, idx) => `
    <article class="trend-item surface">
      <div class="trend-rank">${idx + 1}</div>
      <div>
        <strong>${item.title}</strong>
        <div class="meta"><span>${item.time}</span></div>
      </div>
      <span class="badge ${item.sentiment}">${sentimentEmoji[item.sentiment]}</span>
    </article>
  `).join("");
}

function renderCarousel() {
  const track = document.getElementById("carouselTrack");
  if (!track) return;

  track.innerHTML = sampleNews.slice(0, 4).map((item) => `
    <article class="carousel-item">
      <div class="carousel-image" style="background:${cardImageClass(item.imageClass)}"></div>
      <div>
        <span class="badge ${item.sentiment}">${item.category}</span>
        <h3 style="margin:10px 0;">${item.title}</h3>
        <p style="color:var(--c-secondary);">${item.description}</p>
        <div class="meta"><span>${item.author}</span><span>${item.time}</span></div>
        <button class="btn btn-solid" style="margin-top:10px;">Read Story</button>
      </div>
    </article>
  `).join("");

  const total = 4;
  const apply = () => {
    track.style.transform = `translateX(-${carouselIndex * 100}%)`;
  };

  document.getElementById("carouselPrev")?.addEventListener("click", () => {
    carouselIndex = (carouselIndex - 1 + total) % total;
    apply();
  });

  document.getElementById("carouselNext")?.addEventListener("click", () => {
    carouselIndex = (carouselIndex + 1) % total;
    apply();
  });

  clearInterval(carouselTimer);
  carouselTimer = setInterval(() => {
    carouselIndex = (carouselIndex + 1) % total;
    apply();
  }, 5000);
}

function showToast(message) {
  const wrap = document.getElementById("toastWrap");
  if (!wrap) return;

  const toast = document.createElement("div");
  toast.className = "toast";
  toast.textContent = message;
  wrap.appendChild(toast);
  setTimeout(() => toast.remove(), 2200);
}

function openModal() {
  document.getElementById("confirmModal")?.classList.add("open");
}

function closeModal() {
  document.getElementById("confirmModal")?.classList.remove("open");
}

function initModal() {
  document.getElementById("closeModal")?.addEventListener("click", closeModal);
  document.getElementById("confirmModal")?.addEventListener("click", (event) => {
    if (event.target.id === "confirmModal") closeModal();
  });
}

function initNewsletter() {
  document.getElementById("newsletterForm")?.addEventListener("submit", (event) => {
    event.preventDefault();
    const email = document.getElementById("newsletterEmail");
    if (!email?.value) return;
    showToast("Subscribed. Daily sentiment digest enabled.");
    email.value = "";
  });
}

function initSearch() {
  document.getElementById("searchInput")?.addEventListener("keydown", (event) => {
    if (event.key === "Enter") {
      event.preventDefault();
      showToast("Search demo: connected to sample data.");
    }
  });
}

function initReveal() {
  const observer = new IntersectionObserver((entries) => {
    entries.forEach((entry) => {
      if (entry.isIntersecting) {
        entry.target.classList.add("in");
        observer.unobserve(entry.target);
      }
    });
  }, { threshold: 0.12 });

  document.querySelectorAll(".reveal").forEach((item) => observer.observe(item));
}

function init() {
  initTheme();
  initMenu();
  renderFeatured();
  renderTopics();
  renderGrid();
  renderTrending();
  renderCarousel();
  initModal();
  initNewsletter();
  initSearch();
  initReveal();
}

init();
