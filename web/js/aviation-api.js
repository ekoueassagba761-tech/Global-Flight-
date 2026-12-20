export const AIRSPACE_HUBS = [
  { id: "global", labelKey: "hubGlobal", bounds: { lamin: -60, lomin: -175, lamax: 72, lomax: 175 }, center: [24, 10], zoom: 1 },
  { id: "europe", labelKey: "hubEurope", bounds: { lamin: 35, lomin: -12, lamax: 62, lomax: 30 }, center: [48.5, 8], zoom: 3.4 },
  { id: "north_america", labelKey: "hubNorthAmerica", bounds: { lamin: 22, lomin: -130, lamax: 56, lomax: -60 }, center: [39, -95], zoom: 2.8 },
  { id: "middle_east", labelKey: "hubMiddleEast", bounds: { lamin: 12, lomin: 32, lamax: 42, lomax: 64 }, center: [26, 48], zoom: 3.6 },
  { id: "asia_pacific", labelKey: "hubAsiaPacific", bounds: { lamin: -40, lomin: 95, lamax: 50, lomax: 155 }, center: [22, 122], zoom: 2.5 },
  { id: "africa", labelKey: "hubAfrica", bounds: { lamin: -36, lomin: -20, lamax: 38, lomax: 52 }, center: [6, 18], zoom: 2.5 },
  { id: "nearby", labelKey: "hubNearby", bounds: null, center: [48.85, 2.35], zoom: 4.5 },
  { id: "emergency", labelKey: "hubEmergency", bounds: null, center: [20, 0], zoom: 1.2 }
];

export const OFFICIAL_AIRPORT_CAMERAS = [
  { icao: "LSZH", airport: "Zurich Airport", country: "Switzerland", portalUrl: "https://www.zurich-airport.com/passengers-and-visitors/airport-experience/webcams" },
  { icao: "LFPG", airport: "Paris Charles de Gaulle", country: "France", portalUrl: "https://www.parisaeroport.fr/en" },
  { icao: "EGLL", airport: "London Heathrow", country: "United Kingdom", portalUrl: "https://airportwebcams.net/london-heathrow-webcam-live/" },
  { icao: "EHAM", airport: "Amsterdam Schiphol", country: "Netherlands", portalUrl: "https://airportwebcams.net/amsterdam-schiphol-live-webcam/" },
  { icao: "EDDF", airport: "Frankfurt Airport", country: "Germany", portalUrl: "https://www.frankfurt-airport.com/en.html" },
  { icao: "KJFK", airport: "New York JFK", country: "United States", portalUrl: "https://airportwebcams.net/new-york-jfk-live-webcam/" },
  { icao: "KLAX", airport: "Los Angeles International", country: "United States", portalUrl: "https://airportwebcams.net/los-angeles-lax-live-stream/" },
  { icao: "RJTT", airport: "Tokyo Haneda", country: "Japan", portalUrl: "https://airportwebcams.net/tokyo-haneda-airport-live-webcam/" },
  { icao: "OMDB", airport: "Dubai International", country: "UAE", portalUrl: "https://www.dubaiairports.ae/" },
  { icao: "GMMN", airport: "Casablanca Mohammed V", country: "Morocco", portalUrl: "https://www.onda.ma/en/" },
  { icao: "WSSS", airport: "Singapore Changi", country: "Singapore", portalUrl: "https://www.changiairport.com/" }
];

export const OFFICIAL_ATC_CHANNELS = [
  { icao: "121.500", title: "International Aviation Guard & Emergency", freq: "121.500 MHz", portalUrl: "https://www.icao.int/" },
  { icao: "LFPG", title: "Paris CDG Tower & Approach Directory", freq: "118.100 / 120.900 MHz", portalUrl: "https://www.sia.aviation-civile.gouv.fr/" },
  { icao: "EGLL", title: "London Heathrow / NATS UK Airspace", freq: "118.500 / 120.400 MHz", portalUrl: "https://www.nats.aero/" },
  { icao: "KJFK", title: "New York JFK Tower / TRACON", freq: "119.100 / 125.700 MHz", portalUrl: "https://www.liveatc.net/search/?icao=KJFK" },
  { icao: "KLAX", title: "Los Angeles LAX North & South Tower", freq: "120.950 / 133.900 MHz", portalUrl: "https://www.liveatc.net/search/?icao=KLAX" },
  { icao: "LSZH", title: "Zurich Tower & Arrival", freq: "118.100 MHz", portalUrl: "https://www.liveatc.net/search/?icao=LSZH" },
  { icao: "RJTT", title: "Tokyo Haneda Tower", freq: "118.100 MHz", portalUrl: "https://www.liveatc.net/search/?icao=RJTT" },
  { icao: "EDDF", title: "Frankfurt / DFS Air Traffic Portal", freq: "119.900 MHz", portalUrl: "https://www.dfs.de/" }
];

