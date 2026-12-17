/**
 * Travel Driver Dashboard Logic (Strictly separated from Service Provider Dashboard):
 * - Enforces DRIVER role
 * - Displays Driver Profile & ONLINE 🟢 / OFFLINE 🔴 status toggle
 * - Shows Ride Requests matching this driver's vehicleType (Accept Ride / Reject Ride)
 * - Manages Active Rides lifecycle: DRIVER_ASSIGNED -> DRIVER_ARRIVED -> ONGOING -> COMPLETED
 * - Provides Chat Customer, Call Customer, and View Route map modal
 */
let activeDriverId = null;
let currentDriverStatus = "ONLINE";
let driverPollTimer = null;

document.addEventListener("DOMContentLoaded", async () => {
  const user = getCurrentUser();
  if (!user) {
    window.location.href = "login.html";
    return;
  }

  if (user.role === "PROVIDER") {
    window.location.href = "provider-dashboard.html";
    return;
  }
  if (user.role !== "DRIVER") {
    window.location.href = "user-dashboard.html";
    return;
  }

  await loadDriverProfile(user);
  document.getElementById("driver-profile-form")?.addEventListener("submit", handleDriverProfileSave);
  document.getElementById("driver-status-toggle-btn")?.addEventListener("click", handleToggleDriverStatus);

  driverPollTimer = setInterval(() => {
    if (activeDriverId) refreshDriverDashboard();
  }, 6000);
});

async function loadDriverProfile(user) {
  try {
    const driver = user.driverId
      ? await apiRequest(`/travel/drivers/${user.driverId}`)
      : await apiRequest(`/travel/drivers/by-user/${user.id}`);

    activeDriverId = driver.id;
    renderDriverProfile(driver);
    refreshDriverDashboard();
  } catch {
    document.getElementById("driver-status-banner").innerHTML = `
      <div class="card" style="background:var(--warning-light);border-color:#f59e0b;">
        <strong>No Driver Profile Linked:</strong> Register as a <em>DRIVER</em> or login using demo driver <code>driver@carebridge.com</code> / <code>driver123</code>.
      </div>
    `;
  }
}

function renderDriverProfile(d) {
  const setText = (id, val) => {
    const el = document.getElementById(id);
    if (el) el.textContent = val;
  };
  const setVal = (id, val) => {
    const el = document.getElementById(id);
    if (el) el.value = val;
  };

  setText("drv-display-name", d.name);
  setText("drv-vehicle-badge", d.vehicleType.replace("_", " "));
  setText("drv-number-badge", d.vehicleNumber);
  setText("drv-rating-badge", `★ ${d.rating}`);

  setText("card-drv-name", d.name);
  setText("card-drv-vehicle", d.vehicleType.replace("_", " "));
  setText("card-drv-number", d.vehicleNumber);
  setText("card-drv-area", `${d.availability || "ONLINE"} • ${d.location || d.area}`);

  setVal("dp-name", d.name || "");
  setVal("dp-phone", d.phone || "");
  setVal("dp-vehicle-type", d.vehicleType || "CAB");
  setVal("dp-vehicle-number", d.vehicleNumber || "");
  setVal("dp-location", d.location || d.area || "");

  renderDriverAvailabilityToggle(d.availability || "ONLINE");
}

async function handleDriverProfileSave(e) {
  e.preventDefault();
  if (!activeDriverId) return;

  const payload = {
    name: document.getElementById("dp-name").value.trim(),
    phone: document.getElementById("dp-phone").value.trim(),
    vehicleType: document.getElementById("dp-vehicle-type").value,
    vehicleNumber: document.getElementById("dp-vehicle-number").value.trim(),
    location: document.getElementById("dp-location").value.trim()
  };

  try {
    const updated = await apiRequest(`/travel/drivers/${activeDriverId}`, {
      method: "PUT",
      body: JSON.stringify(payload)
    });
    renderDriverProfile(updated);
    const currentUser = getCurrentUser();
    if (currentUser) {
      setCurrentUser({
        ...currentUser,
        name: updated.name,
        phone: updated.phone,
        address: updated.location
      });
      if (typeof initNavbar === "function") initNavbar();
    }
    showToast("Driver profile updated!", "success");
  } catch (err) {
    showToast(err.message, "error");
  }
}

