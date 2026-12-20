const COASTLINE_POLYGONS = [
  // North America
  [[-168, 66], [-152, 70], [-130, 70], [-95, 72], [-78, 64], [-64, 60], [-56, 52], [-66, 44], [-75, 35], [-81, 25], [-90, 29], [-97, 26], [-96, 18], [-84, 10], [-78, 8], [-87, 14], [-105, 20], [-115, 32], [-124, 42], [-130, 54], [-152, 60], [-168, 66]],
  // South America
  [[-78, 9], [-71, 12], [-61, 10], [-50, 1], [-35, -6], [-38, -14], [-48, -26], [-56, -35], [-66, -45], [-69, -54], [-74, -52], [-72, -36], [-71, -18], [-81, -5], [-78, 9]],
  // Europe
  [[-9, 37], [-9, 43], [-2, 43], [-4, 48], [2, 51], [8, 54], [6, 60], [18, 69], [32, 70], [44, 67], [58, 68], [58, 52], [44, 46], [30, 46], [28, 41], [23, 37], [16, 38], [12, 42], [6, 43], [0, 39], [-5, 36], [-9, 37]],
  // Africa
  [[-17, 15], [-13, 28], [-6, 36], [10, 37], [24, 32], [33, 31], [43, 12], [51, 12], [41, -2], [39, -12], [33, -26], [20, -35], [14, -22], [12, -6], [9, 4], [-8, 5], [-17, 15]],
  // Asia
  [[28, 41], [42, 42], [54, 45], [64, 68], [105, 75], [170, 66], [162, 54], [142, 52], [130, 42], [122, 31], [116, 22], [108, 12], [103, 2], [98, 16], [88, 22], [78, 8], [68, 24], [56, 26], [44, 13], [35, 30], [28, 41]],
  // Australia
  [[114, -22], [130, -12], [142, -11], [153, -26], [150, -37], [138, -36], [124, -34], [114, -33], [114, -22]]
];

export class WorldRadarCanvas {
  constructor(canvas, onSelectFlight) {
    this.canvas = canvas;
    this.ctx = canvas.getContext("2d");
    this.onSelectFlight = onSelectFlight;
    this.flights = [];
    this.selectedIcao = null;
    this.pinnedIds = new Set();
    this.panX = 0;
    this.panY = 0;
    this.zoom = 1.15;
    this.hitTargets = [];
    this.dragging = false;
    this.lastPtr = null;
    this.movedDistance = 0;

    this.resizeObserver = new ResizeObserver(() => this.resize());
    this.resizeObserver.observe(canvas);
    this.bindEvents();
    this.resize();
  }

  resize() {
    const dpr = Math.min(window.devicePixelRatio || 1, 2);
    const rect = this.canvas.getBoundingClientRect();
    this.width = Math.max(300, rect.width);
    this.height = Math.max(240, rect.height);
    this.canvas.width = Math.floor(this.width * dpr);
    this.canvas.height = Math.floor(this.height * dpr);
    this.ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    this.render();
  }

  setState({ flights, selectedIcao, pinnedIds }) {
    if (flights !== undefined) this.flights = flights;
    if (selectedIcao !== undefined) this.selectedIcao = selectedIcao;
    if (pinnedIds !== undefined) this.pinnedIds = pinnedIds;
    this.render();
  }

  focusOn(lat, lon, zoom = 3.2) {
    this.zoom = zoom;
    const baseW = this.width;
    const baseH = this.height;
    const px = ((lon + 180) / 360) * baseW;
    const py = ((90 - lat) / 180) * baseH;
    this.panX = baseW / 2 - (px - baseW / 2) * this.zoom - baseW / 2;
    this.panY = baseH / 2 - (py - baseH / 2) * this.zoom - baseH / 2;
    this.render();
  }

  project(lat, lon) {
    const x0 = ((lon + 180) / 360) * this.width;
    const y0 = ((90 - lat) / 180) * this.height;
    const cx = this.width / 2;
    const cy = this.height / 2;
    return [
      cx + (x0 - cx) * this.zoom + this.panX,
      cy + (y0 - cy) * this.zoom + this.panY
    ];
  }