function normalizeOpenSkyStates(states) {
  if (!Array.isArray(states)) return [];
  const results = [];
  for (const row of states) {
    if (!Array.isArray(row) || row.length < 15) continue;
    const lat = Number(row[6]);
    const lon = Number(row[5]);
    if (!Number.isFinite(lat) || !Number.isFinite(lon)) continue;
    const icao24 = String(row[0] || "").trim().toLowerCase();
    if (!icao24) continue;
    const rawCallsign = String(row[1] || "").trim().toUpperCase();
    const callsign = rawCallsign || icao24.toUpperCase();
    const alt = Number.isFinite(Number(row[13]))
      ? Number(row[13])
      : (Number.isFinite(Number(row[7])) ? Number(row[7]) : 0);
    results.push({
      icao24,
      callsign,
      originCountry: String(row[2] || "Unknown"),
      latitude: lat,
      longitude: lon,
      altitudeMeters: alt,
      velocityMps: Number.isFinite(Number(row[9])) ? Number(row[9]) : 0,
      trueTrackDeg: Number.isFinite(Number(row[10])) ? Number(row[10]) : 0,
      verticalRateMps: Number.isFinite(Number(row[11])) ? Number(row[11]) : 0,
      onGround: Boolean(row[8]),
      squawk: row[14] ? String(row[14]).trim() : "",
      registration: "",
      aircraftTypeCode: "",
      aircraftModelName: ""
    });
    if (results.length >= 450) break;
  }
  return results;
}

function normalizeAdsbLolAircraft(acList) {
  if (!Array.isArray(acList)) return [];
  const results = [];
  for (const item of acList) {
    const lat = Number(item.lat);
    const lon = Number(item.lon);
    if (!Number.isFinite(lat) || !Number.isFinite(lon)) continue;
    const icao24 = String(item.hex || "").trim().toLowerCase();
    if (!icao24) continue;
    const callsign = String(item.flight || "").trim().toUpperCase() || icao24.toUpperCase();
    const altBaro = item.alt_baro === "ground" ? 0 : Number(item.alt_baro || 0) * 0.3048;
    const gsKnots = Number(item.gs || 0);
    results.push({
      icao24,
      callsign,
      originCountry: String(item.r || "ADS-B"),
      latitude: lat,
      longitude: lon,
      altitudeMeters: Number.isFinite(altBaro) ? altBaro : 0,
      velocityMps: Number.isFinite(gsKnots) ? gsKnots * 0.514444 : 0,
      trueTrackDeg: Number.isFinite(Number(item.track)) ? Number(item.track) : 0,
      verticalRateMps: Number.isFinite(Number(item.baro_rate)) ? Number(item.baro_rate) * 0.00508 : 0,
      onGround: item.alt_baro === "ground",
      squawk: item.squawk ? String(item.squawk).trim() : "",
      registration: String(item.r || "").trim().toUpperCase(),
      aircraftTypeCode: String(item.t || "").trim().toUpperCase(),
      aircraftModelName: String(item.desc || "").trim()
    });
    if (results.length >= 450) break;
  }
  return results;
}

