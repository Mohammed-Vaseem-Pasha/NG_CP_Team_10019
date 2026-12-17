/**
 * CareBridge Real Interactive Map Component (Leaflet + OpenStreetMap + Nominatim + OSRM)
 * Features:
 * - Full interactive Drag/Pan, Zoom In/Out, Tap-to-Center
 * - Center Pin Location Picker (Select Pickup Location / Select Destination Location)
 * - Reverse Geocoding (Latitude + Longitude -> Address)
 * - Dynamic state isolation: currentSourceCoordinates, currentDestinationCoordinates, currentRoute
 */
const leafletMapInstances = {};
const leafletMapLayers = {};
let currentSourceCoordinates = null;
let currentDestinationCoordinates = null;
let currentRoute = null;
let activePickerMode = null;
let activeTravelBookedCallback = null;

function getTravelVehicleLucideName(vehicleType) {
  if (vehicleType === "BIKE_TAXI") return "bike";
  if (vehicleType === "AUTO") return "navigation";
  return "car-front";
}

const COMPLETE_PLACE_QUERY_MAP = [
  {
    aliases: ["kazipet railway station", "kazipet junction railway station", "kazipet junction", "kazipet station"],
    queries: [
      "Kazipet Railway Station, Warangal, Telangana, India",
      "Kazipet Junction Railway Station, Hanamkonda, Telangana, India",
      "Kazipet Junction, Hanamkonda, Telangana, India"
    ]
  },
  {
    aliases: ["warangal railway station", "warangal station", "warangal junction"],
    queries: [
      "Warangal Railway Station, Warangal, Telangana, India",
      "Warangal Junction, Warangal, Telangana, India"
    ]
  },
  {
    aliases: ["kakatiya medical college area", "kakatiya medical college", "kmc warangal", "kmc hanamkonda"],
    queries: [
      "Kakatiya Medical College, Hanamkonda, Telangana, India",
      "Kakatiya Medical College, Warangal, Telangana, India"
    ]
  },
  {
    aliases: ["vaagdevi college of engineering area", "vaagdevi college of engineering", "vaagdevi college", "vaagdevi"],
    queries: [
      "Vaagdevi College of Engineering, Warangal, Telangana, India",
      "Vaagdevi College of Engineering, Bollikunta, Warangal, Telangana, India"
    ]
  },
  {
    aliases: ["kakatiya university area", "kakatiya university", "ku warangal"],
    queries: [
      "Kakatiya University, Hanamkonda, Telangana, India",
      "Kakatiya University, Warangal, Telangana, India"
    ]
  },
  {
    aliases: ["subedari"],
    queries: ["Subedari, Hanamkonda, Telangana, India"]
  },
  {
    aliases: ["nakkalagutta"],
    queries: ["Nakkalagutta, Hanamkonda, Telangana, India"]
  },
  {
    aliases: ["balasamudram"],
    queries: ["Balasamudram, Hanamkonda, Telangana, India"]
  },
  {
    aliases: ["kothawada"],
    queries: ["Kothawada, Warangal, Telangana, India"]
  },
  {
    aliases: ["lashkar bazaar", "lashkar bazar"],
    queries: ["Lashkar Bazaar, Hanamkonda, Telangana, India"]
  },
  {
    aliases: ["nit warangal"],
    queries: ["NIT Warangal, Kazipet, Hanamkonda, Telangana, India"]
  },
  {
    aliases: ["hanamkonda", "hanumakonda"],
    queries: [
      "Hanamkonda, Warangal, Telangana, India",
      "Hanamkonda, Telangana, India"
    ]
  },
  {
    aliases: ["kazipet"],
    queries: [
      "Kazipet, Hanamkonda, Telangana, India",
      "Kazipet, Warangal, Telangana, India"
    ]
  },
  {
    aliases: ["warangal"],
    queries: ["Warangal, Telangana, India"]
  }
];