function renderDriverAvailabilityToggle(status) {
  currentDriverStatus = status === "OFFLINE" ? "OFFLINE" : "ONLINE";
  const btn = document.getElementById("driver-status-toggle-btn");
  const pill = document.getElementById("drv-availability-pill");

  if (currentDriverStatus === "ONLINE") {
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
}

async function handleToggleDriverStatus() {
  if (!activeDriverId) return;
  const next = currentDriverStatus === "ONLINE" ? "OFFLINE" : "ONLINE";

  try {
    const updated = await apiRequest(`/travel/drivers/${activeDriverId}/status`, {
      method: "PUT",
      body: JSON.stringify({ availability: next })
    });
    renderDriverAvailabilityToggle(updated.availability);
    showToast(`Driver status updated to ${updated.availability}`, "success");
    refreshDriverDashboard();
  } catch (err) {
    showToast(err.message, "error");
  }
}

function refreshDriverDashboard() {
  if (!activeDriverId) return;
  loadDriverIncomingRequests(activeDriverId);
  loadDriverRides(activeDriverId);
}

async function loadDriverIncomingRequests(driverId) {
  const container = document.getElementById("driver-ride-requests");
  if (!container) return;

  if (currentDriverStatus === "OFFLINE") {
    container.innerHTML = `<p class="muted">You are currently OFFLINE. Switch to ONLINE to receive matching ride requests.</p>`;
    return;
  }

  try {
    const requests = await apiRequest(`/travel/drivers/${driverId}/requests`);
    if (!requests.length) {
      container.innerHTML = `<p class="muted">No incoming ride requests for your vehicle type right now.</p>`;
      return;
    }

    container.innerHTML = requests
      .map(
        (r) => `
      <div class="card booking-card">
        <div>
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
            <strong>Travel Booking ${r.bookingCode || formatCategoryBookingCode("TR", r.bookingNumber || r.id)}</strong>
            <span class="badge badge-info">${r.vehicleType.replace("_", " ")}</span>
          </div>
          <div class="booking-detail-row"><span>Passenger:</span><strong>${escapeMapText(r.passengerName || r.customerName)}</strong></div>
          <div class="booking-detail-row"><span>Customer Name:</span><strong>${escapeMapText(r.customerName)} (${r.customerPhone})</strong></div>
          <div class="booking-detail-row"><span>Pickup Location:</span><strong>${escapeMapText(r.pickupLocation)}</strong></div>
          <div class="booking-detail-row"><span>Destination Location:</span><strong>${escapeMapText(r.destinationLocation)}</strong></div>
          <div class="booking-detail-row"><span>Vehicle Type:</span><strong>${r.vehicleType.replace("_", " ")}</strong></div>
          <div class="booking-detail-row"><span>Distance:</span><span>${r.distance || `${r.distanceKm} km`} (${r.estimatedTime || `${r.estimatedMinutes} mins`})</span></div>
          <div class="booking-detail-row"><span>Estimated Fare:</span><strong style="color:var(--primary-dark);">₹${Math.round(r.fare || r.estimatedFare)}</strong></div>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;justify-content:flex-end;margin-top:8px;">
          <button class="btn btn-outline btn-sm" onclick='openRideRouteModal(${JSON.stringify(r).replace(/'/g, "&#39;")})'>${typeof lucideIcon === "function" ? lucideIcon("map", 14) : ""} View Route</button>
          <button class="btn btn-primary btn-sm" onclick="acceptRideRequest(${r.id})">Accept Ride</button>
          <button class="btn btn-danger btn-sm" onclick="rejectRideRequest(${r.id})">Reject Ride</button>
        </div>
      </div>
    `
      )
      .join("");
    if (typeof refreshLucideIcons === "function") refreshLucideIcons();
  } catch (err) {
    container.innerHTML = `<p class="muted">Error loading requests: ${err.message}</p>`;
  }
}

async function acceptRideRequest(bookingId) {
  if (!activeDriverId) return;
  try {
    await apiRequest(`/travel/bookings/${bookingId}/accept?driverId=${activeDriverId}`, {
      method: "POST"
    });
    const updated = await apiRequest(`/travel/bookings/${bookingId}/status?status=ONGOING`, {
      method: "PATCH"
    });
    const code = updated?.bookingCode || formatCategoryBookingCode("TR", updated?.bookingNumber || bookingId);
    showToast(`Travel Booking ${code} accepted! Status: Ongoing`, "success");
    refreshDriverDashboard();
  } catch (err) {
    showToast(err.message, "error");
  }
}

async function rejectRideRequest(bookingId) {
  if (!activeDriverId) return;
  try {
    const updated = await apiRequest(`/travel/bookings/${bookingId}/reject?driverId=${activeDriverId}`, {
      method: "POST"
    });
    const code = updated?.bookingCode || formatCategoryBookingCode("TR", updated?.bookingNumber || bookingId);
    showToast(`Travel Booking ${code} rejected.`, "success");
    refreshDriverDashboard();
  } catch (err) {
    showToast(err.message, "error");
  }
}

async function loadDriverRides(driverId) {
  const inlineActiveContainer = document.getElementById("driver-active-ride-inline");
  const activeContainer = document.getElementById("driver-active-rides");
  const completedContainer = document.getElementById("driver-completed-rides");
  if (!inlineActiveContainer && !activeContainer && !completedContainer) return;

  try {
    const rides = await apiRequest(`/travel/drivers/${driverId}/rides`);
    const acceptedRides = rides.filter((r) =>
      ["DRIVER_ASSIGNED", "DRIVER_ARRIVED", "ONGOING", "ON_THE_WAY"].includes(r.status)
    );
    const completedRides = rides.filter((r) => r.status === "COMPLETED");

    if (inlineActiveContainer) {
      if (!acceptedRides.length) {
        inlineActiveContainer.style.display = "none";
        inlineActiveContainer.innerHTML = "";
      } else {
        inlineActiveContainer.style.display = "grid";
        renderDriverRidesList(inlineActiveContainer, acceptedRides, "");
      }
    }
    if (activeContainer) {
      renderDriverRidesList(activeContainer, acceptedRides, "No ongoing rides right now.");
    }
    if (completedContainer) {
      renderDriverRidesList(completedContainer, completedRides, "No completed rides yet.");
    }
  } catch (err) {
    if (inlineActiveContainer) {
      inlineActiveContainer.style.display = "none";
      inlineActiveContainer.innerHTML = "";
    }
    if (activeContainer) {
      activeContainer.innerHTML = `<p class="muted">Error loading rides: ${err.message}</p>`;
    }
    if (completedContainer) {
      completedContainer.innerHTML = `<p class="muted">Error loading completed rides: ${err.message}</p>`;
    }
  }
}

function renderDriverRidesList(container, rides, emptyMessage) {
  if (!rides.length) {
    container.innerHTML = `<p class="muted">${emptyMessage}</p>`;
    return;
  }

  container.innerHTML = rides
    .map((r) => {
      const safeCust = String(r.customerName || "Customer").replace(/'/g, "\\'");
      const safePhone = String(r.customerPhone || "").replace(/'/g, "\\'");

      let nextAction = "";
      if (["DRIVER_ASSIGNED", "DRIVER_ARRIVED", "ONGOING", "ON_THE_WAY"].includes(r.status)) {
        nextAction = `<button class="btn btn-primary btn-sm" onclick="updateDriverRideStatus(${r.id}, 'COMPLETED')">Mark as Completed</button>`;
      }

      return `
        <div class="card booking-card">
          <div>
            <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
              <strong>Travel Booking ${r.bookingCode || formatCategoryBookingCode("TR", r.bookingNumber || r.id)} • ${r.vehicleType.replace("_", " ")}</strong>
              ${formatStatusBadge(r.status)}
            </div>
            <div class="booking-detail-row"><span>Passenger:</span><strong>${escapeMapText(r.passengerName || r.customerName)}</strong></div>
            <div class="booking-detail-row"><span>Customer:</span><strong>${escapeMapText(r.customerName)} (${r.customerPhone})</strong></div>
            <div class="booking-detail-row"><span>Pickup:</span><strong>${escapeMapText(r.pickupLocation)}</strong></div>
            <div class="booking-detail-row"><span>Destination:</span><strong>${escapeMapText(r.destinationLocation)}</strong></div>
            <div class="booking-detail-row"><span>Distance / Fare:</span><span>${r.distance} • <strong>₹${Math.round(r.fare || r.estimatedFare)}</strong></span></div>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;justify-content:flex-end;margin-top:8px;">
            <button class="btn btn-outline btn-sm" onclick="openRideChatModal(${r.id}, '${safeCust}')">${typeof lucideIcon === "function" ? lucideIcon("message-square", 14) : ""} Chat Customer</button>
            <button class="btn btn-outline btn-sm" onclick="callContact('${safeCust}', '${safePhone}')">${typeof lucideIcon === "function" ? lucideIcon("phone", 14) : ""} Call Customer</button>
            <button class="btn btn-outline btn-sm" onclick='openRideRouteModal(${JSON.stringify(r).replace(/'/g, "&#39;")})'>${typeof lucideIcon === "function" ? lucideIcon("map", 14) : ""} View Route</button>
            ${nextAction}
          </div>
        </div>
      `;
    })
    .join("");
  if (typeof refreshLucideIcons === "function") refreshLucideIcons();
}

async function updateDriverRideStatus(bookingId, status) {
  try {
    const updated = await apiRequest(`/travel/bookings/${bookingId}/status?status=${status}`, {
      method: "PATCH"
    });
    const code = updated?.bookingCode || formatCategoryBookingCode("TR", updated?.bookingNumber || bookingId);
    showToast(`Travel Booking ${code} updated to ${status.replaceAll("_", " ")}`, "success");
    refreshDriverDashboard();
  } catch (err) {
    showToast(err.message, "error");
  }
}

function openRideRouteModal(ride) {
  document.getElementById("cb-ride-map-modal")?.remove();
  const modal = document.createElement("div");
  modal.id = "cb-ride-map-modal";
  modal.className = "modal-backdrop";
  modal.innerHTML = `
    <div class="modal-card" style="max-width:740px;">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
        <h2 style="display:flex;align-items:center;gap:8px;">${typeof lucideIcon === "function" ? lucideIcon("map", 18) : ""} Ride #${ride.id} Route</h2>
        <button class="btn btn-outline btn-sm" onclick="document.getElementById('cb-ride-map-modal').remove()">${typeof lucideIcon === "function" ? lucideIcon("x", 15) : "&times;"}</button>
      </div>
      <div id="ride-modal-map-box"></div>
    </div>
  `;
  document.body.appendChild(modal);
  if (typeof refreshLucideIcons === "function") refreshLucideIcons();
  renderInteractiveRouteMap("ride-modal-map-box", ride);
}
