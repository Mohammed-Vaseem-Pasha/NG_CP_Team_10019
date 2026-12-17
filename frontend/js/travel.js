/**
 * Dynamic Travel Booking (Typing + Interactive Map Picker), Route State Reset,
 * Pre-Booking Fare Summary & My Rides History
 */
document.addEventListener("DOMContentLoaded", () => {
  if (typeof requireAuth === "function" && !requireAuth()) {
    return;
  }
  const form = document.getElementById("travel-route-form");
  const passengerEl = document.getElementById("tr-passenger");
  const pickupEl = document.getElementById("tr-pickup");
  const destEl = document.getElementById("tr-destination");
  const vehicleEl = document.getElementById("tr-vehicle");

  // Initialize interactive draggable/zoomable OpenStreetMap right away
  initExploreMap("travel-map-container");

  // Keep driver dashboard separate from travel booking page
  const user = getCurrentUser();
  if (user && user.role === "DRIVER") {
    window.location.href = "driver-dashboard.html";
    return;
  }
  if (passengerEl && user?.name && !passengerEl.value) {
    passengerEl.value = user.name;
  }
  passengerEl?.addEventListener("input", () => {
    if (currentRoute) {
      renderPreBookingFareSummary(currentRoute);
    }
  });

  form?.addEventListener("submit", (e) => {
    e.preventDefault();
    calculateAndShowRoute();
  });

  // Reset only the edited endpoint so map-selected other endpoint stays valid
  ["input", "change"].forEach((evt) => {
    pickupEl?.addEventListener(evt, () => {
      currentSourceCoordinates = null;
      currentRoute = null;
      clearFareSummary();
    });
    destEl?.addEventListener(evt, () => {
      currentDestinationCoordinates = null;
      currentRoute = null;
      clearFareSummary();
    });
  });

  vehicleEl?.addEventListener("change", () => {
    if (currentRoute) {
      calculateAndShowRoute();
    } else {
      clearFareSummary();
    }
  });

  attachLiveNominatimAutocomplete("tr-pickup", "pickup-suggestions");
  attachLiveNominatimAutocomplete("tr-destination", "dest-suggestions");

  if (typeof startOngoingSectionSync === "function") {
    startOngoingSectionSync(loadUserTravelBookings);
  } else {
    loadUserTravelBookings();
  }
});

function startMapPicker(mode) {
  openMapLocationPicker("travel-map-container", mode, async ({ lat, lng, address }) => {
    if (mode === "pickup") {
      document.getElementById("tr-pickup").value = address;
      currentSourceCoordinates = { lat, lng, address, pickedFromMap: true, isCurrentLocation: false };
      showToast(`Pickup set: ${address}`, "success");
    } else {
      document.getElementById("tr-destination").value = address;
      currentDestinationCoordinates = { lat, lng, address, pickedFromMap: true };
      showToast(`Destination set: ${address}`, "success");
    }

    const pickupText = document.getElementById("tr-pickup").value.trim();
    const destText = document.getElementById("tr-destination").value.trim();

    // Automatically calculate route once both pickup & destination are available
    if ((currentSourceCoordinates || pickupText) && (currentDestinationCoordinates || destText)) {
      await calculateAndShowRoute();
    } else {
      initExploreMap("travel-map-container");
    }
  });
}