function buildCompletePlaceSearchQueries(query) {
  const clean = (query || "").trim();
  const lower = clean.toLowerCase();

  let matched = null;
  let bestLen = 0;
  for (const entry of COMPLETE_PLACE_QUERY_MAP) {
    for (const alias of entry.aliases) {
      if (lower.includes(alias) && alias.length > bestLen) {
        matched = entry;
        bestLen = alias.length;
      }
    }
  }
  if (matched) {
    return matched.queries;
  }

  const externalCities = [
    "hyderabad", "secunderabad", "shamshabad", "mumbai", "pune",
    "bengaluru", "bangalore", "delhi", "chennai", "kolkata",
    "karimnagar", "khammam", "vijayawada"
  ];
  if (externalCities.some((c) => lower.includes(c))) {
    return lower.includes("india") ? [clean] : [`${clean}, Telangana, India`, `${clean}, India`, clean];
  }
  if (lower.includes("telangana")) {
    return lower.includes("india") ? [clean] : [`${clean}, India`];
  }
  return [`${clean}, Warangal, Telangana, India`, `${clean}, Hanamkonda, Telangana, India`];
}

function isValidGeocodedMatch(requestedQuery, candidate) {
  if (!candidate || !candidate.lat || !candidate.lon) return false;
  const req = (requestedQuery || "").toLowerCase().trim();
  const disp = (candidate.display_name || "").toLowerCase();
  const name = (candidate.name || "").toLowerCase();
  const cls = (candidate.class || "").toLowerCase();
  const type = (candidate.type || "").toLowerCase();
  const combined = `${name} ${disp}`;

  // 1. Kazipet Railway Station / Junction must resolve to Kazipet railway station, never Kazipet Town or Warangal station
  if (req.includes("kazipet") && (req.includes("railway") || req.includes("station") || req.includes("junction"))) {
    if (combined.includes("kazipet town") || combined.includes("warangal railway station")) return false;
    const isStation = combined.includes("railway") || combined.includes("station") || combined.includes("junction")
      || cls === "railway" || type === "station" || type === "halt";
    return combined.includes("kazipet") && isStation;
  }

  // 2. Warangal Railway Station must resolve to Warangal railway station, never Hanamkonda or Kazipet
  if (req.includes("warangal") && (req.includes("railway") || req.includes("station") || req.includes("junction"))) {
    if (combined.includes("kazipet")) return false;
    const isStation = combined.includes("railway") || combined.includes("station") || combined.includes("junction")
      || cls === "railway" || type === "station" || type === "halt";
    return combined.includes("warangal") && isStation;
  }

  // 3. Kakatiya Medical College must resolve to Kakatiya Medical College, never Kakatiya University
  if (req.includes("kakatiya medical") || req === "kmc" || req.includes("kmc ")) {
    if (combined.includes("kakatiya university")) return false;
    return combined.includes("kakatiya") && combined.includes("medical");
  }

  // 4. Vaagdevi College of Engineering must match Vaagdevi
  if (req.includes("vaagdevi")) {
    return combined.includes("vaagdevi");
  }

  // 5. Kakatiya University must not match KMC or railway stations
  if (req.includes("kakatiya university")) {
    if (combined.includes("kakatiya medical")) return false;
    return combined.includes("kakatiya") && combined.includes("university");
  }

  // 6. Pure Hanamkonda request must resolve to Hanamkonda, not a railway station or Warangal Fort
  if ((req.includes("hanamkonda") || req.includes("hanumakonda"))
    && !req.includes("station") && !req.includes("railway") && !req.includes("college") && !req.includes("university")) {
    if (combined.includes("railway station") || combined.includes("warangal fort")) return false;
    return combined.includes("hanamkonda") || combined.includes("hanumakonda");
  }

  // 7. Generic verification: ensure primary tokens from request appear in candidate name/display_name
  const stopWords = new Set(["warangal", "telangana", "india", "area", "near", "road", "the", "of", "in", "at"]);
  const reqTokens = req
    .replace(/[,.-]/g, " ")
    .split(/\s+/)
    .filter((w) => w.length > 2 && !stopWords.has(w));

  if (reqTokens.length > 0) {
    return reqTokens.every((t) => combined.includes(t));
  }
  return disp.includes(req.split(",")[0].trim());
}

function calculateVehicleFare(vehicleType, distanceKm) {
  const dist = Math.max(1, Number(distanceKm) || 1);
  if (vehicleType === "BIKE_TAXI") {
    return Math.round(30 + dist * 10);
  }
  if (vehicleType === "AUTO") {
    return Math.round(50 + dist * 15);
  }
  return Math.round(100 + dist * 20);
}

