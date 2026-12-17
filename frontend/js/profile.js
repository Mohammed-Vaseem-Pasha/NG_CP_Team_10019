/**
 * Profile & Saved Location Page Logic
 */
document.addEventListener("DOMContentLoaded", () => {
  const user = getCurrentUser();
  if (!user) {
    window.location.href = "login.html";
    return;
  }

  if (user.role === "PROVIDER") {
    window.location.href = "provider-dashboard.html";
    return;
  }
  if (user.role === "DRIVER") {
    window.location.href = "driver-dashboard.html";
    return;
  }

  populateProfileForm(user);
  document.getElementById("user-profile-form")?.addEventListener("submit", handleProfileSave);
});

function populateProfileForm(user) {
  if (!user) return;
  const nameEl = document.getElementById("prof-name");
  const phoneEl = document.getElementById("prof-phone");
  const addrEl = document.getElementById("prof-address");
  const latEl = document.getElementById("prof-lat");
  const lngEl = document.getElementById("prof-lng");

  if (nameEl) nameEl.value = user.name || "";
  if (phoneEl) phoneEl.value = user.phone || "";
  if (addrEl) addrEl.value = user.address || "Hanamkonda, Warangal, Telangana";
  if (latEl) latEl.value = user.latitude ?? 18.0072;
  if (lngEl) lngEl.value = user.longitude ?? 79.5584;
}

async function handleProfileSave(e) {
  e.preventDefault();
  const user = getCurrentUser();
  if (!user) return;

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
    if (typeof initNavbar === "function") initNavbar();
    showToast("Profile and location updated!", "success");
  } catch (err) {
    showToast(err.message, "error");
  }
}
