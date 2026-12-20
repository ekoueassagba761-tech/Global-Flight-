import { TRANSLATIONS, detectInitialLanguage } from "/js/i18n.js";
import {
  AIRSPACE_HUBS,
  OFFICIAL_AIRPORT_CAMERAS,
  OFFICIAL_ATC_CHANNELS,
  fetchLiveFlights,
  fetchAircraftPhoto,
  fetchCallsignRoute
} from "/js/aviation-api.js";
import { FirebaseWebClient } from "/js/firebase-auth.js";
import { WorldRadarCanvas } from "/js/radar-canvas.js";

const state = {
  lang: detectInitialLanguage(),
  authMode: "signin",
  authStatus: "loading",
  user: null,
  profile: null,
  activeTab: "radar",
  activeHub: AIRSPACE_HUBS[0],
  flights: [],
  sourceName: "",
  selectedFlight: null,
  flightFilter: "all",
  searchQuery: "",
  pinnedIds: new Set(JSON.parse(localStorage.getItem("gf_pinned") || "[]")),
  unitSystem: localStorage.getItem("gf_units") || "AVIATION",
  textSize: localStorage.getItem("gf_textsize") || "standard",
  nearbyCoords: null,
  deferredInstallPrompt: null
};

const firebaseClient = new FirebaseWebClient();
let radarCanvas = null;

function t(key) {
  return TRANSLATIONS[state.lang]?.[key] || TRANSLATIONS.en[key] || key;
}

function applyTextSize() {
  document.body.classList.remove("text-large", "text-xlarge");
  if (state.textSize === "large") document.body.classList.add("text-large");
  if (state.textSize === "xlarge") document.body.classList.add("text-xlarge");
}

function showEl(el, show) {
  el.classList.toggle("hidden", !show);
}

function setBanner(el, msg) {
  el.textContent = msg || "";
  showEl(el, Boolean(msg));
}

function formatAltitude(meters) {
  if (state.unitSystem === "METRIC") return `${Math.round(meters)} m`;
  return `${Math.round(meters * 3.28084).toLocaleString()} ft`;
}

function formatSpeed(mps) {
  if (state.unitSystem === "METRIC") return `${Math.round(mps * 3.6)} km/h`;
  return `${Math.round(mps * 1.94384)} kt`;
}