  bindEvents() {
    this.canvas.addEventListener("pointerdown", (e) => {
      this.dragging = true;
      this.movedDistance = 0;
      this.lastPtr = { x: e.clientX, y: e.clientY };
      this.canvas.setPointerCapture(e.pointerId);
    });
    this.canvas.addEventListener("pointermove", (e) => {
      if (!this.dragging || !this.lastPtr) return;
      const dx = e.clientX - this.lastPtr.x;
      const dy = e.clientY - this.lastPtr.y;
      this.movedDistance += Math.hypot(dx, dy);
      this.panX += dx;
      this.panY += dy;
      this.lastPtr = { x: e.clientX, y: e.clientY };
      this.render();
    });
    this.canvas.addEventListener("pointerup", (e) => {
      this.dragging = false;
      if (this.movedDistance < 8) {
        const rect = this.canvas.getBoundingClientRect();
        this.handleTap(e.clientX - rect.left, e.clientY - rect.top);
      }
      this.lastPtr = null;
    });
    this.canvas.addEventListener(
      "wheel",
      (e) => {
        e.preventDefault();
        const factor = e.deltaY < 0 ? 1.15 : 0.87;
        this.zoom = Math.min(12, Math.max(0.85, this.zoom * factor));
        this.render();
      },
      { passive: false }
    );
  }

  handleTap(tx, ty) {
    let closest = null;
    let bestDist = 26;
    for (const target of this.hitTargets) {
      const dist = Math.hypot(tx - target.x, ty - target.y);
      if (dist < bestDist) {
        bestDist = dist;
        closest = target.flight;
      }
    }
    this.onSelectFlight(closest);
  }

  render() {
    const ctx = this.ctx;
    if (!ctx || !this.width || !this.height) return;

    // Deep radar backdrop
    const grad = ctx.createRadialGradient(
      this.width * 0.5,
      this.height * 0.45,
      40,
      this.width * 0.5,
      this.height * 0.5,
      Math.max(this.width, this.height) * 0.75
    );
    grad.addColorStop(0, "#0C1829");
    grad.addColorStop(1, "#060A12");
    ctx.fillStyle = grad;
    ctx.fillRect(0, 0, this.width, this.height);

    // Lat/Lon grid
    ctx.strokeStyle = "rgba(56, 189, 248, 0.08)";
    ctx.lineWidth = 1;
    for (let lon = -150; lon <= 150; lon += 30) {
      const [x] = this.project(0, lon);
      ctx.beginPath();
      ctx.moveTo(x, 0);
      ctx.lineTo(x, this.height);
      ctx.stroke();
    }
    for (let lat = -60; lat <= 60; lat += 30) {
      const [, y] = this.project(lat, 0);
      ctx.beginPath();
      ctx.moveTo(0, y);
      ctx.lineTo(this.width, y);
      ctx.stroke();
    }

    // Continents
    ctx.fillStyle = "rgba(30, 58, 95, 0.38)";
    ctx.strokeStyle = "rgba(56, 189, 248, 0.30)";
    ctx.lineWidth = 1.25;
    for (const poly of COASTLINE_POLYGONS) {
      ctx.beginPath();
      poly.forEach(([lon, lat], idx) => {
        const [px, py] = this.project(lat, lon);
        if (idx === 0) ctx.moveTo(px, py);
        else ctx.lineTo(px, py);
      });
      ctx.closePath();
      ctx.fill();
      ctx.stroke();
    }

    // Aircraft markers
    this.hitTargets = [];
    for (const f of this.flights) {
      const [x, y] = this.project(f.latitude, f.longitude);
      if (x < -24 || x > this.width + 24 || y < -24 || y > this.height + 24) continue;
      this.hitTargets.push({ x, y, flight: f });

      const isEmergency = f.squawk === "7700" || f.squawk === "7600" || f.squawk === "7500";
      const isSelected = f.icao24 === this.selectedIcao;
      const isPinned = this.pinnedIds.has(f.icao24);
      const color = isEmergency
        ? "#EF4444"
        : isSelected
          ? "#F59E0B"
          : isPinned
            ? "#22C55E"
            : f.onGround
              ? "#94A3B8"
              : "#38BDF8";

      if (isEmergency || isSelected) {
        ctx.beginPath();
        ctx.arc(x, y, isSelected ? 15 : 13, 0, Math.PI * 2);
        ctx.strokeStyle = isEmergency ? "rgba(239, 68, 68, 0.75)" : "rgba(245, 158, 11, 0.85)";
        ctx.lineWidth = 2;
        ctx.stroke();
      }

      ctx.save();
      ctx.translate(x, y);
      ctx.rotate(((f.trueTrackDeg || 0) * Math.PI) / 180);
      ctx.fillStyle = color;
      ctx.beginPath();
      ctx.moveTo(0, -8);
      ctx.lineTo(6, 6);
      ctx.lineTo(0, 3);
      ctx.lineTo(-6, 6);
      ctx.closePath();
      ctx.fill();
      ctx.restore();

      if (isSelected || isEmergency || this.zoom >= 2.6) {
        ctx.font = "600 11px ui-monospace, SFMono-Regular, Menlo, monospace";
        ctx.fillStyle = "#F8FAFC";
        ctx.fillText(f.callsign, x + 9, y + 4);
      }
    }
  }
}
