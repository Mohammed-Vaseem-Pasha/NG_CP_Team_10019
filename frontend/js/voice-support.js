/**
 * CareBridge AI Voice Support Page Logic
 * Flow for Travel:
 * 1. Voice Request -> 2. Source & Destination Detected ->
 * 3. Choose Vehicle (Bike / Auto / Cab) -> 4. Fare Estimate -> 5. Nearby Drivers -> 6. Book Ride
 */
const VOICE_WARANGAL_DICTIONARY = [
  "Warangal",
  "Hanamkonda",
  "Kazipet",
  "Bollikunta",
  "Subedari",
  "Nakkalagutta",
  "Kothawada",
  "Lashkar Bazaar",
  "Balasamudram",
  "Kakatiya Medical College",
  "Vaagdevi College of Engineering",
  "Kakatiya University",
  "Warangal Railway Station",
  "Kazipet Railway Station",
  "Mulugu Road",
  "Hunter Road",
  "Madikonda",
  "Enumamula",
  "Dharmasagar",
  "Fort Warangal"
];

const VOICE_FUZZY_ALIASES = [
  { canonical: "Bollikunta", aliases: ["bollikunta", "bollywood", "boliwood", "bolly wood", "bollikunda", "bollikonta", "bolikunta"] },
  { canonical: "Vaagdevi College of Engineering", aliases: ["vaagdevi college of engineering", "vaagdevi college", "vaagdevi", "vag devi", "vag devi college", "vagdevi", "wagdevi"] },
  { canonical: "Kakatiya Medical College", aliases: ["kakatiya medical college", "kakatiya medical", "kmc", "k m c"] },
  { canonical: "Kazipet Railway Station", aliases: ["kazipet railway station", "kazipet station", "kazipet junction", "kazi pet station"] },
  { canonical: "Warangal Railway Station", aliases: ["warangal railway station", "warangal station", "warangal junction", "varangal station"] },
  { canonical: "Hanamkonda", aliases: ["hanamkonda", "hanumakonda", "hanuman konda", "hanamakonda", "hanumankonda"] },
  { canonical: "Kakatiya University", aliases: ["kakatiya university", "ku warangal"] },
  { canonical: "Subedari", aliases: ["subedari", "subhedari", "subedhari"] },
  { canonical: "Nakkalagutta", aliases: ["nakkalagutta", "nakkala gutta"] },
  { canonical: "Kothawada", aliases: ["kothawada", "kotha wada"] },
  { canonical: "Lashkar Bazaar", aliases: ["lashkar bazaar", "lashkar bazar", "laskar bazar"] },
  { canonical: "Mulugu Road", aliases: ["mulugu road", "mulug road"] },
  { canonical: "Hunter Road", aliases: ["hunter road"] },
  { canonical: "Madikonda", aliases: ["madikonda", "madi konda"] },
  { canonical: "Enumamula", aliases: ["enumamula", "inumamula", "enamamula"] },
  { canonical: "Dharmasagar", aliases: ["dharmasagar", "dharma sagar"] },
  { canonical: "Fort Warangal", aliases: ["fort warangal", "warangal fort"] },
  { canonical: "Kazipet", aliases: ["kazipet", "kazi pet", "qazipet"] },
  { canonical: "Warangal", aliases: ["warangal", "varangal"] }
];

const VOICE_VEHICLE_OPTIONS = [
  {
    type: "BIKE_TAXI",
    title: "Bike",
    subtitle: "Quick solo rides through city traffic",
    icon: "bike",
    baseFare: 30,
    perKm: 10
  },
  {
    type: "AUTO",
    title: "Auto",
    subtitle: "Convenient everyday local travel",
    icon: "navigation",
    baseFare: 50,
    perKm: 15
  },
  {
    type: "CAB",
    title: "Cab",
    subtitle: "Comfortable AC sedan for up to 4 riders",
    icon: "car",
    baseFare: 100,
    perKm: 20
  }
];

let voiceTravelState = {
  data: null,
  spokenText: "",
  baseRoute: null,
  selectedVehicle: null,
  locationConfirmed: true,
  bookingCompleted: false
};

function voicePhoneticSkeleton(str) {
  return String(str || "")
    .toLowerCase()
    .replace(/w/g, "v")
    .replace(/ph/g, "f")
    .replace(/[kq]/g, "k")
    .replace(/z/g, "j")
    .replace(/aa+/g, "a")
    .replace(/ee+/g, "i")
    .replace(/oo+/g, "u")
    .replace(/([a-z])\1+/g, "$1")
    .replace(/\s+/g, "");
}

function voiceLevenshteinSimilarity(a, b) {
  if (!a || !b) return 0;
  const m = a.length;
  const n = b.length;
  const dp = Array.from({ length: m + 1 }, () => new Array(n + 1).fill(0));
  for (let i = 0; i <= m; i++) dp[i][0] = i;
  for (let j = 0; j <= n; j++) dp[0][j] = j;
  for (let i = 1; i <= m; i++) {
    for (let j = 1; j <= n; j++) {
      const cost = a[i - 1] === b[j - 1] ? 0 : 1;
      dp[i][j] = Math.min(dp[i - 1][j] + 1, dp[i][j - 1] + 1, dp[i - 1][j - 1] + cost);
    }
  }
  return Math.max(0, 1 - dp[m][n] / Math.max(m, n));
}

