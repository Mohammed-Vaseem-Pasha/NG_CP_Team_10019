/**
 * Home Services Page Logic
 */
document.addEventListener("DOMContentLoaded", () => {
  if (typeof requireAuth === "function" && !requireAuth()) {
    return;
  }
  loadHomeServicesCatalog();
  // Technicians stay hidden until the user selects a category or submits a service search.

  const user = getCurrentUser();
  const locEl = document.getElementById("hs-location");
  if (locEl && user?.address) {
    locEl.value = sanitizeWarangalAddress(user.address);
  }

  const reqForm = document.getElementById("home-request-form");
  reqForm?.addEventListener("submit", handleHomeServiceRequest);

  if (typeof startOngoingSectionSync === "function") {
    startOngoingSectionSync(() =>
      renderOngoingBookingsForSection({
        sectionId: "home-ongoing-requests-section",
        listId: "home-ongoing-requests-list",
        entityLabel: "Provider",
        filterFn: (b) => {
          const s = String(b.serviceType || "").toLowerCase();
          return !/(community|helper|elder|grocery|medicine|medical|volunteer|errand|household)/.test(s) &&
            !/(mechanic|vehicle|bike|car|tyre|tire|battery|towing|fuel|breakdown|emergency|roadside)/.test(s);
        }
      })
    );
  }
});

async function loadHomeServicesCatalog() {
  const grid = document.getElementById("home-services-catalog");
  if (!grid) return;

  try {
    const services = await apiRequest("/home-services/catalog");
    const icons = {
      droplet: "droplets",
      bolt: "zap",
      wind: "wind",
      wrench: "wrench",
      sparkles: "sparkles",
      hammer: "hammer"
    };

    grid.innerHTML = services
      .map(
        (svc) => `
        <div class="card card-hover">
          <div class="card-icon">${typeof lucideIcon === "function" ? lucideIcon(icons[svc.icon] || "home", 22) : ""}</div>
          <h3>${svc.name}</h3>
          <p class="muted" style="margin-bottom:12px;">${svc.description}</p>
          <div style="display:flex;justify-content:space-between;align-items:center;">
            <span class="badge badge-info">From Rs. ${svc.baseCharge}</span>
            <button class="btn btn-primary btn-sm" onclick="selectHomeService('${svc.name}')">
              Select &amp; Match
            </button>
          </div>
        </div>
      `
      )
      .join("");
    if (typeof refreshLucideIcons === "function") refreshLucideIcons();
  } catch (err) {
    grid.innerHTML = `<p class="muted">Unable to load home service catalog: ${err.message}</p>`;
  }
}

function selectHomeService(serviceName) {
  const select = document.getElementById("hs-service-type");
  if (select) select.value = serviceName;
  loadHomeProviders(serviceName);
  document.getElementById("hs-request-section")?.scrollIntoView({ behavior: "smooth" });
}

async function loadHomeProviders(category) {
  const section = document.getElementById("home-matched-providers-section");
  const container = document.getElementById("home-matched-providers");
  if (!container) return;

  if (!category) {
    if (section) section.style.display = "none";
    return;
  }

  if (section) section.style.display = "block";
  container.innerHTML = `<p class="muted">Finding verified ${category} technicians...</p>`;

  const user = getCurrentUser();
  const params = new URLSearchParams();
  if (category) params.append("category", category);
  const selectedLoc = document.getElementById("hs-location")?.value.trim() || user?.address;
  if (selectedLoc) params.append("location", sanitizeWarangalAddress(selectedLoc));

  const gps = await tryGetFreshGpsPosition();
  const lat = gps ? gps.lat : user?.latitude;
  const lng = gps ? gps.lng : user?.longitude;
  if (lat !== null && lat !== undefined && lng !== null && lng !== undefined) {
    params.append("latitude", lat);
    params.append("longitude", lng);
  }

  try {
    const providers = await apiRequest(`/matching/providers?${params.toString()}`);
    if (!providers.length) {
      container.innerHTML = `<p class="muted">No matching technicians found right now.</p>`;
      return;
    }
    container.innerHTML = providers.map((p) => renderProviderCard(p, category || p.serviceCategory)).join("");
    if (typeof refreshLucideIcons === "function") refreshLucideIcons();
  } catch (err) {
    container.innerHTML = `<p class="muted">Error loading providers: ${err.message}</p>`;
  }
}

async function handleHomeServiceRequest(e) {
  e.preventDefault();
  const user = getCurrentUser();
  if (!user) {
    showToast("Please login to submit a service request.", "error");
    setTimeout(() => (window.location.href = "login.html"), 900);
    return;
  }

  const serviceType = document.getElementById("hs-service-type").value;
  const description = document.getElementById("hs-description").value.trim();
  const location = document.getElementById("hs-location").value.trim();
  if (!isValidWarangalLocationText(location)) {
    showToast("No matching Warangal location found.", "error");
    return;
  }

  try {
    const gps = await tryGetFreshGpsPosition();
    await apiRequest("/home-services/requests", {
      method: "POST",
      body: JSON.stringify({
        userId: user.id,
        category: "Home Service",
        serviceType,
        description,
        location,
        latitude: gps ? gps.lat : null,
        longitude: gps ? gps.lng : null
      })
    });
    showToast("Service request created! Choose a technician below to book.", "success");
    loadHomeProviders(serviceType);
    document.getElementById("home-request-form").reset();
    document.getElementById("hs-location").value = location;
  } catch (err) {
    showToast(err.message, "error");
  }
}