function translateStaticText() {
  document.documentElement.lang = state.lang;
  document.getElementById("brand-title").textContent = t("appName");
  document.getElementById("fullscreen-btn").textContent = t("fullscreenToggle");
  document.getElementById("install-pwa-btn").textContent = t("installApp");
  document.getElementById("lang-toggle-btn").textContent = state.lang === "fr" ? "FR • EN" : "EN • FR";

  document.getElementById("auth-kicker").textContent = t("brandKicker");
  document.getElementById("auth-subtitle").textContent = t("brandSubtitle");
  document.getElementById("firebase-config-title").textContent = t("firebaseNotConfiguredTitle");
  document.getElementById("firebase-config-body").textContent = t("firebaseNotConfiguredBody");

  document.getElementById("tab-signin").textContent = t("tabSignIn");
  document.getElementById("tab-register").textContent = t("tabRegister");
  document.getElementById("label-fullname").textContent = t("fullNameLabel");
  document.getElementById("label-username").textContent = t("usernameLabel");
  document.getElementById("label-email").textContent = t("emailLabel");
  document.getElementById("label-password").textContent = t("passwordLabel");
  document.getElementById("label-confirm").textContent = t("confirmPasswordLabel");
  document.getElementById("terms-prefix").textContent = t("acceptTermsPrefix");
  document.getElementById("open-terms-link").textContent = t("acceptTermsLink");
  document.getElementById("auth-submit-btn").textContent =
    state.authMode === "signin" ? t("signInCta") : t("registerCta");
  document.getElementById("forgot-password-btn").textContent = t("forgotPassword");
  document.getElementById("or-divider").textContent = t("orDivider");
  document.getElementById("google-signin-btn").textContent = t("googleSignInCta");

  document.getElementById("verify-title").textContent = t("verifyTitle");
  document.getElementById("verify-subtitle").textContent = t("verifySubtitle");
  document.getElementById("check-verify-btn").textContent = t("checkVerification");
  document.getElementById("resend-verify-btn").textContent = t("resendVerification");
  document.getElementById("verify-signout-btn").textContent = t("signOut");

  document.getElementById("radar-refresh-btn").textContent = t("refreshRadar");
  document.getElementById("flight-search-input").placeholder = t("searchPlaceholder");
  document.getElementById("live-cameras-heading").textContent = t("liveCamerasSection");
  document.getElementById("atc-radio-heading").textContent = t("atcRadioSection");
  document.getElementById("watchlist-empty-text").textContent = t("watchlistEmpty");

  document.getElementById("profile-heading").textContent = t("profileTitle");
  document.getElementById("profile-sync-badge").textContent = t("profileCloudSynced");
  document.getElementById("profile-signout-btn").textContent = t("signOut");
  document.getElementById("label-prof-name").textContent = t("fullNameLabel");
  document.getElementById("label-prof-callsign").textContent = t("profileCallsign");
  document.getElementById("label-prof-airport").textContent = t("profileHomeAirport");
  document.getElementById("label-prof-role").textContent = t("profileRole");
  document.getElementById("label-prof-units").textContent = t("profileUnits");
  document.getElementById("opt-units-aviation").textContent = t("unitsAviation");
  document.getElementById("opt-units-metric").textContent = t("unitsMetric");
  document.getElementById("label-prof-textsize").textContent = t("textSizeLabel");
  document.getElementById("opt-text-std").textContent = t("textStandard");
  document.getElementById("opt-text-lg").textContent = t("textLarge");
  document.getElementById("opt-text-xl").textContent = t("textExtraLarge");
  document.getElementById("label-prof-bio").textContent = t("profileBio");
  document.getElementById("profile-save-btn").textContent = t("profileSave");

  document.getElementById("share-section-title").textContent = t("shareProfileTitle");
  document.getElementById("share-privacy-note").textContent = t("shareNoPrivateInfo");
  document.getElementById("site-url-display").textContent = window.location.origin;
  document.getElementById("copy-site-url-btn").textContent = t("copyLinkCta");
  document.getElementById("share-profile-btn").textContent = t("shareProfileCta");
  document.getElementById("share-site-btn").textContent = t("shareSiteCta");

  document.getElementById("terms-modal-title").textContent = t("termsModalTitle");
  document.getElementById("terms-modal-body").textContent = t("termsModalBody");
  document.getElementById("terms-close-btn").textContent = t("close");

  renderNav();
  renderHubChips();
  renderFlightFilters();
  renderLiveDirectories();
  renderFlightsList();
  renderWatchlist();
  if (state.selectedFlight) renderDetailDrawer(state.selectedFlight);
}

function renderNav() {
  const items = [
    { id: "radar", icon: "📡", label: t("navRadar") },
    { id: "flights", icon: "✈", label: t("navFlights") },
    { id: "live", icon: "📺", label: t("navLive") },
    { id: "watchlist", icon: "★", label: `${t("navWatchlist")} (${state.pinnedIds.size})` },
    { id: "profile", icon: "👤", label: t("navProfile") }
  ];

  for (const containerId of ["nav-rail", "bottom-nav"]) {
    const container = document.getElementById(containerId);
    container.replaceChildren();
    for (const item of items) {
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = `nav-btn${state.activeTab === item.id ? " active" : ""}`;
      const ico = document.createElement("span");
      ico.textContent = item.icon;
      const lbl = document.createElement("span");
      lbl.textContent = item.label;
      btn.append(ico, lbl);
      btn.addEventListener("click", () => switchTab(item.id));
      container.appendChild(btn);
    }
  }
}

function switchTab(tabId) {
  state.activeTab = tabId;
  for (const id of ["radar", "flights", "live", "watchlist", "profile"]) {
    showEl(document.getElementById(`view-${id}`), id === tabId);
  }
  renderNav();
  if (tabId === "radar" && radarCanvas) {
    radarCanvas.resize();
  }
}

function renderHubChips() {
  const container = document.getElementById("hub-chips");
  container.replaceChildren();
  for (const hub of AIRSPACE_HUBS) {
    const btn = document.createElement("button");
    btn.type = "button";
    btn.className = `chip${state.activeHub.id === hub.id ? " active" : ""}`;
    btn.textContent = t(hub.labelKey);
    btn.addEventListener("click", () => selectHub(hub));
    container.appendChild(btn);
  }
}

