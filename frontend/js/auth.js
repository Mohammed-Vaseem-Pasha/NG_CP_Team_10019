/**
 * Login, Registration & Common Route Authentication Guard (USER, PROVIDER, DRIVER, ADMIN)
 */
function isPublicAuthPage() {
  const path = (window.location.pathname || "").toLowerCase();
  const page = path.split("/").pop() || "index.html";
  return page === "login.html" || page === "register.html";
}

function getAuthenticatedUser() {
  const raw = localStorage.getItem("carebridge_user");
  if (!raw) return null;
  try {
    const parsed = JSON.parse(raw);
    if (!parsed || typeof parsed !== "object") return null;
    if (!parsed.id && !parsed.email) return null;
    return parsed;
  } catch {
    return null;
  }
}

function getDashboardForRole(role) {
  if (role === "PROVIDER") return "provider-dashboard.html";
  if (role === "DRIVER") return "driver-dashboard.html";
  if (role === "ADMIN") return "admin-dashboard.html";
  return "user-dashboard.html";
}

function getLandingPageForRole(role) {
  if (role === "PROVIDER") return "provider-dashboard.html";
  if (role === "DRIVER") return "driver-dashboard.html";
  if (role === "ADMIN") return "admin-dashboard.html";
  return "index.html";
}

function getCurrentPageName() {
  const path = (window.location.pathname || "").toLowerCase();
  const page = path.split("/").pop();
  return page || "index.html";
}

function isPageAllowedForRole(role, pageName) {
  const page = (pageName || "index.html").toLowerCase();
  if (role === "PROVIDER") {
    return page === "provider-dashboard.html" || page === "provider-completed-bookings.html";
  }
  if (role === "DRIVER") {
    return page === "driver-dashboard.html" || page === "driver-completed-rides.html";
  }
  if (role === "ADMIN") {
    return page === "admin-dashboard.html" || page === "profile.html";
  }
  // USER role: customer pages only (cannot access provider, driver, or admin dashboards)
  const userPages = new Set([
    "index.html",
    "home-services.html",
    "vehicle-emergency.html",
    "community-helpers.html",
    "travel.html",
    "travel-booking.html",
    "voice-support.html",
    "user-dashboard.html",
    "profile.html"
  ]);
  return userPages.has(page);
}

function redirectToLogin() {
  if (document.documentElement) {
    document.documentElement.style.display = "none";
  }
  window.location.replace("login.html");
}

function redirectToRoleHome(role) {
  if (document.documentElement) {
    document.documentElement.style.display = "none";
  }
  window.location.replace(getLandingPageForRole(role));
}

function requireAuth() {
  const user = getAuthenticatedUser();
  if (isPublicAuthPage()) {
    if (user) {
      redirectToRoleHome(user.role);
      return false;
    }
    if (document.documentElement) {
      document.documentElement.style.display = "";
    }
    return true;
  }
  if (!user) {
    redirectToLogin();
    return false;
  }
  const currentPage = getCurrentPageName();
  if (!isPageAllowedForRole(user.role, currentPage)) {
    redirectToRoleHome(user.role);
    return false;
  }
  if (document.documentElement) {
    document.documentElement.style.display = "";
  }
  return true;
}

// Execute immediately before protected page content is painted
requireAuth();

window.addEventListener("pagehide", () => {
  if (!isPublicAuthPage() && document.documentElement) {
    document.documentElement.style.display = "none";
  }
});

// Re-check on browser Back/Forward (including bfcache restore), tab focus, and logout across tabs
window.addEventListener("pageshow", () => {
  requireAuth();
});

window.addEventListener("popstate", () => {
  requireAuth();
});

document.addEventListener("visibilitychange", () => {
  if (document.visibilityState === "visible") {
    requireAuth();
  }
});

window.addEventListener("storage", (e) => {
  if (e.key === "carebridge_user" || e.key === null) {
    requireAuth();
  }
});

