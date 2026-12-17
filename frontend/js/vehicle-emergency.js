/**
 * Vehicle Emergency Page Logic
 */
document.addEventListener("DOMContentLoaded", () => {
  if (typeof requireAuth === "function" && !requireAuth()) {
    return;
  }
  const user = getCurrentUser();
  const locEl = document.getElementById("ve-location");
  if (locEl && user?.address) {
    locEl.value = sanitizeWarangalAddress(user.address);
  }

  document.getElementById("vehicle-emergency-form")?.addEventListener("submit", handleEmergencyReport);
  // Mechanics remain hidden until an emergency search/request is submitted; history is in Dashboard.

  if (typeof startOngoingSectionSync === "function") {
    startOngoingSectionSync(() =>
      renderOngoingBookingsForSection({
        sectionId: "ve-ongoing-section",
        listId: "ve-ongoing-list",
        entityLabel: "Mechanic",
        filterFn: (b) => {
          const s = String(b.serviceType || "").toLowerCase();
          return !/(community|helper|elder|grocery|medicine|medical|volunteer|errand|household)/.test(s) &&
            /(mechanic|vehicle|bike|car|tyre|tire|battery|towing|fuel|breakdown|emergency|roadside)/.test(s);
        }
      })
    );
  }
});

async function handleEmergencyReport(e) {
  e.preventDefault();
  const user = getCurrentUser();
  if (!user) {
    showToast("Please login first to report a roadside emergency.", "error");
    setTimeout(() => (window.location.href = "login.html"), 900);
    return;
  }

  const vehicleType = document.getElementById("ve-vehicle-type").value;
  const emergencyType = document.getElementById("ve-emergency-type").value;
  const problemDescription = document.getElementById("ve-description").value.trim();
  const location = document.getElementById("ve-location").value.trim();
  if (!isValidWarangalLocationText(location)) {
    showToast("No matching Warangal location found.", "error");
    return;
  }

  try {
    const gps = await tryGetFreshGpsPosition();
    const result = await apiRequest("/vehicle-emergencies", {
      method: "POST",
      body: JSON.stringify({
        userId: user.id,
        vehicleType,
        emergencyType,
        problemDescription,
        location,
        latitude: gps ? gps.lat : null,
        longitude: gps ? gps.lng : null
      })
    });

    showToast("Emergency reported! Nearby mechanics alerted.", "success");
    renderMechanicsList(result.nearbyMechanics || [], `${vehicleType} - ${emergencyType}`, problemDescription);
  } catch (err) {
    showToast(err.message, "error");
  }
}

async function loadNearbyMechanics(category) {
  const params = new URLSearchParams({ category });
  const gps = await tryGetFreshGpsPosition();
  if (gps) {
    params.append("latitude", gps.lat);
    params.append("longitude", gps.lng);
  }
  try {
    const mechanics = await apiRequest(`/matching/providers?${params.toString()}`);
    renderMechanicsList(mechanics, "Vehicle Emergency");
  } catch (err) {
    document.getElementById("ve-mechanics-list").innerHTML =
      `<p class="muted">Unable to load nearby mechanics: ${err.message}</p>`;
  }
}

function renderMechanicsList(mechanics, serviceType, desc = "") {
  const section = document.getElementById("ve-mechanics-section");
  if (section) section.style.display = "block";
  const container = document.getElementById("ve-mechanics-list");
  if (!container) return;
  if (!mechanics.length) {
    container.innerHTML = `<p class="muted">No nearby mechanics available right now.</p>`;
    return;
  }
  container.innerHTML = mechanics.map((m) => renderProviderCard(m, serviceType, desc)).join("");
  if (typeof refreshLucideIcons === "function") refreshLucideIcons();
}

async function loadUserEmergencies() {
  const user = getCurrentUser();
  const tbody = document.getElementById("ve-history-body");
  if (!tbody) return;
  if (!user) {
    tbody.innerHTML = `<tr><td colspan="5" class="muted">Login to view your emergency reports.</td></tr>`;
    return;
  }
  try {
    const items = await apiRequest(`/vehicle-emergencies/user/${user.id}`);
    if (!items.length) {
      tbody.innerHTML = `<tr><td colspan="5" class="muted">No vehicle emergencies reported yet.</td></tr>`;
      return;
    }
    tbody.innerHTML = items
      .map(
        (item) => `
        <tr>
          <td>#${item.id}</td>
          <td>${item.vehicleType} (${item.emergencyType})</td>
          <td>${item.problemDescription}</td>
          <td>${item.location}</td>
          <td>${formatStatusBadge(item.status)}</td>
        </tr>
      `
      )
      .join("");
  } catch (err) {
    tbody.innerHTML = `<tr><td colspan="5" class="muted">Error loading history: ${err.message}</td></tr>`;
  }
}
