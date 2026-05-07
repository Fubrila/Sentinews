const API_BASE = "/api/auth";
const CAPTCHA_CONFIG_URL = `${API_BASE}/captcha/config`;
let captchaEnabled = false;
let captchaWidgetId = null;
let captchaProvider = "recaptcha";
let hcaptchaOnloadPromise = null;

function showMessage(message, type = "error") {
  const box = document.getElementById("formMessage");
  if (!box) return;
  box.textContent = message;
  box.className = `message ${type}`;
}

function clearMessage() {
  const box = document.getElementById("formMessage");
  if (!box) return;
  box.className = "message hidden";
  box.textContent = "";
}

function setCaptchaHelp(message) {
  const help = document.getElementById("captchaHelp");
  if (!help) return;
  if (!message) {
    help.classList.add("hidden");
    help.textContent = "";
    return;
  }
  help.textContent = message;
  help.classList.remove("hidden");
}

function loadScript(src) {
  return new Promise((resolve, reject) => {
    if (document.querySelector(`script[src="${src}"]`)) {
      resolve();
      return;
    }
    const script = document.createElement("script");
    script.src = src;
    script.async = true;
    script.defer = true;
    script.onload = () => resolve();
    script.onerror = () => reject(new Error("Failed to load script"));
    document.head.appendChild(script);
  });
}

async function loadCaptchaScript() {
  try {
    await loadScript("https://www.google.com/recaptcha/api.js?render=explicit");
    return;
  } catch (error) {
    // Fall through to recaptcha.net for restricted networks.
  }
  await loadScript("https://www.recaptcha.net/recaptcha/api.js?render=explicit");
}

async function loadTurnstileScript() {
  await loadScript("https://challenges.cloudflare.com/turnstile/v0/api.js?render=explicit");
}

async function loadHcaptchaScript() {
  if (window.hcaptcha) return;
  if (hcaptchaOnloadPromise) {
    await hcaptchaOnloadPromise;
    return;
  }

  hcaptchaOnloadPromise = new Promise((resolve, reject) => {
    const callbackName = "onHcaptchaLoaded";
    if (typeof window[callbackName] !== "function") {
      window[callbackName] = () => resolve();
    }

    const src = `https://js.hcaptcha.com/1/api.js?render=explicit&onload=${callbackName}&recaptchacompat=off`;
    const script = document.createElement("script");
    script.src = src;
    script.async = true;
    script.defer = true;
    script.onload = () => {
      if (window.hcaptcha) resolve();
    };
    script.onerror = () => reject(new Error("Failed to load hCaptcha"));
    document.head.appendChild(script);
  });

  await hcaptchaOnloadPromise;
}

async function setupLoginCaptcha() {
  const container = document.getElementById("loginCaptcha");
  if (!container) return;

  try {
    const response = await fetch(CAPTCHA_CONFIG_URL);
    const config = await response.json();

    if (!config || !config.enabled) {
      captchaEnabled = false;
      return;
    }

    captchaEnabled = true;
    captchaProvider = (config.provider || "recaptcha").toLowerCase();
    if (!config.siteKey) {
      setCaptchaHelp("Captcha is not configured. Add your site key.");
      return;
    }

    if (captchaProvider === "turnstile") {
      await loadTurnstileScript();
      if (typeof turnstile === "undefined") {
        setCaptchaHelp("Captcha failed to load. Please refresh.");
        return;
      }
      captchaWidgetId = turnstile.render(container, { sitekey: config.siteKey });
      return;
    }

    if (captchaProvider === "hcaptcha") {
      await loadHcaptchaScript();
      if (typeof hcaptcha === "undefined") {
        setCaptchaHelp("Captcha failed to load. Please refresh.");
        return;
      }
      captchaWidgetId = hcaptcha.render(container, { sitekey: config.siteKey });
      return;
    }

    if (captchaProvider !== "recaptcha") {
      setCaptchaHelp("Unsupported captcha provider.");
      return;
    }

    await loadCaptchaScript();
    if (typeof grecaptcha === "undefined") {
      setCaptchaHelp("Captcha failed to load. Please refresh.");
      return;
    }

    captchaWidgetId = grecaptcha.render(container, { sitekey: config.siteKey });
  } catch (error) {
    captchaEnabled = true;
    setCaptchaHelp("Captcha failed to load. Check your network or ad blocker, then refresh.");
  }
}

