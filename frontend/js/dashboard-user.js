/**
 * User Dashboard Logic: Booking & Activity History with Category Filters,
 * Automatic Sync, Notifications, Profile & Location, and Nearby Providers.
 */
let activeDashboardFilter = "HOME_SERVICES";
let dashboardActivityItems = [];
let dashboardAutoRefreshTimer = null;

document.addEventListener("DOMContentLoaded", () => {
  const user = getCurrentUser();
  if (!user) {
    window.location.href = "login.html";
    return;
  }

  // Enforce strict role separation
  if (user.role === "PROVIDER") {
    window.location.href = "provider-dashboard.html";
    return;
  }
  if (user.role === "DRIVER") {
    window.location.href = "driver-dashboard.html";
    return;
  }

  const nameEl = document.getElementById("dash-user-name");
  if (nameEl) nameEl.textContent = user.name || "User";

  refreshUserDashboard();

  // Keep Booking & Activity History up to date automatically without manual refresh
  window.addEventListener("pageshow", () => {
    refreshUserDashboard();
  });
  document.addEventListener("visibilitychange", () => {
    if (document.visibilityState === "visible") {
      refreshUserDashboard();
    }
  });
  window.addEventListener("storage", (e) => {
    if (e.key && e.key.startsWith("carebridge_ai_history_")) {
      refreshUserDashboard();
    }
  });
  dashboardAutoRefreshTimer = setInterval(() => {
    if (document.visibilityState === "visible") {
      const current = getCurrentUser();
      if (current) loadUserActivityCategories(current.id);
    }
  }, 15000);
});

function refreshUserDashboard() {
  const user = getCurrentUser();
  if (!user) return;
  const nameEl = document.getElementById("dash-user-name");
  if (nameEl) nameEl.textContent = user.name || "User";
  loadUserActivityCategories(user.id);
}

function setDashboardFilter(filterKey) {
  activeDashboardFilter = filterKey || "HOME_SERVICES";
  const buttons = document.querySelectorAll("#dashboard-filter-bar [data-filter]");
  buttons.forEach((btn) => {
    const isActive = btn.dataset.filter === activeDashboardFilter;
    btn.className = isActive ? "btn btn-accent btn-sm" : "btn btn-outline btn-sm";
    btn.style.opacity = isActive ? "1" : "0.82";
    btn.style.boxShadow = isActive ? "0 0 0 3px rgba(128, 0, 32, 0.24)" : "";
  });
  const viewAllBtn = document.getElementById("view-all-activities-btn");
  if (viewAllBtn) {
    const isAll = activeDashboardFilter === "ALL";
    viewAllBtn.className = isAll ? "btn btn-accent btn-sm" : "btn btn-outline btn-sm";
    viewAllBtn.style.boxShadow = isAll ? "0 0 0 3px rgba(128, 0, 32, 0.24)" : "";
  }
  renderFilteredActivityFeed();
}

function populateProfileForm(user) {
  document.getElementById("dash-user-name").textContent = user.name;
  document.getElementById("prof-name").value = user.name || "";
  document.getElementById("prof-phone").value = user.phone || "";
  document.getElementById("prof-address").value = user.address || "Hanamkonda, Warangal, Telangana";
  document.getElementById("prof-lat").value = user.latitude ?? 18.0072;
  document.getElementById("prof-lng").value = user.longitude ?? 79.5584;
}

async function handleProfileSave(e) {
  e.preventDefault();
  const user = getCurrentUser();
  try {
    const updated = await apiRequest(`/users/${user.id}`, {
      method: "PUT",
      body: JSON.stringify({
        name: document.getElementById("prof-name").value.trim(),
        phone: document.getElementById("prof-phone").value.trim(),
        address: document.getElementById("prof-address").value.trim(),
        latitude: parseFloat(document.getElementById("prof-lat").value) || null,
        longitude: parseFloat(document.getElementById("prof-lng").value) || null
      })
    });
    setCurrentUser(updated);
    populateProfileForm(updated);
    showToast("Profile and location updated!", "success");
    loadAvailableProviders(updated);
  } catch (err) {
    showToast(err.message, "error");
  }
}

function isCommunityHelperCategory(text) {
  const s = String(text || "").toLowerCase();
  return /(community|helper|elder|grocery|medicine|medical|volunteer|errand|household)/.test(s);
}

function isVehicleEmergencyCategory(text) {
  const s = String(text || "").toLowerCase();
  return /(mechanic|vehicle|bike|car|tyre|tire|battery|towing|fuel|breakdown|emergency|roadside)/.test(s);
}

function formatActivityDateTime(dateInput) {
  if (!dateInput) return "-";
  const d = Array.isArray(dateInput) && dateInput.length >= 3
    ? new Date(dateInput[0], (dateInput[1] || 1) - 1, dateInput[2], dateInput[3] || 0, dateInput[4] || 0, dateInput[5] || 0)
    : new Date(dateInput);
  if (Number.isNaN(d.getTime())) return String(dateInput);
  return `${formatDateDDMMYYYY(d)} ${d.toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" })}`;
}

function escapeActivityHtml(str) {
  return String(str || "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;");
}