async function useCurrentLocationForPickup() {
  const btn = document.getElementById("tr-use-current-loc-btn");
  const pickupEl = document.getElementById("tr-pickup");
  const warningBox = document.getElementById("travel-warning-box");
  if (warningBox) {
    warningBox.style.display = "none";
    warningBox.innerHTML = "";
  }

  if (btn) {
    btn.disabled = true;
    btn.innerHTML = `${typeof lucideIcon === "function" ? lucideIcon("locate-fixed", 15) : ""} Detecting Current Location...`;
    if (typeof refreshLucideIcons === "function") refreshLucideIcons();
  }

  try {
    const gps = await getCurrentLocationWithAddress();
    if (pickupEl) pickupEl.value = gps.address;
    currentSourceCoordinates = {
      lat: gps.lat,
      lng: gps.lng,
      address: gps.address,
      pickedFromMap: true,
      isCurrentLocation: true
    };
    currentRoute = null;
    showToast(`Current location detected: ${gps.address}`, "success");

    const destText = document.getElementById("tr-destination")?.value.trim();
    if (destText || currentDestinationCoordinates) {
      await calculateAndShowRoute();
    } else {
      initExploreMap("travel-map-container");
    }
  } catch (err) {
    const msg = err.message || "Unable to access your current location. Please enter your pickup location manually.";
    showToast(msg, "error");
    if (warningBox) {
      warningBox.style.display = "block";
      warningBox.innerHTML = `
        <div class="card" style="background:var(--warning-light);border-color:#f59e0b;color:#92400e;">
          <strong>Location Permission Needed:</strong> ${escapeMapText(msg)}
        </div>
      `;
    }
    pickupEl?.focus();
  } finally {
    if (btn) {
      btn.disabled = false;
      btn.innerHTML = `${typeof lucideIcon === "function" ? lucideIcon("locate-fixed", 15) : ""} Use My Current Location`;
      if (typeof refreshLucideIcons === "function") refreshLucideIcons();
    }
  }
}

function attachLiveNominatimAutocomplete(inputId, datalistId) {
  const input = document.getElementById(inputId);
  const datalist = document.getElementById(datalistId);
  if (!input || !datalist) return;

  let debounceTimer = null;
  input.addEventListener("input", () => {
    clearTimeout(debounceTimer);
    const q = input.value.trim();
    if (q.length < 3) return;

    debounceTimer = setTimeout(async () => {
      const suggestions = await searchAddressSuggestions(q);
      datalist.innerHTML = suggestions
        .map((s) => `<option value="${escapeMapText(s.displayName)}"></option>`)
        .join("");
    }, 350);
  });
}

function quickSelectVehicle(vehicleType) {
  const select = document.getElementById("tr-vehicle");
  if (select) select.value = vehicleType;
  const p = document.getElementById("tr-pickup").value.trim();
  const d = document.getElementById("tr-destination").value.trim();
  if ((currentSourceCoordinates || p) && (currentDestinationCoordinates || d)) {
    calculateAndShowRoute();
  }
}

function clearFareSummary() {
  const box = document.getElementById("travel-fare-summary");
  if (box) {
    box.style.display = "none";
    box.innerHTML = "";
  }
  const warning = document.getElementById("travel-warning-box");
  if (warning) {
    warning.style.display = "none";
    warning.innerHTML = "";
  }
  const driversSec = document.getElementById("travel-drivers-section");
  if (driversSec) {
    driversSec.style.display = "none";
  }
}

function showActiveRideWarning(msg) {
  const warning = document.getElementById("travel-warning-box");
  if (!warning) return;
  warning.style.display = "block";
  warning.innerHTML = `
    <div class="card" style="background:var(--warning-light);border-color:#f59e0b;color:#92400e;">
      <strong>Active Ride Notice:</strong> ${escapeMapText(msg)}
    </div>
  `;
}

