/**
 * Shared User-Provider Booking Chat, Call, and Map Location Sharing UI
 */
let activeChatPollTimer = null;

function closeBookingChatModal() {
  if (activeChatPollTimer) {
    clearInterval(activeChatPollTimer);
    activeChatPollTimer = null;
  }
  document.getElementById("cb-chat-modal")?.remove();
}

async function openBookingChatModal(bookingId, peerName, serviceType = "") {
  const user = getCurrentUser();
  if (!user) {
    showToast("Please login to open chat.", "error");
    return;
  }

  closeBookingChatModal();

  const modal = document.createElement("div");
  modal.id = "cb-chat-modal";
  modal.className = "modal-backdrop";
  modal.innerHTML = `
    <div class="modal-card">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
        <div>
          <h3 style="display:flex;align-items:center;gap:8px;">${typeof lucideIcon === "function" ? lucideIcon("message-square", 18) : ""} Chat with ${peerName}</h3>
          <span class="muted" style="font-size:0.82rem;">Booking #${bookingId}${serviceType ? ` • ${serviceType}` : ""}</span>
        </div>
        <button class="btn btn-outline btn-sm" onclick="closeBookingChatModal()">${typeof lucideIcon === "function" ? lucideIcon("x", 15) : "&times;"}</button>
      </div>

      <div id="cb-chat-messages" class="chat-messages-box">
        <p class="muted">Loading messages...</p>
      </div>

      <form id="cb-chat-form" style="display:flex;gap:8px;">
        <input id="cb-chat-input" type="text" class="form-control" required
               placeholder="Type a message (e.g., Where are you located?)" />
        <button type="submit" class="btn btn-primary btn-sm">Send</button>
      </form>
    </div>
  `;
  document.body.appendChild(modal);
  if (typeof refreshLucideIcons === "function") refreshLucideIcons();

  const loadMessages = async () => {
    const box = document.getElementById("cb-chat-messages");
    if (!box) return;
    try {
      const messages = await apiRequest(`/chat/booking/${bookingId}`);
      if (!messages.length) {
        box.innerHTML = `<p class="muted" style="text-align:center;margin:auto;">No messages yet. Say hello to start coordinating!</p>`;
        return;
      }

      box.innerHTML = messages
        .map((m) => {
          const isMine = Number(m.senderId) === Number(user.id);
          const timeText = m.timestamp
            ? new Date(m.timestamp).toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" })
            : "";
          const formattedText = linkifyMapUrl(escapeHtml(m.message));
          return `
            <div class="chat-bubble ${isMine ? "mine" : "theirs"}">
              <div>${formattedText}</div>
              <div class="chat-meta">${isMine ? "You" : peerName} • ${timeText}</div>
            </div>
          `;
        })
        .join("");
      box.scrollTop = box.scrollHeight;
    } catch (err) {
      box.innerHTML = `<p class="muted">Unable to load chat: ${err.message}</p>`;
    }
  };

  await loadMessages();
  activeChatPollTimer = setInterval(loadMessages, 4000);

  document.getElementById("cb-chat-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    const input = document.getElementById("cb-chat-input");
    const text = input.value.trim();
    if (!text) return;

    try {
      await apiRequest("/chat/send", {
        method: "POST",
        body: JSON.stringify({
          bookingId,
          senderId: user.id,
          message: text
        })
      });
      input.value = "";
      await loadMessages();
    } catch (err) {
      showToast(err.message, "error");
    }
  });
}

async function shareUserLocationForBooking(bookingId, fallbackAddress = "") {
  const user = getCurrentUser();
  if (!user) return;

  const sendLocationMessage = async (mapUrl, label) => {
    try {
      await apiRequest("/chat/send", {
        method: "POST",
        body: JSON.stringify({
          bookingId,
          senderId: user.id,
          message: `Shared Current Location (${label}): ${mapUrl}`
        })
      });
      showToast("Current location shared with provider!", "success");
    } catch (err) {
      showToast(err.message, "error");
    }
  };

  if (navigator.geolocation) {
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        const lat = pos.coords.latitude.toFixed(6);
        const lng = pos.coords.longitude.toFixed(6);
        const url = `https://www.google.com/maps?q=${lat},${lng}`;
        sendLocationMessage(url, `${lat}, ${lng}`);
      },
      () => {
        const url = user.latitude && user.longitude
          ? `https://www.google.com/maps?q=${user.latitude},${user.longitude}`
          : `https://www.google.com/maps?q=${encodeURIComponent(fallbackAddress || user.address || "Hanamkonda, Warangal, Telangana")}`;
        sendLocationMessage(url, fallbackAddress || user.address || "Warangal Location");
      },
      { timeout: 3500 }
    );
  } else {
    const url = user.latitude && user.longitude
      ? `https://www.google.com/maps?q=${user.latitude},${user.longitude}`
      : `https://www.google.com/maps?q=${encodeURIComponent(fallbackAddress || user.address || "Hanamkonda, Warangal, Telangana")}`;
    await sendLocationMessage(url, fallbackAddress || user.address || "Warangal Location");
  }
}