async function loadUserActivityCategories(userId) {
  const listEl = document.getElementById("user-activity-list");
  if (!listEl) return;

  const [ridesRes, bookingsRes, requestsRes, emergenciesRes] = await Promise.allSettled([
    apiRequest(`/travel/bookings/user/${userId}`),
    apiRequest(`/bookings/user/${userId}`),
    apiRequest(`/home-services/requests/user/${userId}`),
    apiRequest(`/vehicle-emergencies/user/${userId}`)
  ]);

  const rides = ridesRes.status === "fulfilled" && Array.isArray(ridesRes.value) ? ridesRes.value : [];
  const bookings = bookingsRes.status === "fulfilled" && Array.isArray(bookingsRes.value) ? bookingsRes.value : [];
  const requests = requestsRes.status === "fulfilled" && Array.isArray(requestsRes.value) ? requestsRes.value : [];
  const emergencies = emergenciesRes.status === "fulfilled" && Array.isArray(emergenciesRes.value) ? emergenciesRes.value : [];

  const communityBookings = bookings.filter((b) => isCommunityHelperCategory(b.serviceType));
  const emergencyBookings = bookings.filter(
    (b) => !isCommunityHelperCategory(b.serviceType) && isVehicleEmergencyCategory(b.serviceType)
  );
  const homeBookings = bookings.filter(
    (b) => !isCommunityHelperCategory(b.serviceType) && !isVehicleEmergencyCategory(b.serviceType)
  );

  const communityRequests = requests.filter(
    (r) =>
      r.source !== "VOICE_AI" &&
      (isCommunityHelperCategory(r.serviceType) || isCommunityHelperCategory(r.category))
  );
  const homeRequests = requests.filter(
    (r) =>
      r.source !== "VOICE_AI" &&
      !isCommunityHelperCategory(r.serviceType) &&
      !isCommunityHelperCategory(r.category) &&
      !isVehicleEmergencyCategory(r.serviceType) &&
      !isVehicleEmergencyCategory(r.category)
  );

  const aiItems = buildAiHistoryList(userId, requests);

  const toTime = (val) => {
    if (Array.isArray(val) && val.length >= 3) {
      const d = new Date(val[0], (val[1] || 1) - 1, val[2], val[3] || 0, val[4] || 0, val[5] || 0);
      return Number.isNaN(d.getTime()) ? 0 : d.getTime();
    }
    const ms = new Date(val || 0).getTime();
    return Number.isFinite(ms) ? ms : 0;
  };

  const assignSequenceFallback = (items, getExistingNum) => {
    const asc = items.slice().sort((a, b) => (a.id || 0) - (b.id || 0));
    return asc.map((item, idx) => ({
      ...item,
      _seqNum: getExistingNum(item) || idx + 1
    }));
  };

  const seqRides = assignSequenceFallback(rides, (r) => r.bookingNumber);
  const seqHomeBookings = assignSequenceFallback(homeBookings, (b) => b.bookingNumber);
  const seqHomeRequests = assignSequenceFallback(homeRequests, (r) => r.bookingNumber);
  const seqEmergencies = assignSequenceFallback(emergencies, (e) => e.bookingNumber);
  const seqEmergencyBookings = assignSequenceFallback(emergencyBookings, (b) => b.bookingNumber);
  const seqCommunityBookings = assignSequenceFallback(communityBookings, (b) => b.bookingNumber);
  const seqCommunityRequests = assignSequenceFallback(communityRequests, (r) => r.bookingNumber);
  const seqAiItems = aiItems
    .slice()
    .sort((a, b) => toTime(a.date) - toTime(b.date))
    .map((item, idx) => ({ ...item, _seqNum: item.requestNumber || idx + 1 }));

  const isCompletedBooking = (status) => ["COMPLETED", "RESOLVED"].includes(String(status || "").toUpperCase());

  const completedRides = seqRides.filter((r) => isCompletedBooking(r.status));
  const completedHomeBookings = seqHomeBookings.filter((b) => isCompletedBooking(b.status));
  const completedHomeRequests = seqHomeRequests.filter((r) => isCompletedBooking(r.status));
  const completedEmergencies = seqEmergencies.filter((e) => isCompletedBooking(e.status));
  const completedEmergencyBookings = seqEmergencyBookings.filter((b) => isCompletedBooking(b.status));
  const completedCommunityBookings = seqCommunityBookings.filter((b) => isCompletedBooking(b.status));
  const completedCommunityRequests = seqCommunityRequests.filter((r) => isCompletedBooking(r.status));

  const rawItems = [
    ...completedRides.map((r) => ({
      uniqueKey: `RIDE:${r.id}`,
      category: "TRAVEL",
      timestamp: toTime(r.createdTime),
      html: renderUserRideCard(r)
    })),
    ...completedHomeBookings.map((b) => ({
      uniqueKey: `BOOKING:${b.id}`,
      category: "HOME_SERVICES",
      timestamp: toTime(b.createdDate),
      html: renderBookingCard(b, "Home Service")
    })),
    ...completedHomeRequests.map((r) => ({
      uniqueKey: `REQUEST:${r.id}`,
      category: "HOME_SERVICES",
      timestamp: toTime(r.createdAt),
      html: renderHomeRequestActivityCard(r)
    })),
    ...completedEmergencies.map((e) => ({
      uniqueKey: `EMERGENCY:${e.id}`,
      category: "VEHICLE_EMERGENCY",
      timestamp: toTime(e.createdAt),
      html: renderVehicleEmergencyCard(e)
    })),
    ...completedEmergencyBookings.map((b) => ({
      uniqueKey: `BOOKING:${b.id}`,
      category: "VEHICLE_EMERGENCY",
      timestamp: toTime(b.createdDate),
      html: renderBookingCard(b, "Vehicle Emergency")
    })),
    ...completedCommunityBookings.map((b) => ({
      uniqueKey: `BOOKING:${b.id}`,
      category: "COMMUNITY_HELPERS",
      timestamp: toTime(b.createdDate),
      html: renderCommunityBookingCard(b)
    })),
    ...completedCommunityRequests.map((r) => ({
      uniqueKey: `REQUEST:${r.id}`,
      category: "COMMUNITY_HELPERS",
      timestamp: toTime(r.createdAt),
      html: renderCommunityRequestCard(r)
    })),
    ...seqAiItems.map((item, idx) => ({
      uniqueKey: `AI:${item.id || `${toTime(item.date)}:${(item.query || "").toLowerCase()}` || idx}`,
      category: "AI_HISTORY",
      timestamp: toTime(item.date),
      html: renderAiHistoryCard(item)
    }))
  ];

  const seenKeys = new Set();
  dashboardActivityItems = rawItems
    .filter((item) => {
      if (seenKeys.has(item.uniqueKey)) return false;
      seenKeys.add(item.uniqueKey);
      return true;
    })
    .sort((a, b) => b.timestamp - a.timestamp);

  renderFilteredActivityFeed();
}

