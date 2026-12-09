(() => {
    const state = {
        stops: [],
        distances: [],
        statuses: [],
        rides: [],
        leaderboard: [],
        totalVehiclesCreated: 0,
        activeFilter: "ALL",
        selectedStopIndex: 0
    };

    const $ = (id) => document.getElementById(id);

    async function api(url, method = "GET", payload = null) {
        const opts = { method, headers: {} };
        if (payload !== null) {
            opts.headers["Content-Type"] = "application/json";
            opts.body = JSON.stringify(payload);
        }
        const res = await fetch(url, opts);
        const data = await res.json();
        if (!res.ok || data.ok === false) {
            const err = new Error(data.error || "Request failed");
            err.exceptionName = data.exception || "Error";
            throw err;
        }
        return data;
    }

    function showToast(title, message, isError = false) {
        const stack = $("toastStack");
        const el = document.createElement("div");
        el.className = `toast ${isError ? "toast-error" : "toast-success"}`;
        el.innerHTML = `<strong>${escapeHtml(title)}</strong><div style="margin-top:3px;color:#cbd5e1;">${escapeHtml(message)}</div>`;
        stack.appendChild(el);
        setTimeout(() => el.remove(), 5200);
    }

    function escapeHtml(str) {
        return String(str ?? "")
            .replace(/&/g, "&amp;")
            .replace(/</g, "&lt;")
            .replace(/>/g, "&gt;")
            .replace(/"/g, "&quot;");
    }

    function applyServerState(s) {
        state.stops = s.stops || [];
        state.distances = s.distances || [];
        state.statuses = s.statuses || [];
        state.rides = s.rides || [];
        state.leaderboard = s.leaderboard || [];
        state.totalVehiclesCreated = s.totalVehiclesCreated || 0;

        renderTelemetry();
        renderCorridorDistances();
        renderRides();
        renderDistanceMatrixTable();
        renderStopCheckboxesOnce();
        renderLeaderboard();
    }

    function renderTelemetry() {
        $("statVehicles").textContent = state.totalVehiclesCreated;
        $("statRides").textContent = state.rides.length;
        const openSeats = state.rides
            .filter((r) => r.status === "OPEN")
            .reduce((sum, r) => sum + (r.vehicle.remainingSeats || 0), 0);
        $("statOpenSeats").textContent = openSeats;
    }

    function renderCorridorDistances() {
        const idx = state.selectedStopIndex;
        if (!state.distances[idx] || !state.stops[idx]) return;
        $("selectedStopBadge").textContent = state.stops[idx].code;
        state.distances[idx].forEach((km, targetIdx) => {
            const labelEl = $(`kmStop${targetIdx}`);
            if (labelEl) labelEl.textContent = `${Number(km).toFixed(1)} km`;
        });
        document.querySelectorAll(".map-stop").forEach((node) => {
            node.classList.toggle("active", Number(node.dataset.stopIdx) === idx);
        });
    }

    function renderRides() {
        const container = $("ridesList");
        const filtered = state.activeFilter === "ALL"
            ? state.rides
            : state.rides.filter((r) => r.status === state.activeFilter);

        if (filtered.length === 0) {
            container.innerHTML = `<div class="empty-hint">No rides match status <code>${state.activeFilter}</code>.</div>`;
            return;
        }

        container.innerHTML = filtered.map((ride) => {
            const v = ride.vehicle;
            const isEv = v.category === "ElectricScooter";
            const seatPills = [];

            ride.bookings.forEach((b) => {
                seatPills.push(
                    `<span class="seat-pill seat-filled">Seat #${b.seatNumber}: ${escapeHtml(b.riderName)} · ₹${b.farePaid.toFixed(2)} (${escapeHtml(b.couponUsed)})</span>`
                );
            });
            for (let i = 0; i < v.remainingSeats; i++) {
                seatPills.push(`<span class="seat-pill seat-open">+ Empty Pillion Seat</span>`);
            }

            const nextStatus = ride.status === "OPEN" || ride.status === "FULL"
                ? "ON_THE_WAY"
                : (ride.status === "ON_THE_WAY" ? "COMPLETED" : null);

            return `
                <article class="ride-card">
                    <div class="ride-top">
                        <div>
                            <div class="ride-route">
                                <span class="ride-id-tag">${escapeHtml(ride.rideId)}</span>
                                <span>${escapeHtml(ride.originStop)} → ${escapeHtml(ride.destinationStop)}</span>
                                <span class="mono" style="color:var(--mint);font-size:0.86rem;">@${escapeHtml(ride.departureTime)}</span>
                            </div>
                            <div class="ride-meta">
                                <span>Rider: <strong>${escapeHtml(v.ownerName)}</strong></span>
                                <span>${isEv ? "⚡" : "⛽"} <strong>${escapeHtml(v.modelName)}</strong> (${escapeHtml(v.category)})</span>
                                <span class="mono">₹${v.costPerKm.toFixed(2)}/km</span>
                                <span class="mono">${ride.totalDistanceKm.toFixed(1)} km</span>
                                ${isEv && v.batteryPercent ? `<span class="mono text-mint">${v.batteryPercent}% SoC</span>` : ""}
                            </div>
                        </div>
                        <span class="status-badge status-${escapeHtml(ride.status)}">${escapeHtml(ride.status)}</span>
                    </div>

                    <div class="seat-bar">
                        <div class="seat-dots">${seatPills.join("")}</div>
                        <div class="ride-actions">
                            <button type="button" class="btn btn-primary btn-sm book-btn"
                                    data-ride-id="${escapeHtml(ride.rideId)}"
                                    ${ride.status === "COMPLETED" || ride.status === "ON_THE_WAY" ? "disabled" : ""}>
                                Book Pillion
                            </button>
                            ${nextStatus ? `
                                <button type="button" class="btn btn-ghost btn-sm advance-btn"
                                        data-ride-id="${escapeHtml(ride.rideId)}"
                                        data-next-status="${nextStatus}">
                                    → ${nextStatus}
                                </button>
                            ` : ""}
                        </div>
                    </div>
                </article>
            `;
        }).join("");

        container.querySelectorAll(".book-btn").forEach((btn) => {
            btn.addEventListener("click", () => openBookingModal(btn.dataset.rideId));
        });
        container.querySelectorAll(".advance-btn").forEach((btn) => {
            btn.addEventListener("click", () => advanceStatus(btn.dataset.rideId, btn.dataset.nextStatus));
        });
    }

    function openBookingModal(rideId) {
        const ride = state.rides.find((r) => r.rideId === rideId);
        if (!ride) return;
        $("modalRideId").value = ride.rideId;
        $("modalRideTitle").textContent = `Book Pillion Seat · ${ride.rideId}`;
        $("modalRideRoute").textContent = `${ride.routeSpec} (${ride.vehicle.modelName})`;

        const pickupSel = $("bookPickup");
        const dropSel = $("bookDrop");
        pickupSel.innerHTML = state.stops.map((s) => `<option value="${s.code}">${s.code} (${s.label})</option>`).join("");
        dropSel.innerHTML = pickupSel.innerHTML;
        pickupSel.value = ride.originStop;
        dropSel.value = ride.destinationStop;

        updateCouponHint();
        $("bookingModal").classList.remove("hidden");
    }

    function closeBookingModal() {
        $("bookingModal").classList.add("hidden");
    }

    async function updateCouponHint() {
        const code = $("bookCoupon").value.trim();
        if (!code) {
            $("couponLiveHint").textContent = "Optional: try SMVITM20, ECORIDE, or FIRSTPILLION";
            return;
        }
        try {
            const data = await api(`/api/coupon?code=${encodeURIComponent(code)}`);
            $("couponLiveHint").textContent = data.valid ? `✓ ${data.description}` : "Unrecognized coupon code";
        } catch {
            $("couponLiveHint").textContent = "";
        }
    }

    async function advanceStatus(rideId, nextStatus) {
        try {
            const data = await api("/api/status", "POST", { rideId, status: nextStatus });
            applyServerState(data.state);
            showToast("RideStatus Updated", `${rideId} transitioned to ${nextStatus}`);
        } catch (err) {
            showToast("Status Update Error", err.message, true);
        }
    }

    let checkboxesBuilt = false;
    function renderStopCheckboxesOnce() {
        if (checkboxesBuilt || state.stops.length === 0) return;
        checkboxesBuilt = true;
        const container = $("splitStopsCheckboxes");
        const defaults = new Set([0, 2, 4, 5]);

        container.innerHTML = state.stops.map((s) => `
            <label class="stop-check-item">
                <input type="checkbox" value="${s.index}" ${defaults.has(s.index) ? "checked" : ""} />
                <span><strong>${escapeHtml(s.label)}</strong><br/><span class="mono-dim">${escapeHtml(s.code)}</span></span>
            </label>
        `).join("");

        container.querySelectorAll("input").forEach((cb) => {
            cb.addEventListener("change", renderLegRiderInputs);
        });
        renderLegRiderInputs();
        computeRecursiveFareSplit();
    }

    function getSelectedSplitStops() {
        return Array.from(document.querySelectorAll("#splitStopsCheckboxes input:checked"))
            .map((cb) => Number(cb.value))
            .sort((a, b) => a - b);
    }

    function renderLegRiderInputs() {
        const indices = getSelectedSplitStops();
        const wrap = $("legRidersInputs");
        if (indices.length < 2) {
            wrap.innerHTML = `<div class="empty-hint">Select at least 2 stops to compute multi-stop recursive split.</div>`;
            return;
        }
        const rows = [];
        for (let i = 0; i < indices.length - 1; i++) {
            const fromStop = state.stops[indices[i]];
            const toStop = state.stops[indices[i + 1]];
            const km = state.distances[indices[i]][indices[i + 1]];
            rows.push(`
                <div class="leg-row">
                    <span>Leg ${i + 1}: <strong>${escapeHtml(fromStop.label)} → ${escapeHtml(toStop.label)}</strong> <span class="mono-dim">(${km.toFixed(1)} km)</span></span>
                    <select class="leg-rider-select" data-leg="${i}">
                        <option value="2" ${i === 0 ? "selected" : ""}>2 Riders</option>
                        <option value="3" ${i > 0 ? "selected" : ""}>3 Riders</option>
                    </select>
                </div>
            `);
        }
        wrap.innerHTML = rows.join("");
    }

    async function computeRecursiveFareSplit() {
        const indices = getSelectedSplitStops();
        if (indices.length < 2) {
            showToast("Select Stops", "Pick at least 2 stops for recursive splitting.", true);
            return;
        }
        const riders = Array.from(document.querySelectorAll(".leg-rider-select")).map((sel) => sel.value);
        try {
            const data = await api("/api/fare-split", "POST", {
                stops: indices.join(","),
                riders: riders.join(","),
                vehicleType: $("splitVehicleSelect").value,
                couponCode: $("splitCouponInput").value.trim()
            });

            $("splitSummaryCards").innerHTML = `
                <div class="metric-box">
                    <span class="metric-label">Total Corridor</span>
                    <strong class="metric-value mono">${data.totalKm.toFixed(1)} km</strong>
                </div>
                <div class="metric-box">
                    <span class="metric-label">Solo Cost</span>
                    <strong class="metric-value mono text-amber">₹${data.soloTotal.toFixed(2)}</strong>
                </div>
                <div class="metric-box">
                    <span class="metric-label">Recursive Split</span>
                    <strong class="metric-value mono text-mint">₹${data.recursivePerRider.toFixed(2)}</strong>
                </div>
                <div class="metric-box">
                    <span class="metric-label">After Coupon</span>
                    <strong class="metric-value mono text-mint">₹${data.afterCouponPerRider.toFixed(2)}</strong>
                </div>
            `;

            $("recursionFrames").innerHTML = data.frames.map((f) => `
                <div class="rec-frame">
                    <span class="depth-badge">Depth ${f.depth}</span>
                    <div>
                        <strong>${escapeHtml(f.fromStop)} → ${escapeHtml(f.toStop)}</strong>
                        <div class="mono-dim">${f.segmentKm.toFixed(1)} km · Leg ₹${f.segmentCost.toFixed(2)} ÷ ${f.riders} riders</div>
                    </div>
                    <div class="mono" style="text-align:right;">
                        <div class="text-mint">+₹${f.perRiderShare.toFixed(2)}</div>
                        <div class="mono-dim">Total ₹${f.cumulative.toFixed(2)}</div>
                    </div>
                </div>
            `).join("") + `
                <div class="rec-frame" style="border-left-color:#38bdf8;">
                    <span class="depth-badge" style="background:var(--cyan-dim);color:var(--cyan);">Base Case</span>
                    <div><strong>legIndex == stops.length - 1</strong><div class="mono-dim">Recursion unwinds returning 0.0</div></div>
                    <div class="mono text-mint">₹${data.recursivePerRider.toFixed(2)}</div>
                </div>
            `;
        } catch (err) {
            showToast("Recursive Split Error", err.message, true);
        }
    }

    function renderDistanceMatrixTable() {
        const tbl = $("distanceMatrixTable");
        if (!state.stops.length || !state.distances.length) return;
        const head = `<tr><th>Stop \\ Stop</th>${state.stops.map((s) => `<th>${escapeHtml(s.code.replace(/_/g, " "))}</th>`).join("")}</tr>`;
        const body = state.distances.map((row, i) => `
            <tr>
                <th>${escapeHtml(state.stops[i].code)}</th>
                ${row.map((km, j) => `<td style="${i === j ? "color:#64748b;" : "color:#22f29b;"}">${km.toFixed(1)}</td>`).join("")}
            </tr>
        `).join("");
        tbl.innerHTML = `<thead>${head}</thead><tbody>${body}</tbody>`;
    }

    async function launchConcurrencyRace() {
        const btn = $("launchRaceBtn");
        btn.disabled = true;
        btn.textContent = "Running Java Threads...";
        try {
            const data = await api("/api/race", "POST", {
                seats: $("raceSeatsSelect").value,
                electric: $("raceVehicleSelect").value,
                riders: $("raceRidersInput").value
            });

            if (data.state) applyServerState(data.state);

            const threadResults = new Map();
            data.events.forEach((ev) => {
                if (ev.status === "BOOKED" || ev.status === "NO_SEATS" || ev.status === "ROUTE_MISMATCH") {
                    threadResults.set(ev.riderName, ev);
                }
            });

            $("raceLanes").innerHTML = Array.from(threadResults.values()).map((ev) => `
                <div class="lane-card">
                    <div class="lane-top">
                        <span><strong>${escapeHtml(ev.threadName)}</strong></span>
                        <span class="mono" style="color:${ev.status === "BOOKED" ? "#22f29b" : (ev.status === "NO_SEATS" ? "#ff5a6e" : "#ff8a1f")};">${escapeHtml(ev.status)}</span>
                    </div>
                    <div class="lane-bar-bg">
                        <div class="lane-bar-fill fill-${escapeHtml(ev.status)}"></div>
                    </div>
                    <div class="mono-dim" style="margin-top:6px;">${escapeHtml(ev.message)}</div>
                </div>
            `).join("");

            $("raceConsoleLog").textContent = data.events
                .map((ev) => `[+${String(ev.elapsedMs).padStart(3, " ")}ms] ${ev.threadName.padEnd(22, " ")} | ${ev.status.padEnd(14, " ")} | ${ev.message}`)
                .join("\n");

            showToast("Thread Race Complete", `${data.totalThreads} threads joined cleanly via synchronized + notifyAll().`);
        } catch (err) {
            showToast("Thread Race Failed", err.message, true);
        } finally {
            btn.disabled = false;
            btn.textContent = "Launch Competing Threads";
        }
    }

    function renderLeaderboard() {
        $("leaderboardList").innerHTML = state.leaderboard.slice(0, 6).map((entry, idx) => `
            <div class="lb-row">
                <div class="lb-rank">#${idx + 1}</div>
                <div>
                    <strong>${escapeHtml(entry.name)}</strong>
                    <div class="mono-dim">${entry.ridesShared} rides shared · ${entry.co2SavedGrams.toFixed(0)}g CO₂ saved</div>
                </div>
                <div class="lb-stats">
                    <div class="text-mint">${entry.ecoPoints} pts</div>
                    <div class="mono-dim">₹${entry.rupeesSaved.toFixed(2)} saved</div>
                </div>
            </div>
        `).join("");
    }

    function initMotionEffects() {
        // 1. 3D Mouse Tilt on Hero Showcase
        const showcase = $("heroShowcase");
        const hero = $("hero");
        if (showcase && hero && window.matchMedia("(pointer: fine)").matches) {
            hero.addEventListener("pointermove", (e) => {
                const rect = hero.getBoundingClientRect();
                const nx = (e.clientX - rect.left) / rect.width - 0.5;
                const ny = (e.clientY - rect.top) / rect.height - 0.5;
                showcase.style.transform = `perspective(1200px) rotateY(${(nx * 5).toFixed(2)}deg) rotateX(${(-ny * 4).toFixed(2)}deg)`;
            });
            hero.addEventListener("pointerleave", () => {
                showcase.style.transform = "perspective(1200px) rotateY(0deg) rotateX(0deg)";
            });
        }

        // 2. Spotlight Cursor Glow across Bento Cards
        document.querySelectorAll(".spotlight-card").forEach((card) => {
            card.addEventListener("pointermove", (e) => {
                const r = card.getBoundingClientRect();
                card.style.setProperty("--mx", `${e.clientX - r.left}px`);
                card.style.setProperty("--my", `${e.clientY - r.top}px`);
            });
        });

        // 3. Scroll-Triggered Reveal Animations
        const revealEls = document.querySelectorAll("[data-reveal]");
        if ("IntersectionObserver" in window) {
            const io = new IntersectionObserver((entries) => {
                entries.forEach((entry) => {
                    if (entry.isIntersecting) {
                        entry.target.classList.add("revealed");
                        io.unobserve(entry.target);
                    }
                });
            }, { threshold: 0.12 });
            revealEls.forEach((el) => io.observe(el));
        } else {
            revealEls.forEach((el) => el.classList.add("revealed"));
        }
    }

    function initBackgroundNetwork() {
        const canvas = $("bgCanvas");
        if (!canvas) return;
        const ctx = canvas.getContext("2d");
        if (!ctx) return;

        const prefersReduced = window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches;
        const palette = ["#22f29b", "#38bdf8", "#ff8a1f"];
        let width = 0;
        let height = 0;
        let nodes = [];

        function resize() {
            const dpr = Math.min(window.devicePixelRatio || 1, 2);
            width = window.innerWidth;
            height = window.innerHeight;
            canvas.width = Math.floor(width * dpr);
            canvas.height = Math.floor(height * dpr);
            ctx.setTransform(dpr, 0, 0, dpr, 0, 0);

            const count = Math.min(54, Math.max(24, Math.floor((width * height) / 26000)));
            nodes = Array.from({ length: count }, (_, idx) => ({
                x: Math.random() * width,
                y: Math.random() * height,
                vx: (Math.random() - 0.5) * 0.48,
                vy: (Math.random() - 0.5) * 0.48,
                r: 1.4 + Math.random() * 1.9,
                color: palette[idx % palette.length],
                phase: Math.random() * Math.PI * 2
            }));
        }

        resize();
        window.addEventListener("resize", resize);

        function drawFrame(now) {
            ctx.clearRect(0, 0, width, height);

            for (let i = 0; i < nodes.length; i++) {
                const n = nodes[i];
                if (!prefersReduced) {
                    n.x += n.vx;
                    n.y += n.vy;
                    if (n.x < -20) n.x = width + 20;
                    if (n.x > width + 20) n.x = -20;
                    if (n.y < -20) n.y = height + 20;
                    if (n.y > height + 20) n.y = -20;
                }

                for (let j = i + 1; j < nodes.length; j++) {
                    const m = nodes[j];
                    const dx = m.x - n.x;
                    const dy = m.y - n.y;
                    const dist = Math.hypot(dx, dy);
                    if (dist < 150) {
                        const alpha = (1 - dist / 150) * 0.16;
                        ctx.strokeStyle = `rgba(56, 189, 248, ${alpha.toFixed(3)})`;
                        ctx.lineWidth = 1;
                        ctx.beginPath();
                        ctx.moveTo(n.x, n.y);
                        ctx.lineTo(m.x, m.y);
                        ctx.stroke();

                        if (!prefersReduced && (i + j) % 7 === 0) {
                            const t = ((now * 0.00035) + (i * 0.17)) % 1;
                            const px = n.x + dx * t;
                            const py = n.y + dy * t;
                            ctx.fillStyle = `rgba(34, 242, 155, ${(alpha * 2.6).toFixed(3)})`;
                            ctx.beginPath();
                            ctx.arc(px, py, 1.5, 0, Math.PI * 2);
                            ctx.fill();
                        }
                    }
                }

                const pulse = 0.65 + 0.35 * Math.sin(now * 0.002 + n.phase);
                ctx.globalAlpha = 0.45 * pulse;
                ctx.fillStyle = n.color;
                ctx.beginPath();
                ctx.arc(n.x, n.y, n.r, 0, Math.PI * 2);
                ctx.fill();
                ctx.globalAlpha = 1;
            }

            if (!prefersReduced) requestAnimationFrame(drawFrame);
        }

        requestAnimationFrame(drawFrame);
    }

    function wireEvents() {
        document.querySelectorAll(".map-stop").forEach((node) => {
            node.addEventListener("click", () => {
                state.selectedStopIndex = Number(node.dataset.stopIdx);
                renderCorridorDistances();
            });
        });

        document.querySelectorAll(".mini-chip").forEach((chip) => {
            chip.addEventListener("click", () => { $("routeInput").value = chip.dataset.route; });
        });

        document.querySelectorAll(".coupon-chip").forEach((chip) => {
            chip.addEventListener("click", () => {
                $("splitCouponInput").value = chip.dataset.coupon;
                $("bookCoupon").value = chip.dataset.coupon;
                showToast("Coupon Applied", `${chip.dataset.coupon} applied to fare splitter & booking form.`);
                computeRecursiveFareSplit();
            });
        });

        document.querySelectorAll("input[name='vehicleType']").forEach((radio) => {
            radio.addEventListener("change", () => {
                const isEv = radio.value === "ElectricScooter";
                $("batteryField").style.opacity = isEv ? "1" : "0.4";
                $("modelNameInput").value = isEv ? "Ather 450X" : "Honda Activa 6G";
            });
        });

        $("createRideForm").addEventListener("submit", async (e) => {
            e.preventDefault();
            const vehicleType = document.querySelector("input[name='vehicleType']:checked").value;
            try {
                const data = await api("/api/rides", "POST", {
                    route: $("routeInput").value.trim(),
                    vehicleType,
                    modelName: $("modelNameInput").value.trim(),
                    ownerName: $("ownerNameInput").value.trim(),
                    seats: $("seatsInput").value,
                    battery: $("batteryInput").value
                });
                applyServerState(data.state);
                showToast("Ride Published", `${data.createdRide.rideId}: ${data.createdRide.routeSpec}`);
            } catch (err) {
                showToast(err.exceptionName || "Invalid Route", err.message, true);
            }
        });

        document.querySelectorAll("#statusFilterBar .filter-pill").forEach((pill) => {
            pill.addEventListener("click", () => {
                document.querySelectorAll("#statusFilterBar .filter-pill").forEach((p) => p.classList.remove("active"));
                pill.classList.add("active");
                state.activeFilter = pill.dataset.status;
                renderRides();
            });
        });

        $("closeModalBtn").addEventListener("click", closeBookingModal);
        $("bookingModal").addEventListener("click", (e) => {
            if (e.target === $("bookingModal")) closeBookingModal();
        });
        $("bookCoupon").addEventListener("input", updateCouponHint);

        $("bookSeatForm").addEventListener("submit", async (e) => {
            e.preventDefault();
            try {
                const data = await api("/api/book", "POST", {
                    rideId: $("modalRideId").value,
                    riderName: $("bookRiderName").value.trim(),
                    pickupStop: $("bookPickup").value,
                    dropStop: $("bookDrop").value,
                    couponCode: $("bookCoupon").value.trim()
                });
                applyServerState(data.state);
                closeBookingModal();
                showToast(
                    `Seat #${data.receipt.seatNumber} Confirmed!`,
                    `Fare: ₹${data.receipt.farePaid.toFixed(2)} (Saved ₹${data.receipt.soloCostSaved.toFixed(2)}) · ${data.couponNote}`
                );
            } catch (err) {
                showToast(err.exceptionName || "Booking Error", err.message, true);
            }
        });

        $("triggerRouteMismatchBtn").addEventListener("click", async () => {
            const firstRide = state.rides[0];
            if (!firstRide) return;
            try {
                await api("/api/book", "POST", {
                    rideId: firstRide.rideId,
                    riderName: "ExceptionTester",
                    pickupStop: "COLLEGE",
                    dropStop: "UDUPI_BUS_STAND",
                    couponCode: ""
                });
            } catch (err) {
                showToast(`Caught ${err.exceptionName}`, err.message, true);
            }
        });

        $("triggerNoSeatsBtn").addEventListener("click", async () => {
            const fullRide = state.rides.find((r) => r.status === "FULL");
            if (!fullRide) {
                showToast("Info", "Book an open 1-seat ride first or run the Thread Race to fill a ride!", false);
                return;
            }
            try {
                await api("/api/book", "POST", {
                    rideId: fullRide.rideId,
                    riderName: "LateRider",
                    pickupStop: fullRide.originStop,
                    dropStop: fullRide.destinationStop,
                    couponCode: ""
                });
            } catch (err) {
                showToast(`Caught ${err.exceptionName}`, err.message, true);
            }
        });

        $("runSplitBtn").addEventListener("click", computeRecursiveFareSplit);
        $("launchRaceBtn").addEventListener("click", launchConcurrencyRace);
    }

    async function bootstrap() {
        initBackgroundNetwork();
        initMotionEffects();
        wireEvents();
        try {
            const data = await api("/api/state");
            applyServerState(data);
            $("engineStatusText").textContent = "Java 26 Engine Live";
        } catch (err) {
            $("engineStatusText").textContent = "Java Server Offline";
            $("engineStatusPill").style.background = "var(--red-dim)";
            $("engineStatusPill").style.color = "var(--red)";
            showToast("Backend Offline", "Start CampusRideWebServer to interact with the live Java engine.", true);
        }
    }

    bootstrap();
})();
