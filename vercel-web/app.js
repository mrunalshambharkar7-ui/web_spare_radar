import { CATEGORIES, CONDITIONS, SELLER_TYPES, STRINGS, ZONES, createSeedState, parsePartSpec } from "./data.js";
import { adaptWeightsFromChoice, computeMetrics, displaySellerName, filterAndSortLots, formatInr, lotFreshness, lotMatchesAlert, rankBroadcastRecipients, rankLotsForRequest } from "./engine.js";
import { buildBroadcastText, buildMenuShareText, closeModal, el, freshnessPill, openModal, openTelegram, openWhatsApp, showToast, urgencyPill } from "./ui-helpers.js";
import { renderClusterView, renderSellView } from "./views-cluster.js";

const STORAGE_KEY = "spareradar_web_state_v1";

function loadState() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (raw) {
      const parsed = JSON.parse(raw);
      if (parsed && Array.isArray(parsed.lots) && Array.isArray(parsed.members)) return parsed;
    }
  } catch { /* fall back to seed */ }
  return createSeedState();
}

let state = loadState();
let activeTab = "home";
let subView = null; // { type: "newRequest" } | { type: "requestDetail", id }
let clusterTab = "orders";
let filterState = { query: "", category: "all", zone: "All", condition: "all", sellerType: "all", sort: "nearest" };
let requestDraft = { note: "", urgency: "line_down", zone: "Hingna", hourlyCost: "18000", leadHours: "24", anonymous: false, photoUrl: "", parsed: null };
let sellDraft = { partName: "", category: "bearing", brand: "", modelNumber: "", sizeSpec: "", condition: "new", zone: "Hingna", quantity: "1", priceInr: "", baseline: 0, anonymous: false, photoUrl: "" };

function save() {
  try { localStorage.setItem(STORAGE_KEY, JSON.stringify(state)); } catch { /* ignore quota */ }
}

function t() { return STRINGS[state.lang] || STRINGS.en; }

function addLotAndCheckAlerts(lot) {
  state.lots.unshift(lot);
  let hits = 0;
  state.alerts.forEach((a) => {
    if (lotMatchesAlert(lot, a) && !a.matchedLotIds.includes(lot.id)) {
      a.matchedLotIds.push(lot.id);
      hits += 1;
    }
  });
  save();
  return hits;
}

function createOrder(lot, qty, sourceMode, requestId = "", hourlyCost = 12000, leadHours = 24, refTop = null) {
  const safeQty = Math.max(1, Math.min(lot.quantity || 1, qty));
  const partPrice = lot.priceInr * safeQty;
  const baseline = Math.max(lot.dealerBaselineInr || lot.priceInr, lot.priceInr) * safeQty;
  const riderFee = Math.min(650, Math.max(90, Math.round(90 + lot.distanceKm * 18)));
  const platformFee = Math.min(750, Math.max(40, Math.round(partPrice * 0.02)));
  const savedHrs = Math.max(1.5, Number((leadHours - lot.deliveryEtaMinutes / 60).toFixed(1)));
  const ord = {
    id: `ord_${Date.now()}`,
    sourceMode,
    requestId,
    lotId: lot.id,
    partTitle: lot.partName,
    category: lot.category,
    brandModel: `${lot.brand} ${lot.modelNumber}`.trim(),
    quantity: safeQty,
    sellerId: lot.sellerId,
    sellerDisplayName: displaySellerName(lot),
    zone: lot.zone,
    distanceKm: lot.distanceKm,
    anonymous: lot.visibility === "anonymous",
    photoConfirmed: false,
    partPriceInr: partPrice,
    discountInr: Math.max(0, baseline - partPrice),
    riderFeeInr: riderFee,
    platformFeeInr: platformFee,
    totalInr: partPrice + riderFee + platformFee,
    riderName: "Suresh Deshmukh",
    riderVehicle: "MH-31-CR-4412 • Two-Wheeler",
    riderPhone: "+91 98230 ••419",
    pickupOtp: String(Math.floor(1000 + Math.random() * 9000)),
    deliveryOtp: String(Math.floor(1000 + Math.random() * 9000)),
    upiStatus: "pending",
    returnWindowHours: 24,
    status: "reserved",
    buyerRating: 0,
    downtimeHoursAvoided: savedHrs,
    moneySavedInr: Math.round(savedHrs * hourlyCost),
    matchMinutes: sourceMode === "mode1_ai" ? 12 : 0,
  };
  state.orders.unshift(ord);
  if (requestId) {
    const req = state.requests.find((r) => r.id === requestId);
    if (req) req.status = "matched";
  }
  state.weights = adaptWeightsFromChoice(state.weights, lot, refTop, sourceMode === "mode2_browse" ? "Mode 2 choice" : "Mode 1 selection");
  save();
  subView = null;
  activeTab = "cluster";
  clusterTab = "orders";
  showToast("Order created! Confirm part photo to share Pickup OTP.");
  render();
}