function renderFilteredActivityFeed() {
  const listEl = document.getElementById("user-activity-list");
  if (!listEl) return;

  const filtered =
    activeDashboardFilter === "ALL"
      ? dashboardActivityItems
      : dashboardActivityItems.filter((item) => item.category === activeDashboardFilter);

  if (!filtered.length) {
    const emptyMap = {
      ALL: "No completed bookings or activity history yet.",
      HOME_SERVICES: "No completed home service bookings yet.",
      VEHICLE_EMERGENCY: "No completed vehicle emergency requests yet.",
      COMMUNITY_HELPERS: "No completed community helper requests yet.",
      TRAVEL: "No completed travel bookings yet.",
      AI_HISTORY: "No AI Assistant history yet."
    };
    listEl.innerHTML = `<p class="muted" style="grid-column:1 / -1;">${emptyMap[activeDashboardFilter] || "No completed history found."}</p>`;
    return;
  }

  listEl.innerHTML = filtered.map((item) => item.html).join("");
  if (typeof refreshLucideIcons === "function") refreshLucideIcons();
}

function buildAiHistoryList(userId, serviceRequests) {
  let localHistory = [];
  try {
    const parsed = JSON.parse(localStorage.getItem(`carebridge_ai_history_${userId}`) || "[]");
    if (Array.isArray(parsed)) localHistory = parsed;
  } catch {
    localHistory = [];
  }

  const seenQueries = new Set();
  const dedupedLocal = [];
  for (const item of localHistory) {
    const key = `${(item.query || "").trim().toLowerCase()}|${formatDateDDMMYYYY(item.date)}`;
    if (!seenQueries.has(key)) {
      seenQueries.add(key);
      dedupedLocal.push(item);
    }
  }
  const voiceBackendItems = (serviceRequests || [])
    .filter((r) => r.source === "VOICE_AI")
    .filter((r) => {
      const key = `${(r.description || "").trim().toLowerCase()}|${formatDateDDMMYYYY(r.createdAt)}`;
      if (seenQueries.has(key)) return false;
      seenQueries.add(key);
      return true;
    })
    .map((r) => ({
      id: `sr-${r.id}`,
      requestNumber: r.bookingNumber || null,
      requestCode: r.bookingCode || null,
      query: r.description,
      responseSummary: `${r.serviceType} (${r.category}) — ${r.location}`,
      detectedService: r.serviceType,
      date: r.createdAt
    }));

  return [...dedupedLocal, ...voiceBackendItems];
}

function renderAiHistoryCard(item) {
  return `
    <div class="card booking-card">
      <div>
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;gap:8px;">
          <strong>AI Assistance ${item.requestCode || formatCategoryBookingCode("AI", item._seqNum || item.requestNumber || 1)}</strong>
          <span class="badge badge-info">AI History</span>
        </div>
        <div class="booking-detail-row"><span>User query:</span><strong>${escapeActivityHtml(item.query)}</strong></div>
        <div class="booking-detail-row"><span>AI response summary:</span><span>${escapeActivityHtml(item.responseSummary)}</span></div>
        <div class="booking-detail-row"><span>Date:</span><strong>${formatActivityDateTime(item.date)}</strong></div>
      </div>
    </div>
  `;
}

function renderHomeRequestActivityCard(r) {
  return `
    <div class="card booking-card">
      <div>
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;gap:8px;">
          <strong>Home Service Request ${r.bookingCode || formatCategoryBookingCode("HS", r._seqNum || r.bookingNumber || r.id)}</strong>
          ${formatStatusBadge(r.status)}
        </div>
        <div class="booking-detail-row"><span>Service name:</span><strong>${escapeActivityHtml(r.serviceType)}</strong></div>
        <div class="booking-detail-row"><span>Booking date:</span><strong>${formatActivityDateTime(r.createdAt)}</strong></div>
        <div class="booking-detail-row"><span>Provider:</span><span>Matching nearby provider</span></div>
        <div class="booking-detail-row"><span>Status:</span><strong>${escapeActivityHtml(r.status)}</strong></div>
        <div class="booking-detail-row"><span>Location:</span><span>${escapeActivityHtml(r.location)}</span></div>
        <div class="booking-detail-row"><span>Details:</span><span>${escapeActivityHtml(r.description)}</span></div>
      </div>
    </div>
  `;
}

