/**
 * Provider Dashboard Logic (Strictly separated from User features):
 * 1. Role Check (PROVIDER only)
 * 2. Provider Profile (Name, Service Category, Rating, Location)
 * 3. Availability Status Toggle (ONLINE 🟢 / OFFLINE 🔴 via GET/PUT /api/providers/{id}/status)
 * 4. Service Requests (Pending: Accept Request / Reject Request)
 * 5. Active Jobs (Accepted / In Progress / Completed)
 */
let activeProviderId = null;
let currentAvailability = "ONLINE";

document.addEventListener("DOMContentLoaded", async () => {
  const user = getCurrentUser();
  if (!user) {
    window.location.href = "login.html";
    return;
  }

  // Enforce strict role separation: DRIVER and USER accounts cannot use Provider Dashboard
  if (user.role === "DRIVER") {
    window.location.href = "driver-dashboard.html";
    return;
  }
  if (user.role !== "PROVIDER") {
    window.location.href = "user-dashboard.html";
    return;
  }

  await loadProviderProfile(user);
  document.getElementById("provider-profile-form")?.addEventListener("submit", handleProviderProfileSave);
  document.getElementById("provider-status-toggle-btn")?.addEventListener("click", handleToggleOnlineStatus);
});

function refreshProviderView() {
  if (!activeProviderId) return;
  loadProviderStatus(activeProviderId);
  loadProviderNotifications(activeProviderId);
  loadProviderRequestsAndJobs(activeProviderId);
}

async function loadProviderProfile(user) {
  try {
    const provider = user.providerId
      ? await apiRequest(`/providers/${user.providerId}`)
      : await apiRequest(`/providers/by-user/${user.id}`);

    activeProviderId = provider.id;
    renderProviderProfile(provider);
    refreshProviderView();
  } catch {
    document.getElementById("provider-status-banner").innerHTML = `
      <div class="card" style="background:var(--warning-light);border-color:#f59e0b;">
        <strong>No Provider Profile Linked:</strong> Register as a <em>PROVIDER</em> or login using demo provider <code>provider@carebridge.com</code> / <code>password123</code>.
      </div>
    `;
  }
}

function renderProviderProfile(p) {
  const setText = (id, val) => {
    const el = document.getElementById(id);
    if (el) el.textContent = val;
  };
  const setHtml = (id, val) => {
    const el = document.getElementById(id);
    if (el) el.innerHTML = val;
  };
  const setVal = (id, val) => {
    const el = document.getElementById(id);
    if (el) el.value = val;
  };

  setText("prov-display-name", p.name);
  setHtml("prov-verification-badge", formatStatusBadge(p.verificationStatus));
  setHtml("prov-rating-text", `${typeof lucideIcon === "function" ? lucideIcon("star", 14) : ""} ${p.rating}`);
  setText("prov-category-badge", p.serviceCategory);

  setText("card-prof-name", p.name);
  setText("card-prof-category", p.serviceCategory);
  setHtml("card-prof-rating", `${typeof lucideIcon === "function" ? lucideIcon("star", 14) : ""} ${p.rating} / 5.0`);
  setText("card-prof-location", p.location);

  setVal("pp-name", p.name || "");
  setVal("pp-phone", p.phone || "");
  setVal("pp-category", p.serviceCategory || "");
  setVal("pp-experience", p.experience ?? 0);
  setVal("pp-location", p.location || "");
  setVal("pp-charges", p.charges ?? 0);

  renderAvailabilityToggle(p.availability || "ONLINE");
}

async function loadProviderStatus(providerId) {
  try {
    const statusData = await apiRequest(`/providers/${providerId}/status`);
    renderAvailabilityToggle(statusData.availability);
  } catch {
    // Fallback already rendered from profile
  }
}

function renderAvailabilityToggle(status) {
  currentAvailability = status === "OFFLINE" ? "OFFLINE" : "ONLINE";
  const btn = document.getElementById("provider-status-toggle-btn");
  const pill = document.getElementById("prov-availability-pill");

  if (currentAvailability === "ONLINE") {
    if (btn) {
      btn.innerHTML = `<span class="status-dot is-online"></span> ONLINE`;
      btn.className = "btn btn-primary";
    }
    if (pill) {
      pill.innerHTML = `<span class="status-dot is-online"></span> ONLINE`;
      pill.className = "badge badge-success";
    }
  } else {
    if (btn) {
      btn.innerHTML = `<span class="status-dot is-offline"></span> OFFLINE`;
      btn.className = "btn btn-danger";
    }
    if (pill) {
      pill.innerHTML = `<span class="status-dot is-offline"></span> OFFLINE`;
      pill.className = "badge badge-danger";
    }
  }
  if (typeof refreshLucideIcons === "function") refreshLucideIcons();
}