function selectHub(hub) {
  state.activeHub = hub;
  renderHubChips();
  if (hub.id === "nearby" && navigator.geolocation) {
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        state.nearbyCoords = { lat: pos.coords.latitude, lon: pos.coords.longitude };
        radarCanvas?.focusOn(pos.coords.latitude, pos.coords.longitude, 5.2);
        refreshRadar();
      },
      () => {
        radarCanvas?.focusOn(hub.center[0], hub.center[1], hub.zoom);
        refreshRadar();
      }
    );
  } else {
    radarCanvas?.focusOn(hub.center[0], hub.center[1], hub.zoom);
    refreshRadar();
  }
}

async function refreshRadar() {
  const errorEl = document.getElementById("radar-error-banner");
  const countPill = document.getElementById("radar-count-pill");
  const sourcePill = document.getElementById("radar-source-pill");
  const emergencyPill = document.getElementById("radar-emergency-pill");

  setBanner(errorEl, "");
  countPill.textContent = t("loadingRadar");
  try {
    const { flights, source } = await fetchLiveFlights(state.activeHub, state.nearbyCoords);
    state.flights = flights;
    state.sourceName = source;
    countPill.textContent = `${flights.length} ${t("liveCountSuffix")}`;
    sourcePill.textContent = `${t("sourceLabel")}: ${source}`;

    const emergencyCount = flights.filter((f) => f.squawk === "7700").length;
    if (emergencyCount > 0) {
      emergencyPill.textContent = `${t("emergencyAlertBadge")} (${emergencyCount})`;
      showEl(emergencyPill, true);
    } else {
      showEl(emergencyPill, false);
    }

    radarCanvas?.setState({
      flights,
      selectedIcao: state.selectedFlight?.icao24 || null,
      pinnedIds: state.pinnedIds
    });
    renderFlightsList();
    renderWatchlist();
  } catch (err) {
    countPill.textContent = `0 ${t("liveCountSuffix")}`;
    setBanner(errorEl, `${t("radarErrorHint")} (${err.message || ""})`);
  }
}

function renderFlightFilters() {
  const filters = [
    { id: "all", label: t("filterAll") },
    { id: "airborne", label: t("filterAirborne") },
    { id: "ground", label: t("filterGround") },
    { id: "emergency", label: t("filterEmergency") }
  ];
  const container = document.getElementById("flight-filter-chips");
  container.replaceChildren();
  for (const f of filters) {
    const btn = document.createElement("button");
    btn.type = "button";
    btn.className = `chip${state.flightFilter === f.id ? " active" : ""}`;
    btn.textContent = f.label;
    btn.addEventListener("click", () => {
      state.flightFilter = f.id;
      renderFlightFilters();
      renderFlightsList();
    });
    container.appendChild(btn);
  }
}

function buildFlightCard(flight) {
  const card = document.createElement("article");
  card.className = "card flight-card";

  const top = document.createElement("div");
  top.style.display = "flex";
  top.style.justifyContent = "space-between";
  top.style.alignItems = "center";

  const cs = document.createElement("strong");
  cs.className = "mono";
  cs.textContent = flight.callsign;

  const badge = document.createElement("span");
  const isEmergency = flight.squawk === "7700";
  badge.className = `badge ${isEmergency ? "badge-red" : flight.onGround ? "badge-cyan" : "badge-green"}`;
  badge.textContent = isEmergency ? "SQUAWK 7700" : flight.onGround ? t("statusGround") : t("statusAirborne");
  top.append(cs, badge);

  const meta = document.createElement("div");
  meta.style.color = "var(--text-muted)";
  meta.style.fontSize = "0.86rem";
  meta.textContent = `${flight.icao24.toUpperCase()} • ${flight.originCountry}`;

  const metrics = document.createElement("div");
  metrics.className = "mono";
  metrics.style.fontSize = "0.84rem";
  metrics.textContent = `${formatAltitude(flight.altitudeMeters)} • ${formatSpeed(flight.velocityMps)} • ${Math.round(flight.trueTrackDeg)}°`;

  card.append(top, meta, metrics);
  card.addEventListener("click", () => openFlightDetail(flight));
  return card;
}