function fuzzyMatchWarangalDictionary(rawInput) {
  const clean = (rawInput || "").trim();
  const norm = clean
    .toLowerCase()
    .replace(/[,.;!?]+/g, " ")
    .replace(/\b(warangal|telangana|india|area|near)\b/g, " ")
    .replace(/\s+/g, " ")
    .trim();
  if (!norm) return null;

  const externalMarkers = ["indiranagar", "bengaluru", "bangalore", "hyderabad", "mumbai", "delhi", "chennai", "pune"];
  if (externalMarkers.some((m) => norm.includes(m))) return null;

  for (const entry of VOICE_FUZZY_ALIASES) {
    if (entry.aliases.some((a) => norm === a || (a.length >= 4 && norm.includes(a)))) {
      return {
        canonical: entry.canonical,
        wasCorrected: clean.toLowerCase() !== entry.canonical.toLowerCase()
      };
    }
  }

  let best = null;
  let bestScore = 0;
  for (const entry of VOICE_FUZZY_ALIASES) {
    for (const alias of entry.aliases) {
      const rawSim = voiceLevenshteinSimilarity(norm, alias);
      const phSim = voiceLevenshteinSimilarity(voicePhoneticSkeleton(norm), voicePhoneticSkeleton(alias));
      const score = Math.max(rawSim, phSim);
      if (score > bestScore) {
        bestScore = score;
        best = entry.canonical;
      }
    }
  }
  if (best && bestScore >= 0.52) {
    return { canonical: best, wasCorrected: clean.toLowerCase() !== best.toLowerCase() };
  }
  return null;
}

document.addEventListener("DOMContentLoaded", () => {
  if (typeof requireAuth === "function" && !requireAuth()) {
    return;
  }
  const micBtn = document.getElementById("mic-btn");
  const statusEl = document.getElementById("voice-status");
  const inputEl = document.getElementById("voice-text-input");
  const analyzeBtn = document.getElementById("analyze-btn");
  const langSelect = document.getElementById("voice-lang-select");

  const locEl = document.getElementById("voice-location");
  if (locEl) {
    locEl.value = "";
    if (statusEl) statusEl.textContent = "Detecting your current location...";
    getCurrentLocationWithAddress()
      .then((gps) => {
        locEl.value = gps.address;
        if (statusEl) statusEl.textContent = `Current Location: ${gps.address}`;
      })
      .catch((error) => {
        const message = error.message || "Location permission denied. Please enable location access in your browser and try again.";
        locEl.value = "";
        if (statusEl) statusEl.textContent = message;
        showToast(message, "error");
      });
  }

  const SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition;
  let recognition = null;
  let isListening = false;
  let silenceTimer = null;
  let submittedCurrentSpeech = false;
  let accumulatedTranscript = "";

  const isTrailingIncompletePhrase = (text) => {
    const clean = (text || "").trim().toLowerCase();
    return /\b(from|to|and|at|near|in)$/.test(clean)
      || /(से|को|तक|నుంచి|నుండి|కి|కు)$/.test(clean);
  };

  const commitTranscript = (transcript) => {
    const clean = (transcript || "").trim();
    if (!clean || submittedCurrentSpeech) return;
    submittedCurrentSpeech = true;
    clearTimeout(silenceTimer);
    if (isListening && recognition) {
      isListening = false;
      try {
        recognition.stop();
      } catch {
        // Ignore stop errors
      }
    }
    micBtn?.classList.remove("listening");
    statusEl.textContent = `Captured voice request: "${clean}"`;
    analyzeProblemText(clean);
  };

  if (SpeechRecognition) {
    recognition = new SpeechRecognition();
    recognition.lang = langSelect?.value || "en-IN";
    recognition.interimResults = true;
    recognition.continuous = true;
    recognition.maxAlternatives = 1;

    langSelect?.addEventListener("change", () => {
      if (recognition) recognition.lang = langSelect.value;
    });

    recognition.onstart = () => {
      isListening = true;
      submittedCurrentSpeech = false;
      accumulatedTranscript = "";
      clearTimeout(silenceTimer);
      micBtn.classList.add("listening");
      statusEl.textContent = "Listening... Speak your complete request (auto-submits after a short pause).";
    };

    recognition.onresult = (event) => {
      let finalChunk = "";
      let interimChunk = "";

      for (let i = 0; i < event.results.length; i++) {
        const piece = event.results[i][0].transcript;
        if (event.results[i].isFinal) {
          finalChunk += piece + " ";
        } else {
          interimChunk += piece + " ";
        }
      }

      const fullLiveText = (finalChunk + interimChunk).replace(/\s+/g, " ").trim();
      if (!fullLiveText) return;

      accumulatedTranscript = fullLiveText;
      inputEl.value = fullLiveText;
      statusEl.textContent = `Listening: "${fullLiveText}"`;

      clearTimeout(silenceTimer);
      const silenceDelayMs = isTrailingIncompletePhrase(fullLiveText) ? 3200 : 2400;
      silenceTimer = setTimeout(() => {
        commitTranscript(accumulatedTranscript);
      }, silenceDelayMs);
    };

    recognition.onerror = (event) => {
      if (event.error === "no-speech" && isListening) {
        return;
      }
      clearTimeout(silenceTimer);
      isListening = false;
      micBtn?.classList.remove("listening");
      if (event.error !== "aborted") {
        statusEl.textContent = `Voice input unavailable (${event.error}). Type your request below instead.`;
      }
    };

    recognition.onend = () => {
      isListening = false;
      clearTimeout(silenceTimer);
      micBtn.classList.remove("listening");
      const captured = (inputEl.value || accumulatedTranscript).trim();
      if (captured && !submittedCurrentSpeech) {
        commitTranscript(captured);
      }
    };
  }

  micBtn?.addEventListener("click", () => {
    if (!recognition) {
      statusEl.textContent = "Browser voice recognition not supported. Please type your request below.";
      inputEl.focus();
      return;
    }
    if (isListening) {
      const captured = (inputEl.value || accumulatedTranscript).trim();
      clearTimeout(silenceTimer);
      isListening = false;
      recognition.stop();
      if (captured && !submittedCurrentSpeech) {
        commitTranscript(captured);
      }
    } else {
      inputEl.value = "";
      accumulatedTranscript = "";
      submittedCurrentSpeech = false;
      recognition.lang = langSelect?.value || "en-IN";
      recognition.start();
    }
  });

  analyzeBtn?.addEventListener("click", () => {
    const text = inputEl.value.trim();
    if (!text) {
      showToast("Please speak or describe your problem or ride first.", "error");
      return;
    }
    analyzeProblemText(text);
  });

  refreshLucideIcons();
});