function clearPreviousMapLayers(containerId) {
  const map = leafletMapInstances[containerId];
  const layers = leafletMapLayers[containerId];
  if (map) {
    if (layers?.pickupMarker) {
      map.removeLayer(layers.pickupMarker);
    }
    if (layers?.destMarker) {
      map.removeLayer(layers.destMarker);
    }
    if (layers?.polyline) {
      map.removeLayer(layers.polyline);
    }
    map.remove();
    delete leafletMapInstances[containerId];
  }
  delete leafletMapLayers[containerId];
}

function resetTravelRouteState(containerId = "travel-map-container", keepEndpoints = false) {
  if (!keepEndpoints) {
    currentSourceCoordinates = null;
    currentDestinationCoordinates = null;
  }
  currentRoute = null;
  activePickerMode = null;
  clearPreviousMapLayers(containerId);

  const container = document.getElementById(containerId);
  if (container && !keepEndpoints) {
    initExploreMap(containerId);
  }
}

function createInteractiveLeafletMap(canvasId, centerLat, centerLng, zoom = 13) {
  return L.map(canvasId, {
    center: [centerLat, centerLng],
    zoom,
    zoomControl: true,
    dragging: true,
    touchZoom: true,
    scrollWheelZoom: true,
    doubleClickZoom: true,
    boxZoom: true,
    keyboard: true
  });
}

function attachOpenStreetMapTiles(map) {
  L.tileLayer("https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png", {
    maxZoom: 19,
    attribution: "&copy; OpenStreetMap contributors"
  }).addTo(map);
}

function initExploreMap(containerId = "travel-map-container") {
  const container = document.getElementById(containerId);
  if (!container || typeof L === "undefined") return;

  clearPreviousMapLayers(containerId);

  const centerLat = currentSourceCoordinates?.lat || 17.9889;
  const centerLng = currentSourceCoordinates?.lng || 79.5641;
  const canvasId = `${containerId}-leaflet`;

  container.innerHTML = `
    <div class="card">
      <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;margin-bottom:12px;">
        <div>
          <h3 style="display:flex;align-items:center;gap:8px;">${typeof lucideIcon === "function" ? lucideIcon("map", 18) : ""} Interactive Travel Map</h3>
          <p class="muted" style="font-size:0.85rem;">Drag, pan, zoom, or click "Select Pickup Location" / "Select Destination Location" to pick points visually.</p>
        </div>
      </div>
      <div class="travel-map-stage">
        <div id="${canvasId}" class="travel-map-canvas"></div>
      </div>
    </div>
  `;

  const map = createInteractiveLeafletMap(canvasId, centerLat, centerLng, 13);
  leafletMapInstances[containerId] = map;
  attachOpenStreetMapTiles(map);

  leafletMapLayers[containerId] = {};
  if (currentSourceCoordinates) {
    const pickupTitle = currentSourceCoordinates.isCurrentLocation
      ? `<strong>Current Location</strong><br>${escapeMapText(currentSourceCoordinates.address || "")}`
      : `<strong>Pickup</strong><br>${escapeMapText(currentSourceCoordinates.address || "")}`;
    leafletMapLayers[containerId].pickupMarker = L.marker([currentSourceCoordinates.lat, currentSourceCoordinates.lng])
      .addTo(map)
      .bindPopup(pickupTitle);
  }
  if (currentDestinationCoordinates) {
    leafletMapLayers[containerId].destMarker = L.marker([currentDestinationCoordinates.lat, currentDestinationCoordinates.lng])
      .addTo(map)
      .bindPopup(`<strong>Destination</strong><br>${escapeMapText(currentDestinationCoordinates.address || "")}`);
  }

  if (typeof refreshLucideIcons === "function") refreshLucideIcons();
  setTimeout(() => map.invalidateSize(), 120);
}