function openLotModal(lot) {
  const s = t();
  let qty = 1;
  const qtyVal = el("span", { class: "mono title-md", text: "1" });
  const fresh = lotFreshness(lot);
  const content = el("div", { class: "stack" }, [
    el("div", { class: "row-between" }, [
      el("span", { class: "pill pill-slate", text: `${lot.category.toUpperCase()} • ${lot.condition.toUpperCase()}` }),
      el("button", { type: "button", class: "btn btn-sm btn-outline", text: "✕", onclick: closeModal }),
    ]),
    el("h2", { class: "title-lg", text: lot.partName }),
    el("div", { class: "muted", text: `${lot.brand} ${lot.modelNumber} • ${lot.sizeSpec || "-"}` }),
    el("div", { class: "row" }, [
      el("span", { class: "price", text: formatInr(lot.priceInr) }),
      lot.visibility === "anonymous"
        ? el("span", { class: "pill pill-slate", text: s.anonBadge })
        : el("span", { class: "pill pill-emerald", text: `GST Verified ★ ${lot.sellerRating.toFixed(1)}` }),
      freshnessPill(fresh, s),
    ]),
    el("div", { class: "body-sm", text: `Seller: ${displaySellerName(lot)} • MIDC ${lot.zone} (${lot.distanceKm} km) • ETA ~${lot.deliveryEtaMinutes} min` }),
    el("div", { class: "muted", text: `Price rule: ${lot.priceRuleLabel} • Return: ${lot.returnPolicy}` }),
    (lot.equivalents || []).length ? el("div", { class: "muted", text: `Equivalents: ${lot.equivalents.join(", ")}` }) : null,
    el("div", { class: "row-between card card-muted", style: "padding:10px;" }, [
      el("span", { class: "title-sm", text: `Quantity (max ${lot.quantity})` }),
      el("div", { class: "row" }, [
        el("button", { type: "button", class: "btn btn-sm btn-outline", text: "−", onclick: () => { if (qty > 1) { qty -= 1; qtyVal.textContent = String(qty); } } }),
        qtyVal,
        el("button", { type: "button", class: "btn btn-sm btn-outline", text: "+", onclick: () => { if (qty < lot.quantity) { qty += 1; qtyVal.textContent = String(qty); } } }),
      ]),
    ]),
    el("button", {
      type: "button",
      class: "btn btn-primary btn-block",
      text: `${s.reserve} • ${formatInr(lot.priceInr)}`,
      onclick: () => { closeModal(); createOrder(lot, qty, "mode2_browse"); },
    }),
    el("div", { class: "row" }, [
      el("button", { type: "button", class: "btn btn-outline-wa", style: "flex:1;", text: "WhatsApp", onclick: () => openWhatsApp(`*SpareRadar Lot*: ${lot.partName} (${lot.brand} ${lot.modelNumber})\nPrice: ${formatInr(lot.priceInr)} | Qty: ${lot.quantity}\n${displaySellerName(lot)}`) }),
      el("button", { type: "button", class: "btn btn-outline-tg", style: "flex:1;", text: "Telegram", onclick: () => openTelegram(`SpareRadar Lot: ${lot.partName} — ${formatInr(lot.priceInr)} (${displaySellerName(lot)})`) }),
    ]),
  ]);
  openModal(content);
}

