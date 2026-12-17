/**
 * CareBridge Shared API Client, Session Store, and UI Helpers
 */
const API_BASE_URL = "https://ng-cp-team-10019.onrender.com/api";

async function apiRequest(endpoint, options = {}) {
  const config = {
    headers: {
      "Content-Type": "application/json",
      ...(options.headers || {})
    },
    ...options
  };

  const response = await fetch(`${API_BASE_URL}${endpoint}`, config);
  const payload = await response.json().catch(() => ({
    success: false,
    message: "Invalid JSON response from server"
  }));

  if (!response.ok || payload.success === false) {
    throw new Error(payload.message || `Request failed (${response.status})`);
  }
  return payload.data;
}

function getCurrentUser() {
  if (typeof getAuthenticatedUser === "function") {
    return getAuthenticatedUser();
  }
  const raw = localStorage.getItem("carebridge_user");
  if (!raw) return null;
  try {
    const parsed = JSON.parse(raw);
    if (!parsed || typeof parsed !== "object" || (!parsed.id && !parsed.email)) {
      return null;
    }
    return parsed;
  } catch {
    return null;
  }
}

function setCurrentUser(user) {
  localStorage.setItem("carebridge_user", JSON.stringify(user));
}

function logoutUser() {
  localStorage.removeItem("carebridge_user");
  sessionStorage.clear();
  if (typeof redirectToLogin === "function") {
    redirectToLogin();
  } else {
    if (document.documentElement) {
      document.documentElement.style.display = "none";
    }
    window.location.replace("login.html");
  }
}

async function requestFreshGpsPosition() {
  if (!navigator.geolocation) {
    throw new Error("Unable to access your current location. Please enter your pickup location manually.");
  }
  return new Promise((resolve, reject) => {
    navigator.geolocation.getCurrentPosition(
      (pos) => resolve({
        lat: Number(pos.coords.latitude.toFixed(6)),
        lng: Number(pos.coords.longitude.toFixed(6))
      }),
      (error) => {
        const message = error && error.code === 1
          ? "Location permission denied. Please enable location access in your browser and try again."
          : "Unable to access your current location. Please enter your pickup location manually.";
        reject(new Error(message));
      },
      { enableHighAccuracy: true, maximumAge: 0, timeout: 10000 }
    );
  });
}

let cachedQuickGps = null;
let cachedQuickGpsAt = 0;

async function tryGetFreshGpsPosition() {
  if (!navigator.geolocation) {
    return null;
  }
  const now = Date.now();
  if (cachedQuickGps && now - cachedQuickGpsAt < 120000) {
    return cachedQuickGps;
  }
  return new Promise((resolve) => {
    let settled = false;
    const timer = setTimeout(() => {
      if (!settled) {
        settled = true;
        resolve(null);
      }
    }, 800);

    navigator.geolocation.getCurrentPosition(
      (pos) => {
        clearTimeout(timer);
        if (settled) return;
        settled = true;
        cachedQuickGps = {
          lat: Number(pos.coords.latitude.toFixed(6)),
          lng: Number(pos.coords.longitude.toFixed(6))
        };
        cachedQuickGpsAt = Date.now();
        resolve(cachedQuickGps);
      },
      () => {
        clearTimeout(timer);
        if (!settled) {
          settled = true;
          resolve(null);
        }
      },
      { enableHighAccuracy: false, maximumAge: 300000, timeout: 800 }
    );
  });
}

function showToast(message, type = "success") {
  let container = document.getElementById("toast-container");
  if (!container) {
    container = document.createElement("div");
    container.id = "toast-container";
    container.className = "toast-container";
    document.body.appendChild(container);
  }
  const toast = document.createElement("div");
  toast.className = `toast ${type}`;
  toast.textContent = message;
  container.appendChild(toast);

  setTimeout(() => {
    toast.remove();
  }, 3600);
}