function renderFlightsList() {
  const grid = document.getElementById("flights-grid");
  grid.replaceChildren();
  const q = state.searchQuery.trim().toLowerCase();
  const filtered = state.flights.filter((f) => {
    if (state.flightFilter === "airborne" && f.onGround) return false;
    if (state.flightFilter === "ground" && !f.onGround) return false;
    if (state.flightFilter === "emergency" && f.squawk !== "7700") return false;
    if (!q) return true;
    return (
      f.callsign.toLowerCase().includes(q) ||
      f.icao24.toLowerCase().includes(q) ||
      f.originCountry.toLowerCase().includes(q)
    );
  });

  if (filtered.length === 0) {
    const empty = document.createElement("div");
    empty.className = "card";
    empty.textContent = t("noFlightsMatch");
    grid.appendChild(empty);
    return;
  }

  for (const flight of filtered.slice(0, 90)) {
    grid.appendChild(buildFlightCard(flight));
  }
}

function renderWatchlist() {
  const pinnedFlights = state.flights.filter((f) => state.pinnedIds.has(f.icao24));
  const emptyCard = document.getElementById("watchlist-empty-card");
  const grid = document.getElementById("watchlist-grid");
  grid.replaceChildren();
  showEl(emptyCard, pinnedFlights.length === 0);
  for (const flight of pinnedFlights) {
    grid.appendChild(buildFlightCard(flight));
  }
}

function renderLiveDirectories() {
  const camGrid = document.getElementById("live-cameras-grid");
  camGrid.replaceChildren();
  for (const cam of OFFICIAL_AIRPORT_CAMERAS) {
    const card = document.createElement("article");
    card.className = "card";
    const title = document.createElement("strong");
    title.textContent = `${cam.icao} — ${cam.airport}`;
    const sub = document.createElement("span");
    sub.style.color = "var(--text-muted)";
    sub.style.fontSize = "0.88rem";
    sub.textContent = cam.country;
    const link = document.createElement("a");
    link.className = "btn btn-sm";
    link.href = cam.portalUrl;
    link.target = "_blank";
    link.rel = "noopener noreferrer";
    link.textContent = t("openOfficialPortal");
    card.append(title, sub, link);
    camGrid.appendChild(card);
  }

  const radioGrid = document.getElementById("atc-radio-grid");
  radioGrid.replaceChildren();
  for (const ch of OFFICIAL_ATC_CHANNELS) {
    const card = document.createElement("article");
    card.className = "card";
    const title = document.createElement("strong");
    title.textContent = `${ch.icao} — ${ch.title}`;
    const freq = document.createElement("span");
    freq.className = "mono";
    freq.style.color = "var(--cyan)";
    freq.style.fontSize = "0.86rem";
    freq.textContent = ch.freq;
    const link = document.createElement("a");
    link.className = "btn btn-sm";
    link.href = ch.portalUrl;
    link.target = "_blank";
    link.rel = "noopener noreferrer";
    link.textContent = t("openOfficialPortal");
    card.append(title, freq, link);
    radioGrid.appendChild(card);
  }
}

async function openFlightDetail(flight) {
  state.selectedFlight = flight;
  radarCanvas?.setState({ selectedIcao: flight?.icao24 || null });
  if (!flight) {
    showEl(document.getElementById("flight-detail-drawer"), false);
    return;
  }
  await renderDetailDrawer(flight);
}

