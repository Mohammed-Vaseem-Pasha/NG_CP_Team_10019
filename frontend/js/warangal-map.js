/**
 * Pure SVG Warangal City Route Map Renderer (No external dependencies).
 * Displays only Warangal, Telangana, India localities, pickup/destination markers,
 * route line, distance, and estimated time.
 */
const WARANGAL_MAP_NODES = [
  { name: "Kazipet", lat: 17.9784, lng: 79.5150 },
  { name: "NIT Warangal", lat: 17.9836, lng: 79.5308 },
  { name: "Subedari", lat: 18.0010, lng: 79.5535 },
  { name: "Hanamkonda", lat: 18.0072, lng: 79.5584 },
  { name: "Nakkalagutta", lat: 18.0045, lng: 79.5598 },
  { name: "Balasamudram", lat: 18.0022, lng: 79.5661 },
  { name: "Lashkar Bazaar", lat: 18.0091, lng: 79.5620 },
  { name: "Kakatiya Univ", lat: 18.0345, lng: 79.5546 },
  { name: "Kothawada", lat: 17.9652, lng: 79.5892 },
  { name: "Warangal Chowk", lat: 17.9698, lng: 79.5935 },
  { name: "Warangal Railway Station", lat: 17.9714, lng: 79.6012 },
  { name: "Warangal Fort", lat: 17.9565, lng: 79.6137 }
];

function projectWarangalPoint(lat, lng, width = 640, height = 280) {
  const minLat = 17.945;
  const maxLat = 18.042;
  const minLng = 79.495;
  const maxLng = 79.625;

  const padX = 48;
  const padY = 34;
  const x = padX + ((lng - minLng) / (maxLng - minLng)) * (width - padX * 2);
  const y = height - padY - ((lat - minLat) / (maxLat - minLat)) * (height - padY * 2);

  return {
    x: Math.max(24, Math.min(width - 24, x)),
    y: Math.max(24, Math.min(height - 24, y))
  };
}

function renderWarangalRouteMap(containerId, route) {
  const container = document.getElementById(containerId);
  if (!container) return;

  if (!route || !route.valid) {
    container.innerHTML = "";
    return;
  }

  const width = 640;
  const height = 280;
  const pPt = projectWarangalPoint(route.pickupLatitude, route.pickupLongitude, width, height);
  const dPt = projectWarangalPoint(route.destinationLatitude, route.destinationLongitude, width, height);

  const midX = (pPt.x + dPt.x) / 2;
  const midY = (pPt.y + dPt.y) / 2 - 22;

  const landmarkDots = WARANGAL_MAP_NODES.map((n) => {
    const pt = projectWarangalPoint(n.lat, n.lng, width, height);
    return `
      <circle cx="${pt.x}" cy="${pt.y}" r="3.5" fill="#94a3b8" />
      <text x="${pt.x + 6}" y="${pt.y + 3}" font-size="9.5" fill="#475569">${n.name}</text>
    `;
  }).join("");

  const vehicleIcon = route.vehicleType === "AUTO" ? "🛺" : route.vehicleType === "BIKE_TAXI" ? "🏍️" : "🚕";

  container.innerHTML = `
    <div class="card" style="background:#f8fafc;border:1px solid var(--border);">
      <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;margin-bottom:12px;">
        <div>
          <h3>📍 ${route.pickupArea} &nbsp;${vehicleIcon} Route&nbsp; 📍 ${route.destinationArea}</h3>
          <p class="muted" style="font-size:0.85rem;">Warangal City Map • Telangana, India</p>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;">
          <span class="badge badge-info">Distance: ${route.distanceKm} km</span>
          <span class="badge badge-success">Est. Time: ${route.estimatedMinutes} mins</span>
          <span class="badge badge-warning">Est. Fare: Rs. ${Math.round(route.estimatedFare)}</span>
        </div>
      </div>

      <svg viewBox="0 0 ${width} ${height}" style="width:100%;height:auto;border-radius:10px;background:#eef4fb;border:1px solid #cbd5e1;">
        <defs>
          <pattern id="wg-grid" width="32" height="32" patternUnits="userSpaceOnUse">
            <path d="M 32 0 L 0 0 0 32" fill="none" stroke="#d3efec" stroke-width="1"/>
          </pattern>
        </defs>
        <rect width="${width}" height="${height}" fill="url(#wg-grid)" />
        <text x="14" y="20" font-size="11" font-weight="700" fill="#0f766e">WARANGAL, TELANGANA</text>

        ${landmarkDots}

        <!-- Curved Route Line -->
        <path d="M ${pPt.x} ${pPt.y} Q ${midX} ${midY} ${dPt.x} ${dPt.y}"
              fill="none" stroke="#0b6e6e" stroke-width="4" stroke-dasharray="8 6" />

        <!-- Pickup Marker -->
        <circle cx="${pPt.x}" cy="${pPt.y}" r="8" fill="#15803d" stroke="#ffffff" stroke-width="2.5" />
        <rect x="${Math.min(width - 150, pPt.x + 10)}" y="${pPt.y - 24}" rx="6" width="140" height="22" fill="#15803d" />
        <text x="${Math.min(width - 144, pPt.x + 16)}" y="${pPt.y - 9}" font-size="10.5" font-weight="700" fill="#ffffff">
          Pickup: ${route.pickupArea}
        </text>

        <!-- Destination Marker -->
        <circle cx="${dPt.x}" cy="${dPt.y}" r="8" fill="#dc2626" stroke="#ffffff" stroke-width="2.5" />
        <rect x="${Math.min(width - 165, dPt.x + 10)}" y="${dPt.y + 6}" rx="6" width="155" height="22" fill="#dc2626" />
        <text x="${Math.min(width - 159, dPt.x + 16)}" y="${dPt.y + 21}" font-size="10.5" font-weight="700" fill="#ffffff">
          Drop: ${route.destinationArea}
        </text>
      </svg>
    </div>
  `;
}