async function calculateAndShowRoute() {
  const vehicleType = document.getElementById("tr-vehicle").value;
  const pickupInput = document.getElementById("tr-pickup").value.trim();
  const destInput = document.getElementById("tr-destination").value.trim();
  const searchBtn = document.getElementById("tr-search-btn");
  const driversGrid = document.getElementById("travel-drivers-grid");

  if (!pickupInput && !currentSourceCoordinates) {
    showToast("Please enter or select a pickup location.", "error");
    return;
  }
  if (!destInput && !currentDestinationCoordinates) {
    showToast("Please enter or select a destination location.", "error");
    return;
  }

  // Clear previous markers, polyline, route, and fare summary before resolving new coordinates
  currentRoute = null;
  clearPreviousMapLayers("travel-map-container");
  clearFareSummary();

  if (searchBtn) {
    searchBtn.disabled = true;
    searchBtn.textContent = "Calculating Route & Fare...";
  }

  try {
    const usePickedPickup =
      currentSourceCoordinates?.pickedFromMap === true &&
      (!pickupInput || currentSourceCoordinates.address === pickupInput);
    const usePickedDest =
      currentDestinationCoordinates?.pickedFromMap === true &&
      (!destInput || currentDestinationCoordinates.address === destInput);

    // Always clear non-map-picked coordinates and geocode source and destination independently
    const pickupGeo = usePickedPickup
      ? {
        lat: currentSourceCoordinates.lat,
        lng: currentSourceCoordinates.lng,
        displayName: pickupInput || currentSourceCoordinates.address
      }
      : await geocodeAddress(pickupInput);

    const destGeo = usePickedDest
      ? {
        lat: currentDestinationCoordinates.lat,
        lng: currentDestinationCoordinates.lng,
        displayName: destInput || currentDestinationCoordinates.address
      }
      : await geocodeAddress(destInput);

    const isCurrentPickup = Boolean(usePickedPickup && currentSourceCoordinates?.isCurrentLocation);

    // Keep state only for map-picked endpoints so subsequent text searches never reuse old coordinates
    currentSourceCoordinates = usePickedPickup
      ? {
        lat: pickupGeo.lat,
        lng: pickupGeo.lng,
        address: pickupInput || pickupGeo.displayName,
        pickedFromMap: true,
        isCurrentLocation: isCurrentPickup
      }
      : null;
    currentDestinationCoordinates = usePickedDest
      ? { lat: destGeo.lat, lng: destGeo.lng, address: destInput || destGeo.displayName, pickedFromMap: true }
      : null;

    const finalPickupLabel = pickupInput || pickupGeo.displayName;
    const finalDestLabel = destInput || destGeo.displayName;

    const initialRoute = {
      vehicleType,
      isCurrentLocation: isCurrentPickup,
      pickupLocation: finalPickupLabel,
      destinationLocation: finalDestLabel,
      pickupLatitude: pickupGeo.lat,
      pickupLongitude: pickupGeo.lng,
      destinationLatitude: destGeo.lat,
      destinationLongitude: destGeo.lng
    };

    // Draw fresh markers, polyline, distance, and estimated time
    const resolvedRoute = await renderInteractiveRouteMap("travel-map-container", initialRoute);
    if (!resolvedRoute) return;

    const params = new URLSearchParams({
      pickupLocation: finalPickupLabel,
      destinationLocation: finalDestLabel,
      pickupLatitude: String(pickupGeo.lat),
      pickupLongitude: String(pickupGeo.lng),
      destinationLatitude: String(destGeo.lat),
      destinationLongitude: String(destGeo.lng),
      distanceKm: String(resolvedRoute.distanceKm),
      estimatedMinutes: String(resolvedRoute.estimatedMinutes),
      vehicleType,
      language: "English"
    });

    const backendPreview = await apiRequest(`/travel/route-preview?${params.toString()}`);

    currentRoute = {
      ...resolvedRoute,
      estimatedFare: backendPreview.estimatedFare || resolvedRoute.fare,
      fare: backendPreview.estimatedFare || resolvedRoute.fare,
      nearbyDrivers: backendPreview.nearbyDrivers || []
    };

    renderPreBookingFareSummary(currentRoute);

    const driversSec = document.getElementById("travel-drivers-section");
    if (driversSec) {
      driversSec.style.display = "block";
    }

    if (currentRoute.nearbyDrivers.length > 0) {
      driversGrid.innerHTML = currentRoute.nearbyDrivers
        .map((d) => renderTravelDriverCard(d, currentRoute, { onBookedCallback: null }))
        .join("");
      if (typeof refreshLucideIcons === "function") refreshLucideIcons();
    } else {
      driversGrid.innerHTML = `<p class="muted">No ${vehicleType} drivers online right now. Use "Confirm Booking" above to book directly.</p>`;
    }
  } catch (err) {
    showToast(err.message, "error");
  } finally {
    if (searchBtn) {
      searchBtn.disabled = false;
      searchBtn.textContent = "Search Location & Show Route";
    }
  }
}