async function handleToggleOnlineStatus() {
  if (!activeProviderId) return;
  const nextStatus = currentAvailability === "ONLINE" ? "OFFLINE" : "ONLINE";

  try {
    const updated = await apiRequest(`/providers/${activeProviderId}/status`, {
      method: "PUT",
      body: JSON.stringify({ availability: nextStatus })
    });
    renderAvailabilityToggle(updated.availability);
    showToast(`Availability changed to ${updated.availability}`, "success");
  } catch (err) {
    showToast(err.message, "error");
  }
}

async function handleProviderProfileSave(e) {
  e.preventDefault();
  if (!activeProviderId) return;

  try {
    const updated = await apiRequest(`/providers/${activeProviderId}`, {
      method: "PUT",
      body: JSON.stringify({
        name: document.getElementById("pp-name").value.trim(),
        phone: document.getElementById("pp-phone").value.trim(),
        serviceCategory: document.getElementById("pp-category").value.trim(),
        experience: parseInt(document.getElementById("pp-experience").value, 10) || 0,
        location: document.getElementById("pp-location").value.trim(),
        charges: parseFloat(document.getElementById("pp-charges").value) || 0
      })
    });
    renderProviderProfile(updated);
    showToast("Provider profile updated!", "success");
  } catch (err) {
    showToast(err.message, "error");
  }
}

async function loadProviderRequestsAndJobs(providerId) {
  const requestsContainer = document.getElementById("provider-requests-list");
  const inlineActiveContainer = document.getElementById("provider-active-job-inline");
  const jobsBody = document.getElementById("provider-active-jobs-body");
  const completedBody = document.getElementById("provider-completed-jobs-body");

  try {
    const bookings = await apiRequest(`/bookings/provider/${providerId}`);

    const pendingRequests = bookings.filter(
      (b) => b.status === "REQUEST_CREATED" || b.status === "PROVIDER_SELECTED"
    );
    const acceptedJobs = bookings.filter(
      (b) => b.status === "ACCEPTED" || b.status === "SERVICE_STARTED"
    );
    const completedJobs = bookings.filter((b) => b.status === "COMPLETED");

    if (inlineActiveContainer) {
      renderInlineOngoingJobs(inlineActiveContainer, acceptedJobs);
    }
    if (requestsContainer) {
      renderPendingRequests(requestsContainer, pendingRequests);
    }
    if (jobsBody) {
      renderActiveJobs(jobsBody, acceptedJobs, "No ongoing bookings right now.");
    }
    if (completedBody) {
      renderActiveJobs(completedBody, completedJobs, "No completed bookings yet.");
    }
  } catch (err) {
    if (inlineActiveContainer) {
      inlineActiveContainer.style.display = "none";
      inlineActiveContainer.innerHTML = "";
    }
    if (requestsContainer) {
      requestsContainer.innerHTML = `<p class="muted">Error loading requests: ${err.message}</p>`;
    }
    if (jobsBody) {
      jobsBody.innerHTML = `<tr><td colspan="7" class="muted">Error loading bookings: ${err.message}</td></tr>`;
    }
    if (completedBody) {
      completedBody.innerHTML = `<tr><td colspan="7" class="muted">Error loading completed bookings: ${err.message}</td></tr>`;
    }
  }
}