function getCaptchaToken() {
  if (!captchaEnabled) return null;
  if (captchaProvider === "turnstile") {
    if (typeof turnstile === "undefined" || captchaWidgetId === null) {
      return null;
    }
    return turnstile.getResponse(captchaWidgetId);
  }
  if (captchaProvider === "hcaptcha") {
    if (typeof hcaptcha === "undefined" || captchaWidgetId === null) {
      return null;
    }
    return hcaptcha.getResponse(captchaWidgetId);
  }
  if (typeof grecaptcha === "undefined" || captchaWidgetId === null) {
    return null;
  }
  return grecaptcha.getResponse(captchaWidgetId);
}

function resetCaptcha() {
  if (!captchaEnabled) return;
  if (captchaProvider === "turnstile") {
    if (typeof turnstile === "undefined" || captchaWidgetId === null) return;
    turnstile.reset(captchaWidgetId);
    return;
  }
  if (captchaProvider === "hcaptcha") {
    if (typeof hcaptcha === "undefined" || captchaWidgetId === null) return;
    hcaptcha.reset(captchaWidgetId);
    return;
  }
  if (typeof grecaptcha === "undefined" || captchaWidgetId === null) return;
  grecaptcha.reset(captchaWidgetId);
}

async function apiPost(url, body, token) {
  const headers = { "Content-Type": "application/json" };
  if (token) headers.Authorization = `Bearer ${token}`;

  const response = await fetch(url, {
    method: "POST",
    headers,
    body: JSON.stringify(body)
  });

  const data = await response.json().catch(() => ({}));
  if (!response.ok) {
    let message = data.message || "Request failed";
    if (data.validationErrors && typeof data.validationErrors === "object") {
      const list = Object.values(data.validationErrors).filter(Boolean);
      if (list.length > 0) message = list.join(" ");
    }
    throw new Error(message);
  }

  return data;
}

function saveToken(token, rememberMe) {
  if (!token) return;
  if (rememberMe) localStorage.setItem("jwtToken", token);
  else sessionStorage.setItem("jwtToken", token);
}

function getStoredToken() {
  return localStorage.getItem("jwtToken") || sessionStorage.getItem("jwtToken");
}

function passwordScore(password) {
  let score = 0;
  if (password.length >= 8) score++;
  if (/[A-Z]/.test(password)) score++;
  if (/[a-z]/.test(password)) score++;
  if (/\d/.test(password)) score++;
  if (/[^A-Za-z0-9]/.test(password)) score++;
  return score;
}

function updatePasswordMeter(password) {
  const meter = document.getElementById("passwordMeter");
  if (!meter) return;
  const score = passwordScore(password);
  meter.style.width = `${(score / 5) * 100}%`;

  if (score <= 2) meter.style.backgroundColor = "#ef4444";
  else if (score <= 3) meter.style.backgroundColor = "#f59e0b";
  else meter.style.backgroundColor = "#16a34a";
}

function setupLogin() {
  const form = document.getElementById("loginForm");
  if (!form) return;
  const loginStartMs = Date.now();

  form.addEventListener("submit", async (event) => {
    event.preventDefault();
    clearMessage();

    const email = document.getElementById("email").value.trim();
    const password = document.getElementById("password").value;
    const rememberMe = document.getElementById("rememberMe")?.checked;

    if (!email || !password) {
      showMessage("Email and password are required.");
      return;
    }

    try {
      const captchaToken = getCaptchaToken();
      if (captchaEnabled && !captchaToken) {
        showMessage("Please complete the CAPTCHA.");
        return;
      }

      const result = await apiPost(`${API_BASE}/login`, { email, password, captchaToken, loginStartMs });
      saveToken(result.token, rememberMe);
      showMessage("Login successful. Redirecting...", "success");
      const next = result.redirectPath || "/index.html";
      setTimeout(() => { window.location.href = next; }, 700);
    } catch (error) {
      resetCaptcha();
      showMessage(error.message);
    }
  });

  document.getElementById("forgotPasswordLink")?.addEventListener("click", async (event) => {
    event.preventDefault();
    clearMessage();
    const email = document.getElementById("email").value.trim();

    if (!email) {
      showMessage("Enter your email first, then click Forgot password.");
      return;
    }

    try {
      const result = await apiPost(`${API_BASE}/forgot-password`, { email });
      showMessage(result.message || "Reset link sent.", "success");
    } catch (error) {
      showMessage(error.message);
    }
  });

  document.getElementById("googleLoginBtn")?.addEventListener("click", async () => {
    clearMessage();
    const idToken = prompt("Paste Google ID token for demo:");
    if (!idToken) return;

    try {
      const result = await apiPost(`${API_BASE}/google`, { idToken });
      saveToken(result.token, true);
      showMessage("Google login successful. Redirecting...", "success");
      const next = result.redirectPath || "/index.html";
      setTimeout(() => { window.location.href = next; }, 700);
    } catch (error) {
      showMessage(error.message);
    }
  });

  document.getElementById("facebookLoginBtn")?.addEventListener("click", () => {
    showMessage("Facebook login integration is coming soon.", "success");
  });
}

