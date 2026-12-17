/**
 * CareBridge Global Navigation, Warangal Location Autocomplete & Home Page Initialization
 */
const WARANGAL_SERVICE_LOCATIONS = [
  "Warangal",
  "Hanamkonda",
  "Kazipet",
  "Bollikunta",
  "Subedari",
  "Nakkalagutta",
  "Balasamudram",
  "Kothawada",
  "Lashkar Bazaar",
  "Kakatiya Medical College area",
  "Kakatiya University area",
  "Warangal Railway Station",
  "Kazipet Railway Station",
  "Vaagdevi College of Engineering area",
  "Mulugu Road",
  "Hunter Road",
  "Madikonda",
  "Enumamula",
  "Dharmasagar",
  "Fort Warangal"
];

function isValidWarangalLocationText(value) {
  const clean = (value || "").trim().toLowerCase();
  if (!clean) return false;
  return WARANGAL_SERVICE_LOCATIONS.some((loc) => {
    const l = loc.toLowerCase();
    return clean.includes(l) || l.includes(clean);
  });
}

function sanitizeWarangalAddress(address) {
  if (!address || !isValidWarangalLocationText(address)) {
    return "Hanamkonda, Warangal";
  }
  return address;
}

function initWarangalLocationInputs() {
  const targetIds = [
    "voice-location",
    "hs-location",
    "match-location",
    "filter-location",
    "ch-location",
    "ve-location"
  ];

  targetIds.forEach((id) => {
    const input = document.getElementById(id);
    if (!input || input.dataset.warangalBound === "true") return;

    input.dataset.warangalBound = "true";
    input.setAttribute("autocomplete", "off");
    if (input.value && !isValidWarangalLocationText(input.value)) {
      input.value = "Hanamkonda, Warangal";
    }

    const wrap = document.createElement("div");
    wrap.className = "warangal-loc-wrap";
    input.parentNode.insertBefore(wrap, input);
    wrap.appendChild(input);

    const dropdown = document.createElement("div");
    dropdown.className = "warangal-loc-dropdown";
    dropdown.style.display = "none";
    wrap.appendChild(dropdown);

    const renderOptions = () => {
      const q = input.value.trim().toLowerCase();
      const matches = q
        ? WARANGAL_SERVICE_LOCATIONS.filter((loc) => loc.toLowerCase().includes(q))
        : WARANGAL_SERVICE_LOCATIONS;

      if (!matches.length) {
        dropdown.innerHTML = `<div class="warangal-loc-empty">No matching Warangal location found.</div>`;
      } else {
        dropdown.innerHTML = matches
          .map((loc) => `<div class="warangal-loc-option" data-loc="${loc}">${loc}</div>`)
          .join("");
      }
      dropdown.style.display = "block";
    };

    input.addEventListener("focus", renderOptions);
    input.addEventListener("input", renderOptions);
    input.addEventListener("blur", () => {
      setTimeout(() => {
        dropdown.style.display = "none";
      }, 150);
    });

    dropdown.addEventListener("mousedown", (e) => {
      const opt = e.target.closest(".warangal-loc-option");
      if (!opt) {
        e.preventDefault();
        return;
      }
      e.preventDefault();
      input.value = opt.dataset.loc;
      dropdown.style.display = "none";
    });

    document.addEventListener("click", (e) => {
      if (!wrap.contains(e.target)) {
        dropdown.style.display = "none";
      }
    });
  });
}

async function syncCurrentUserFromDatabase() {
  const user = getCurrentUser();
  if (!user || !user.id || user.role === "DRIVER") {
    return;
  }

  try {
    const freshUser = await apiRequest(`/users/${user.id}`);
    if (!freshUser || (user.email && freshUser.email && freshUser.email.toLowerCase() !== user.email.toLowerCase())) {
      logoutUser();
      return;
    }
    setCurrentUser(freshUser);
    initNavbar();
    if (typeof populateProfileForm === "function" && document.getElementById("user-profile-form")) {
      populateProfileForm(freshUser);
    }
  } catch (err) {
    // Only invalidate session if backend explicitly confirms user record is missing
    if (err && /not found/i.test(err.message || "")) {
      logoutUser();
    }
  }
}

document.addEventListener("DOMContentLoaded", () => {
  if (typeof requireAuth === "function" && !requireAuth()) {
    return;
  }
  initNavbar();
  syncCurrentUserFromDatabase();
  initWarangalLocationInputs();
  initHomeSearch();
  if (typeof refreshLucideIcons === "function") {
    refreshLucideIcons();
  }
});

