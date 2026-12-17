/**
 * Community Helpers Page Logic
 */
document.addEventListener("DOMContentLoaded", () => {
  if (typeof requireAuth === "function" && !requireAuth()) {
    return;
  }
  // Helpers remain hidden until the user submits a search via the filter form.

  document.getElementById("helper-filter-form")?.addEventListener("submit", (e) => {
    e.preventDefault();
    const skill = document.getElementById("filter-skill").value.trim();
    const location = document.getElementById("filter-location").value.trim();
    if (location && !isValidWarangalLocationText(location)) {
      showToast("No matching Warangal location found.", "error");
      return;
    }
    const resultsSection = document.getElementById("helpers-results-section");
    if (resultsSection) resultsSection.style.display = "block";
    loadCommunityHelpers(skill, location);
  });

  const registerSection = document.getElementById("helper-register-section");
  const currentUser = typeof getCurrentUser === "function" ? getCurrentUser() : null;
  if (registerSection) {
    if (currentUser && (currentUser.role === "PROVIDER" || currentUser.role === "ADMIN")) {
      registerSection.style.display = "block";
    } else {
      registerSection.remove();
    }
  }

  document.getElementById("helper-register-form")?.addEventListener("submit", handleHelperRegister);

  if (typeof startOngoingSectionSync === "function") {
    startOngoingSectionSync(() =>
      renderOngoingBookingsForSection({
        sectionId: "helpers-ongoing-section",
        listId: "helpers-ongoing-list",
        entityLabel: "Helper",
        filterFn: (b) => /(community|helper|elder|grocery|medicine|medical|volunteer|errand|household)/.test(String(b.serviceType || "").toLowerCase())
      })
    );
  }
});

async function loadCommunityHelpers(skill = "", location = "") {
  const grid = document.getElementById("helpers-grid");
  if (!grid) return;

  const params = new URLSearchParams();
  if (skill) params.append("skill", skill);
  if (location) params.append("location", location);

  try {
    const helpers = await apiRequest(`/community-helpers?${params.toString()}`);
    if (!helpers.length) {
      grid.innerHTML = `<p class="muted">No community helpers matched your filter.</p>`;
      return;
    }

    grid.innerHTML = helpers
      .map((h) => {
        const availBadge = h.availability
          ? `<span class="badge badge-success">Available</span>`
          : `<span class="badge badge-neutral">Unavailable</span>`;
        const safeSkills = String(h.skills).replace(/'/g, "\\'");
        const safeLoc = String(h.location).replace(/'/g, "\\'");
        const bookBtn = h.providerId
          ? `<button class="btn btn-primary btn-sm" onclick="quickBookProvider(${h.providerId}, 'Community Assistance', '${safeLoc}', '${safeSkills}')">Book Helper</button>`
          : `<span class="badge badge-neutral">Contact: ${h.phone}</span>`;

        return `
          <div class="card provider-card card-hover">
            <div>
              <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:8px;margin-bottom:8px;">
                <h3>${h.name}</h3>
                ${availBadge}
              </div>
              <p style="margin-bottom:10px;"><strong>Skills:</strong> ${h.skills}</p>
              <div class="provider-meta">
                <span>Rating: <strong style="display:inline-flex;align-items:center;gap:3px;">${typeof lucideIcon === "function" ? lucideIcon("star", 13) : ""} ${h.rating}</strong></span>
                <span>Charges: <strong>Rs. ${h.charges}/visit</strong></span>
              </div>
              <p class="muted" style="margin-top:8px;">Location: ${h.location} • Phone: ${h.phone}</p>
            </div>
            <div style="display:flex;justify-content:flex-end;margin-top:8px;">
              ${bookBtn}
            </div>
          </div>
        `;
      })
      .join("");
    if (typeof refreshLucideIcons === "function") refreshLucideIcons();
  } catch (err) {
    grid.innerHTML = `<p class="muted">Unable to load helpers: ${err.message}</p>`;
  }
}

async function handleHelperRegister(e) {
  e.preventDefault();
  const loc = document.getElementById("ch-location").value.trim();
  if (!isValidWarangalLocationText(loc)) {
    showToast("No matching Warangal location found.", "error");
    return;
  }
  const gps = await tryGetFreshGpsPosition();
  const payload = {
    name: document.getElementById("ch-name").value.trim(),
    phone: document.getElementById("ch-phone").value.trim(),
    skills: document.getElementById("ch-skills").value.trim(),
    location: loc,
    latitude: gps ? gps.lat : null,
    longitude: gps ? gps.lng : null,
    charges: parseFloat(document.getElementById("ch-charges").value) || 150,
    availability: true
  };

  try {
    await apiRequest("/community-helpers/register", {
      method: "POST",
      body: JSON.stringify(payload)
    });
    showToast("Thank you! Registered as a CareBridge Community Helper.", "success");
    document.getElementById("helper-register-form").reset();
    const resultsSection = document.getElementById("helpers-results-section");
    if (resultsSection && resultsSection.style.display !== "none") {
      loadCommunityHelpers();
    }
  } catch (err) {
    showToast(err.message, "error");
  }
}