async function viewCustomerLocationModal(bookingId) {
  try {
    const loc = await apiRequest(`/chat/booking/${bookingId}/location`);
    document.getElementById("cb-location-modal")?.remove();

    const coordsText =
      loc.latitude != null && loc.longitude != null
        ? `${loc.latitude}, ${loc.longitude}`
        : "Address based";

    const modal = document.createElement("div");
    modal.id = "cb-location-modal";
    modal.className = "modal-backdrop";
    modal.innerHTML = `
      <div class="modal-card">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
          <h2 style="display:flex;align-items:center;gap:8px;">${typeof lucideIcon === "function" ? lucideIcon("map-pin", 18) : ""} Customer Location</h2>
          <button class="btn btn-outline btn-sm" onclick="document.getElementById('cb-location-modal').remove()">${typeof lucideIcon === "function" ? lucideIcon("x", 15) : "&times;"}</button>
        </div>
        <div class="booking-detail-row"><span>Customer:</span><strong>${loc.customerName}</strong></div>
        <div class="booking-detail-row"><span>Address:</span><strong>${loc.address}</strong></div>
        <div class="booking-detail-row"><span>Coordinates:</span><span>${coordsText}</span></div>
        <div class="booking-detail-row"><span>Source:</span><span>${loc.sharedViaChat ? "Shared Live via Chat" : "Saved Profile / Booking Address"}</span></div>

        <div style="display:flex;justify-content:flex-end;gap:10px;margin-top:18px;">
          <button class="btn btn-outline btn-sm" onclick="document.getElementById('cb-location-modal').remove()">Close</button>
          <a href="${loc.mapUrl}" target="_blank" rel="noopener noreferrer" class="btn btn-primary btn-sm">
            ${typeof lucideIcon === "function" ? lucideIcon("map", 15) : ""} Open Map Location
          </a>
        </div>
      </div>
    `;
    document.body.appendChild(modal);
    if (typeof refreshLucideIcons === "function") refreshLucideIcons();
  } catch (err) {
    showToast(err.message, "error");
  }
}

function callContact(label, phone) {
  if (!phone || phone === "-") {
    showToast("Phone number not available.", "error");
    return;
  }
  showToast(`Calling ${label}: ${phone}`, "success");
  window.location.href = `tel:${phone}`;
}

function escapeHtml(str) {
  return String(str)
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;");
}

function linkifyMapUrl(text) {
  return text.replace(
    /(https:\/\/www\.google\.com\/maps\?q=[^\s<]+)/g,
    '<a href="$1" target="_blank" rel="noopener noreferrer" style="text-decoration:underline;font-weight:700;color:inherit;">$1</a>'
  );
}

/**
 * Travel Ride Chat Modal (User <-> Driver, isolated from Service Booking Chat)
 */
let activeRideChatPollTimer = null;

function closeRideChatModal() {
  if (activeRideChatPollTimer) {
    clearInterval(activeRideChatPollTimer);
    activeRideChatPollTimer = null;
  }
  document.getElementById("cb-ride-chat-modal")?.remove();
}

async function openRideChatModal(bookingId, peerName) {
  const user = getCurrentUser();
  if (!user) {
    showToast("Please login to open ride chat.", "error");
    return;
  }

  closeRideChatModal();

  const modal = document.createElement("div");
  modal.id = "cb-ride-chat-modal";
  modal.className = "modal-backdrop";
  modal.innerHTML = `
    <div class="modal-card">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
        <div>
          <h3 style="display:flex;align-items:center;gap:8px;">${typeof lucideIcon === "function" ? lucideIcon("message-square", 18) : ""} Ride Chat with ${escapeHtml(peerName)}</h3>
          <span class="muted" style="font-size:0.82rem;">Ride #${bookingId}</span>
        </div>
        <button class="btn btn-outline btn-sm" onclick="closeRideChatModal()">${typeof lucideIcon === "function" ? lucideIcon("x", 15) : "&times;"}</button>
      </div>

      <div id="cb-ride-chat-messages" class="chat-messages-box">
        <p class="muted">Loading ride messages...</p>
      </div>

      <form id="cb-ride-chat-form" style="display:flex;gap:8px;">
        <input id="cb-ride-chat-input" type="text" class="form-control" required
               placeholder="Message about pickup or arrival..." />
        <button type="submit" class="btn btn-primary btn-sm">Send</button>
      </form>
    </div>
  `;
  document.body.appendChild(modal);
  if (typeof refreshLucideIcons === "function") refreshLucideIcons();

  const loadMessages = async () => {
    const box = document.getElementById("cb-ride-chat-messages");
    if (!box) return;
    try {
      const messages = await apiRequest(`/travel/chat/${bookingId}`);
      if (!messages.length) {
        box.innerHTML = `<p class="muted" style="text-align:center;margin:auto;">No messages yet. Coordinate pickup with ${escapeHtml(peerName)}!</p>`;
        return;
      }

      box.innerHTML = messages
        .map((m) => {
          const isMine = Number(m.senderId) === Number(user.id);
          const timeText = m.timestamp
            ? new Date(m.timestamp).toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" })
            : "";
          return `
            <div class="chat-bubble ${isMine ? "mine" : "theirs"}">
              <div>${linkifyMapUrl(escapeHtml(m.message))}</div>
              <div class="chat-meta">${isMine ? "You" : escapeHtml(peerName)} • ${timeText}</div>
            </div>
          `;
        })
        .join("");
      box.scrollTop = box.scrollHeight;
    } catch (err) {
      box.innerHTML = `<p class="muted">Unable to load ride chat: ${err.message}</p>`;
    }
  };

  await loadMessages();
  activeRideChatPollTimer = setInterval(loadMessages, 4000);

  document.getElementById("cb-ride-chat-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    const input = document.getElementById("cb-ride-chat-input");
    const text = input.value.trim();
    if (!text) return;

    try {
      await apiRequest("/travel/chat/send", {
        method: "POST",
        body: JSON.stringify({
          bookingId,
          senderId: user.id,
          message: text
        })
      });
      input.value = "";
      await loadMessages();
    } catch (err) {
      showToast(err.message, "error");
    }
  });
}