function renderInlineOngoingJobs(container, jobs) {
  if (!jobs.length) {
    container.style.display = "none";
    container.innerHTML = "";
    return;
  }

  container.style.display = "grid";
  container.innerHTML = jobs
    .map((j) => {
      const safeCust = String(j.userName || "Customer").replace(/'/g, "\\'");
      const safeSvc = String(j.serviceType || "").replace(/'/g, "\\'");
      const safePhone = String(j.userPhone || "").replace(/'/g, "\\'");
      const codeTitle = typeof getCategoryBookingTitle === "function"
        ? getCategoryBookingTitle(j.serviceType, j.bookingCode || j.bookingNumber || j.id)
        : `Booking #${j.bookingNumber || j.id}`;
      return `
        <div class="card booking-card">
          <div>
            <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
              <strong>${codeTitle}</strong>
              <span class="badge badge-info">ONGOING</span>
            </div>
            <div class="booking-detail-row"><span>Customer Name:</span><strong>${j.userName} (${j.userPhone})</strong></div>
            <div class="booking-detail-row"><span>Problem Description:</span><span>${j.description || "Service assistance needed"}</span></div>
            <div class="booking-detail-row"><span>Service Type:</span><strong>${j.serviceType}</strong></div>
            <div class="booking-detail-row"><span>Customer Location:</span><span>${j.location}</span></div>
            <div class="booking-detail-row"><span>Request Time:</span><span>${formatDateTime(j.createdDate)}</span></div>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;justify-content:flex-end;margin-top:8px;">
            <button class="btn btn-outline btn-sm" onclick="openBookingChatModal(${j.id}, '${safeCust}', '${safeSvc}')">${typeof lucideIcon === "function" ? lucideIcon("message-square", 14) : ""} Chat</button>
            <button class="btn btn-outline btn-sm" onclick="callContact('${safeCust}', '${safePhone}')">${typeof lucideIcon === "function" ? lucideIcon("phone", 14) : ""} Call Customer</button>
            <button class="btn btn-outline btn-sm" onclick="viewCustomerLocationModal(${j.id})">${typeof lucideIcon === "function" ? lucideIcon("map-pin", 14) : ""} View Location</button>
            <button class="btn btn-primary btn-sm" onclick="updateProviderBooking(${j.id}, 'COMPLETED')">Mark as Completed</button>
          </div>
        </div>
      `;
    })
    .join("");
  if (typeof refreshLucideIcons === "function") refreshLucideIcons();
}

function renderPendingRequests(container, requests) {
  if (!requests.length) {
    container.innerHTML = `<p class="muted">No pending service requests right now.</p>`;
    return;
  }

  container.innerHTML = requests
    .map(
      (r) => {
        const safeCust = String(r.userName || "Customer").replace(/'/g, "\\'");
        const safeSvc = String(r.serviceType || "").replace(/'/g, "\\'");
        const safePhone = String(r.userPhone || "").replace(/'/g, "\\'");
        return `
      <div class="card booking-card">
        <div>
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
            <strong>${typeof getCategoryBookingTitle === "function" ? getCategoryBookingTitle(r.serviceType, r.bookingCode || r.bookingNumber || r.id) : `Booking #${r.bookingNumber || r.id}`}</strong>
            <span class="badge badge-info">NEW REQUEST</span>
          </div>
          <div class="booking-detail-row"><span>Customer Name:</span><strong>${r.userName} (${r.userPhone})</strong></div>
          <div class="booking-detail-row"><span>Problem Description:</span><span>${r.description || "Service assistance needed"}</span></div>
          <div class="booking-detail-row"><span>Service Type:</span><strong>${r.serviceType}</strong></div>
          <div class="booking-detail-row"><span>Customer Location:</span><span>${r.location}</span></div>
          <div class="booking-detail-row"><span>Request Time:</span><span>${formatDateTime(r.createdDate)}</span></div>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;justify-content:flex-end;margin-top:8px;">
          <button class="btn btn-outline btn-sm" onclick="openBookingChatModal(${r.id}, '${safeCust}', '${safeSvc}')">${typeof lucideIcon === "function" ? lucideIcon("message-square", 14) : ""} Chat</button>
          <button class="btn btn-outline btn-sm" onclick="callContact('${safeCust}', '${safePhone}')">${typeof lucideIcon === "function" ? lucideIcon("phone", 14) : ""} Call Customer</button>
          <button class="btn btn-outline btn-sm" onclick="viewCustomerLocationModal(${r.id})">${typeof lucideIcon === "function" ? lucideIcon("map-pin", 14) : ""} View Location</button>
          <button class="btn btn-primary btn-sm" onclick="updateProviderBooking(${r.id}, 'ACCEPTED')">Accept Request</button>
          <button class="btn btn-danger btn-sm" onclick="updateProviderBooking(${r.id}, 'REJECTED')">Reject Request</button>
        </div>
      </div>
    `;
      }
    )
    .join("");
  if (typeof refreshLucideIcons === "function") refreshLucideIcons();
}

function renderActiveJobs(tbody, jobs, emptyMsg = "No accepted or active jobs yet.") {
  if (!tbody) return;
  if (!jobs.length) {
    tbody.innerHTML = `<tr><td colspan="7" class="muted">${emptyMsg}</td></tr>`;
    return;
  }

  tbody.innerHTML = jobs
    .map((j) => {
      const statusLabel = j.status === "COMPLETED" ? "Completed" : "Ongoing";

      const safeCust = String(j.userName || "Customer").replace(/'/g, "\\'");
      const safeSvc = String(j.serviceType || "").replace(/'/g, "\\'");
      const safePhone = String(j.userPhone || "").replace(/'/g, "\\'");
      const commButtons = `
        <button class="btn btn-outline btn-sm" onclick="openBookingChatModal(${j.id}, '${safeCust}', '${safeSvc}')">${typeof lucideIcon === "function" ? lucideIcon("message-square", 14) : ""} Chat</button>
        <button class="btn btn-outline btn-sm" onclick="callContact('${safeCust}', '${safePhone}')">${typeof lucideIcon === "function" ? lucideIcon("phone", 14) : ""} Call Customer</button>
        <button class="btn btn-outline btn-sm" onclick="viewCustomerLocationModal(${j.id})">${typeof lucideIcon === "function" ? lucideIcon("map-pin", 14) : ""} View Location</button>
      `;

      let actionHtml = commButtons;
      if (j.status === "ACCEPTED" || j.status === "SERVICE_STARTED") {
        actionHtml = `
          ${commButtons}
          <button class="btn btn-primary btn-sm" onclick="updateProviderBooking(${j.id}, 'COMPLETED')">Mark as Completed</button>
        `;
      } else if (j.status === "COMPLETED") {
        actionHtml = j.userRating
          ? `${commButtons}<span class="badge badge-success" style="display:inline-flex;align-items:center;gap:4px;">Rated ${typeof lucideIcon === "function" ? lucideIcon("star", 12) : ""} ${j.userRating}/5</span>`
          : `${commButtons}<span class="badge badge-neutral">Awaiting Rating</span>`;
      }

      return `
        <tr>
          <td>${j.bookingCode || (typeof formatCategoryBookingCode === "function" ? formatCategoryBookingCode("HS", j.bookingNumber || j.id) : `#${j.bookingNumber || j.id}`)}</td>
          <td><strong>${j.userName}</strong><br><span class="muted">${j.userPhone}</span></td>
          <td>${j.description || "-"}</td>
          <td><strong>${j.serviceType}</strong></td>
          <td>${j.location}</td>
          <td>${formatStatusBadge(j.status)} <span class="muted" style="font-size:0.8rem;">(${statusLabel})</span></td>
          <td style="display:flex;gap:6px;flex-wrap:wrap;">${actionHtml}</td>
        </tr>
      `;
    })
    .join("");
  if (typeof refreshLucideIcons === "function") refreshLucideIcons();
}

async function updateProviderBooking(bookingId, status) {
  try {
    let updated = await apiRequest(`/bookings/${bookingId}/status`, {
      method: "PATCH",
      body: JSON.stringify({ status })
    });
    if (status === "ACCEPTED") {
      updated = await apiRequest(`/bookings/${bookingId}/status`, {
        method: "PATCH",
        body: JSON.stringify({ status: "SERVICE_STARTED" })
      });
    }
    const label = status === "ACCEPTED" ? "Ongoing" : status.replaceAll("_", " ");
    const code = updated?.bookingCode || (typeof formatCategoryBookingCode === "function" ? formatCategoryBookingCode("HS", updated?.bookingNumber || bookingId) : `#${bookingId}`);
    showToast(`Request ${code} moved to ${label}`, "success");
    refreshProviderView();
  } catch (err) {
    showToast(err.message, "error");
  }
}

async function loadProviderNotifications(providerId) {
  const listEl = document.getElementById("provider-notifications-list");
  if (!listEl) return;
  try {
    const items = await apiRequest(`/notifications/provider/${providerId}`);
    if (!items.length) {
      listEl.innerHTML = `<p class="muted">No incoming notifications yet.</p>`;
      return;
    }
    listEl.innerHTML = items
      .map(
        (n) => `
        <div class="notif-item ${n.status === "UNREAD" ? "unread" : ""}">
          <div>
            <strong>Booking #${n.bookingId}:</strong> ${n.message}
            <div class="muted" style="font-size:0.78rem;">${formatDateTime(n.createdTime)}</div>
          </div>
          ${n.status === "UNREAD"
            ? `<button class="btn btn-outline btn-sm" onclick="markProviderNotificationRead(${n.id})">Mark Read</button>`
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

async function markProviderNotificationRead(notificationId) {
  try {
    await apiRequest(`/notifications/${notificationId}/read`, { method: "PATCH" });
    if (activeProviderId) loadProviderNotifications(activeProviderId);
  } catch (err) {
    showToast(err.message, "error");
  }
}

function formatDateTime(dateInput) {
  if (!dateInput) return "-";
  const d = new Date(dateInput);
  if (Number.isNaN(d.getTime())) return String(dateInput);
  return `${formatDateDDMMYYYY(d)} ${d.toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" })}`;
}