function initNavbar() {
  const navActions = document.getElementById("nav-actions");
  const navLinks = document.getElementById("nav-links");
  const menuToggle = document.getElementById("menu-toggle");
  const brandLink = document.querySelector(".brand");

  if (menuToggle && navLinks && !menuToggle.dataset.boundToggle) {
    menuToggle.dataset.boundToggle = "true";
    menuToggle.addEventListener("click", () => {
      navLinks.classList.toggle("open");
    });
  }

  const user = getCurrentUser();

  if (user) {
    const dashboardHref =
      typeof getDashboardForRole === "function"
        ? getDashboardForRole(user.role)
        : user.role === "PROVIDER"
        ? "provider-dashboard.html"
        : user.role === "DRIVER"
        ? "driver-dashboard.html"
        : user.role === "ADMIN"
        ? "admin-dashboard.html"
        : "user-dashboard.html";

    const landingHref =
      typeof getLandingPageForRole === "function"
        ? getLandingPageForRole(user.role)
        : dashboardHref;

    if (brandLink) {
      brandLink.setAttribute("href", landingHref);
    }

    if (menuToggle) {
      menuToggle.style.display = "";
    }

    if (navLinks) {
      const currentPage = (window.location.pathname || "").toLowerCase().split("/").pop() || "index.html";
      const currentHash = (window.location.hash || "").toLowerCase();
      let navItems = [];

      if (user.role === "PROVIDER") {
        navItems = [
          { href: "provider-dashboard.html", label: "Dashboard", match: ["provider-dashboard.html"] },
          { href: "provider-completed-bookings.html", label: "Completed Bookings", match: ["provider-completed-bookings.html"] }
        ];
      } else if (user.role === "DRIVER") {
        navItems = [
          { href: "driver-dashboard.html", label: "Dashboard", match: ["driver-dashboard.html"] },
          { href: "driver-completed-rides.html", label: "Completed Rides", match: ["driver-completed-rides.html"] }
        ];
      } else if (user.role === "ADMIN") {
        navItems = [
          { href: "admin-dashboard.html", label: "Admin Dashboard", match: ["admin-dashboard.html"] }
        ];
      } else {
        navItems = [
          { href: "index.html", label: "Home", match: ["index.html", ""] },
          { href: "home-services.html", label: "Home Services", match: ["home-services.html"] },
          { href: "vehicle-emergency.html", label: "Vehicle Emergency", match: ["vehicle-emergency.html"] },
          { href: "community-helpers.html", label: "Community Helpers", match: ["community-helpers.html"] },
          { href: "travel.html", label: "Travel", match: ["travel.html", "travel-booking.html"] },
          { href: "voice-support.html", label: "AI Assistant", match: ["voice-support.html"] },
          { href: "user-dashboard.html", label: "Dashboard", match: ["user-dashboard.html"] }
        ];
      }

      navLinks.style.display = "";
      navLinks.innerHTML = navItems
        .map((item, idx) => {
          const isActive = item.hash
            ? (currentHash ? currentHash === item.hash : idx === 0)
            : (item.match || []).includes(currentPage);
          return `<a href="${item.href}"${isActive ? ' class="active"' : ""}>${item.label}</a>`;
        })
        .join("");

      if (user.role === "PROVIDER" || user.role === "DRIVER") {
        navLinks.querySelectorAll("a").forEach((link) => {
          link.addEventListener("click", () => {
            navLinks.querySelectorAll("a").forEach((a) => a.classList.remove("active"));
            link.classList.add("active");
          });
        });
      }
    }

    if (navActions) {
      const accountHref = user.role === "USER" ? "profile.html" : dashboardHref;
      navActions.innerHTML = `
        <a href="${accountHref}" class="btn btn-outline btn-sm">
          ${user.name.split(" ")[0]} (${user.role})
        </a>
        <button class="btn btn-primary btn-sm" onclick="logoutUser()">Logout</button>
      `;
    }
  } else {
    if (brandLink) {
      brandLink.setAttribute("href", "login.html");
    }
    if (menuToggle) {
      menuToggle.style.display = "none";
    }
    if (navLinks) {
      navLinks.innerHTML = "";
      navLinks.style.display = "none";
    }
    if (navActions) {
      navActions.innerHTML = `
        <a href="login.html" class="btn btn-outline btn-sm">Login</a>
        <a href="register.html" class="btn btn-primary btn-sm">Register</a>
      `;
    }
  }
}

function initHomeSearch() {
  const form = document.getElementById("home-match-form");
  const resultsGrid = document.getElementById("home-matched-providers");
  if (!form || !resultsGrid) return;

  const loadMatched = async (category = "", location = "") => {
    try {
      const params = new URLSearchParams();
      if (category) params.append("category", category);
      if (location) params.append("location", location);
      const gps = await tryGetFreshGpsPosition();
      if (gps) {
        params.append("latitude", gps.lat);
        params.append("longitude", gps.lng);
      }

      const providers = await apiRequest(`/matching/providers?${params.toString()}`);
      if (!providers.length) {
        resultsGrid.innerHTML = `<p class="muted">No nearby providers matched your query.</p>`;
        return;
      }
      resultsGrid.innerHTML = providers.slice(0, 6).map((p) => renderProviderCard(p)).join("");
      if (typeof refreshLucideIcons === "function") {
        refreshLucideIcons();
      }
    } catch (err) {
      resultsGrid.innerHTML = `<p class="muted">Connect backend server to load live providers (${err.message}).</p>`;
    }
  };

  form.addEventListener("submit", (e) => {
    e.preventDefault();
    const category = document.getElementById("match-category").value;
    const location = document.getElementById("match-location").value.trim();
    if (location && !isValidWarangalLocationText(location)) {
      showToast("No matching Warangal location found.", "error");
      return;
    }
    loadMatched(category, location);
  });

  loadMatched();
}