async function openMapLocationPicker(containerId, mode, onConfirmCallback) {
  const container = document.getElementById(containerId);
  if (!container || typeof L === "undefined") {
    showToast("Map library is not loaded.", "error");
    return;
  }

  activePickerMode = mode;
  clearPreviousMapLayers(containerId);

  const existingCoord =
    mode === "pickup"
      ? currentSourceCoordinates || currentDestinationCoordinates
      : currentDestinationCoordinates || currentSourceCoordinates;

  const startLat = existingCoord?.lat || 17.9889;
  const startLng = existingCoord?.lng || 79.5641;
  const isPickup = mode === "pickup";
  const label = isPickup ? "Pickup Location" : "Destination Location";
  const confirmText = isPickup ? "Confirm Pickup Location" : "Confirm Destination Location";
  const canvasId = `${containerId}-leaflet`;

  container.innerHTML = `
    <div class="card" style="border:2px solid var(--accent);">
      <div class="map-picker-banner">
        <div>
          <strong style="color:var(--accent);display:inline-flex;align-items:center;gap:6px;">${typeof lucideIcon === "function" ? lucideIcon("map-pin", 16) : ""} Selecting ${label}</strong>
          <div class="muted" style="font-size:0.84rem;">
            Drag/pan the map or tap anywhere so the fixed center pin points to your ${label.toLowerCase()}.
          </div>
          <div style="margin-top:6px;font-size:0.85rem;">
            <span>Coordinates: <strong id="picker-coords-text">${startLat.toFixed(6)}, ${startLng.toFixed(6)}</strong></span>
            &nbsp;•&nbsp;
            <span>Address: <strong id="picker-address-text">Move map to preview address...</strong></span>
          </div>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;">
          <button id="picker-confirm-btn" type="button" class="btn btn-primary btn-sm">${confirmText}</button>
          <button id="picker-cancel-btn" type="button" class="btn btn-outline btn-sm">Cancel</button>
        </div>
      </div>

      <div class="travel-map-stage">
        <div id="${canvasId}" class="travel-map-canvas"></div>
        <div class="map-center-pin" aria-hidden="true">${typeof lucideIcon === "function" ? lucideIcon("map-pin", 30) : ""}</div>
        <div class="map-center-shadow" aria-hidden="true"></div>
      </div>
    </div>
  `;

  if (typeof refreshLucideIcons === "function") refreshLucideIcons();
  const map = createInteractiveLeafletMap(canvasId, startLat, startLng, 15);
  leafletMapInstances[containerId] = map;
  attachOpenStreetMapTiles(map);

  leafletMapLayers[containerId] = {};
  // Show the other endpoint if already chosen
  if (isPickup && currentDestinationCoordinates) {
    leafletMapLayers[containerId].destMarker = L.marker([currentDestinationCoordinates.lat, currentDestinationCoordinates.lng])
      .addTo(map)
      .bindPopup(`<strong>Destination</strong><br>${escapeMapText(currentDestinationCoordinates.address || "")}`);
  } else if (!isPickup && currentSourceCoordinates) {
    leafletMapLayers[containerId].pickupMarker = L.marker([currentSourceCoordinates.lat, currentSourceCoordinates.lng])
      .addTo(map)
      .bindPopup(`<strong>Pickup</strong><br>${escapeMapText(currentSourceCoordinates.address || "")}`);
  }

  let latestAddress = `${startLat.toFixed(6)}, ${startLng.toFixed(6)}`;
  let reverseTimer = null;

  const updateCenterPreview = async (fetchAddress = false) => {
    const center = map.getCenter();
    const coordsEl = document.getElementById("picker-coords-text");
    const addrEl = document.getElementById("picker-address-text");
    if (coordsEl) {
      coordsEl.textContent = `${center.lat.toFixed(6)}, ${center.lng.toFixed(6)}`;
    }
    if (fetchAddress && addrEl) {
      addrEl.textContent = "Resolving address...";
      latestAddress = await reverseGeocodeCoordinates(center.lat, center.lng);
      if (document.getElementById("picker-address-text")) {
        document.getElementById("picker-address-text").textContent = latestAddress;
      }
    }
  };

  map.on("click", (e) => {
    map.panTo(e.latlng, { animate: true });
  });

  map.on("move", () => {
    updateCenterPreview(false);
  });

  map.on("moveend", () => {
    clearTimeout(reverseTimer);
    reverseTimer = setTimeout(() => updateCenterPreview(true), 250);
  });

  // Initial reverse geocode for starting center
  updateCenterPreview(true);

  document.getElementById("picker-confirm-btn")?.addEventListener("click", async () => {
    const btn = document.getElementById("picker-confirm-btn");
    if (btn) {
      btn.disabled = true;
      btn.textContent = "Resolving Address...";
    }

    const center = map.getCenter();
    const lat = Number(center.lat.toFixed(6));
    const lng = Number(center.lng.toFixed(6));
    const address = await reverseGeocodeCoordinates(lat, lng);

    if (isPickup) {
      currentSourceCoordinates = { lat, lng, address, pickedFromMap: true };
    } else {
      currentDestinationCoordinates = { lat, lng, address, pickedFromMap: true };
    }

    activePickerMode = null;
    if (typeof onConfirmCallback === "function") {
      await onConfirmCallback({ lat, lng, address, mode });
    }
  });

  document.getElementById("picker-cancel-btn")?.addEventListener("click", () => {
    activePickerMode = null;
    if (currentRoute) {
      renderInteractiveRouteMap(containerId, currentRoute);
    } else {
      initExploreMap(containerId);
    }
  });

  container.scrollIntoView({ behavior: "smooth", block: "center" });
  setTimeout(() => map.invalidateSize(), 150);
}