function renderHome() {
  const s = t();
  const m = computeMetrics(state);
  const triggered = state.alerts.filter((a) => a.active && (a.matchedLotIds || []).length > 0);
  const wrap = el("div", { class: "stack" });

  wrap.appendChild(el("div", { class: "kpi-grid" }, [
    el("div", { class: "kpi-card" }, [el("div", { class: "kpi-label", text: s.medianMatch }), el("div", { class: "kpi-val", text: m.medianMatchMinutes ? `${m.medianMatchMinutes}m` : "--" }), el("div", { class: "kpi-note", text: "Target < 30m" })]),
    el("div", { class: "kpi-card" }, [el("div", { class: "kpi-label", text: s.localMatchRate }), el("div", { class: "kpi-val", text: `${m.localMatchRatePct}%` }), el("div", { class: "kpi-note", text: "Target > 60%" })]),
    el("div", { class: "kpi-card" }, [el("div", { class: "kpi-label", text: s.downtimeSaved }), el("div", { class: "kpi-val", text: `${m.downtimeHoursAvoided}h` }), el("div", { class: "kpi-note", text: formatInr(m.moneySavedInr) })]),
  ]));

  wrap.appendChild(el("section", { class: "card stack" }, [
    el("div", { class: "row-between" }, [
      el("div", {}, [
        el("h1", { class: "title-lg", text: s.whatDoYouNeed }),
        el("div", { class: "muted", text: `MIDC Nagpur • ${m.activeLotsCount} ready lots` }),
      ]),
      el("span", { class: "pulse-dot", title: "Live cluster radar" }),
    ]),
    el("button", { type: "button", class: "launcher-tile tile-amber", onclick: () => { subView = { type: "newRequest" }; render(); } }, [
      el("div", { class: "tile-icon bg-amber", text: "✦" }),
      el("div", { class: "min-w-0" }, [el("div", { class: "title-sm", text: s.findPart }), el("div", { class: "muted", text: s.findPartSub })]),
      el("span", { class: "tile-arrow", text: "→" }),
    ]),
    el("button", { type: "button", class: "launcher-tile tile-slate", onclick: () => { subView = null; activeTab = "lots"; render(); } }, [
      el("div", { class: "tile-icon bg-slate", text: "🛒" }),
      el("div", { class: "min-w-0" }, [el("div", { class: "title-sm", text: s.browseLots }), el("div", { class: "muted", text: s.browseLotsSub })]),
      el("span", { class: "tile-arrow", text: "→" }),
    ]),
    el("button", { type: "button", class: "launcher-tile tile-green", onclick: () => { subView = null; activeTab = "sell"; render(); } }, [
      el("div", { class: "tile-icon bg-emerald", text: "+" }),
      el("div", { class: "min-w-0" }, [el("div", { class: "title-sm", text: s.sellLot }), el("div", { class: "muted", text: s.sellLotSub })]),
      el("span", { class: "tile-arrow", text: "→" }),
    ]),
    el("div", { class: "row" }, [
      el("button", { type: "button", class: "btn btn-outline-wa", style: "flex:1;", text: s.shareWaMenu, onclick: () => openWhatsApp(buildMenuShareText(state.lang)) }),
      el("a", { class: "btn btn-outline", href: "./download", text: "📲 APK" }),
    ]),
  ]));

  if (triggered.length) {
    const first = triggered[0];
    wrap.appendChild(el("button", {
      type: "button",
      class: "card card-amber row-between",
      style: "text-align:left;cursor:pointer;width:100%;",
      onclick: () => { filterState.query = first.query; activeTab = "lots"; render(); },
    }, [
      el("div", {}, [
        el("div", { class: "title-sm", text: `🔔 ${s.triggeredAlerts}: "${first.query}"` }),
        el("div", { class: "muted", text: `${first.matchedLotIds.length} matching lot(s) ready` }),
      ]),
      el("span", { text: "→" }),
    ]));
  }

  wrap.appendChild(el("div", { class: "section-head" }, [
    el("h2", { class: "title-md", text: s.activeRequests }),
    el("button", { type: "button", class: "btn btn-sm btn-primary", text: s.newRequest, onclick: () => { subView = { type: "newRequest" }; render(); } }),
  ]));

  state.requests.forEach((req) => {
    const ranked = rankLotsForRequest(state.lots, req, state.weights, state.lang, 3);
    const reps = state.replies.filter((r) => r.requestId === req.id);
    const haveCount = reps.filter((r) => r.replyStatus === "have_it").length;
    wrap.appendChild(el("article", { class: `card stack ${req.urgency === "line_down" ? "card-danger" : ""}` }, [
      el("div", { class: "row-between" }, [
        el("div", { class: "row" }, [urgencyPill(req.urgency, s), req.anonymousMode ? el("span", { class: "pill pill-slate", text: s.anonBadge }) : null]),
        el("span", { class: "pill pill-slate mono", text: req.status.toUpperCase() }),
      ]),
      el("div", { class: "title-md", text: `${req.partType} ${req.modelNumber}`.trim() }),
      el("div", { class: "body-sm", text: req.originalNote }),
      el("div", { class: "row" }, [
        el("span", { class: "pill pill-amber", text: `${ranked.length} ranked lot(s)` }),
        el("span", { class: "pill pill-emerald", text: `${haveCount}/${reps.length} ${s.haveIt}` }),
      ]),
      ranked[0] ? el("div", { class: "why-line", text: `${s.recommended}: ${ranked[0].why}` }) : null,
      el("div", { class: "row" }, [
        el("button", { type: "button", class: "btn btn-primary", style: "flex:1;", text: "View Ranked Lots", onclick: () => { subView = { type: "requestDetail", id: req.id }; render(); } }),
        el("button", { type: "button", class: "btn btn-outline-wa", text: "WhatsApp", onclick: () => openWhatsApp(buildBroadcastText(req)) }),
      ]),
    ]));
  });

  return wrap;
}