async function renderDetailDrawer(flight) {
  const drawer = document.getElementById("flight-detail-drawer");
  showEl(drawer, true);
  document.getElementById("detail-callsign").textContent = flight.callsign;
  document.getElementById("detail-icao").textContent = `${flight.icao24.toUpperCase()} • ${flight.originCountry}`;

  const pinBtn = document.getElementById("detail-pin-btn");
  const isPinned = state.pinnedIds.has(flight.icao24);
  pinBtn.textContent = isPinned ? t("unpinFlight") : t("pinFlight");

  const metricsGrid = document.getElementById("detail-metrics-grid");
  metricsGrid.replaceChildren();
  const metricPairs = [
    [t("altitude"), formatAltitude(flight.altitudeMeters)],
    [t("speed"), formatSpeed(flight.velocityMps)],
    [t("heading"), `${Math.round(flight.trueTrackDeg)}°`],
    [t("squawk"), flight.squawk || "—"]
  ];
  for (const [k, v] of metricPairs) {
    const box = document.createElement("div");
    box.style.padding = "8px 10px";
    box.style.borderRadius = "10px";
    box.style.background = "rgba(7,11,20,0.65)";
    const lbl = document.createElement("div");
    lbl.style.fontSize = "0.75rem";
    lbl.style.color = "var(--text-muted)";
    lbl.textContent = k;
    const val = document.createElement("div");
    val.className = "mono";
    val.style.fontWeight = "700";
    val.textContent = v;
    box.append(lbl, val);
    metricsGrid.appendChild(box);
  }

  const photoContainer = document.getElementById("detail-photo-container");
  photoContainer.replaceChildren();
  const loadingMsg = document.createElement("div");
  loadingMsg.style.color = "var(--text-muted)";
  loadingMsg.style.fontSize = "0.86rem";
  loadingMsg.textContent = t("aircraftPhotoLoading");
  photoContainer.appendChild(loadingMsg);

  const routeBox = document.getElementById("detail-route-box");
  routeBox.textContent = t("routeLoading");

  const [photo, route] = await Promise.all([
    fetchAircraftPhoto(flight.icao24, flight.registration),
    fetchCallsignRoute(flight.callsign, flight.icao24)
  ]);

  if (state.selectedFlight?.icao24 !== flight.icao24) return;

  photoContainer.replaceChildren();
  if (photo) {
    const img = document.createElement("img");
    img.className = "aircraft-photo";
    img.src = photo.imageUrl;
    img.alt = flight.callsign;
    const caption = document.createElement("div");
    caption.style.display = "flex";
    caption.style.justifyContent = "space-between";
    caption.style.fontSize = "0.78rem";
    caption.style.color = "var(--text-muted)";
    caption.style.marginTop = "6px";
    const credit = document.createElement("span");
    credit.textContent = `${t("aircraftPhotoCredit")} ${photo.photographer}`;
    const srcLink = document.createElement("a");
    srcLink.href = photo.link;
    srcLink.target = "_blank";
    srcLink.rel = "noopener noreferrer";
    srcLink.style.color = "var(--cyan)";
    srcLink.textContent = t("aircraftPhotoSource");
    caption.append(credit, srcLink);
    photoContainer.append(img, caption);
  } else {
    const none = document.createElement("div");
    none.style.color = "var(--text-muted)";
    none.style.fontSize = "0.85rem";
    none.textContent = t("aircraftPhotoUnavailable");
    photoContainer.appendChild(none);
  }

  if (route) {
    routeBox.textContent = `${t("routeLabel")}: ${route.origin} → ${route.destination}`;
  } else {
    routeBox.textContent = t("routeUnavailable");
  }
}

function populateProfileForm() {
  const p = state.profile || {};
  document.getElementById("prof-displayname").value = p.displayName || state.user?.displayName || "";
  document.getElementById("prof-callsign").value = p.callsign || "";
  document.getElementById("prof-airport").value = p.homeAirport || "";
  document.getElementById("prof-role").value = p.role || "SPOTTER";
  document.getElementById("prof-units").value = p.preferredUnitSystem || state.unitSystem;
  document.getElementById("prof-textsize").value = state.textSize;
  document.getElementById("prof-bio").value = p.bio || "";
}

function handleAuthStateUpdate({ status, user, profile }) {
  state.authStatus = status;
  state.user = user;
  state.profile = profile;

  const authGate = document.getElementById("auth-gate");
  const appMain = document.getElementById("app-main");
  const formsPanel = document.getElementById("auth-forms-panel");
  const verifyPanel = document.getElementById("verify-panel");
  const configBanner = document.getElementById("firebase-config-banner");

  showEl(configBanner, status === "not_configured");

  if (status === "authenticated") {
    showEl(authGate, false);
    showEl(appMain, true);
    if (profile?.preferredUnitSystem) {
      state.unitSystem = profile.preferredUnitSystem;
      localStorage.setItem("gf_units", state.unitSystem);
    }
    populateProfileForm();
    if (!radarCanvas) {
      radarCanvas = new WorldRadarCanvas(document.getElementById("radar-canvas"), openFlightDetail);
    }
    radarCanvas.resize();
    refreshRadar();
  } else {
    showEl(authGate, true);
    showEl(appMain, false);
    showEl(formsPanel, status !== "verification_required");
    showEl(verifyPanel, status === "verification_required");
  }
}