async function reverseGeocodeCoordinates(lat, lng) {
  try {
    const url = `https://nominatim.openstreetmap.org/reverse?format=json&lat=${encodeURIComponent(lat)}&lon=${encodeURIComponent(lng)}&zoom=17&addressdetails=1`;
    const resp = await fetch(url, { cache: "no-store", headers: { Accept: "application/json" } });
    if (!resp.ok) throw new Error("Reverse geocoding error");

    const data = await resp.json();
    if (data && data.address) {
      const a = data.address;
      const parts = [
        a.amenity || a.building || a.neighbourhood || a.suburb || a.road || a.village,
        a.town || a.city_district || a.city,
        a.state_district,
        a.state
      ]
        .filter(Boolean)
        .map((s) => String(s).trim())
        .filter((val, idx, arr) => val && arr.findIndex((x) => x.toLowerCase() === val.toLowerCase()) === idx);

      if (parts.length > 0) {
        return parts.join(", ");
      }
      if (data.display_name) {
        return data.display_name.split(",").slice(0, 4).join(",").trim();
      }
    }
    if (data && data.display_name) {
      return data.display_name.split(",").slice(0, 4).join(",").trim();
    }
  } catch {
    // Fallback to raw coordinate label if network/Nominatim unavailable
  }
  return `${Number(lat).toFixed(6)}, ${Number(lng).toFixed(6)}`;
}

async function getCurrentLocationWithAddress() {
  const coords = await requestFreshGpsPosition();
  const address = await reverseGeocodeCoordinates(coords.lat, coords.lng);
  return {
    lat: coords.lat,
    lng: coords.lng,
    address: address || `${coords.lat}, ${coords.lng}`
  };
}

async function geocodeAddress(query) {
  const clean = (query || "").trim();
  if (!clean) {
    throw new Error("Please enter a location.");
  }

  const candidateQueries = buildCompletePlaceSearchQueries(clean);

  for (const searchText of candidateQueries) {
    try {
      const url = `https://nominatim.openstreetmap.org/search?format=json&limit=8&addressdetails=1&countrycodes=in&q=${encodeURIComponent(searchText)}`;
      const resp = await fetch(url, {
        cache: "no-store",
        headers: { Accept: "application/json" }
      });
      if (!resp.ok) continue;

      const results = await resp.json();
      if (!Array.isArray(results) || results.length === 0) continue;

      for (const item of results) {
        if (isValidGeocodedMatch(clean, item)) {
          return {
            query: clean,
            displayName: item.display_name || searchText,
            lat: parseFloat(item.lat),
            lng: parseFloat(item.lon),
            pickedFromMap: false
          };
        }
      }
    } catch {
      // Try next query variant
    }
  }

  throw new Error(`Could not verify exact location for "${clean}" via geocoding. Try specifying more detail.`);
}