function renderNewRequest() {
  const s = t();
  const noteIn = el("textarea", { class: "textarea", placeholder: "Describe part, model, brand or speak in EN/HI/MR (e.g. 6205 bearing line down)...", value: requestDraft.note, oninput: (e) => { requestDraft.note = e.target.value; } });
  const zoneSel = el("select", { class: "select", onchange: (e) => { requestDraft.zone = e.target.value; } },
    ZONES.map((z) => el("option", { value: z, selected: requestDraft.zone === z, text: z }))
  );
  const costIn = el("input", { class: "input", type: "number", value: requestDraft.hourlyCost, oninput: (e) => { requestDraft.hourlyCost = e.target.value; } });
  const leadIn = el("input", { class: "input", type: "number", value: requestDraft.leadHours, oninput: (e) => { requestDraft.leadHours = e.target.value; } });
  const anonChk = el("input", { type: "checkbox", checked: requestDraft.anonymous, onchange: (e) => { requestDraft.anonymous = e.target.checked; } });

  const startVoice = () => {
    const SR = window.SpeechRecognition || window.webkitSpeechRecognition;
    if (!SR) { showToast("Voice input isn't supported in this browser."); return; }
    const rec = new SR();
    rec.lang = state.lang === "hi" ? "hi-IN" : state.lang === "mr" ? "mr-IN" : "en-IN";
    rec.onresult = (ev) => {
      const txt = ev.results?.[0]?.[0]?.transcript || "";
      requestDraft.note = `${requestDraft.note} ${txt}`.trim();
      noteIn.value = requestDraft.note;
      showToast("Voice note captured!");
    };
    rec.onerror = () => showToast("Could not capture voice note.");
    rec.start();
    showToast("Listening… speak the part name");
  };

  const p = requestDraft.parsed;
  return el("div", { class: "stack" }, [
    el("button", { type: "button", class: "btn btn-sm btn-outline", style: "align-self:flex-start;", text: "← Back", onclick: () => { subView = null; render(); } }),
    el("section", { class: "card stack" }, [
      el("h1", { class: "title-lg", text: s.findPart }),
      el("div", { class: "muted", text: "Smart spec matcher extracts brand, model & cross-brand equivalents (SKF/FAG/NBC, etc.)." }),
      el("div", { class: "field" }, [el("label", { text: "Part description, number or voice note" }), noteIn]),
      el("div", { class: "row" }, [
        el("button", { type: "button", class: "btn btn-outline", text: "🎤 Voice (EN/HI/MR)", onclick: startVoice }),
        el("button", {
          type: "button",
          class: "btn btn-slate",
          text: "Extract Specs",
          onclick: () => {
            requestDraft.parsed = parsePartSpec(requestDraft.note);
            showToast(`Matched ${requestDraft.parsed.category.toUpperCase()} ${requestDraft.parsed.modelNumber}`);
            render();
          },
        }),
      ]),
      p ? el("div", { class: "card card-muted stack", style: "padding:12px;" }, [
        el("div", { class: "title-sm", text: `Detected: ${p.partType} ${p.brand} ${p.modelNumber}`.trim() }),
        el("div", { class: "muted", text: `Category: ${p.category.toUpperCase()} • Size: ${p.sizeSpec || "auto"}` }),
        p.equivalents.length ? el("div", { class: "muted", text: `Cross-brand equivalents: ${p.equivalents.join(", ")}` }) : null,
      ]) : null,
      el("div", { class: "chip-row" }, [
        ["line_down", s.urgencyLineDown],
        ["today", s.urgencyToday],
        ["this_week", s.urgencyThisWeek],
      ].map(([val, lbl]) => el("button", {
        type: "button",
        class: `chip ${requestDraft.urgency === val ? "active" : ""}`,
        text: lbl,
        onclick: () => { requestDraft.urgency = val; render(); },
      }))),
      el("div", { class: "grid-2" }, [
        el("div", { class: "field" }, [el("label", { text: "MIDC Zone" }), zoneSel]),
        el("div", { class: "field" }, [el("label", { text: "Downtime cost (₹/hr)" }), costIn]),
        el("div", { class: "field" }, [el("label", { text: "Normal lead time (hrs)" }), leadIn]),
      ]),
      el("label", { class: "row body-sm", style: "cursor:pointer;" }, [anonChk, s.anonMode]),
      el("button", {
        type: "button",
        class: "btn btn-primary btn-block",
        text: "Rank Lots & Broadcast Request",
        onclick: () => {
          const note = (requestDraft.note || "").trim();
          if (!note) { showToast("Enter a part name or number."); return; }
          const spec = requestDraft.parsed || parsePartSpec(note);
          const req = {
            id: `req_${Date.now()}`,
            originalNote: note,
            urgency: requestDraft.urgency,
            zone: requestDraft.zone,
            hourlyDowntimeCostInr: Math.max(0, parseInt(requestDraft.hourlyCost, 10) || 12000),
            normalProcurementHours: Math.max(1, parseInt(requestDraft.leadHours, 10) || 24),
            anonymousMode: requestDraft.anonymous,
            partType: spec.partType,
            brand: spec.brand,
            modelNumber: spec.modelNumber,
            sizeSpec: spec.sizeSpec,
            category: spec.category,
            equivalents: spec.equivalents,
            status: "open",
            matchedMinutes: 9,
          };
          state.requests.unshift(req);
          const recipients = rankBroadcastRecipients(state.members, req).slice(0, 4);
          recipients.forEach((m) => {
            state.replies.unshift({
              id: `rep_${Date.now()}_${m.id}`,
              requestId: req.id,
              memberId: m.id,
              memberName: m.name,
              memberType: m.memberType,
              zone: m.zone,
              distanceKm: m.distanceKm,
              reliabilityScore: m.reliabilityScore,
              replyStatus: "pending",
              etaHours: 0,
              quotedPriceInr: 0,
              responseMinutes: 0,
              note: "",
              convertedLotId: "",
            });
          });
          requestDraft = { note: "", urgency: "line_down", zone: "Hingna", hourlyCost: "18000", leadHours: "24", anonymous: false, photoUrl: "", parsed: null };
          save();
          subView = { type: "requestDetail", id: req.id };
          showToast(`Broadcast sent to ${recipients.length} nearby members!`);
          render();
        },
      }),
    ]),
  ]);
}