function useExamplePrompt(text) {
  const inputEl = document.getElementById("voice-text-input");
  inputEl.value = text;
  analyzeProblemText(text);
}

function requiresCurrentLocationForTravel(spokenText) {
  const lower = (spokenText || "").trim().toLowerCase();
  if (!lower) return false;
  if (/(mechanic|breakdown|repair|puncture|flat tyre|battery|खराब|मैकेनिक|మెకానిక్)/.test(lower)) {
    return false;
  }
  const usesMyLocationPhrase =
    /\bfrom\s+(?:my\s+current\s+location|my\s+location|current\s+location|current\s+gps\s+location|here)\b/i.test(lower) ||
    /(?:मेरी लोकेशन|मेरा लोकेशन)\s*से/.test(lower) ||
    /(?:నా లొకేషన్|ప్రస్తుత లొకేషన్)\s*(?:నుంచి|నుండి)/.test(lower);
  if (usesMyLocationPhrase) {
    return true;
  }

  const hasExplicitFromTo =
    /\bfrom\s+.+\s+\bto\b\s+.+/i.test(lower) ||
    /.+\s*से\s+.+/.test(lower) ||
    /.+\s*(?:నుంచి|నుండి)\s+.+/.test(lower);
  if (hasExplicitFromTo) {
    return true;
  }
  const hasTravelVerbOrVehicle =
    /\b(book|cab|taxi|auto|rickshaw|bike)\b/i.test(lower) ||
    /\b(take\s+me\s+to|want\s+to\s+go\s+to|go\s+to|drop\s+me|ride\s+to|travel\s+to)\b/i.test(lower) ||
    /\bview\s+route\b/i.test(lower) ||
    /(जाना है|कैब|ऑटो|बाइक|క్యాబ్|ఆటో|బైక్|వెళ్ళాలి|వెళ్లాలి)/.test(lower);
  const hasDestMarker = /\bto\s+\S+/i.test(lower) || /(जाना है|तक|కి|కు)/.test(lower);
  return hasTravelVerbOrVehicle && hasDestMarker;
}

function renderVoiceFlowStepper(activeStep) {
  const stepperEl = document.getElementById("voice-flow-stepper");
  if (!stepperEl) return;

  const steps = [
    { num: 1, label: "Voice Request" },
    { num: 2, label: "Source & Destination Detected" },
    { num: 3, label: "Vehicle Selection" },
    { num: 4, label: "Fare Estimate" },
    { num: 5, label: "Nearby Drivers" },
    { num: 6, label: "Book Ride" }
  ];

  stepperEl.style.display = "grid";
  stepperEl.innerHTML = steps
    .map((s) => {
      const cls = s.num < activeStep ? "done" : s.num === activeStep ? "active" : "";
      const iconOrNum =
        s.num < activeStep
          ? lucideIcon("check", 15)
          : `<span>${s.num}</span>`;
      return `
        <div class="voice-step-item ${cls}">
          <div class="voice-step-circle">${iconOrNum}</div>
          <div class="voice-step-label">${s.label}</div>
        </div>
      `;
    })
    .join("");

  refreshLucideIcons();
}