function bindAuthUI() {
  const tabSignin = document.getElementById("tab-signin");
  const tabRegister = document.getElementById("tab-register");
  const fullNameGroup = document.getElementById("field-fullname-group");
  const usernameGroup = document.getElementById("field-username-group");
  const confirmGroup = document.getElementById("field-confirm-group");
  const termsRow = document.getElementById("terms-row");
  const forgotBtn = document.getElementById("forgot-password-btn");
  const errBanner = document.getElementById("auth-error-banner");
  const okBanner = document.getElementById("auth-success-banner");

  function setAuthMode(mode) {
    state.authMode = mode;
    tabSignin.classList.toggle("active", mode === "signin");
    tabRegister.classList.toggle("active", mode === "register");
    showEl(fullNameGroup, mode === "register");
    showEl(usernameGroup, mode === "register");
    showEl(confirmGroup, mode === "register");
    showEl(termsRow, mode === "register");
    showEl(forgotBtn, mode === "signin");
    setBanner(errBanner, "");
    setBanner(okBanner, "");
    translateStaticText();
  }

  tabSignin.addEventListener("click", () => setAuthMode("signin"));
  tabRegister.addEventListener("click", () => setAuthMode("register"));

  document.getElementById("auth-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    setBanner(errBanner, "");
    setBanner(okBanner, "");
    if (!firebaseClient.configured) {
      setBanner(errBanner, t("firebaseNotConfiguredBody"));
      return;
    }

    const email = document.getElementById("input-email").value.trim();
    const password = document.getElementById("input-password").value;
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
      setBanner(errBanner, t("errInvalidEmail"));
      return;
    }

    try {
      if (state.authMode === "signin") {
        await firebaseClient.signInEmail(email, password);
      } else {
        const fullName = document.getElementById("input-fullname").value.trim();
        const username = document.getElementById("input-username").value.trim().toLowerCase();
        const confirm = document.getElementById("input-confirm-password").value;
        const accepted = document.getElementById("input-terms").checked;

        if (fullName.length < 2 || fullName.length > 60) {
          setBanner(errBanner, t("errFullName"));
          return;
        }
        if (!/^[a-z0-9_]{3,24}$/.test(username)) {
          setBanner(errBanner, t("errUsername"));
          return;
        }
        if (
          password.length < 8 ||
          !/[A-Z]/.test(password) ||
          !/[a-z]/.test(password) ||
          !/[0-9]/.test(password) ||
          !/[^A-Za-z0-9]/.test(password)
        ) {
          setBanner(errBanner, t("errPasswordPolicy"));
          return;
        }
        if (password !== confirm) {
          setBanner(errBanner, t("errPasswordMismatch"));
          return;
        }
        if (!accepted) {
          setBanner(errBanner, t("errAcceptTerms"));
          return;
        }
        await firebaseClient.registerEmail({ fullName, username, email, password });
      }
    } catch (err) {
      setBanner(errBanner, err.message || "Authentication error");
    }
  });

  document.getElementById("forgot-password-btn").addEventListener("click", async () => {
    setBanner(errBanner, "");
    const email = document.getElementById("input-email").value.trim();
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
      setBanner(errBanner, t("errInvalidEmail"));
      return;
    }
    try {
      await firebaseClient.sendPasswordReset(email);
      setBanner(okBanner, t("resetSent"));
    } catch (err) {
      setBanner(errBanner, err.message);
    }
  });

  document.getElementById("google-signin-btn").addEventListener("click", async () => {
    setBanner(errBanner, "");
    if (!firebaseClient.configured) {
      setBanner(errBanner, t("firebaseNotConfiguredBody"));
      return;
    }
    try {
      await firebaseClient.signInGoogle();
    } catch (err) {
      setBanner(errBanner, err.message);
    }
  });

  document.getElementById("check-verify-btn").addEventListener("click", async () => {
    const user = await firebaseClient.reloadUser();
    if (user?.emailVerified) {
      const profile = await firebaseClient.loadUserProfile(user.uid);
      handleAuthStateUpdate({ status: "authenticated", user, profile });
    }
  });

  document.getElementById("resend-verify-btn").addEventListener("click", async () => {
    await firebaseClient.resendVerification();
    setBanner(okBanner, t("verifySubtitle"));
  });

  document.getElementById("verify-signout-btn").addEventListener("click", () => firebaseClient.signOut());
  document.getElementById("open-terms-link").addEventListener("click", (e) => {
    e.preventDefault();
    showEl(document.getElementById("terms-modal"), true);
  });
  document.getElementById("terms-close-btn").addEventListener("click", () => {
    showEl(document.getElementById("terms-modal"), false);
  });
}