document.addEventListener("DOMContentLoaded", () => {
  const loginForm = document.getElementById("login-form");
  if (loginForm) {
    loginForm.addEventListener("submit", handleLogin);
  }

  const registerForm = document.getElementById("register-form");
  if (registerForm) {
    const roleSelect = document.getElementById("reg-role");
    const providerFields = document.getElementById("provider-extra-fields");
    const driverFields = document.getElementById("driver-extra-fields");

    roleSelect?.addEventListener("change", () => {
      if (providerFields) providerFields.style.display = roleSelect.value === "PROVIDER" ? "block" : "none";
      if (driverFields) driverFields.style.display = roleSelect.value === "DRIVER" ? "block" : "none";
    });

    registerForm.addEventListener("submit", handleRegister);
  }
});

async function handleLogin(e) {
  e.preventDefault();
  const email = document.getElementById("login-email").value.trim();
  const password = document.getElementById("login-password").value;

  try {
    const user = await apiRequest("/users/login", {
      method: "POST",
      body: JSON.stringify({ email, password })
    });
    setCurrentUser(user);
    showToast(`Welcome back, ${user.name}!`, "success");
    setTimeout(() => {
      window.location.replace(getLandingPageForRole(user.role));
    }, 600);
  } catch (err) {
    showToast(err.message, "error");
  }
}

function fillDemoCredentials(type) {
  const emailEl = document.getElementById("login-email");
  const passEl = document.getElementById("login-password");
  if (!emailEl || !passEl) return;
  if (type === "provider") {
    emailEl.value = "provider@carebridge.com";
    passEl.value = "password123";
  } else if (type === "driver") {
    emailEl.value = "driver@carebridge.com";
    passEl.value = "driver123";
  } else {
    emailEl.value = "user@carebridge.com";
    passEl.value = "password123";
  }
}

async function handleRegister(e) {
  e.preventDefault();
  const role = document.getElementById("reg-role").value;

  const payload = {
    name: document.getElementById("reg-name").value.trim(),
    email: document.getElementById("reg-email").value.trim(),
    phone: document.getElementById("reg-phone").value.trim(),
    password: document.getElementById("reg-password").value,
    address: document.getElementById("reg-address").value.trim(),
    latitude: parseFloat(document.getElementById("reg-lat").value) || 18.0072,
    longitude: parseFloat(document.getElementById("reg-lng").value) || 79.5584,
    role
  };

  if (role === "PROVIDER") {
    payload.providerType = document.getElementById("reg-provider-type").value;
    payload.serviceCategory = document.getElementById("reg-service-category").value.trim();
    payload.experience = parseInt(document.getElementById("reg-experience").value, 10) || 1;
    payload.charges = parseFloat(document.getElementById("reg-charges").value) || 300;
  } else if (role === "DRIVER") {
    payload.vehicleType = document.getElementById("reg-vehicle-type").value;
    payload.vehicleNumber = document.getElementById("reg-vehicle-number").value.trim();
  }

  try {
    const user = await apiRequest("/users/register", {
      method: "POST",
      body: JSON.stringify(payload)
    });
    setCurrentUser(user);
    showToast("Account created successfully!", "success");
    setTimeout(() => {
      window.location.replace(getLandingPageForRole(user.role));
    }, 700);
  } catch (err) {
    showToast(err.message, "error");
  }
}

function detectBrowserLocation(latInputId, lngInputId) {
  if (!navigator.geolocation) {
    showToast("Geolocation is not supported by your browser.", "error");
    return;
  }
  navigator.geolocation.getCurrentPosition(
    (pos) => {
      document.getElementById(latInputId).value = pos.coords.latitude.toFixed(6);
      document.getElementById(lngInputId).value = pos.coords.longitude.toFixed(6);
      showToast("GPS coordinates captured!", "success");
    },
    () => {
      showToast("Unable to access GPS location. Default coordinates kept.", "error");
    }
  );
}