function renderDetectedRouteBar(route, isCurrentLocPickup) {
  const bar = document.getElementById("voice-route-detected-bar");
  if (!bar || !route) return;

  bar.style.display = "grid";
  bar.className = "voice-endpoints-bar";
  bar.innerHTML = `
    <div class="voice-endpoint-box">
      <div class="voice-endpoint-tag">
        ${lucideIcon("map-pin", 13)}
        <span>${isCurrentLocPickup ? "Pickup (Current GPS)" : "Source Location"}</span>
      </div>
      <div style="font-weight:600;color:var(--dark);">${escapeMapText(route.pickupLocation)}</div>
    </div>
    <div style="display:flex;flex-direction:column;align-items:center;gap:4px;color:var(--primary);">
      ${lucideIcon("arrow-right", 20)}
      <span class="badge badge-info">${route.distance || `${route.distanceKm} km`}</span>
    </div>
    <div class="voice-endpoint-box">
      <div class="voice-endpoint-tag">
        ${lucideIcon("navigation", 13)}
        <span>Destination Location</span>
      </div>
      <div style="font-weight:600;color:var(--dark);">${escapeMapText(route.destinationLocation)}</div>
    </div>
  `;
  refreshLucideIcons();
}

function renderChooseVehicleCards(baseRoute) {
  const section = document.getElementById("voice-vehicle-section");
  const grid = document.getElementById("voice-vehicle-grid");
  if (!section || !grid || !baseRoute) return;

  const distKm = Number(baseRoute.distanceKm) || 1;
  section.style.display = "block";

  grid.innerHTML = VOICE_VEHICLE_OPTIONS.map((opt) => {
    const estFare = calculateVehicleFare(opt.type, distKm);
    const isSelected = voiceTravelState.selectedVehicle === opt.type;
    return `
      <button
        type="button"
        class="vehicle-option-card ${isSelected ? "is-selected" : ""}"
        onclick="selectVoiceVehicle('${opt.type}')"
      >
        <div>
          <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:12px;margin-bottom:14px;">
            <div class="vehicle-option-icon">
              ${lucideIcon(opt.icon, 26)}
            </div>
            <span class="badge ${isSelected ? "badge-info" : "badge-neutral"}">
              ${isSelected ? `${lucideIcon("check", 12)} Selected` : "Choose"}
            </span>
          </div>
          <h3 style="font-size:1.15rem;margin-bottom:4px;">${opt.title}</h3>
          <p class="muted" style="font-size:0.86rem;margin-bottom:12px;">${opt.subtitle}</p>
        </div>

        <div style="padding-top:14px;border-top:1px solid var(--border);display:flex;justify-content:space-between;align-items:flex-end;">
          <div>
            <div style="font-size:0.74rem;color:var(--muted);font-weight:500;">Base ₹${opt.baseFare} + ₹${opt.perKm}/km</div>
            <div style="font-size:1.25rem;font-weight:800;color:var(--dark);">₹${estFare}</div>
          </div>
          <span style="display:inline-flex;align-items:center;gap:5px;font-size:0.84rem;font-weight:600;color:var(--primary);">
            <span>Select ${opt.title}</span>
            ${lucideIcon("arrow-right", 14)}
          </span>
        </div>
      </button>
    `;
  }).join("");

  refreshLucideIcons();
}

async function selectVoiceVehicle(vehicleType) {
  if (!voiceTravelState.baseRoute) return;

  if (!voiceTravelState.locationConfirmed) {
    showToast("Please confirm the corrected location above first.", "warning");
    document.getElementById("voice-location-confirm-bar")?.scrollIntoView({ behavior: "smooth", block: "center" });
    return;
  }

  voiceTravelState.selectedVehicle = vehicleType;
  voiceTravelState.bookingCompleted = false;
  renderChooseVehicleCards(voiceTravelState.baseRoute);
  renderVoiceFlowStepper(4);

  const travelWrapper = document.getElementById("voice-travel-wrapper");
  const fareBox = document.getElementById("voice-fare-summary-box");
  const driversContainer = document.getElementById("voice-travel-drivers");
  travelWrapper.style.display = "block";
  driversContainer.innerHTML = `<p class="muted">Finding verified ${vehicleType.replace("_", " ")} drivers near pickup...</p>`;

  const base = voiceTravelState.baseRoute;
  const routePayload = {
    ...base,
    vehicleType,
    isCurrentLocation: Boolean(voiceTravelState.data?.usingCurrentLocationPickup)
  };

  try {
    const params = new URLSearchParams({
      pickupLocation: base.pickupLocation,
      destinationLocation: base.destinationLocation,
      pickupLatitude: String(base.pickupLatitude),
      pickupLongitude: String(base.pickupLongitude),
      destinationLatitude: String(base.destinationLatitude),
      destinationLongitude: String(base.destinationLongitude),
      distanceKm: String(base.distanceKm),
      estimatedMinutes: String(base.estimatedMinutes),
      vehicleType,
      language: voiceTravelState.data?.detectedLanguage || "English"
    });

    const preview = await apiRequest(`/travel/route-preview?${params.toString()}`);
    const renderedRoute = await renderInteractiveRouteMap("voice-travel-map", {
      ...routePayload,
      distanceKm: preview.distanceKm || base.distanceKm,
      estimatedMinutes: preview.estimatedMinutes || base.estimatedMinutes
    });

    const finalRoute = renderedRoute || { ...routePayload, ...preview };
    const fareAmount = Math.round(finalRoute.fare || preview.estimatedFare || calculateVehicleFare(vehicleType, finalRoute.distanceKm));
    const vehicleLabel = vehicleType === "BIKE_TAXI" ? "Bike" : vehicleType === "AUTO" ? "Auto" : "Cab";

    fareBox.innerHTML = `
      <div class="voice-fare-banner">
        <div>
          <div style="display:flex;align-items:center;gap:8px;margin-bottom:6px;">
            <span class="badge badge-info">Step 4 • Fare Estimate</span>
            <strong>${vehicleLabel}</strong>
          </div>
          <div style="display:flex;flex-wrap:wrap;gap:20px;font-size:0.93rem;margin-top:8px;">
            <span style="display:inline-flex;align-items:center;gap:6px;">
              ${lucideIcon("route", 15)} Distance: <strong>${finalRoute.distance || `${finalRoute.distanceKm} km`}</strong>
            </span>
            <span style="display:inline-flex;align-items:center;gap:6px;">
              ${lucideIcon("clock", 15)} Estimated Time: <strong>${finalRoute.estimatedTime || `${finalRoute.estimatedMinutes} mins`}</strong>
            </span>
            <span style="display:inline-flex;align-items:center;gap:6px;">
              Estimated Fare: <strong style="font-size:1.18rem;color:var(--primary);">₹${fareAmount}</strong>
            </span>
          </div>
        </div>
        <button id="voice-direct-book-btn" type="button" class="btn btn-primary">
          <span>Book Ride</span>
          ${lucideIcon("arrow-right", 15)}
        </button>
      </div>
    `;

    document.getElementById("voice-direct-book-btn")?.addEventListener("click", async () => {
      const booking = await bookTravelDriver(null, vehicleType, finalRoute);
      if (booking) {
        voiceTravelState.bookingCompleted = true;
        renderVoiceFlowStepper(7);
      }
    });

    const drivers = preview.nearbyDrivers || [];
    renderVoiceFlowStepper(5);

    if (drivers.length > 0) {
      driversContainer.innerHTML = drivers
        .map((d) => renderTravelDriverCard(d, finalRoute, { onBookedCallback: () => renderVoiceFlowStepper(7) }))
        .join("");
    } else {
      driversContainer.innerHTML = `
        <div class="card" style="grid-column:1 / -1;">
          <p class="muted">No specific ${vehicleLabel} drivers are online right now, or use "Book Ride" above to broadcast your request.</p>
        </div>
      `;
    }

    refreshLucideIcons();
    fareBox.scrollIntoView({ behavior: "smooth", block: "nearest" });
  } catch (err) {
    showToast(err.message, "error");
  }
}