function formatStatusBadge(status) {
  if (!status) return `<span class="badge badge-neutral">UNKNOWN</span>`;
  const map = {
    REQUEST_CREATED: "badge-info",
    REQUESTED: "badge-info",
    PROVIDER_SELECTED: "badge-info",
    DRIVER_ASSIGNED: "badge-info",
    ACCEPTED: "badge-warning",
    DRIVER_ARRIVED: "badge-warning",
    SERVICE_STARTED: "badge-warning",
    ONGOING: "badge-warning",
    ON_THE_WAY: "badge-warning",
    COMPLETED: "badge-success",
    RESOLVED: "badge-success",
    VERIFIED: "badge-success",
    REJECTED: "badge-danger",
    CANCELLED: "badge-danger",
    REPORTED: "badge-danger",
    MECHANIC_DISPATCHED: "badge-warning",
    IN_PROGRESS: "badge-info",
    OPEN: "badge-info"
  };
  const labelMap = {
    REQUEST_CREATED: "New Request",
    PROVIDER_SELECTED: "New Request",
    REQUESTED: "New Request",
    BOOKED: "Upcoming",
    CONFIRMED: "Upcoming",
    ACCEPTED: "Ongoing",
    SERVICE_STARTED: "Ongoing",
    DRIVER_ASSIGNED: "Ongoing",
    DRIVER_ARRIVED: "Ongoing",
    ONGOING: "Ongoing",
    ON_THE_WAY: "Ongoing",
    IN_PROGRESS: "Ongoing",
    MECHANIC_DISPATCHED: "Ongoing",
    COMPLETED: "Completed",
    RESOLVED: "Completed",
    REJECTED: "Rejected",
    CANCELLED: "Cancelled"
  };
  const cls = map[status] || "badge-neutral";
  const text = labelMap[status] || status.replaceAll("_", " ");
  return `<span class="badge ${cls}">${text}</span>`;
}

async function quickBookProvider(providerId, serviceType, defaultLocation, description = "") {
  const user = getCurrentUser();
  if (!user) {
    showToast("Please login first to book a provider.", "error");
    setTimeout(() => {
      window.location.href = "login.html";
    }, 900);
    return;
  }

  const location = defaultLocation || user.address || "Hanamkonda, Warangal";
  try {
    const booking = await apiRequest("/bookings", {
      method: "POST",
      body: JSON.stringify({
        userId: user.id,
        providerId,
        serviceType,
        description: description || `Booking for ${serviceType}`,
        location
      })
    });
    showBookingCreatedModal(booking);
    if (typeof refreshUserDashboard === "function") {
      refreshUserDashboard();
    }
    if (typeof refreshOngoingPageSections === "function") {
      refreshOngoingPageSections();
    }
    return booking;
  } catch (err) {
    showToast(err.message, "error");
    throw err;
  }
}

function formatDateDDMMYYYY(dateInput) {
  if (!dateInput) return "-";
  const d = new Date(dateInput);
  if (Number.isNaN(d.getTime())) return String(dateInput);
  const dd = String(d.getDate()).padStart(2, "0");
  const mm = String(d.getMonth() + 1).padStart(2, "0");
  const yyyy = d.getFullYear();
  return `${dd}-${mm}-${yyyy}`;
}

function formatBookingStatusLabel(status) {
  const labels = {
    REQUEST_CREATED: "New Request",
    PROVIDER_SELECTED: "New Request",
    ACCEPTED: "Ongoing",
    SERVICE_STARTED: "Ongoing",
    COMPLETED: "Completed",
    REJECTED: "Rejected",
    CANCELLED: "Cancelled"
  };
  return labels[status] || status;
}

function lucideIcon(name, size = 16, extraClass = "") {
  return `<i data-lucide="${name}" class="cb-lucide ${extraClass}" style="width:${size}px;height:${size}px;"></i>`;
}

function refreshLucideIcons() {
  if (window.lucide && typeof window.lucide.createIcons === "function") {
    window.lucide.createIcons();
  }
}

function showBookingCreatedModal(booking) {
  const existing = document.getElementById("cb-booking-modal");
  if (existing) existing.remove();

  const modal = document.createElement("div");
  modal.id = "cb-booking-modal";
  modal.className = "modal-backdrop";
  modal.innerHTML = `
    <div class="modal-card">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
        <h2 style="display:inline-flex;align-items:center;gap:8px;">
          ${lucideIcon("check-circle-2", 22)} <span>Booking Request Sent</span>
        </h2>
        <button class="btn btn-outline btn-sm" onclick="document.getElementById('cb-booking-modal').remove()">
          ${lucideIcon("x", 15)}
        </button>
      </div>
      <p class="muted" style="margin-bottom:14px;">
        Your <strong>${getCategoryBookingTitle(booking.serviceType, booking.bookingCode || booking.bookingNumber || booking.id)}</strong> has been saved and a notification was dispatched to <strong>${booking.providerName}</strong>.
      </p>
      <div class="booking-detail-row"><span>Service</span><strong>${booking.serviceType}</strong></div>
      <div class="booking-detail-row"><span>Provider</span><strong>${booking.providerName}</strong></div>
      <div class="booking-detail-row"><span>Location</span><strong>${booking.location}</strong></div>
      <div class="booking-detail-row"><span>Status</span><strong>${formatBookingStatusLabel(booking.status)}</strong></div>
      <div class="booking-detail-row"><span>Date</span><strong>${formatDateDDMMYYYY(booking.createdDate)}</strong></div>

      <div class="demo-flow-bar" style="margin-top:16px;padding:12px;">
        <span class="demo-flow-node" style="padding:6px 10px;font-size:0.78rem;">User Dashboard</span>
        <span class="demo-flow-arrow">${lucideIcon("arrow-right", 14)}</span>
        <span class="demo-flow-node" style="padding:6px 10px;font-size:0.78rem;">Booking Table</span>
        <span class="demo-flow-arrow">${lucideIcon("arrow-right", 14)}</span>
        <span class="demo-flow-node" style="padding:6px 10px;font-size:0.78rem;">Provider Dashboard</span>
      </div>

      <div style="display:flex;justify-content:flex-end;gap:10px;margin-top:18px;">
        <button class="btn btn-outline btn-sm" onclick="document.getElementById('cb-booking-modal').remove()">Close</button>
        <a href="user-dashboard.html" class="btn btn-primary btn-sm">Track in My Bookings</a>
      </div>
    </div>
  `;
  document.body.appendChild(modal);
  refreshLucideIcons();
}

