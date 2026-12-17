/**
 * CareBridge Admin & Presentation Demo Dashboard Logic
 */
document.addEventListener("DOMContentLoaded", () => {
  if (typeof requireAuth === "function" && !requireAuth()) {
    return;
  }
  loadAdminDashboard();
});

async function loadAdminDashboard() {
  try {
    const data = await apiRequest("/admin/dashboard");

    document.getElementById("kpi-users").textContent = data.totalUsers ?? 0;
    document.getElementById("kpi-providers").textContent = data.totalProviders ?? 0;
    document.getElementById("kpi-active").textContent = data.activeRequests ?? 0;
    document.getElementById("kpi-completed").textContent = data.completedServices ?? 0;

    renderAdminBookings(data.currentBookings || []);
    renderAdminNotifications(data.recentNotifications || []);
  } catch (err) {
    showToast(`Unable to load admin summary: ${err.message}`, "error");
  }
}

function renderAdminBookings(bookings) {
  const tbody = document.getElementById("admin-bookings-body");
  if (!tbody) return;
  if (!bookings.length) {
    tbody.innerHTML = `<tr><td colspan="8" class="muted">No bookings recorded yet.</td></tr>`;
    return;
  }

  tbody.innerHTML = bookings
    .map(
      (b) => `
      <tr>
        <td>#${b.id}</td>
        <td><strong>${b.userName}</strong><br><span class="muted">${b.userPhone}</span></td>
        <td><strong>${b.providerName}</strong><br><span class="muted">${b.providerPhone}</span></td>
        <td>${b.serviceType}</td>
        <td>${b.location}</td>
        <td>${formatDateDDMMYYYY(b.createdDate)}</td>
        <td>${formatStatusBadge(b.status)}</td>
        <td>${b.userRating ? `★ ${b.userRating}/5` : "-"}</td>
      </tr>
    `
    )
    .join("");
}

function renderAdminNotifications(notifications) {
  const tbody = document.getElementById("admin-notifications-body");
  if (!tbody) return;
  if (!notifications.length) {
    tbody.innerHTML = `<tr><td colspan="6" class="muted">No booking notifications recorded yet.</td></tr>`;
    return;
  }

  tbody.innerHTML = notifications
    .map(
      (n) => `
      <tr>
        <td>#${n.id}</td>
        <td>#${n.bookingId}</td>
        <td><span class="badge badge-info">${n.receiverType}</span></td>
        <td>${n.message}</td>
        <td>${formatStatusBadge(n.status)}</td>
        <td>${formatDateDDMMYYYY(n.createdTime)}</td>
      </tr>
    `
    )
    .join("");
}