async function analyzeProblemText(spokenText) {
  const user = getCurrentUser();
  const rawLoc = document.getElementById("voice-location")?.value.trim();
  const statusEl = document.getElementById("voice-status");
  let clientLocCorrection = null;
  let location = rawLoc || "";
  let requestLat = null;
  let requestLng = null;
  let usingCurrentLocationGps = false;

  if (requiresCurrentLocationForTravel(spokenText)) {
    if (statusEl) statusEl.textContent = "Accessing your current GPS location...";
    try {
      const gps = await getCurrentLocationWithAddress();
      location = gps.address;
      requestLat = gps.lat;
      requestLng = gps.lng;
      usingCurrentLocationGps = true;
      const locInput = document.getElementById("voice-location");
      if (locInput) locInput.value = gps.address;
      if (statusEl) statusEl.textContent = `Current Location: ${gps.address}`;
    } catch (gpsErr) {
      const deniedMsg = gpsErr.message || "Unable to access your current location. Please enter your pickup location manually.";
      showToast(deniedMsg, "error");
      if (statusEl) statusEl.textContent = deniedMsg;
      const resultBox = document.getElementById("voice-result-section");
      const analysisCard = document.getElementById("voice-analysis-card");
      const msgBox = document.getElementById("res-message-box");
      if (resultBox && analysisCard && msgBox) {
        document.getElementById("voice-flow-stepper").style.display = "none";
        document.getElementById("voice-vehicle-section").style.display = "none";
        analysisCard.style.borderLeftColor = "var(--warning)";
        msgBox.style.background = "var(--warning-light)";
        document.getElementById("res-response-message").textContent = deniedMsg;
        document.getElementById("voice-travel-wrapper").style.display = "none";
        document.getElementById("voice-providers-wrapper").style.display = "none";
        resultBox.style.display = "block";
      }
      return;
    }
  } else {
    if (rawLoc) {
      if (isValidWarangalLocationText(rawLoc)) {
        location = rawLoc;
      } else {
        const fuzzyLoc = fuzzyMatchWarangalDictionary(rawLoc);
        if (fuzzyLoc) {
          location = fuzzyLoc.canonical;
          clientLocCorrection = { original: rawLoc, corrected: fuzzyLoc.canonical };
        } else {
          showToast("No matching Warangal location found.", "error");
          return;
        }
      }
    }
    const gpsCoords = await tryGetFreshGpsPosition();
    if (gpsCoords) {
      requestLat = gpsCoords.lat;
      requestLng = gpsCoords.lng;
    }
  }

  const resultBox = document.getElementById("voice-result-section");
  const analysisCard = document.getElementById("voice-analysis-card");
  const msgBox = document.getElementById("res-message-box");
  const providersWrapper = document.getElementById("voice-providers-wrapper");
  const providersContainer = document.getElementById("voice-nearby-providers");
  const vehicleSection = document.getElementById("voice-vehicle-section");
  const travelWrapper = document.getElementById("voice-travel-wrapper");
  const routeDetectedBar = document.getElementById("voice-route-detected-bar");
  const stepperEl = document.getElementById("voice-flow-stepper");
  const analyzeBtn = document.getElementById("analyze-btn");

  document.getElementById("voice-location-confirm-bar")?.remove();
  voiceTravelState = {
    data: null,
    spokenText,
    baseRoute: null,
    selectedVehicle: null,
    locationConfirmed: true,
    bookingCompleted: false
  };

  if (analyzeBtn) {
    analyzeBtn.disabled = true;
    analyzeBtn.innerHTML = `<span>Analyzing...</span>`;
  }

  try {
    const data = await apiRequest("/voice-support/analyze", {
      method: "POST",
      body: JSON.stringify({
        userId: user ? user.id : null,
        spokenText,
        location,
        latitude: requestLat,
        longitude: requestLng,
        usingCurrentLocationGps
      })
    });

    if (user && user.id) {
      recordAiAssistanceHistory(user.id, spokenText, data);
    }

    const confidencePct = Math.round((data.confidence || 0) * 100);
    document.getElementById("res-language").textContent = `Lang: ${data.detectedLanguage || "English"}`;
    document.getElementById("res-confidence").textContent = `Confidence: ${confidencePct}%`;
    document.getElementById("res-urgency").innerHTML = formatStatusBadge(data.urgency);
    document.getElementById("res-response-message").textContent = data.responseMessage || data.detectedProblem;

    document.getElementById("res-detected-lang").textContent = data.detectedLanguage || "English";
    document.getElementById("res-intent").textContent = data.intent || "-";
    document.getElementById("res-category").textContent = data.category || "-";
    document.getElementById("res-required-service").textContent = data.requiredService || "-";
    document.getElementById("res-advice").textContent = data.aiAdvice || "";

    stepperEl.style.display = "none";
    vehicleSection.style.display = "none";
    travelWrapper.style.display = "none";
    providersWrapper.style.display = "none";
    providersContainer.innerHTML = "";
    document.getElementById("voice-fare-summary-box").innerHTML = "";
    document.getElementById("voice-travel-map").innerHTML = "";
    document.getElementById("voice-travel-drivers").innerHTML = "";

    if (data.travelRequest) {
      if (data.clarificationRequired || !data.travelRoute) {
        routeDetectedBar.style.display = "none";
        analysisCard.style.borderLeftColor = "var(--warning)";
        msgBox.style.background = "var(--warning-light)";
      } else {
        analysisCard.style.borderLeftColor = "var(--primary)";
        msgBox.style.background = "var(--primary-light)";
        document.getElementById("res-response-message").textContent =
          "Source and destination detected. Please choose your vehicle (Bike, Auto, or Cab) below.";
        document.getElementById("res-required-service").textContent = "Choose Vehicle";

        voiceTravelState.data = data;
        voiceTravelState.baseRoute = data.travelRoute;
        voiceTravelState.selectedVehicle = null;
        voiceTravelState.locationConfirmed = !data.locationConfirmationRequired;

        // Show 6-step in-page flow starting at Step 3 (Vehicle Selection), never leaving voice-support.html
        renderVoiceFlowStepper(3);
        renderDetectedRouteBar(data.travelRoute, Boolean(data.usingCurrentLocationPickup));

        if (data.locationConfirmationRequired) {
          renderLocationConfirmationBox(analysisCard, data, spokenText, () => {
            voiceTravelState.locationConfirmed = true;
            renderChooseVehicleCards(voiceTravelState.baseRoute);
          });
        }
        renderChooseVehicleCards(data.travelRoute);
      }
    } else {
      routeDetectedBar.style.display = "none";
      const fallbackMatch = data.clarificationRequired ? resolveFallbackServiceMatch(spokenText) : null;

      if (data.clarificationRequired && !fallbackMatch) {
        analysisCard.style.borderLeftColor = "var(--warning)";
        msgBox.style.background = "var(--warning-light)";
      } else {
        let effectiveService = data.requiredService;
        let effectiveProviders = Array.isArray(data.nearbyProviders) ? data.nearbyProviders : [];

        if (fallbackMatch) {
          effectiveService = fallbackMatch.requiredService;
          document.getElementById("res-intent").textContent = fallbackMatch.intent;
          document.getElementById("res-category").textContent = fallbackMatch.category;
          document.getElementById("res-required-service").textContent = fallbackMatch.requiredService;
          document.getElementById("res-response-message").textContent = `${fallbackMatch.requiredService} detected. Showing nearby verified providers.`;
          document.getElementById("res-advice").textContent = fallbackMatch.advice;

          const matchParams = new URLSearchParams({ category: fallbackMatch.matchingQuery });
          if (location) matchParams.append("location", location);
          if (requestLat !== null && requestLng !== null) {
            matchParams.append("latitude", String(requestLat));
            matchParams.append("longitude", String(requestLng));
          }
          effectiveProviders = await apiRequest(`/matching/providers?${matchParams.toString()}`);
        }

        analysisCard.style.borderLeftColor = "var(--primary)";
        msgBox.style.background = "var(--primary-light)";
        providersWrapper.style.display = "block";

        const renderServiceCards = () => {
          if (effectiveProviders && effectiveProviders.length > 0) {
            providersContainer.innerHTML = effectiveProviders
              .map((p) => renderProviderCard(p, effectiveService, spokenText))
              .join("");
          } else {
            providersContainer.innerHTML = `<p class="muted">No nearby Warangal providers available for ${effectiveService}.</p>`;
          }
          refreshLucideIcons();
        };

        const needsServiceConfirm = data.locationConfirmationRequired || Boolean(clientLocCorrection);
        if (needsServiceConfirm) {
          const confirmPayload = data.locationConfirmationRequired
            ? data
            : {
              ...data,
              serviceLocationCorrected: true,
              originalServiceLocation: clientLocCorrection.original,
              correctedServiceLocation: clientLocCorrection.corrected,
              locationConfirmationPrompt: `${clientLocCorrection.corrected}, Warangal?`
            };
          renderLocationConfirmationBox(analysisCard, confirmPayload, spokenText, () => {
            renderServiceCards();
          });
          providersContainer.innerHTML = `<p class="muted">Please confirm the corrected Warangal location above (<strong>Yes</strong>) before booking.</p>`;
        } else {
          renderServiceCards();
        }
      }
    }

    resultBox.style.display = "block";
    refreshLucideIcons();
    resultBox.scrollIntoView({ behavior: "smooth", block: "start" });
  } catch (err) {
    showToast(err.message, "error");
  } finally {
    if (analyzeBtn) {
      analyzeBtn.disabled = false;
      analyzeBtn.innerHTML = `<span>Analyze Request</span> ${lucideIcon("arrow-right", 15)}`;
      refreshLucideIcons();
    }
  }
}