function renderVehicleEmergencyCard(e) {
  return `
    <div class="card booking-card">
      <div>
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;gap:8px;">
          <strong>Vehicle Emergency Request ${e.bookingCode || formatCategoryBookingCode("VE", e._seqNum || e.bookingNumber || e.id)}</strong>
          ${formatStatusBadge(e.status)}
        </div>
        <div class="booking-detail-row"><span>Emergency type:</span><strong>${escapeActivityHtml(e.emergencyType)} (${escapeActivityHtml(e.vehicleType)})</strong></div>
        <div class="booking-detail-row"><span>Location:</span><span>${escapeActivityHtml(e.location)}</span></div>
        <div class="booking-detail-row"><span>Date:</span><strong>${formatActivityDateTime(e.createdAt)}</strong></div>
        <div class="booking-detail-row"><span>Status:</span><strong>${escapeActivityHtml(String(e.status || "").replaceAll("_", " "))}</strong></div>
        <div class="booking-detail-row"><span>Details:</span><span>${escapeActivityHtml(e.problemDescription)}</span></div>
      </div>
    </div>
  `;
}

function renderCommunityBookingCard(b) {
  const statusLabel = formatBookingStatusLabel(b.status);
  const dateText = formatActivityDateTime(b.createdDate);
  const canCancel = b.status === "REQUEST_CREATED" || b.status === "PROVIDER_SELECTED" || b.status === "ACCEPTED";
  const canRate = b.status === "COMPLETED" && !b.userRating;
  const canCommunicate = b.status !== "CANCELLED" && b.status !== "REJECTED";
  const safeProviderName = String(b.providerName || "Helper").replace(/'/g, "\\'");
  const safeService = String(b.serviceType || "").replace(/'/g, "\\'");
  const safePhone = String(b.providerPhone || "").replace(/'/g, "\\'");
  const safeLoc = String(b.location || "").replace(/'/g, "\\'");

  return `
    <div class="card booking-card">
      <div>
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;gap:8px;">
          <strong>Community Helper Request ${b.bookingCode || formatCategoryBookingCode("CH", b._seqNum || b.bookingNumber || b.id)}</strong>
          ${formatStatusBadge(b.status)}
        </div>
        <div class="booking-detail-row"><span>Request type:</span><strong>${escapeActivityHtml(b.serviceType)}</strong></div>
        <div class="booking-detail-row"><span>Assigned helper:</span><strong>${escapeActivityHtml(b.providerName)} (${escapeActivityHtml(b.providerPhone)})</strong></div>
        <div class="booking-detail-row"><span>Status:</span><strong>${statusLabel}</strong></div>
        <div class="booking-detail-row"><span>Date:</span><strong>${dateText}</strong></div>
        <div class="booking-detail-row"><span>Location:</span><span>${escapeActivityHtml(b.location)}</span></div>
      </div>

      <div style="display:flex;gap:8px;flex-wrap:wrap;justify-content:flex-end;margin-top:8px;">
        ${canCommunicate ? `<button class="btn btn-primary btn-sm" onclick="openBookingChatModal(${b.id}, '${safeProviderName}', '${safeService}')">${typeof lucideIcon === "function" ? lucideIcon("message-square", 14) : ""} Chat</button>` : ""}
        ${canCommunicate ? `<button class="btn btn-outline btn-sm" onclick="callContact('${safeProviderName}', '${safePhone}')">${typeof lucideIcon === "function" ? lucideIcon("phone", 14) : ""} Call</button>` : ""}
        ${canCommunicate ? `<button class="btn btn-outline btn-sm" onclick="shareUserLocationForBooking(${b.id}, '${safeLoc}')">${typeof lucideIcon === "function" ? lucideIcon("map-pin", 14) : ""} Share Location</button>` : ""}
        <button class="btn btn-accent btn-sm" onclick="openTrackBookingModal(${b.id})">Track Request</button>
        ${canRate ? `<button class="btn btn-primary btn-sm" onclick="openRatingModal(${b.id}, '${safeProviderName}')">Give Rating</button>` : ""}
        ${canCancel ? `<button class="btn btn-outline btn-sm" onclick="cancelUserBooking(${b.id})">Cancel</button>` : ""}
      </div>
    </div>
  `;
}

function renderCommunityRequestCard(r) {
  return `
    <div class="card booking-card">
      <div>
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;gap:8px;">
          <strong>Community Helper Request ${r.bookingCode || formatCategoryBookingCode("CH", r._seqNum || r.bookingNumber || r.id)}</strong>
          ${formatStatusBadge(r.status)}
        </div>
        <div class="booking-detail-row"><span>Request type:</span><strong>${escapeActivityHtml(r.serviceType)}</strong></div>
        <div class="booking-detail-row"><span>Assigned helper:</span><span>Pending helper match</span></div>
        <div class="booking-detail-row"><span>Status:</span><strong>${escapeActivityHtml(r.status)}</strong></div>
        <div class="booking-detail-row"><span>Date:</span><strong>${formatActivityDateTime(r.createdAt)}</strong></div>
        <div class="booking-detail-row"><span>Details:</span><span>${escapeActivityHtml(r.description)}</span></div>
      </div>
    </div>
  `;
}

function renderBookingCard(b, categoryLabel = "Home Service") {
  const statusLabel = formatBookingStatusLabel(b.status);
  const dateText = formatActivityDateTime(b.createdDate);
  const canCancel = b.status === "REQUEST_CREATED" || b.status === "PROVIDER_SELECTED" || b.status === "ACCEPTED";
  const canRate = b.status === "COMPLETED" && !b.userRating;
  const canCommunicate = b.status !== "CANCELLED" && b.status !== "REJECTED";
  const safeProviderName = String(b.providerName || "Provider").replace(/'/g, "\\'");
  const safeService = String(b.serviceType || "").replace(/'/g, "\\'");
  const safePhone = String(b.providerPhone || "").replace(/'/g, "\\'");
  const safeLoc = String(b.location || "").replace(/'/g, "\\'");

  const steps = buildLifecycleStepsHtml(b);
  const ratingBadge = b.userRating
    ? `<span class="badge badge-success" style="display:inline-flex;align-items:center;gap:4px;">Rated ${typeof lucideIcon === "function" ? lucideIcon("star", 12) : ""} ${b.userRating}/5</span>`
    : "";

  return `
    <div class="card booking-card">
      <div>
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;gap:8px;flex-wrap:wrap;">
          <strong>${categoryLabel === "Vehicle Emergency" ? `Vehicle Emergency Request ${b.bookingCode || formatCategoryBookingCode("VE", b._seqNum || b.bookingNumber || b.id)}` : `Home Service Booking ${b.bookingCode || formatCategoryBookingCode("HS", b._seqNum || b.bookingNumber || b.id)}`}</strong>
          <div style="display:flex;gap:6px;align-items:center;flex-wrap:wrap;">
            <span class="badge badge-neutral">${escapeActivityHtml(categoryLabel)}</span>
            ${ratingBadge}
            ${formatStatusBadge(b.status)}
          </div>
        </div>
        <div class="booking-detail-row"><span>Service name:</span><strong>${b.serviceType}</strong></div>
        <div class="booking-detail-row"><span>Booking date:</span><strong>${dateText}</strong></div>
        <div class="booking-detail-row"><span>Provider:</span><strong>${b.providerName} (${b.providerPhone})</strong></div>
        <div class="booking-detail-row"><span>Status:</span><strong>${statusLabel}</strong></div>
        <div class="booking-detail-row"><span>Location:</span><span>${b.location}</span></div>
        ${steps}
      </div>

      <div style="display:flex;gap:8px;flex-wrap:wrap;justify-content:flex-end;margin-top:8px;">
        ${canCommunicate ? `<button class="btn btn-primary btn-sm" onclick="openBookingChatModal(${b.id}, '${safeProviderName}', '${safeService}')">${typeof lucideIcon === "function" ? lucideIcon("message-square", 14) : ""} Chat</button>` : ""}
        ${canCommunicate ? `<button class="btn btn-outline btn-sm" onclick="callContact('${safeProviderName}', '${safePhone}')">${typeof lucideIcon === "function" ? lucideIcon("phone", 14) : ""} Call Provider</button>` : ""}
        ${canCommunicate ? `<button class="btn btn-outline btn-sm" onclick="shareUserLocationForBooking(${b.id}, '${safeLoc}')">${typeof lucideIcon === "function" ? lucideIcon("map-pin", 14) : ""} Share Location</button>` : ""}
        <button class="btn btn-accent btn-sm" onclick="openTrackBookingModal(${b.id})">Track Request</button>
        ${canRate ? `<button class="btn btn-primary btn-sm" onclick="openRatingModal(${b.id}, '${safeProviderName}')">Give Rating</button>` : ""}
        ${canCancel ? `<button class="btn btn-outline btn-sm" onclick="cancelUserBooking(${b.id})">Cancel</button>` : ""}
      </div>
    </div>
  `;
}

function buildLifecycleStepsHtml(b) {
  if (b.status === "CANCELLED" || b.status === "REJECTED") {
    return `<div class="lifecycle-steps"><span class="lifecycle-step" style="background:var(--danger-light);color:var(--danger);">${b.status}</span></div>`;
  }

  const order = ["CREATED", "ACCEPTED", "IN_PROGRESS", "COMPLETED", "RATED"];
  let reached = 0;
  if (b.status === "REQUEST_CREATED" || b.status === "PROVIDER_SELECTED") reached = 0;
  if (b.status === "ACCEPTED") reached = 1;
  if (b.status === "SERVICE_STARTED") reached = 2;
  if (b.status === "COMPLETED") reached = b.userRating ? 4 : 3;

  const labels = ["Request Created", "Provider Accepted", "In Progress", "Completed", "Rated"];
  return `
    <div class="lifecycle-steps">
      ${order
        .map((_, idx) => {
          let cls = "lifecycle-step";
          if (idx < reached || (idx === 4 && b.userRating)) cls += " done";
          else if (idx === reached) cls += " active";
          return `<span class="${cls}">${labels[idx]}</span>`;
        })
        .join("")}
    </div>
  `;
}

async function openTrackBookingModal(bookingId) {
  try {
    const [booking, notifications] = await Promise.all([
      apiRequest(`/bookings/${bookingId}`),
      apiRequest(`/notifications/booking/${bookingId}`)
    ]);

    const existing = document.getElementById("track-modal");
    if (existing) existing.remove();

    const notifHtml = notifications.length
      ? notifications
          .map(
            (n) => `
          <div class="notif-item">
            <div>
              <strong>[${n.receiverType}]</strong> ${n.message}
              <div class="muted" style="font-size:0.78rem;">${formatDateDDMMYYYY(n.createdTime)}</div>
            </div>
            <span class="badge badge-info">${n.status}</span>
          </div>`
          )
          .join("")
      : `<p class="muted">No notification events recorded yet.</p>`;

    const modal = document.createElement("div");
    modal.id = "track-modal";
    modal.className = "modal-backdrop";
    modal.innerHTML = `
      <div class="modal-card">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
          <h2>Track Request #${booking.id}</h2>
          <button class="btn btn-outline btn-sm" onclick="document.getElementById('track-modal').remove()">${typeof lucideIcon === "function" ? lucideIcon("x", 15) : "&times;"}</button>
        </div>
        <div class="booking-detail-row"><span>Service:</span><strong>${booking.serviceType}</strong></div>
        <div class="booking-detail-row"><span>Provider:</span><strong>${booking.providerName}</strong></div>
        <div class="booking-detail-row"><span>Current Status:</span><strong>${formatBookingStatusLabel(booking.status)}</strong></div>
        <div class="booking-detail-row"><span>Date:</span><strong>${formatDateDDMMYYYY(booking.createdDate)}</strong></div>
        ${buildLifecycleStepsHtml(booking)}

        <h3 style="margin:18px 0 10px;">Notification &amp; Activity Log</h3>
        <div class="notif-list">${notifHtml}</div>

        <div style="text-align:right;margin-top:16px;">
          <button class="btn btn-primary btn-sm" onclick="document.getElementById('track-modal').remove()">Close</button>
        </div>
      </div>
    `;
    document.body.appendChild(modal);
    if (typeof refreshLucideIcons === "function") refreshLucideIcons();
  } catch (err) {
    showToast(err.message, "error");
  }
}

function openRatingModal(bookingId, providerName) {
  const existing = document.getElementById("rating-modal");
  if (existing) existing.remove();

  const modal = document.createElement("div");
  modal.id = "rating-modal";
  modal.className = "modal-backdrop";
  modal.innerHTML = `
    <div class="modal-card">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
        <h2>Rate ${providerName}</h2>
        <button class="btn btn-outline btn-sm" onclick="document.getElementById('rating-modal').remove()">${typeof lucideIcon === "function" ? lucideIcon("x", 15) : "&times;"}</button>
      </div>
      <form id="rating-submit-form">
        <div class="form-group">
          <label for="rate-stars">Rating (1 to 5 Stars)</label>
          <select id="rate-stars" class="form-control">
            <option value="5">5 Stars - Excellent</option>
            <option value="4">4 Stars - Very Good</option>
            <option value="3">3 Stars - Good</option>
            <option value="2">2 Stars - Fair</option>
            <option value="1">1 Star - Poor</option>
          </select>
        </div>
        <div class="form-group">
          <label for="rate-feedback">Feedback (Optional)</label>
          <textarea id="rate-feedback" rows="3" class="form-control" placeholder="Share your experience..."></textarea>
        </div>
        <div style="display:flex;justify-content:flex-end;gap:10px;">
          <button type="button" class="btn btn-outline btn-sm" onclick="document.getElementById('rating-modal').remove()">Cancel</button>
          <button type="submit" class="btn btn-primary btn-sm">Submit Rating</button>
        </div>
      </form>
    </div>
  `;
  document.body.appendChild(modal);
  if (typeof refreshLucideIcons === "function") refreshLucideIcons();

  document.getElementById("rating-submit-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    const rating = parseInt(document.getElementById("rate-stars").value, 10);
    const feedback = document.getElementById("rate-feedback").value.trim();

    try {
      await apiRequest(`/bookings/${bookingId}/rating`, {
        method: "POST",
        body: JSON.stringify({ rating, feedback })
      });
      document.getElementById("rating-modal").remove();
      showToast("Rating submitted! Provider rating updated.", "success");
      refreshUserDashboard();
    } catch (err) {
      showToast(err.message, "error");
    }
  });
}

async function cancelUserBooking(bookingId) {
  try {
    await apiRequest(`/bookings/${bookingId}/status`, {
      method: "PATCH",
      body: JSON.stringify({ status: "CANCELLED" })
    });
    showToast(`Booking #${bookingId} cancelled.`, "success");
    refreshUserDashboard();
  } catch (err) {
    showToast(err.message, "error");
  }
}

async function loadUserNotifications(userId) {
  const listEl = document.getElementById("user-notifications-list");
  if (!listEl) return;
  try {
    const items = await apiRequest(`/notifications/user/${userId}`);
    if (!items.length) {
      listEl.innerHTML = `<p class="muted">No notifications yet.</p>`;
      return;
    }
    listEl.innerHTML = items
      .map(
        (n) => `
        <div class="notif-item ${n.status === "UNREAD" ? "unread" : ""}">
          <div>
            <strong>Booking #${n.bookingId}:</strong> ${n.message}
            <div class="muted" style="font-size:0.78rem;">${formatDateDDMMYYYY(n.createdTime)}</div>
          </div>
          ${
            n.status === "UNREAD"
              ? `<button class="btn btn-outline btn-sm" onclick="markUserNotificationRead(${n.id})">Mark Read</button>`
              : `<span class="badge badge-neutral">READ</span>`
          }
        </div>
      `
      )
      .join("");
  } catch (err) {
    listEl.innerHTML = `<p class="muted">Error loading notifications: ${err.message}</p>`;
  }
}

async function markUserNotificationRead(notificationId) {
  try {
    await apiRequest(`/notifications/${notificationId}/read`, { method: "PATCH" });
    const user = getCurrentUser();
    if (user) loadUserNotifications(user.id);
  } catch (err) {
    showToast(err.message, "error");
  }
}

async function loadUserRequests(userId) {
  const tbody = document.getElementById("user-requests-body");
  try {
    const requests = await apiRequest(`/home-services/requests/user/${userId}`);
    if (!requests.length) {
      tbody.innerHTML = `<tr><td colspan="5" class="muted">No service requests yet. Try AI Voice Support or Home Services!</td></tr>`;
      return;
    }
    tbody.innerHTML = requests
      .map(
        (r) => `
        <tr>
          <td>${r.bookingCode || formatCategoryBookingCode(r.source === "VOICE_AI" ? "AI" : "HS", r.bookingNumber || r.id)}</td>
          <td><strong>${r.serviceType}</strong><br><span class="muted">${r.category}</span></td>
          <td>${r.description}</td>
          <td>${r.location}</td>
          <td>${formatStatusBadge(r.status)} <span class="badge badge-neutral">${r.source}</span></td>
        </tr>
      `
      )
      .join("");
  } catch (err) {
    tbody.innerHTML = `<tr><td colspan="5" class="muted">Error: ${err.message}</td></tr>`;
  }
}

async function loadAvailableProviders(user) {
  const grid = document.getElementById("user-available-providers");
  try {
    const params = new URLSearchParams();
    if (user.address) params.append("location", sanitizeWarangalAddress(user.address));
    const gps = await tryGetFreshGpsPosition();
    if (gps) {
      params.append("latitude", gps.lat);
      params.append("longitude", gps.lng);
    }
    const providers = await apiRequest(`/matching/providers?${params.toString()}`);
    if (!providers.length) {
      grid.innerHTML = `<p class="muted">No available providers nearby.</p>`;
      return;
    }
    grid.innerHTML = providers.map((p) => renderProviderCard(p)).join("");
    if (typeof refreshLucideIcons === "function") refreshLucideIcons();
  } catch (err) {
    grid.innerHTML = `<p class="muted">Error loading providers: ${err.message}</p>`;
  }
}

// ============================================================
// User Dashboard — My Rides (Travel Bookings Module)
// ============================================================
async function loadUserRides(userId) {
  const container = document.getElementById("user-rides-cards");
  if (!container) return;

  try {
    const rides = await apiRequest(`/travel/bookings/user/${userId}`);
    if (!rides.length) {
      container.innerHTML = `<p class="muted">No travel bookings yet.</p>`;
      return;
    }

    container.innerHTML = rides.map((r) => renderUserRideCard(r)).join("");
    if (typeof refreshLucideIcons === "function") refreshLucideIcons();
  } catch (err) {
    container.innerHTML = `<p class="muted">Error loading rides: ${err.message}</p>`;
  }
}

function formatRideStatusLabel(status) {
  const map = {
    REQUESTED: "Upcoming / New",
    DRIVER_ASSIGNED: "Ongoing",
    DRIVER_ARRIVED: "Ongoing",
    ONGOING: "Ongoing",
    ON_THE_WAY: "Ongoing",
    COMPLETED: "Completed",
    REJECTED: "Rejected",
    CANCELLED: "Cancelled",
    CONFIRMED: "Upcoming / New",
    BOOKED: "Upcoming / New"
  };
  return map[status] || status;
}

function renderUserRideCard(r) {
  const hasDriver = Boolean(r.driverId);
  const canCancel = ["REQUESTED", "DRIVER_ASSIGNED", "DRIVER_ARRIVED", "BOOKED", "CONFIRMED"].includes(r.status);
  const safeDriver = String(r.driverName || "Driver").replace(/'/g, "\\'");
  const safePhone = String(r.driverPhone || "").replace(/'/g, "\\'");
  const fareValue = Math.round(r.fare || r.estimatedFare || 0);

  const highlightBanner =
    (r.status === "DRIVER_ASSIGNED" || r.status === "ONGOING") && r.statusMessage
      ? `<div style="display:flex;align-items:center;gap:6px;padding:8px 10px;border-radius:8px;background:var(--success-light);color:var(--success);font-weight:600;font-size:0.85rem;margin-bottom:8px;">
           ${typeof lucideIcon === "function" ? lucideIcon("check-circle-2", 15) : ""} ${escapeMapText(r.statusMessage)}
         </div>`
      : r.statusMessage
      ? `<p class="muted" style="font-size:0.83rem;margin-bottom:8px;">${escapeMapText(r.statusMessage)}</p>`
      : "";

  return `
    <div class="card booking-card">
      <div>
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;gap:8px;">
          <strong>Travel Booking ${r.bookingCode || formatCategoryBookingCode("TR", r._seqNum || r.bookingNumber || r.id)}</strong>
          ${formatStatusBadge(r.status)}
        </div>
        ${highlightBanner}
        <div class="booking-detail-row"><span>Source:</span><strong>${escapeMapText(r.pickupLocation)}</strong></div>
        <div class="booking-detail-row"><span>Destination:</span><strong>${escapeMapText(r.destinationLocation)}</strong></div>
        <div class="booking-detail-row"><span>Vehicle type:</span><strong>${r.vehicleType.replace("_", " ")}</strong></div>
        <div class="booking-detail-row"><span>Date &amp; Time:</span><strong>${formatActivityDateTime(r.createdTime)}</strong></div>
        <div class="booking-detail-row"><span>Driver:</span><strong>${escapeMapText(r.driverName)} (${escapeMapText(r.vehicleNumber)})</strong></div>
        <div class="booking-detail-row"><span>Fare:</span><strong>₹${fareValue} (${r.distance || `${r.distanceKm} km`})</strong></div>
        <div class="booking-detail-row"><span>Status:</span><strong>${formatRideStatusLabel(r.status)}</strong></div>
      </div>

      <div style="display:flex;gap:8px;flex-wrap:wrap;justify-content:flex-end;margin-top:8px;">
        ${hasDriver && r.status !== "CANCELLED" && r.status !== "REJECTED" ? `<button class="btn btn-primary btn-sm" onclick="openRideChatModal(${r.id}, '${safeDriver}')">${typeof lucideIcon === "function" ? lucideIcon("message-square", 14) : ""} Chat Driver</button>` : ""}
        ${hasDriver && r.status !== "CANCELLED" && r.status !== "REJECTED" ? `<button class="btn btn-outline btn-sm" onclick="callContact('${safeDriver}', '${safePhone}')">${typeof lucideIcon === "function" ? lucideIcon("phone", 14) : ""} Call Driver</button>` : ""}
        <button class="btn btn-accent btn-sm" onclick='openTrackRideModal(${JSON.stringify(r).replace(/'/g, "&#39;")})'>${typeof lucideIcon === "function" ? lucideIcon("map", 14) : ""} Track Ride</button>
        ${canCancel ? `<button class="btn btn-outline btn-sm" onclick="cancelUserRide(${r.id})">Cancel</button>` : ""}
      </div>
    </div>
  `;
}

async function cancelUserRide(rideId) {
  try {
    const updated = await apiRequest(`/travel/bookings/${rideId}/status?status=CANCELLED`, {
      method: "PATCH"
    });
    const code = updated?.bookingCode || formatCategoryBookingCode("TR", updated?.bookingNumber || rideId);
    showToast(`Travel Booking ${code} cancelled.`, "success");
    refreshUserDashboard();
  } catch (err) {
    showToast(err.message, "error");
  }
}

function openTrackRideModal(ride) {
  document.getElementById("cb-track-ride-modal")?.remove();
  const order = ["REQUESTED", "DRIVER_ASSIGNED", "DRIVER_ARRIVED", "ONGOING", "COMPLETED"];
  const labels = ["Requested", "Driver Assigned", "Driver Arrived", "Ongoing", "Completed"];
  const idx = order.indexOf(ride.status);

  const stepperHtml =
    ride.status === "CANCELLED" || ride.status === "REJECTED"
      ? `<div class="lifecycle-steps"><span class="lifecycle-step" style="background:var(--danger-light);color:var(--danger);">${ride.status}</span></div>`
      : `<div class="lifecycle-steps">${order
          .map((_, i) => {
            let cls = "lifecycle-step";
            if (i < idx || (i === 4 && ride.status === "COMPLETED")) cls += " done";
            else if (i === idx) cls += " active";
            return `<span class="${cls}">${labels[i]}</span>`;
          })
          .join("")}</div>`;

  const modal = document.createElement("div");
  modal.id = "cb-track-ride-modal";
  modal.className = "modal-backdrop";
  modal.innerHTML = `
    <div class="modal-card" style="max-width:740px;">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
        <h2 style="display:flex;align-items:center;gap:8px;">${typeof lucideIcon === "function" ? lucideIcon("map", 18) : ""} Track Ride #${ride.id}</h2>
        <button class="btn btn-outline btn-sm" onclick="document.getElementById('cb-track-ride-modal').remove()">${typeof lucideIcon === "function" ? lucideIcon("x", 15) : "&times;"}</button>
      </div>
      <div class="booking-detail-row"><span>Driver:</span><strong>${escapeMapText(ride.driverName)} (${escapeMapText(ride.vehicleNumber)})</strong></div>
      <div class="booking-detail-row"><span>Status:</span><strong>${formatRideStatusLabel(ride.status)}</strong></div>
      ${stepperHtml}
      <div id="user-track-ride-map" style="margin-top:14px;"></div>
    </div>
  `;
  document.body.appendChild(modal);
  if (typeof refreshLucideIcons === "function") refreshLucideIcons();
  renderInteractiveRouteMap("user-track-ride-map", ride);
}