function renderRequestDetail(reqId) {
  const s = t();
  const req = state.requests.find((r) => r.id === reqId);
  if (!req) { subView = null; return renderHome(); }
  const ranked = rankLotsForRequest(state.lots, req, state.weights, state.lang, 3);
  const topLot = ranked[0]?.lot || null;
  const reps = state.replies.filter((r) => r.requestId === req.id);

  return el("div", { class: "stack" }, [
    el("div", { class: "row-between" }, [
      el("button", { type: "button", class: "btn btn-sm btn-outline", text: "← Back", onclick: () => { subView = null; render(); } }),
      el("button", { type: "button", class: "btn btn-sm btn-outline-wa", text: "Share Broadcast on WhatsApp", onclick: () => openWhatsApp(buildBroadcastText(req)) }),
    ]),
    el("section", { class: "card stack" }, [
      el("div", { class: "row" }, [urgencyPill(req.urgency, s), req.anonymousMode ? el("span", { class: "pill pill-slate", text: s.anonBadge }) : null]),
      el("h1", { class: "title-lg", text: `${req.partType} ${req.modelNumber}`.trim() }),
      el("div", { class: "body-sm", text: req.originalNote }),
      (req.equivalents || []).length ? el("div", { class: "muted", text: `Cross-brand equivalents: ${req.equivalents.join(", ")}` }) : null,
      el("button", {
        type: "button",
        class: "btn btn-outline btn-sm",
        style: "align-self:flex-start;",
        text: `${s.seeAllMatching} →`,
        onclick: () => { filterState.category = req.category; filterState.query = req.modelNumber || ""; subView = null; activeTab = "lots"; render(); },
      }),
    ]),
    el("h2", { class: "title-md", text: `Mode 1 Ranked Recommendations (${ranked.length})` }),
    ranked.length
      ? el("div", { class: "stack" }, ranked.map((r, idx) => el("article", { class: `card stack ${idx === 0 ? "card-amber" : ""}` }, [
          el("div", { class: "row-between" }, [
            idx === 0 ? el("span", { class: "pill pill-amber", text: `★ ${s.recommended}` }) : el("span", { class: "pill pill-slate", text: `#${idx + 1}` }),
            el("span", { class: "price", text: formatInr(r.lot.priceInr) }),
          ]),
          el("div", { class: "title-md", text: r.lot.partName }),
          el("div", { class: "muted", text: `${displaySellerName(r.lot)} • ${r.lot.distanceKm} km • ETA ${r.lot.deliveryEtaMinutes}m • ★ ${r.lot.sellerRating.toFixed(1)}` }),
          el("div", { class: "why-line", text: r.why }),
          el("button", {
            type: "button",
            class: "btn btn-primary btn-block",
            text: `${s.bookNow} • ${formatInr(r.lot.priceInr)}`,
            onclick: () => createOrder(r.lot, 1, "mode1_ai", req.id, req.hourlyDowntimeCostInr, req.normalProcurementHours, topLot),
          }),
        ])))
      : el("div", { class: "card muted", text: "No uploaded lot matches yet — live broadcast replies below can be converted into Mode 2 lots with one tap." }),
    el("h2", { class: "title-md", text: `Live Broadcast Replies (${reps.length})` }),
    ...reps.map((rep) => el("article", { class: "card stack" }, [
      el("div", { class: "row-between" }, [
        el("div", {}, [el("div", { class: "title-sm", text: rep.memberName }), el("div", { class: "muted", text: `MIDC ${rep.zone} • ${rep.distanceKm} km • ★ ${rep.reliabilityScore.toFixed(1)}` })]),
        el("span", { class: `pill ${rep.replyStatus === "have_it" ? "pill-emerald" : rep.replyStatus === "can_get" ? "pill-amber" : "pill-slate"}`, text: rep.replyStatus.replace("_", " ").toUpperCase() }),
      ]),
      rep.note ? el("div", { class: "body-sm", text: rep.note }) : null,
      el("div", { class: "row" }, [
        el("button", { type: "button", class: "btn btn-sm btn-emerald", text: s.haveIt, onclick: () => { rep.replyStatus = "have_it"; rep.etaHours = 1; rep.quotedPriceInr = rep.quotedPriceInr || 450; req.status = "matched"; save(); render(); } }),
        el("button", { type: "button", class: "btn btn-sm btn-outline", text: s.canGetIn, onclick: () => { rep.replyStatus = "can_get"; rep.etaHours = 3; save(); render(); } }),
        el("button", { type: "button", class: "btn btn-sm btn-outline", text: s.replyNo, onclick: () => { rep.replyStatus = "no"; save(); render(); } }),
        rep.replyStatus === "have_it" && !rep.convertedLotId ? el("button", {
          type: "button",
          class: "btn btn-sm btn-primary",
          text: s.convertToLot,
          onclick: () => {
            const lid = `lot_rep_${Date.now()}`;
            addLotAndCheckAlerts({
              id: lid, partName: `${req.partType} ${req.modelNumber}`.trim(), category: req.category, brand: req.brand || "Standard",
              modelNumber: req.modelNumber, sizeSpec: req.sizeSpec, equivalents: req.equivalents, condition: "new", quantity: 1,
              priceInr: rep.quotedPriceInr || 500, dealerBaselineInr: Math.round((rep.quotedPriceInr || 500) * 1.1),
              priceRuleLabel: "Converted from live reply", sellerId: rep.memberId, sellerName: rep.memberName, sellerType: rep.memberType,
              sellerRating: rep.reliabilityScore, zone: rep.zone, distanceKm: rep.distanceKm, deliveryEtaMinutes: 45,
              returnPolicy: "24-hour wrong-part return", visibility: "public", anonymousLabel: "", lastCheckedEpochMs: Date.now(), active: true,
            });
            rep.convertedLotId = lid;
            save();
            showToast("Reply added to Mode 2 catalog!");
            render();
          },
        }) : null,
      ]),
    ])),
  ]);
}