function renderPreBookingFareSummary(route) {
  const summaryBox = document.getElementById("travel-fare-summary");
  if (!summaryBox) return;

  const vehicleName =
    route.vehicleType === "BIKE_TAXI"
      ? "Bike Taxi (₹30 base + ₹10/km)"
      : route.vehicleType === "AUTO"
        ? "Auto (₹50 base + ₹15/km)"
        : "Cab (₹100 base + ₹20/km)";

  const passengerName = (document.getElementById("tr-passenger")?.value || getCurrentUser()?.name || "Self").trim();
  summaryBox.style.display = "block";
  summaryBox.innerHTML = `
    <div class="card" style="border-left:5px solid var(--primary);background:#f0fdf4;">
      <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:14px;">
        <div>
          <h2 style="margin-bottom:8px;">Fare Estimate &amp; Booking Summary</h2>
          <div style="display:flex;flex-wrap:wrap;gap:18px;font-size:0.95rem;">
            <div><span class="muted">Passenger:</span> <strong>${escapeMapText(passengerName)}</strong></div>
            <div><span class="muted">Vehicle:</span> <strong>${vehicleName}</strong></div>
            <div><span class="muted">Distance:</span> <strong>${route.distance}</strong></div>
            <div><span class="muted">Estimated Time:</span> <strong>${route.estimatedTime}</strong></div>
            <div><span class="muted">Estimated Fare:</span> <strong style="color:var(--primary-dark);font-size:1.15rem;">₹${route.fare}</strong></div>
          </div>
          <p class="muted" style="margin-top:6px;font-size:0.86rem;display:flex;align-items:center;flex-wrap:wrap;gap:6px;">
            ${typeof lucideIcon === "function" ? lucideIcon("map-pin", 14) : ""} ${escapeMapText(route.pickupLocation)}
            ${typeof lucideIcon === "function" ? lucideIcon("arrow-right", 14) : "&rarr;"}
            ${typeof lucideIcon === "function" ? lucideIcon("map-pin", 14) : ""} ${escapeMapText(route.destinationLocation)}
          </p>
        </div>
        <button type="button" class="btn btn-primary" onclick="confirmCurrentRideBooking()">
          Confirm Booking
        </button>
      </div>
    </div>
  `;
  if (typeof refreshLucideIcons === "function") refreshLucideIcons();
}

async function confirmCurrentRideBooking() {
  if (!currentRoute) {
    showToast("Please search or select source and destination first.", "error");
    return;
  }
  const vehicleType = document.getElementById("tr-vehicle").value;
  const passengerName = (document.getElementById("tr-passenger")?.value || getCurrentUser()?.name || "").trim();
  await bookTravelDriver(null, vehicleType, { ...currentRoute, passengerName });
}

async function loadUserTravelBookings() {
  const user = getCurrentUser();
  const container = document.getElementById("my-rides-cards");
  if (!container) return;

  if (!user) {
    container.innerHTML = `<p class="muted">Login to view your ongoing rides.</p>`;
    return;
  }

  try {
    const list = await apiRequest(`/travel/bookings/user/${user.id}`);
    const activeStatuses = new Set(["REQUESTED", "DRIVER_ASSIGNED", "DRIVER_ARRIVED", "ONGOING", "ON_THE_WAY", "BOOKED", "CONFIRMED"]);
    const ongoingRides = list.filter((b) => activeStatuses.has(b.status));

    if (!ongoingRides.length) {
      container.innerHTML = `<p class="muted">No ongoing rides right now. Completed rides appear in Dashboard history.</p>`;
      return;
    }

    container.innerHTML = `
      <div class="booking-cards-grid">
        ${ongoingRides.map((b) => renderRideHistoryCard(b)).join("")}
      </div>
    `;
    if (typeof refreshLucideIcons === "function") refreshLucideIcons();
  } catch (err) {
    container.innerHTML = `<p class="muted">Error loading ongoing rides: ${err.message}</p>`;
  }
}