function resolveFallbackServiceMatch(spokenText) {
  const lower = String(spokenText || "").toLowerCase();
  if (/(fan\s*is\s*not\s*working|\bfan\b)/.test(lower)) {
    return {
      intent: "SERVICE_REQUEST",
      category: "HOME_SERVICE",
      requiredService: "Electrician",
      matchingQuery: "Electric",
      advice: "Switch off the fan regulator/MCB before a technician inspects the wiring."
    };
  }
  if (/fuel\s*delivery|\bfuel\b|\bpetrol\b|\bdiesel\b/.test(lower)) {
    return {
      intent: "VEHICLE_EMERGENCY",
      category: "VEHICLE_SERVICE",
      requiredService: "Fuel Delivery",
      matchingQuery: "Mechanic",
      advice: "Move your vehicle to a safe road shoulder while roadside fuel help arrives."
    };
  }
  if (/\btow\b|towing/.test(lower)) {
    return {
      intent: "VEHICLE_EMERGENCY",
      category: "VEHICLE_SERVICE",
      requiredService: "Vehicle Towing",
      matchingQuery: "Mechanic",
      advice: "Turn on hazard lights and wait at a safe roadside spot."
    };
  }
  if (/battery\s*issue|battery\s*problem/.test(lower)) {
    return {
      intent: "VEHICLE_EMERGENCY",
      category: "VEHICLE_SERVICE",
      requiredService: "Battery Assistance",
      matchingQuery: "Mechanic",
      advice: "Avoid repeated cranking to prevent draining the battery completely."
    };
  }
  return null;
}