function renderLots() {
  const s = t();
  const filtered = filterAndSortLots(state.lots, filterState);
  const searchIn = el("input", { class: "input", placeholder: s.searchPlaceholder, value: filterState.query, oninput: (e) => { filterState.query = e.target.value; renderLotsList(); } });
  const listWrap = el("div", { class: "grid-2" });

  function renderLotsList() {
    const items = filterAndSortLots(state.lots, filterState);
    if (!items.length) {
      listWrap.replaceChildren(el("div", { class: "card muted", text: "No lots match your filters. Try creating a Watch Alert above." }));
      return;
    }
    listWrap.replaceChildren(...items.map((lot) => {
      const f = lotFreshness(lot);
      return el("article", { class: "card stack", style: "cursor:pointer;", onclick: () => openLotModal(lot) }, [
        el("div", { class: "row-between" }, [
          el("span", { class: "pill pill-slate", text: `${lot.category.toUpperCase()} • ${lot.condition}` }),
          freshnessPill(f, s),
        ]),
        el("div", { class: "title-md", text: lot.partName }),
        el("div", { class: "muted", text: `${lot.brand} ${lot.modelNumber} • ${lot.sizeSpec || "-"}` }),
        el("div", { class: "row-between" }, [
          el("span", { class: "price", text: formatInr(lot.priceInr) }),
          el("span", { class: "muted", text: `Qty ${lot.quantity} • ${lot.distanceKm} km • ${lot.deliveryEtaMinutes}m` }),
        ]),
        el("div", { class: "muted", text: `${displaySellerName(lot)} • ★ ${lot.sellerRating.toFixed(1)}` }),
        el("button", { type: "button", class: "btn btn-primary btn-block", text: s.reserve, onclick: (e) => { e.stopPropagation(); openLotModal(lot); } }),
      ]);
    }));
  }

  const wrap = el("div", { class: "stack" }, [
    el("section", { class: "card stack" }, [
      el("div", { class: "row-between" }, [
        el("h1", { class: "title-lg", text: s.browseLots }),
        el("button", {
          type: "button",
          class: "btn btn-sm btn-slate",
          text: `🔔 ${s.alertMe}`,
          onclick: () => {
            const q = (filterState.query || "").trim() || (filterState.category !== "all" ? filterState.category : "6205");
            const draft = { id: `alert_${Date.now()}`, query: q, category: filterState.category, zone: filterState.zone, maxPriceInr: 0, active: true, matchedLotIds: [] };
            draft.matchedLotIds = state.lots.filter((l) => lotMatchesAlert(l, draft)).map((l) => l.id);
            state.alerts.unshift(draft);
            save();
            showToast(`Alert created for "${q}" (${draft.matchedLotIds.length} match now)`);
            render();
          },
        }),
      ]),
      searchIn,
      el("div", { class: "chip-row" }, ["all", ...CATEGORIES].map((c) => el("button", { type: "button", class: `chip ${filterState.category === c ? "active" : ""}`, text: c === "all" ? "All" : c.toUpperCase(), onclick: () => { filterState.category = c; render(); } }))),
      el("div", { class: "row" }, [
        el("select", { class: "select", style: "flex:1;", onchange: (e) => { filterState.zone = e.target.value; render(); } },
          ["All", ...ZONES].map((z) => el("option", { value: z, selected: filterState.zone === z, text: z === "All" ? "All Zones" : z }))
        ),
        el("select", { class: "select", style: "flex:1;", onchange: (e) => { filterState.condition = e.target.value; render(); } },
          ["all", ...CONDITIONS].map((c) => el("option", { value: c, selected: filterState.condition === c, text: c === "all" ? "Any Condition" : c.toUpperCase() }))
        ),
        el("select", { class: "select", style: "flex:1;", onchange: (e) => { filterState.sellerType = e.target.value; render(); } },
          ["all", ...SELLER_TYPES].map((st) => el("option", { value: st, selected: filterState.sellerType === st, text: st === "all" ? "All Sellers" : st.replace("_", " ") }))
        ),
        el("select", { class: "select", style: "flex:1;", onchange: (e) => { filterState.sort = e.target.value; renderLotsList(); } }, [
          el("option", { value: "nearest", selected: filterState.sort === "nearest", text: "Nearest" }),
          el("option", { value: "cheapest", selected: filterState.sort === "cheapest", text: "Cheapest" }),
          el("option", { value: "fastest", selected: filterState.sort === "fastest", text: "Fastest" }),
          el("option", { value: "rated", selected: filterState.sort === "rated", text: "Best Rated" }),
        ]),
      ]),
    ]),
    listWrap,
    state.alerts.length ? el("section", { class: "card stack" }, [
      el("h3", { class: "title-md", text: `${s.watchAlerts} (${state.alerts.length})` }),
      ...state.alerts.map((a) => el("div", { class: "row-between muted" }, [
        el("span", { text: `"${a.query}" • ${a.category} • ${a.matchedLotIds.length} match(es)` }),
        el("button", { type: "button", class: "btn btn-sm btn-outline", text: "Remove", onclick: () => { state.alerts = state.alerts.filter((x) => x.id !== a.id); save(); render(); } }),
      ])),
    ]) : null,
  ]);
  renderLotsList();
  return wrap;
}

