export function formatInr(amount) {
  return "₹" + Math.round(Number(amount || 0)).toLocaleString("en-IN");
}

export function displaySellerName(lot) {
  if (lot.visibility === "anonymous") {
    return lot.anonymousLabel || `A verified unit in ${lot.zone} • ${lot.distanceKm} km`;
  }
  return lot.sellerName;
}

export function lotFreshness(lot, nowMs = Date.now()) {
  const days = Math.max(0, Math.floor((nowMs - (lot.lastCheckedEpochMs || nowMs)) / 86_400_000));
  if (days >= 30) return { state: "expired", days };
  if (days >= 24) return { state: "check_due", days };
  return { state: "fresh", days };
}

export function suggestPriceInr(category, condition, dealerBaseline) {
  const defaults = {
    bearing: 480,
    drive: 16000,
    valve: 1300,
    sensor: 900,
    plc: 14500,
    belt: 440,
    other: 1200,
  };
  const base = dealerBaseline > 0 ? dealerBaseline : (defaults[category] || 1200);
  const factor = condition === "used" ? 0.58 : condition === "refurbished" ? 0.72 : 0.92;
  return {
    baseline: Math.round(base),
    suggested: Math.max(50, Math.round((base * factor) / 10) * 10),
  };
}

export function lotMatchesAlert(lot, alert) {
  if (!alert.active || !lot.active) return false;
  if (alert.category !== "all" && lot.category !== alert.category) return false;
  if (alert.zone !== "All" && lot.zone !== alert.zone) return false;
  if (alert.maxPriceInr > 0 && lot.priceInr > alert.maxPriceInr) return false;
  const q = (alert.query || "").trim().toLowerCase();
  if (!q) return true;
  const hay = [lot.partName, lot.brand, lot.modelNumber, lot.sizeSpec, ...(lot.equivalents || [])].join(" ").toLowerCase();
  return hay.includes(q);
}

export function rankLotsForRequest(lots, request, weights, lang = "en", limit = 3) {
  const modelQ = (request.modelNumber || "").toLowerCase();
  const brandQ = (request.brand || "").toLowerCase();
  const equivs = (request.equivalents || []).map((e) => e.toLowerCase());
  const active = lots.filter((l) => l.active && l.quantity > 0);
  const candidates = active.filter((l) => {
    if (l.category === request.category) return true;
    const hay = `${l.partName} ${l.modelNumber} ${(l.equivalents || []).join(" ")}`.toLowerCase();
    if (modelQ && hay.includes(modelQ)) return true;
    return equivs.some((eq) => eq && hay.includes(eq.split(" ")[0]));
  });
  if (!candidates.length) return [];

  const speedBoost = request.urgency === "line_down" ? 2.1 : request.urgency === "today" ? 1.35 : 0.85;
  const priceBoost = request.urgency === "this_week" ? 1.45 : 1.0;

  const minPrice = Math.min(...candidates.map((c) => c.priceInr));
  const maxPrice = Math.max(...candidates.map((c) => c.priceInr));
  const minDist = Math.min(...candidates.map((c) => c.distanceKm));
  const minEta = Math.min(...candidates.map((c) => c.deliveryEtaMinutes));

  const ranked = candidates.map((lot) => {
    const exactBrand = brandQ && lot.brand.toLowerCase() === brandQ;
    const exactModel = modelQ && lot.modelNumber.toLowerCase().includes(modelQ);
    const fitScore = exactBrand && exactModel ? 1.0 : exactModel ? 0.88 : 0.72;
    const speedScore = Math.max(0.1, 1 - lot.deliveryEtaMinutes / 180);
    const distScore = Math.max(0.1, 1 - lot.distanceKm / 20);
    const priceScore = maxPrice === minPrice ? 1.0 : 1 - (lot.priceInr - minPrice) / (maxPrice - minPrice);
    const relScore = Math.min(1, lot.sellerRating / 5);

    const score =
      speedScore * (weights.speedWeight || 0.3) * speedBoost +
      distScore * (weights.distanceWeight || 0.2) +
      priceScore * (weights.priceWeight || 0.2) * priceBoost +
      relScore * (weights.reliabilityWeight || 0.15) +
      fitScore * (weights.fitWeight || 0.15);

    const reasons = [];
    if (lot.deliveryEtaMinutes === minEta) reasons.push(lang === "hi" ? "सबसे तेज़ डिलीवरी" : lang === "mr" ? "सर्वात जलद डिलिव्हरी" : "Fastest delivery");
    if (lot.distanceKm === minDist) reasons.push(lang === "hi" ? "सबसे नज़दीक" : lang === "mr" ? "सर्वात जवळ" : "Nearest");
    if (lot.priceInr === minPrice && candidates.length > 1) reasons.push(lang === "hi" ? "सबसे कम कीमत" : lang === "mr" ? "सर्वात कमी किंमत" : "Lowest price");
    if (lot.sellerRating >= 4.7) reasons.push(`${lot.sellerRating.toFixed(1)}★`);
    if (exactModel) reasons.push(lang === "hi" ? "सटीक मैच" : lang === "mr" ? "अचूक जुळणी" : "Exact match");
    else reasons.push(lang === "hi" ? "समतुल्य फिट" : lang === "mr" ? "सममूल्य फिट" : "Substitute fit");

    return { lot, score, why: reasons.slice(0, 3).join(" • ") };
  });

  return ranked.sort((a, b) => b.score - a.score).slice(0, limit);
}