function recordAiAssistanceHistory(userId, queryText, data) {
  if (!userId || !queryText) return;
  const storageKey = `carebridge_ai_history_${userId}`;
  let existing = [];
  try {
    existing = JSON.parse(localStorage.getItem(storageKey) || "[]");
    if (!Array.isArray(existing)) existing = [];
  } catch {
    existing = [];
  }

  let summary = data.responseMessage || data.aiAdvice || data.detectedProblem || "Processed AI request";
  if (data.travelRequest && data.travelRoute && !data.clarificationRequired) {
    summary = `Travel route detected: ${data.travelRoute.pickupLocation} to ${data.travelRoute.destinationLocation} (${data.travelRoute.distance || `${data.travelRoute.distanceKm} km`})`;
  } else if (data.requiredService && data.requiredService !== "Clarification Needed") {
    const providerCount = Array.isArray(data.nearbyProviders) ? data.nearbyProviders.length : 0;
    summary = `${data.requiredService}: ${data.responseMessage || `${providerCount} nearby providers matched`}`;
  }

  const seqNum = data.savedRequestNumber || existing.length + 1;
  const entry = {
    id: data.savedRequestId || Date.now(),
    requestNumber: seqNum,
    requestCode: data.savedRequestCode || (typeof formatCategoryBookingCode === "function" ? formatCategoryBookingCode("AI", seqNum) : `AI-${String(seqNum).padStart(3, "0")}`),
    query: queryText,
    responseSummary: summary,
    detectedService: data.requiredService || "-",
    date: new Date().toISOString()
  };

  localStorage.setItem(storageKey, JSON.stringify([entry, ...existing].slice(0, 30)));
}