async function searchAddressSuggestions(query) {
  const clean = (query || "").trim();
  if (clean.length < 3) return [];

  try {
    const queries = buildCompletePlaceSearchQueries(clean);
    const searchText = queries[0] || `${clean}, Warangal, Telangana, India`;
    const url = `https://nominatim.openstreetmap.org/search?format=json&limit=6&addressdetails=1&countrycodes=in&q=${encodeURIComponent(searchText)}`;
    const resp = await fetch(url, { cache: "no-store", headers: { Accept: "application/json" } });
    if (!resp.ok) return [];
    const data = await resp.json();
    return (data || [])
      .filter((item) => isValidGeocodedMatch(clean, item))
      .map((item) => ({
        displayName: item.display_name,
        lat: parseFloat(item.lat),
        lng: parseFloat(item.lon)
      }))
      .slice(0, 6);
  } catch {
    return [];
  }
}

function computeHaversineKm(lat1, lng1, lat2, lng2) {
  const R = 6371;
  const dLat = ((lat2 - lat1) * Math.PI) / 180;
  const dLng = ((lng2 - lng1) * Math.PI) / 180;
  const a =
    Math.sin(dLat / 2) * Math.sin(dLat / 2) +
    Math.cos((lat1 * Math.PI) / 180) *
    Math.cos((lat2 * Math.PI) / 180) *
    Math.sin(dLng / 2) *
    Math.sin(dLng / 2);
  return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
}

async function fetchDrivingRouteGeometry(pickupLat, pickupLng, destLat, destLng) {
  try {
    const url = `https://router.project-osrm.org/route/v1/driving/${pickupLng},${pickupLat};${destLng},${destLat}?overview=full&geometries=geojson`;
    const resp = await fetch(url, { cache: "no-store" });
    if (!resp.ok) throw new Error("Routing unavailable");

    const data = await resp.json();
    if (data.code === "Ok" && data.routes && data.routes.length > 0) {
      const r = data.routes[0];
      const latLngs = r.geometry.coordinates.map(([lng, lat]) => [lat, lng]);
      const distanceKm = Math.max(0.5, Math.round((r.distance / 1000) * 10) / 10);
      const estimatedMinutes = Math.max(3, Math.ceil(r.duration / 60));
      return { latLngs, distanceKm, estimatedMinutes };
    }
  } catch {
    // Fallback to geodesic distance if OSRM is unreachable
  }

  const straightKm = computeHaversineKm(pickupLat, pickupLng, destLat, destLng);
  const fallbackKm = Math.max(1.0, Math.round(straightKm * 1.24 * 10) / 10);
  const fallbackMinutes = Math.max(5, Math.ceil((fallbackKm / 30) * 60));
  return {
    latLngs: [
      [pickupLat, pickupLng],
      [destLat, destLng]
    ],
    distanceKm: fallbackKm,
    estimatedMinutes: fallbackMinutes
  };
}