export function rankBroadcastRecipients(members, request) {
  return [...members]
    .map((m) => {
      const catHit = (m.likelihoodCategories || []).includes(request.category) ? 2.5 : 0;
      const zoneHit = m.zone === request.zone ? 1.5 : 0;
      const distBonus = Math.max(0, 1.5 - m.distanceKm / 10);
      const relBonus = m.reliabilityScore * 0.4;
      return { member: m, s: catHit + zoneHit + distBonus + relBonus };
    })
    .sort((a, b) => b.s - a.s)
    .map((x) => x.member);
}

export function adaptWeightsFromChoice(current, chosen, refTop, label) {
  const next = { ...current };
  if (refTop && refTop.id !== chosen.id) {
    if (chosen.priceInr < refTop.priceInr) {
      next.priceWeight += 0.04;
      next.lastReason = `${label}: prioritized lower price (${chosen.brand})`;
    } else if (chosen.deliveryEtaMinutes < refTop.deliveryEtaMinutes) {
      next.speedWeight += 0.04;
      next.lastReason = `${label}: prioritized faster delivery ETA`;
    } else if (chosen.distanceKm < refTop.distanceKm) {
      next.distanceWeight += 0.04;
      next.lastReason = `${label}: prioritized shorter distance`;
    } else if (chosen.sellerRating > refTop.sellerRating) {
      next.reliabilityWeight += 0.04;
      next.lastReason = `${label}: prioritized higher seller rating`;
    } else {
      next.fitWeight += 0.03;
      next.lastReason = `${label}: adjusted brand/spec fit preference`;
    }
  } else {
    next.fitWeight += 0.01;
    next.lastReason = `${label}: confirmed top-ranked recommendation`;
  }
  const sum = next.speedWeight + next.distanceWeight + next.priceWeight + next.reliabilityWeight + next.fitWeight;
  next.speedWeight = Number((next.speedWeight / sum).toFixed(3));
  next.distanceWeight = Number((next.distanceWeight / sum).toFixed(3));
  next.priceWeight = Number((next.priceWeight / sum).toFixed(3));
  next.reliabilityWeight = Number((next.reliabilityWeight / sum).toFixed(3));
  next.fitWeight = Number((next.fitWeight / sum).toFixed(3));
  next.updateCount = (current.updateCount || 0) + 1;
  return next;
}

export function filterAndSortLots(lots, filter) {
  const q = (filter.query || "").trim().toLowerCase();
  const out = lots.filter((l) => {
    if (!l.active) return false;
    if (filter.category !== "all" && l.category !== filter.category) return false;
    if (filter.zone !== "All" && l.zone !== filter.zone) return false;
    if (filter.condition !== "all" && l.condition !== filter.condition) return false;
    if (filter.sellerType !== "all" && l.sellerType !== filter.sellerType) return false;
    if (q) {
      const hay = [l.partName, l.brand, l.modelNumber, l.sizeSpec, ...(l.equivalents || [])].join(" ").toLowerCase();
      if (!hay.includes(q)) return false;
    }
    return true;
  });

  switch (filter.sort) {
    case "cheapest": return out.sort((a, b) => a.priceInr - b.priceInr);
    case "fastest": return out.sort((a, b) => a.deliveryEtaMinutes - b.deliveryEtaMinutes);
    case "rated": return out.sort((a, b) => b.sellerRating - a.sellerRating);
    default: return out.sort((a, b) => a.distanceKm - b.distanceKm);
  }
}

export function computeMetrics(state) {
  const matchedReqs = state.requests.filter((r) => r.matchedMinutes > 0);
  const medianMatchMinutes = matchedReqs.length
    ? matchedReqs.map((r) => r.matchedMinutes).sort((a, b) => a - b)[Math.floor(matchedReqs.length / 2)]
    : 0;
  const localMatchRatePct = state.requests.length
    ? Math.round((state.requests.filter((r) => r.status === "matched" || state.replies.some((rep) => rep.requestId === r.id && rep.replyStatus === "have_it")).length / state.requests.length) * 100)
    : 0;
  const downtimeHoursAvoided = Number(state.orders.reduce((s, o) => s + Number(o.downtimeHoursAvoided || 0), 0).toFixed(1));
  const moneySavedInr = state.orders.reduce((s, o) => s + Number(o.moneySavedInr || 0), 0);
  const dualRoleMembers = state.members.filter((m) => m.buyCount > 0 && m.sellCount > 0).length;
  const activeLotsCount = state.lots.filter((l) => l.active).length;
  const mode1Orders = state.orders.filter((o) => o.sourceMode === "mode1_ai").length;
  const mode2Orders = state.orders.filter((o) => o.sourceMode === "mode2_browse").length;
  return { medianMatchMinutes, localMatchRatePct, downtimeHoursAvoided, moneySavedInr, dualRoleMembers, activeLotsCount, mode1Orders, mode2Orders };
}