function renderLocationConfirmationBox(analysisCard, data, spokenText, onConfirmCallback) {
  document.getElementById("voice-location-confirm-bar")?.remove();
  if (!analysisCard) return;

  const isTravel = Boolean(data.travelRequest);
  const pickupVal = data.correctedPickupLocation || data.travelRoute?.pickupArea || "";
  const destVal = data.correctedDestinationLocation || data.travelRoute?.destinationArea || "Warangal";
  const serviceLocVal = data.correctedServiceLocation || "";

  const promptText = data.locationConfirmationPrompt
    || (isTravel ? `${pickupVal}, Warangal -> ${destVal}, Warangal?` : `${serviceLocVal}, Warangal?`);

  const detailsLine = isTravel
    ? `${data.pickupCorrected ? `Speech "${escapeMapText(data.originalPickupLocation)}" to <strong>${escapeMapText(pickupVal)}</strong>` : escapeMapText(pickupVal)} &nbsp;|&nbsp; ${data.destinationCorrected ? `Speech "${escapeMapText(data.originalDestinationLocation)}" to <strong>${escapeMapText(destVal)}</strong>` : escapeMapText(destVal)}`
    : `Speech "${escapeMapText(data.originalServiceLocation)}" to <strong>${escapeMapText(serviceLocVal)}</strong>`;

  const dictOptions = (selected) =>
    VOICE_WARANGAL_DICTIONARY.map(
      (loc) => `<option value="${loc}" ${loc.toLowerCase() === String(selected || "").toLowerCase() ? "selected" : ""}>${loc}</option>`
    ).join("");

  const bar = document.createElement("div");
  bar.id = "voice-location-confirm-bar";
  bar.style.cssText =
    "margin-top:16px;padding:16px 18px;border-radius:12px;background:#e6f6f4;border:1px solid #93C5FD;";
  bar.innerHTML = `
    <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;">
      <div>
        <div style="font-weight:700;color:#1E3A8A;margin-bottom:4px;">Did you mean:</div>
        <div style="font-size:1.02rem;font-weight:600;color:#0F172A;display:flex;align-items:center;gap:6px;">
          ${lucideIcon("map-pin", 16)}
          <span>${escapeMapText(promptText)}</span>
        </div>
        <div class="muted" style="font-size:0.84rem;margin-top:4px;">${detailsLine}</div>
      </div>
      <div style="display:flex;gap:8px;flex-wrap:wrap;">
        <button id="vlc-yes-btn" type="button" class="btn btn-primary btn-sm">Yes</button>
        <button id="vlc-other-btn" type="button" class="btn btn-outline btn-sm">Choose Another</button>
      </div>
    </div>
    <div id="vlc-picker-box" style="display:none;margin-top:12px;padding-top:12px;border-top:1px solid #BFDBFE;">
      ${isTravel
      ? `
            <div class="form-row" style="margin-bottom:10px;">
              <div class="form-group" style="margin-bottom:0;">
                <label for="vlc-pickup-select">Pickup (Warangal Dictionary)</label>
                <select id="vlc-pickup-select" class="form-control">${dictOptions(pickupVal)}</select>
              </div>
              <div class="form-group" style="margin-bottom:0;">
                <label for="vlc-dest-select">Destination (Warangal Dictionary)</label>
                <select id="vlc-dest-select" class="form-control">${dictOptions(destVal)}</select>
              </div>
            </div>
          `
      : `
            <div class="form-group" style="margin-bottom:10px;max-width:340px;">
              <label for="vlc-service-select">Select Warangal Location</label>
              <select id="vlc-service-select" class="form-control">${dictOptions(serviceLocVal)}</select>
            </div>
          `
    }
      <button id="vlc-apply-btn" type="button" class="btn btn-accent btn-sm">Apply Location</button>
    </div>
  `;

  analysisCard.appendChild(bar);
  refreshLucideIcons();

  document.getElementById("vlc-yes-btn")?.addEventListener("click", () => {
    if (!isTravel) {
      const locInput = document.getElementById("voice-location");
      if (locInput) locInput.value = serviceLocVal;
    }
    bar.style.background = "#ECFDF5";
    bar.style.borderColor = "#6EE7B7";
    bar.innerHTML = `
      <div style="font-weight:600;color:#047857;display:flex;align-items:center;gap:6px;">
        ${lucideIcon("check-circle-2", 16)}
        <span>Confirmed: ${escapeMapText(promptText.replace(/\?$/, ""))}</span>
      </div>
    `;
    refreshLucideIcons();
    if (typeof onConfirmCallback === "function") {
      onConfirmCallback();
    }
  });

  document.getElementById("vlc-other-btn")?.addEventListener("click", () => {
    const picker = document.getElementById("vlc-picker-box");
    if (picker) picker.style.display = picker.style.display === "none" ? "block" : "none";
  });

  document.getElementById("vlc-apply-btn")?.addEventListener("click", () => {
    if (isTravel) {
      const chosenPickup = document.getElementById("vlc-pickup-select").value;
      const chosenDest = document.getElementById("vlc-dest-select").value;
      const updatedPrompt = `Book from ${chosenPickup} to ${chosenDest}`;
      document.getElementById("voice-text-input").value = updatedPrompt;
      analyzeProblemText(updatedPrompt);
    } else {
      const chosenLoc = document.getElementById("vlc-service-select").value;
      document.getElementById("voice-location").value = chosenLoc;
      analyzeProblemText(spokenText);
    }
  });
}