function renderProviderCard(provider, serviceLabelOverride = null, descriptionOverride = "") {
  const category = serviceLabelOverride || provider.serviceCategory;
  const distanceHtml =
    provider.distanceKm !== null && provider.distanceKm !== undefined
      ? `<span style="display:inline-flex;align-items:center;gap:4px;">${lucideIcon("navigation", 13)} Distance: <strong>${provider.distanceKm} km</strong></span>`
      : "";
  const chargesHtml =
    provider.charges && provider.charges > 0
      ? `<span>Est. Charge: <strong>Rs. ${provider.charges}</strong></span>`
      : "";
  const isOnline = provider.availability === "ONLINE" || provider.availability === true;
  const availBadge = isOnline
    ? `<span class="badge badge-success"><span class="status-dot online"></span> ONLINE</span>`
    : `<span class="badge badge-danger"><span class="status-dot offline"></span> OFFLINE</span>`;

  const safeCategory = String(category).replace(/'/g, "\\'");
  const safeLoc = String(provider.location || "Hanamkonda, Warangal").replace(/'/g, "\\'");
  const safeDesc = String(descriptionOverride || "").replace(/'/g, "\\'");

  return `
    <div class="card provider-card card-hover">
      <div>
        <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:8px;margin-bottom:8px;">
          <h3>${provider.name}</h3>
          ${availBadge}
        </div>
        <p class="muted" style="margin-bottom:10px;">${provider.serviceCategory}</p>
        <div class="provider-meta">
          <span style="display:inline-flex;align-items:center;gap:4px;">${lucideIcon("star", 13)} <strong>${provider.rating}</strong></span>
          ${distanceHtml}
          <span>Exp: <strong>${provider.experience} yrs</strong></span>
          ${chargesHtml}
        </div>
        <p class="muted" style="margin-top:10px;display:flex;align-items:center;gap:6px;">
          ${lucideIcon("map-pin", 14)} <span>${provider.location}</span>
        </p>
      </div>
      <div style="display:flex;justify-content:flex-end;gap:10px;margin-top:6px;">
        <span class="badge badge-info" style="display:inline-flex;align-items:center;gap:4px;">
          ${lucideIcon("shield-check", 13)} ${provider.verificationStatus || "VERIFIED"}
        </span>
        <button class="btn btn-primary btn-sm"
          onclick="quickBookProvider(${provider.id}, '${safeCategory}', '${safeLoc}', '${safeDesc}')">
          Book Provider
        </button>
      </div>
    </div>
  `;
}

let activeOngoingPageLoader = null;
let ongoingPagePollTimer = null;

function refreshOngoingPageSections() {
  if (typeof activeOngoingPageLoader === "function") {
    activeOngoingPageLoader();
  }
}

function startOngoingSectionSync(loaderFn) {
  activeOngoingPageLoader = loaderFn;
  loaderFn();
  if (!ongoingPagePollTimer) {
    window.addEventListener("pageshow", () => refreshOngoingPageSections());
    document.addEventListener("visibilitychange", () => {
      if (document.visibilityState === "visible") refreshOngoingPageSections();
    });
    ongoingPagePollTimer = setInterval(() => {
      if (document.visibilityState === "visible") refreshOngoingPageSections();
    }, 10000);
  }
}

function formatCategoryBookingCode(prefix, num) {
  const n = Math.max(1, Number.parseInt(num, 10) || 1);
  return `${prefix}-${String(n).padStart(3, "0")}`;
}

function getCategoryBookingTitle(serviceType, numOrCode) {
  const s = String(serviceType || "").toLowerCase();
  const isCode = typeof numOrCode === "string" && /^[A-Z]+-\d+$/.test(numOrCode);
  if (/(community|helper|elder|grocery|medicine|medical|volunteer|errand|household)/.test(s)) {
    const code = isCode ? numOrCode : formatCategoryBookingCode("CH", numOrCode);
    return `Community Helper Request ${code}`;
  }
  if (/(mechanic|vehicle|bike|car|tyre|tire|battery|towing|fuel|breakdown|emergency|roadside)/.test(s)) {
    const code = isCode ? numOrCode : formatCategoryBookingCode("VE", numOrCode);
    return `Vehicle Emergency Request ${code}`;
  }
  const code = isCode ? numOrCode : formatCategoryBookingCode("HS", numOrCode);
  return `Home Service Booking ${code}`;
}

async function renderOngoingBookingsForSection({ sectionId, listId, filterFn, entityLabel = "Provider" }) {
  const user = getCurrentUser();
  const section = document.getElementById(sectionId);
  const listEl = document.getElementById(listId);
  if (!user || !section || !listEl) return;

  const activeStatuses = new Set(["REQUEST_CREATED", "PROVIDER_SELECTED", "ACCEPTED", "SERVICE_STARTED"]);
  try {
    const bookings = await apiRequest(`/bookings/user/${user.id}`);
    const matchingAll = (Array.isArray(bookings) ? bookings : [])
      .filter((b) => !filterFn || filterFn(b))
      .slice()
      .sort((a, b) => (a.id || 0) - (b.id || 0));
    const fallbackNumMap = new Map(matchingAll.map((b, idx) => [b.id, idx + 1]));

    const ongoing = (Array.isArray(bookings) ? bookings : [])
      .filter((b) => activeStatuses.has(b.status) && (!filterFn || filterFn(b)));

    if (!ongoing.length) {
      section.style.display = "none";
      listEl.innerHTML = "";
      return;
    }

    section.style.display = "block";
    listEl.innerHTML = ongoing
      .map((b) => {
        const safeName = String(b.providerName || entityLabel).replace(/'/g, "\\'");
        const safeSvc = String(b.serviceType || "").replace(/'/g, "\\'");
        const safePhone = String(b.providerPhone || "").replace(/'/g, "\\'");
        const safeLoc = String(b.location || "").replace(/'/g, "\\'");
        const displayRef = b.bookingCode || fallbackNumMap.get(b.id) || b.id;
        return `
          <div class="card booking-card">
            <div>
              <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;gap:8px;">
                <strong>${getCategoryBookingTitle(b.serviceType, displayRef)} • ${b.serviceType}</strong>
                ${formatStatusBadge(b.status)}
              </div>
              <div class="booking-detail-row"><span>${entityLabel}:</span><strong>${b.providerName} (${b.providerPhone})</strong></div>
              <div class="booking-detail-row"><span>Location:</span><span>${b.location}</span></div>
              <div class="booking-detail-row"><span>Status:</span><strong>${formatBookingStatusLabel(b.status)}</strong></div>
              <div class="booking-detail-row"><span>Date:</span><span>${formatDateDDMMYYYY(b.createdDate)}</span></div>
            </div>
            <div style="display:flex;gap:8px;flex-wrap:wrap;justify-content:flex-end;margin-top:8px;">
              ${typeof openBookingChatModal === "function" ? `<button class="btn btn-primary btn-sm" onclick="openBookingChatModal(${b.id}, '${safeName}', '${safeSvc}')">${lucideIcon("message-square", 14)} Chat</button>` : ""}
              ${typeof callContact === "function" ? `<button class="btn btn-outline btn-sm" onclick="callContact('${safeName}', '${safePhone}')">${lucideIcon("phone", 14)} Call</button>` : ""}
              ${typeof shareUserLocationForBooking === "function" ? `<button class="btn btn-outline btn-sm" onclick="shareUserLocationForBooking(${b.id}, '${safeLoc}')">${lucideIcon("map-pin", 14)} Share Location</button>` : ""}
              <button class="btn btn-outline btn-sm" onclick="cancelOngoingServiceBooking(${b.id})">Cancel</button>
            </div>
          </div>
        `;
      })
      .join("");
    refreshLucideIcons();
  } catch {
    // Keep silent if backend unreachable
  }
}

async function cancelOngoingServiceBooking(bookingId) {
  try {
    await apiRequest(`/bookings/${bookingId}/status`, {
      method: "PATCH",
      body: JSON.stringify({ status: "CANCELLED" })
    });
    showToast(`Request #${bookingId} cancelled.`, "success");
    refreshOngoingPageSections();
  } catch (err) {
    showToast(err.message, "error");
  }
}