function setupRegisterSteps() {
  const steps = Array.from(document.querySelectorAll(".form-step"));
  if (steps.length === 0) return { getStep: () => 1 };

  const progressBar = document.getElementById("registerProgress");
  const dots = Array.from(document.querySelectorAll("[data-step-dot]"));
  let current = 1;

  const syncStep = () => {
    steps.forEach((step) => {
      step.classList.toggle("active", Number(step.dataset.step) === current);
    });

    dots.forEach((dot) => {
      dot.classList.toggle("active", Number(dot.dataset.stepDot) <= current);
    });

    if (progressBar) {
      progressBar.style.width = `${(current / steps.length) * 100}%`;
    }
  };

  document.querySelectorAll("[data-next-step]").forEach((button) => {
    button.addEventListener("click", () => {
      clearMessage();
      if (current < steps.length) {
        current += 1;
        syncStep();
      }
    });
  });

  document.querySelectorAll("[data-prev-step]").forEach((button) => {
    button.addEventListener("click", () => {
      clearMessage();
      if (current > 1) {
        current -= 1;
        syncStep();
      }
    });
  });

  return { getStep: () => current };
}

function setupRegisterTopicSync() {
  const hidden = document.getElementById("newsGenre");
  if (!hidden) return;

  document.querySelectorAll('input[name="topicChoice"]').forEach((radio) => {
    radio.addEventListener("change", () => {
      if (radio.checked) hidden.value = radio.value;
    });
  });
}

function setupRegister() {
  const form = document.getElementById("registerForm");
  if (!form) return;

  const stepController = setupRegisterSteps();
  setupRegisterTopicSync();

  document.getElementById("password")?.addEventListener("input", (event) => {
    updatePasswordMeter(event.target.value);
  });

  form.addEventListener("submit", async (event) => {
    event.preventDefault();
    clearMessage();

    const firstName = document.getElementById("firstName").value.trim();
    const lastName = document.getElementById("lastName").value.trim();
    const email = document.getElementById("email").value.trim();
    const password = document.getElementById("password").value;
    const confirmPassword = document.getElementById("confirmPassword").value;
    const ageValue = document.getElementById("age").value;
    const age = Number(ageValue);
    const newsGenre = document.getElementById("newsGenre").value;
    const termsAccepted = document.getElementById("termsAccepted").checked;

    if (!firstName || !lastName || !email || !password || !confirmPassword || !ageValue || !newsGenre) {
      showMessage("All fields are required.");
      return;
    }

    if (stepController.getStep() < 3) {
      showMessage("Complete all registration steps.");
      return;
    }

    if (!Number.isInteger(age) || age < 13 || age > 120) {
      showMessage("Please enter a valid age between 13 and 120.");
      return;
    }

    if (password !== confirmPassword) {
      showMessage("Passwords do not match.");
      return;
    }

    if (passwordScore(password) < 3) {
      showMessage("Use a stronger password.");
      return;
    }

    if (!termsAccepted) {
      showMessage("You must accept Terms and Conditions.");
      return;
    }

    try {
      const result = await apiPost(`${API_BASE}/register`, {
        firstName,
        lastName,
        email,
        password,
        age,
        newsGenre
      });

      showMessage(result.message || "Registration successful.", "success");
      form.reset();
      document.getElementById("newsGenre").value = "technology";
      updatePasswordMeter("");
    } catch (error) {
      showMessage(error.message);
    }
  });

  document.getElementById("googleSignupBtn")?.addEventListener("click", async () => {
    clearMessage();
    const idToken = prompt("Paste Google ID token for demo:");
    if (!idToken) return;

    try {
      const result = await apiPost(`${API_BASE}/google`, { idToken });
      localStorage.setItem("jwtToken", result.token);
      showMessage("Signup successful. Redirecting...", "success");
      const next = result.redirectPath || "/index.html";
      setTimeout(() => { window.location.href = next; }, 700);
    } catch (error) {
      showMessage(error.message);
    }
  });

  document.getElementById("facebookSignupBtn")?.addEventListener("click", () => {
    showMessage("Facebook signup integration is coming soon.", "success");
  });
}

async function logout() {
  const token = getStoredToken();
  try {
    await apiPost(`${API_BASE}/logout`, {}, token);
  } catch (error) {
    // best effort
  } finally {
    localStorage.removeItem("jwtToken");
    sessionStorage.removeItem("jwtToken");
  }
}

setupLoginCaptcha();
setupLogin();
setupRegister();
