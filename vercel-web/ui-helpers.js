export function el(tag, attrs = {}, children = []) {
  const node = document.createElement(tag);
  for (const [k, v] of Object.entries(attrs || {})) {
    if (v === null || v === undefined || v === false) continue;
    if (k === "class") node.className = v;
    else if (k === "text") node.textContent = v;
    else if (k === "style" && typeof v === "string") node.setAttribute("style", v);
    else if (k.startsWith("on") && typeof v === "function") node.addEventListener(k.slice(2).toLowerCase(), v);
    else if (k === "checked") node.checked = Boolean(v);
    else if (k === "selected") node.selected = Boolean(v);
    else if (k === "value") node.value = v;
    else if (k === "disabled") node.disabled = Boolean(v);
    else node.setAttribute(k, String(v));
  }
  const list = Array.isArray(children) ? children : [children];
  for (const child of list) {
    if (child === null || child === undefined || child === false) continue;
    node.appendChild(typeof child === "string" || typeof child === "number" ? document.createTextNode(String(child)) : child);
  }
  return node;
}

let toastTimer;
export function showToast(msg) {
  const toast = document.getElementById("toast");
  if (!toast) return;
  toast.textContent = msg;
  toast.classList.remove("hidden");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => toast.classList.add("hidden"), 2600);
}

export function openModal(contentNode) {
  const backdrop = document.getElementById("modalBackdrop");
  const sheet = document.getElementById("modalSheet");
  sheet.replaceChildren(contentNode);
  backdrop.classList.remove("hidden");
}

export function closeModal() {
  const backdrop = document.getElementById("modalBackdrop");
  const sheet = document.getElementById("modalSheet");
  backdrop.classList.add("hidden");
  sheet.replaceChildren();
}

export function openWhatsApp(message) {
  window.open(`https://wa.me/?text=${encodeURIComponent(message)}`, "_blank", "noopener,noreferrer");
}

export function openTelegram(message) {
  window.open(`https://t.me/share/url?url=${encodeURIComponent(window.location.href)}&text=${encodeURIComponent(message)}`, "_blank", "noopener,noreferrer");
}

export function buildMenuShareText(lang) {
  if (lang === "hi") {
    return `*SpareRadar — MIDC नागपुर स्पेयर पार्ट रडार*\n1) पार्ट खोजें (Mode 1)\n2) लॉट ब्राउज़ करें (Mode 2)\n3) लॉट बेचें\nखोलें: ${window.location.href}`;
  }
  if (lang === "mr") {
    return `*SpareRadar — MIDC नागपूर स्पेअर पार्ट रडार*\n1) पार्ट शोधा (Mode 1)\n2) लॉट पहा (Mode 2)\n3) लॉट विका\nउघडा: ${window.location.href}`;
  }
  return `*SpareRadar — MIDC Nagpur Spare Part Radar*\n1) Find a part (Mode 1)\n2) Browse lots (Mode 2)\n3) Sell a lot\nOpen: ${window.location.href}`;
}

export function buildBroadcastText(req) {
  const tag = req.urgency === "line_down" ? "🚨 LINE DOWN" : req.urgency === "today" ? "🟠 TODAY" : "🟢 THIS WEEK";
  const eq = (req.equivalents || []).join(", ") || "-";
  const who = req.anonymousMode ? "Verified unit (No-Names mode)" : "Cluster Member";
  return `*SpareRadar Request* [${tag}]\nPart: ${req.partType} ${req.brand} ${req.modelNumber}\nSize: ${req.sizeSpec || "-"}\nEquivalents: ${eq}\nZone: MIDC ${req.zone} | From: ${who}\nNote: ${req.originalNote}\n\nReply: ✅ Have it | ⏱️ Can get in X hrs | ❌ No`;
}

export function urgencyPill(urgency, t) {
  if (urgency === "line_down") return el("span", { class: "pill pill-crimson", text: `● ${t.urgencyLineDown}` });
  if (urgency === "today") return el("span", { class: "pill pill-amber", text: t.urgencyToday });
  return el("span", { class: "pill pill-emerald", text: t.urgencyThisWeek });
}

export function freshnessPill(freshness, t) {
  if (freshness.state === "expired") return el("span", { class: "pill pill-crimson", text: `${t.expired} • ${freshness.days}d` });
  if (freshness.state === "check_due") return el("span", { class: "pill pill-amber", text: `${t.checkDue} • ${freshness.days}d` });
  return el("span", { class: "pill pill-emerald", text: `${t.fresh} • ${freshness.days}d` });
}

export function upiPayHref(amountInr, note) {
  const params = new URLSearchParams({
    pa: "spareradar.midc@upi",
    pn: "SpareRadar MIDC Escrow",
    am: String(Math.round(amountInr)),
    cu: "INR",
    tn: String(note || "SpareRadar order").slice(0, 60),
  });
  return `upi://pay?${params.toString()}`;
}