async function renderInteractiveRouteMap(containerId, routeInfo) {
  const container = document.getElementById(containerId);
  if (!container) return null;

  if (typeof L === "undefined") {
    container.innerHTML = `<div class="card"><p class="muted">Leaflet map library failed to load. Check internet connectivity.</p></div>`;
    return null;
  }

  // Always clear old markers, polyline, distance, time, and map instance first
  clearPreviousMapLayers(containerId);
  container.innerHTML = "";

  const pickupLat = Number(routeInfo.pickupLatitude);
  const pickupLng = Number(routeInfo.pickupLongitude);
  const destLat = Number(routeInfo.destinationLatitude);
  const destLng = Number(routeInfo.destinationLongitude);

  const osrm = await fetchDrivingRouteGeometry(pickupLat, pickupLng, destLat, destLng);
  const finalDistanceKm = osrm.distanceKm || Number(routeInfo.distanceKm) || 1;
  const finalMinutes = osrm.estimatedMinutes || Number(routeInfo.estimatedMinutes) || 10;
  const vehicleType = routeInfo.vehicleType || "CAB";
  const finalFare = calculateVehicleFare(vehicleType, finalDistanceKm);

  const renderedRoute = {
    ...routeInfo,
    vehicleType,
    pickupLatitude: pickupLat,
    pickupLongitude: pickupLng,
    destinationLatitude: destLat,
    destinationLongitude: destLng,
    distanceKm: finalDistanceKm,
    estimatedMinutes: finalMinutes,
    distance: `${finalDistanceKm} km`,
    estimatedTime: formatDurationLabel(finalMinutes),
    estimatedFare: finalFare,
    fare: finalFare
  };
  if (containerId === "travel-map-container") {
    currentRoute = renderedRoute;
  }

  const mapCanvasId = `${containerId}-leaflet`;
  const vehicleIconHtml = typeof lucideIcon === "function" ? lucideIcon(getTravelVehicleLucideName(vehicleType), 16) : "";
  const pinIconHtml = typeof lucideIcon === "function" ? lucideIcon("map-pin", 15) : "";
  const arrowIconHtml = typeof lucideIcon === "function" ? lucideIcon("arrow-right", 15) : "&rarr;";
  const pickupDisplayTitle = renderedRoute.isCurrentLocation
    ? `${pinIconHtml} Current Location (${escapeMapText(renderedRoute.pickupLocation)})`
    : `${pinIconHtml} ${escapeMapText(renderedRoute.pickupLocation)}`;
  const pickupPopupLabel = renderedRoute.isCurrentLocation
    ? `<strong>Current Location</strong><br>${escapeMapText(renderedRoute.pickupLocation)}`
    : `<strong>Pickup Location</strong><br>${escapeMapText(renderedRoute.pickupLocation)}`;

  container.innerHTML = `
    <div class="card">
      <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;margin-bottom:14px;">
        <div>
          <h3 style="display:flex;align-items:center;flex-wrap:wrap;gap:8px;">
            <span style="display:inline-flex;align-items:center;gap:5px;">${pickupDisplayTitle}</span>
            <span style="display:inline-flex;align-items:center;gap:4px;color:var(--primary);">${vehicleIconHtml} ${arrowIconHtml}</span>
            <span style="display:inline-flex;align-items:center;gap:5px;">${pinIconHtml} ${escapeMapText(renderedRoute.destinationLocation)}</span>
          </h3>
          <p class="muted" style="font-size:0.85rem;">Interactive OpenStreetMap Route — Drag, pan, and zoom freely</p>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;">
          <span class="badge badge-info">Distance: ${renderedRoute.distance}</span>
          <span class="badge badge-success">Estimated Time: ${renderedRoute.estimatedTime}</span>
          <span class="badge badge-warning">Estimated Fare: ₹${renderedRoute.fare}</span>
        </div>
      </div>
      <div class="travel-map-stage">
        <div id="${mapCanvasId}" class="travel-map-canvas"></div>
      </div>
    </div>
  `;
  if (typeof refreshLucideIcons === "function") refreshLucideIcons();

  const map = createInteractiveLeafletMap(mapCanvasId, pickupLat, pickupLng, 12);
  leafletMapInstances[containerId] = map;
  attachOpenStreetMapTiles(map);

  const pickupMarker = L.marker([pickupLat, pickupLng])
    .addTo(map)
    .bindPopup(pickupPopupLabel)
    .openPopup();

  const destMarker = L.marker([destLat, destLng])
    .addTo(map)
    .bindPopup(`<strong>Destination Location</strong><br>${escapeMapText(renderedRoute.destinationLocation)}`);

  const polyline = L.polyline(osrm.latLngs, {
    color: "#0b6e6e",
    weight: 5,
    opacity: 0.88
  }).addTo(map);

  leafletMapLayers[containerId] = { pickupMarker, destMarker, polyline };

  const bounds = polyline.getBounds();
  if (bounds.isValid()) {
    map.fitBounds(bounds, { padding: [45, 45] });
  } else {
    map.setView(pickupMarker.getLatLng(), 13);
  }

  setTimeout(() => map.invalidateSize(), 150);
  return renderedRoute;
}

function formatDurationLabel(totalMinutes) {
  if (totalMinutes >= 60) {
    const hrs = Math.floor(totalMinutes / 60);
    const mins = totalMinutes % 60;
    return `${hrs} hr ${mins} mins`;
  }
  return `${totalMinutes} minutes`;
}