async function bookWarangalDriver(driverId, vehicleType, pickupLocation, destinationLocation) {
  const user = getCurrentUser();
  if (!user) {
    showToast("Please login first to book a ride in Warangal.", "error");
    setTimeout(() => (window.location.href = "login.html"), 900);
    return;
  }

  try {
    const booking = await apiRequest("/travel/bookings", {
      method: "POST",
      body: JSON.stringify({
        userId: user.id,
        driverId,
        vehicleType,
        pickupLocation,
        destinationLocation,
        language: "English"
      })
    });
    showToast(
      `Ride #${booking.id} booked with ${booking.driverName} (${booking.vehicleNumber})!`,
      "success"
    );
    if (typeof loadUserTravelBookings === "function") {
      loadUserTravelBookings();
    }
    return booking;
  } catch (err) {
    showToast(err.message, "error");
    throw err;
  }
}

function renderWarangalDriverCard(driver, pickupArea, destinationArea) {
  const safePickup = String(pickupArea).replace(/'/g, "\\'");
  const safeDest = String(destinationArea).replace(/'/g, "\\'");
  const icon = driver.vehicleType === "AUTO" ? "🛺" : driver.vehicleType === "BIKE_TAXI" ? "🏍️" : "🚕";

  return `
    <div class="card provider-card card-hover">
      <div>
        <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:8px;margin-bottom:8px;">
          <h3>${icon} ${driver.name}</h3>
          <span class="badge badge-success">ONLINE 🟢</span>
        </div>
        <p class="muted" style="margin-bottom:8px;">
          ${driver.vehicleType.replace("_", " ")} • <strong>${driver.vehicleNumber}</strong>
        </p>
        <div class="provider-meta">
          <span>Rating: <strong>★ ${driver.rating}</strong></span>
          <span>Area: <strong>${driver.area}</strong></span>
        </div>
        <p class="muted" style="margin-top:8px;">${driver.address}</p>
      </div>
      <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;margin-top:8px;">
        <a href="tel:${driver.phone}" class="btn btn-outline btn-sm">☎ ${driver.phone}</a>
        <button class="btn btn-primary btn-sm"
          onclick="bookWarangalDriver(${driver.id}, '${driver.vehicleType}', '${safePickup}', '${safeDest}')">
          Book Ride
        </button>
      </div>
    </div>
  `;
}