function renderRideHistoryCard(b) {
  const isActive = ["REQUESTED", "DRIVER_ASSIGNED", "DRIVER_ARRIVED", "ONGOING", "ON_THE_WAY", "BOOKED", "CONFIRMED"].includes(b.status);
  const fareValue = Math.round(b.fare || b.estimatedFare || 0);
  const distText = b.distance || `${b.distanceKm} km`;
  const timeText = b.estimatedTime || `${b.estimatedMinutes} mins`;
  const hasDriver = Boolean(b.driverId);
  const safeDriver = String(b.driverName || "Driver").replace(/'/g, "\\'");
  const safePhone = String(b.driverPhone || "").replace(/'/g, "\\'");

  return `
    <div class="card booking-card">
      <div>
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;gap:8px;">
          <strong>Travel Booking ${b.bookingCode || formatCategoryBookingCode("TR", b.bookingNumber || b.id)} • ${b.vehicleType.replace("_", " ")}</strong>
          ${formatStatusBadge(b.status)}
        </div>
        ${b.statusMessage ? `<p class="muted" style="font-size:0.83rem;margin-bottom:8px;">${escapeMapText(b.statusMessage)}</p>` : ""}
        <div class="booking-detail-row"><span>Passenger:</span><strong>${escapeMapText(b.passengerName || b.customerName || "Self")}</strong></div>
        <div class="booking-detail-row"><span>Vehicle:</span><strong>${b.vehicleType.replace("_", " ")} (${b.vehicleNumber})</strong></div>
        <div class="booking-detail-row"><span>Driver:</span><strong>${escapeMapText(b.driverName)}</strong></div>
        <div class="booking-detail-row"><span>Pickup:</span><strong>${escapeMapText(b.pickupLocation)}</strong></div>
        <div class="booking-detail-row"><span>Destination:</span><strong>${escapeMapText(b.destinationLocation)}</strong></div>
        <div class="booking-detail-row"><span>Distance / Time:</span><span>${distText} • ${timeText}</span></div>
        <div class="booking-detail-row"><span>Fare:</span><strong style="color:var(--primary-dark);">₹${fareValue}</strong></div>
      </div>

      <div style="display:flex;gap:8px;flex-wrap:wrap;justify-content:flex-end;margin-top:8px;">
        ${hasDriver && isActive ? `<button class="btn btn-primary btn-sm" onclick="openRideChatModal(${b.id}, '${safeDriver}')">${typeof lucideIcon === "function" ? lucideIcon("message-square", 14) : ""} Chat Driver</button>` : ""}
        ${hasDriver && isActive ? `<button class="btn btn-outline btn-sm" onclick="callContact('${safeDriver}', '${safePhone}')">${typeof lucideIcon === "function" ? lucideIcon("phone", 14) : ""} Call Driver</button>` : ""}
        ${isActive
      ? `<button class="btn btn-danger btn-sm" onclick="updateRideStatus(${b.id}, 'CANCELLED')">Cancel Ride</button>`
      : ""
    }
      </div>
    </div>
  `;
}

async function updateRideStatus(bookingId, status) {
  try {
    const updated = await apiRequest(`/travel/bookings/${bookingId}/status?status=${status}`, {
      method: "PATCH"
    });
    const code = updated?.bookingCode || formatCategoryBookingCode("TR", updated?.bookingNumber || bookingId);
    showToast(`Travel Booking ${code} marked as ${status}.`, "success");
    const warning = document.getElementById("travel-warning-box");
    if (warning) warning.style.display = "none";
    loadUserTravelBookings();
  } catch (err) {
    showToast(err.message, "error");
  }
}