async function bookTravelDriver(driverId, vehicleType, routeSnapshot) {
  const user = getCurrentUser();
  if (!user) {
    showToast("Please login first to book a ride.", "error");
    setTimeout(() => (window.location.href = "login.html"), 900);
    return;
  }

  const route = routeSnapshot || currentRoute;
  if (!route) {
    showToast("Please search or pick pickup and destination locations first.", "error");
    return;
  }

  const passengerName = (
    document.getElementById("tr-passenger")?.value ||
    route.passengerName ||
    user.name ||
    "Self"
  ).trim();

  try {
    const booking = await apiRequest("/travel/bookings", {
      method: "POST",
      body: JSON.stringify({
        userId: user.id,
        passengerName,
        driverId,
        vehicleType: vehicleType || route.vehicleType,
        pickupLocation: route.pickupLocation,
        destinationLocation: route.destinationLocation,
        pickupLatitude: route.pickupLatitude,
        pickupLongitude: route.pickupLongitude,
        destinationLatitude: route.destinationLatitude,
        destinationLongitude: route.destinationLongitude,
        distanceKm: route.distanceKm,
        estimatedMinutes: route.estimatedMinutes,
        language: "English"
      })
    });
    showToast(
      `Travel Booking ${booking.bookingCode || formatCategoryBookingCode("TR", booking.bookingNumber || booking.id)} for ${booking.passengerName || passengerName} requested (${booking.vehicleType.replace("_", " ")}) • Fare: ₹${Math.round(booking.fare || booking.estimatedFare)}.`,
      "success"
    );
    if (typeof loadUserTravelBookings === "function") {
      loadUserTravelBookings();
    }
    if (typeof activeTravelBookedCallback === "function") {
      activeTravelBookedCallback(booking);
    }
    if (document.getElementById("travel-map-container")) {
      currentSourceCoordinates = null;
      currentDestinationCoordinates = null;
    }
    return booking;
  } catch (err) {
    showToast(err.message, "error");
    throw err;
  }
}

function renderTravelDriverCard(driver, routePayload, options = {}) {
  if (options && typeof options.onBookedCallback === "function") {
    activeTravelBookedCallback = options.onBookedCallback;
  } else if (options && options.onBookedCallback === null) {
    activeTravelBookedCallback = null;
  }

  const iconHtml = typeof lucideIcon === "function"
    ? lucideIcon(getTravelVehicleLucideName(driver.vehicleType), 18)
    : "";
  const starHtml = typeof lucideIcon === "function" ? lucideIcon("star", 13) : "";
  const phoneHtml = typeof lucideIcon === "function" ? lucideIcon("phone", 14) : "";
  const fareForDriver = calculateVehicleFare(driver.vehicleType, routePayload.distanceKm);
  const buttonText = options?.buttonLabel || "Book Ride";
  const encodedPayload = encodeURIComponent(JSON.stringify({
    vehicleType: driver.vehicleType,
    pickupLocation: routePayload.pickupLocation,
    destinationLocation: routePayload.destinationLocation,
    pickupLatitude: routePayload.pickupLatitude,
    pickupLongitude: routePayload.pickupLongitude,
    destinationLatitude: routePayload.destinationLatitude,
    destinationLongitude: routePayload.destinationLongitude,
    distanceKm: routePayload.distanceKm,
    estimatedMinutes: routePayload.estimatedMinutes
  }));

  return `
    <div class="card provider-card card-hover">
      <div>
        <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:8px;margin-bottom:8px;">
          <h3 style="display:inline-flex;align-items:center;gap:8px;">${iconHtml} ${escapeMapText(driver.name)}</h3>
          <span class="badge badge-success"><span class="status-dot is-online"></span> ONLINE</span>
        </div>
        <p class="muted" style="margin-bottom:8px;">
          ${driver.vehicleType.replace("_", " ")} • <strong>${escapeMapText(driver.vehicleNumber)}</strong>
        </p>
        <div class="provider-meta">
          <span>Rating: <strong style="display:inline-flex;align-items:center;gap:3px;">${starHtml} ${driver.rating}</strong></span>
          <span>Fare: <strong>₹${fareForDriver}</strong></span>
        </div>
        <p class="muted" style="margin-top:8px;">${escapeMapText(driver.address)}</p>
      </div>
      <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;margin-top:8px;">
        <a href="tel:${driver.phone}" class="btn btn-outline btn-sm">${phoneHtml} ${driver.phone}</a>
        <button class="btn btn-primary btn-sm"
          onclick="bookTravelDriver(${driver.id}, '${driver.vehicleType}', JSON.parse(decodeURIComponent('${encodedPayload}')))">
          ${buttonText}
        </button>
      </div>
    </div>
  `;
}

function escapeMapText(str) {
  return String(str || "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;");
}