function bindAppUI() {
  document.getElementById("lang-toggle-btn").addEventListener("click", () => {
    state.lang = state.lang === "fr" ? "en" : "fr";
    localStorage.setItem("gf_lang", state.lang);
    translateStaticText();
  });

  document.getElementById("fullscreen-btn").addEventListener("click", async () => {
    if (!document.fullscreenElement) {
      await document.documentElement.requestFullscreen?.().catch(() => {});
    } else {
      await document.exitFullscreen?.().catch(() => {});
    }
  });

  window.addEventListener("beforeinstallprompt", (e) => {
    e.preventDefault();
    state.deferredInstallPrompt = e;
    showEl(document.getElementById("install-pwa-btn"), true);
  });

  document.getElementById("install-pwa-btn").addEventListener("click", async () => {
    if (!state.deferredInstallPrompt) return;
    state.deferredInstallPrompt.prompt();
    await state.deferredInstallPrompt.userChoice;
    state.deferredInstallPrompt = null;
    showEl(document.getElementById("install-pwa-btn"), false);
  });

  document.getElementById("radar-refresh-btn").addEventListener("click", refreshRadar);
  document.getElementById("flight-search-input").addEventListener("input", (e) => {
    state.searchQuery = e.target.value || "";
    renderFlightsList();
  });

  document.getElementById("detail-close-btn").addEventListener("click", () => openFlightDetail(null));
  document.getElementById("detail-pin-btn").addEventListener("click", () => {
    if (!state.selectedFlight) return;
    const id = state.selectedFlight.icao24;
    if (state.pinnedIds.has(id)) state.pinnedIds.delete(id);
    else state.pinnedIds.add(id);
    localStorage.setItem("gf_pinned", JSON.stringify([...state.pinnedIds]));
    renderDetailDrawer(state.selectedFlight);
    renderNav();
    renderWatchlist();
    radarCanvas?.setState({ pinnedIds: state.pinnedIds });
  });

  document.getElementById("profile-signout-btn").addEventListener("click", () => firebaseClient.signOut());

  document.getElementById("profile-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    if (!state.user) return;
    const units = document.getElementById("prof-units").value;
    const textSize = document.getElementById("prof-textsize").value;
    state.unitSystem = units;
    state.textSize = textSize;
    localStorage.setItem("gf_units", units);
    localStorage.setItem("gf_textsize", textSize);
    applyTextSize();

    await firebaseClient.saveUserProfile(state.user.uid, {
      displayName: document.getElementById("prof-displayname").value,
      callsign: document.getElementById("prof-callsign").value,
      homeAirport: document.getElementById("prof-airport").value,
      role: document.getElementById("prof-role").value,
      preferredUnitSystem: units,
      bio: document.getElementById("prof-bio").value
    });
    state.profile = firebaseClient.profile;
    setBanner(document.getElementById("profile-status-banner"), t("profileSaved"));
    renderFlightsList();
  });

  const shareBanner = document.getElementById("share-feedback-banner");
  document.getElementById("copy-site-url-btn").addEventListener("click", async () => {
    await navigator.clipboard?.writeText(window.location.origin);
    setBanner(shareBanner, t("linkCopied"));
  });

  document.getElementById("share-profile-btn").addEventListener("click", async () => {
    const p = state.profile || {};
    const name = p.displayName || state.user?.displayName || "Aviator";
    const handle = p.username ? ` (@${p.username})` : "";
    const callsign = p.callsign ? `\nCallsign: ${p.callsign}` : "";
    const airport = p.homeAirport ? `\nHome Airport: ${p.homeAirport}` : "";
    const text = `Global Flight Tracking — ${name}${handle}${callsign}${airport}\n${window.location.origin}`;
    if (navigator.share) {
      await navigator.share({ title: `Global Flight • ${name}`, text, url: window.location.origin }).catch(() => {});
    } else {
      await navigator.clipboard?.writeText(text);
      setBanner(shareBanner, t("linkCopied"));
    }
  });

  document.getElementById("share-site-btn").addEventListener("click", async () => {
    const text = `Global Flight Tracking — ${window.location.origin}`;
    if (navigator.share) {
      await navigator.share({ title: "Global Flight Tracking", text, url: window.location.origin }).catch(() => {});
    } else {
      await navigator.clipboard?.writeText(window.location.origin);
      setBanner(shareBanner, t("linkCopied"));
    }
  });
}

applyTextSize();
translateStaticText();
bindAuthUI();
bindAppUI();

if ("serviceWorker" in navigator) {
  navigator.serviceWorker.register("/sw.js").catch(() => {});
}

firebaseClient.init(handleAuthStateUpdate);