export async function fetchLiveFlights(hub, nearbyCoords) {
  if (hub.id === "emergency") {
    const res = await fetch("https://api.adsb.lol/v2/squawk/7700");
    if (!res.ok) throw new Error(`ADSB.lol HTTP ${res.status}`);
    const data = await res.json();
    return { flights: normalizeAdsbLolAircraft(data.ac), source: "adsb.lol (Squawk 7700)" };
  }

  let bounds = hub.bounds;
  if (hub.id === "nearby" && nearbyCoords) {
    bounds = {
      lamin: nearbyCoords.lat - 2.5,
      lomin: nearbyCoords.lon - 3.5,
      lamax: nearbyCoords.lat + 2.5,
      lomax: nearbyCoords.lon + 3.5
    };
  } else if (hub.id === "nearby") {
    bounds = { lamin: 46.3, lomin: -1.0, lamax: 51.3, lomax: 5.8 };
  }

  try {
    const url = bounds
      ? `https://opensky-network.org/api/states/all?lamin=${bounds.lamin}&lomin=${bounds.lomin}&lamax=${bounds.lamax}&lomax=${bounds.lomax}`
      : "https://opensky-network.org/api/states/all?lamin=35&lomin=-12&lamax=60&lomax=28";
    const res = await fetch(url);
    if (!res.ok) throw new Error(`OpenSky HTTP ${res.status}`);
    const data = await res.json();
    const flights = normalizeOpenSkyStates(data.states);
    if (flights.length > 0) {
      return { flights, source: "OpenSky Network ADS-B" };
    }
  } catch {
    // Fall back to ADSB.lol point radius if OpenSky is rate-limited
  }

  const centerLat = bounds ? (bounds.lamin + bounds.lamax) / 2 : 48.85;
  const centerLon = bounds ? (bounds.lomin + bounds.lomax) / 2 : 2.35;
  const distNm = hub.id === "global" ? 250 : 250;
  const fallbackRes = await fetch(`https://api.adsb.lol/v2/point/${centerLat.toFixed(2)}/${centerLon.toFixed(2)}/${distNm}`);
  if (!fallbackRes.ok) throw new Error(`ADSB.lol HTTP ${fallbackRes.status}`);
  const fallbackData = await fallbackRes.json();
  return {
    flights: normalizeAdsbLolAircraft(fallbackData.ac),
    source: "adsb.lol ADS-B"
  };
}

const photoCache = new Map();

export async function fetchAircraftPhoto(icao24, registration = "") {
  const key = `${icao24}:${registration}`;
  if (photoCache.has(key)) return photoCache.get(key);

  const candidates = [];
  if (icao24) {
    candidates.push(`https://api.planespotters.net/pub/photos/hex/${encodeURIComponent(icao24)}`);
  }
  if (registration) {
    candidates.push(`https://api.planespotters.net/pub/photos/reg/${encodeURIComponent(registration)}`);
  }

  for (const url of candidates) {
    try {
      const res = await fetch(url);
      if (!res.ok) continue;
      const data = await res.json();
      const first = data?.photos?.[0];
      if (first?.thumbnail_large?.src || first?.thumbnail?.src) {
        const result = {
          imageUrl: first.thumbnail_large?.src || first.thumbnail?.src,
          photographer: first.photographer || "Planespotters",
          link: first.link || "https://www.planespotters.net/"
        };
        photoCache.set(key, result);
        return result;
      }
    } catch {
      // Ignore network/CORS errors and try next lookup
    }
  }
  photoCache.set(key, null);
  return null;
}

const routeCache = new Map();

export async function fetchCallsignRoute(callsign, icao24) {
  const cleanCallsign = String(callsign || "").trim();
  const key = `${cleanCallsign}:${icao24}`;
  if (routeCache.has(key)) return routeCache.get(key);
  try {
    if (cleanCallsign && cleanCallsign !== icao24.toUpperCase()) {
      const res = await fetch(`https://api.adsbdb.com/v0/callsign/${encodeURIComponent(cleanCallsign)}`);
      if (res.ok) {
        const json = await res.json();
        const route = json?.response?.flightroute;
        if (route?.origin && route?.destination) {
          const info = {
            origin: `${route.origin.icao_code || ""} (${route.origin.municipality || route.origin.name || ""})`.trim(),
            destination: `${route.destination.icao_code || ""} (${route.destination.municipality || route.destination.name || ""})`.trim(),
            airline: route.airline?.name || ""
          };
          routeCache.set(key, info);
          return info;
        }
      }
    }
  } catch {
    // Public route lookup unavailable
  }
  routeCache.set(key, null);
  return null;
}