function renderNav() {
  const s = t();
  const items = [
    ["home", "⌂", s.navHome],
    ["lots", "🛒", s.navLots],
    ["sell", "+", s.navSell],
    ["cluster", "◈", s.navCluster],
  ];
  document.getElementById("sideNav").replaceChildren(...items.map(([id, ico, lbl]) => el("button", {
    type: "button",
    class: `nav-btn ${activeTab === id && !subView ? "active" : ""}`,
    onclick: () => { subView = null; activeTab = id; render(); },
  }, [el("span", { class: "nav-ico", text: ico }), lbl])));

  document.getElementById("bottomNav").replaceChildren(...items.map(([id, ico, lbl]) => el("button", {
    type: "button",
    class: `bnav-btn ${activeTab === id && !subView ? "active" : ""}`,
    onclick: () => { subView = null; activeTab = id; render(); },
  }, [el("span", { class: "bnav-ico", text: ico }), lbl])));

  document.getElementById("topbarSub").textContent = s.subtitle;
  document.getElementById("sidebarSubtitle").textContent = s.subtitle;
  document.getElementById("sideApkLabel").textContent = s.downloadApk;
  document.getElementById("sideLocalNote").textContent = s.localNote;
  document.querySelectorAll(".lang-btn").forEach((b) => b.classList.toggle("active", b.getAttribute("data-lang") === state.lang));
}

function render() {
  renderNav();
  const root = document.getElementById("appRoot");
  let view;
  if (subView?.type === "newRequest") view = renderNewRequest();
  else if (subView?.type === "requestDetail") view = renderRequestDetail(subView.id);
  else if (activeTab === "lots") view = renderLots();
  else if (activeTab === "sell") view = renderSellView({
    state, t: t(), save, render, sellDraft, setSellDraft: (d) => { sellDraft = d; }, addLotAndCheckAlerts,
  });
  else if (activeTab === "cluster") view = renderClusterView({
    state, t: t(), save, render, clusterTab, setClusterTab: (c) => { clusterTab = c; },
    resetDemo: () => { state = createSeedState(); save(); showToast("Demo cluster reset."); render(); },
  });
  else view = renderHome();
  root.replaceChildren(view);
}

document.querySelectorAll(".lang-btn").forEach((btn) => {
  btn.addEventListener("click", () => {
    state.lang = btn.getAttribute("data-lang") || "en";
    save();
    render();
  });
});

document.getElementById("modalBackdrop").addEventListener("click", (e) => {
  if (e.target.id === "modalBackdrop") closeModal();
});

render();
