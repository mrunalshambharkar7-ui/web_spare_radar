import { CATEGORIES, CONDITIONS, ZONES, parseCsvLots, parsePartSpec } from "./data.js";
import { computeMetrics, formatInr, lotFreshness, suggestPriceInr } from "./engine.js";
import { el, freshnessPill, openWhatsApp, showToast, upiPayHref } from "./ui-helpers.js";

export function renderSellView(ctx) {
  const { state, t, save, render, sellDraft, setSellDraft } = ctx;
  const wrap = el("div", { class: "stack" });

  // Single lot upload card
  const photoPreview = sellDraft.photoUrl
    ? el("img", { src: sellDraft.photoUrl, alt: "Selected part preview", class: "photo-preview" })
    : null;

  const photoInput = el("input", {
    type: "file",
    accept: "image/*",
    class: "input",
    onchange: (e) => {
      const f = e.target.files?.[0];
      if (!f) return;
      const reader = new FileReader();
      reader.onload = () => {
        const parsed = parsePartSpec(f.name.replace(/\.[^.]+$/, ""));
        setSellDraft({
          ...sellDraft,
          photoUrl: String(reader.result || ""),
          partName: sellDraft.partName || (parsed.modelNumber ? `${parsed.partType} ${parsed.modelNumber}` : ""),
          category: parsed.category !== "other" ? parsed.category : sellDraft.category,
          brand: sellDraft.brand || parsed.brand,
          modelNumber: sellDraft.modelNumber || parsed.modelNumber,
        });
        showToast("Photo attached — confirm details below");
        render();
      };
      reader.readAsDataURL(f);
    },
  });

  const nameIn = el("input", { class: "input", placeholder: "e.g. Deep Groove Bearing 6205-2RS", value: sellDraft.partName, oninput: (e) => { sellDraft.partName = e.target.value; } });
  const brandIn = el("input", { class: "input", placeholder: "e.g. SKF, NBC, Delta", value: sellDraft.brand, oninput: (e) => { sellDraft.brand = e.target.value; } });
  const modelIn = el("input", { class: "input", placeholder: "e.g. 6205-2RS1", value: sellDraft.modelNumber, oninput: (e) => { sellDraft.modelNumber = e.target.value; } });
  const sizeIn = el("input", { class: "input", placeholder: "e.g. 25×52×15 mm", value: sellDraft.sizeSpec, oninput: (e) => { sellDraft.sizeSpec = e.target.value; } });
  const catSel = el("select", { class: "select", onchange: (e) => { sellDraft.category = e.target.value; } },
    CATEGORIES.map((c) => el("option", { value: c, selected: sellDraft.category === c, text: c.toUpperCase() }))
  );
  const condSel = el("select", { class: "select", onchange: (e) => { sellDraft.condition = e.target.value; } },
    CONDITIONS.map((c) => el("option", { value: c, selected: sellDraft.condition === c, text: c.toUpperCase() }))
  );
  const zoneSel = el("select", { class: "select", onchange: (e) => { sellDraft.zone = e.target.value; } },
    ZONES.map((z) => el("option", { value: z, selected: sellDraft.zone === z, text: z }))
  );
  const qtyIn = el("input", { class: "input", type: "number", min: "1", value: sellDraft.quantity, oninput: (e) => { sellDraft.quantity = e.target.value; } });
  const priceIn = el("input", { class: "input", type: "number", min: "0", placeholder: "₹", value: sellDraft.priceInr, oninput: (e) => { sellDraft.priceInr = e.target.value; } });
  const anonChk = el("input", { type: "checkbox", checked: sellDraft.anonymous, onchange: (e) => { sellDraft.anonymous = e.target.checked; } });

  const uploadCard = el("section", { class: "card stack" }, [
    el("div", { class: "row-between" }, [
      el("h2", { class: "title-lg", text: t.sellLot }),
      el("span", { class: "pill pill-emerald", text: "30-day freshness" }),
    ]),
    el("div", { class: "field" }, [el("label", { text: "Part Photo (optional)" }), photoInput, photoPreview]),
    el("div", { class: "grid-2" }, [
      el("div", { class: "field" }, [el("label", { text: "Part Name *" }), nameIn]),
      el("div", { class: "field" }, [el("label", { text: "Category" }), catSel]),
      el("div", { class: "field" }, [el("label", { text: "Brand" }), brandIn]),
      el("div", { class: "field" }, [el("label", { text: "Model Number" }), modelIn]),
      el("div", { class: "field" }, [el("label", { text: "Size / Spec" }), sizeIn]),
      el("div", { class: "field" }, [el("label", { text: "Condition" }), condSel]),
      el("div", { class: "field" }, [el("label", { text: "MIDC Zone" }), zoneSel]),
      el("div", { class: "field" }, [el("label", { text: "Quantity" }), qtyIn]),
    ]),
    el("div", { class: "row-between" }, [
      el("div", { class: "field", style: "flex:1;min-width:160px;" }, [el("label", { text: "Price (₹ INR) *" }), priceIn]),
      el("button", {
        type: "button",
        class: "btn btn-outline",
        style: "margin-top:18px;",
        text: `💡 ${t.suggestPrice}`,
        onclick: () => {
          const s = suggestPriceInr(sellDraft.category, sellDraft.condition, 0);
          sellDraft.priceInr = String(s.suggested);
          sellDraft.baseline = s.baseline;
          priceIn.value = String(s.suggested);
          showToast(`Suggested ${formatInr(s.suggested)} (dealer baseline ${formatInr(s.baseline)})`);
        },
      }),
    ]),
    el("label", { class: "row body-sm", style: "cursor:pointer;" }, [anonChk, t.anonMode]),
    el("button", {
      type: "button",
      class: "btn btn-primary btn-block",
      text: "Publish Lot to Mode 2 Catalog",
      onclick: () => {
        if ((sellDraft.partName || "").trim().length < 2) {
          showToast("Enter a part name (min 2 chars).");
          return;
        }
        const price = Math.max(0, parseInt(sellDraft.priceInr, 10) || 0);
        const qty = Math.max(1, parseInt(sellDraft.quantity, 10) || 1);
        const baseline = sellDraft.baseline || Math.round(price * 1.1);
        const parsed = parsePartSpec(`${sellDraft.partName} ${sellDraft.brand} ${sellDraft.modelNumber}`);
        const newLot = {
          id: `lot_${Date.now()}`,
          partName: sellDraft.partName.trim(),
          category: sellDraft.category,
          brand: (sellDraft.brand || "Generic").trim(),
          modelNumber: (sellDraft.modelNumber || "").trim(),
          sizeSpec: (sellDraft.sizeSpec || "").trim(),
          equivalents: parsed.equivalents,
          condition: sellDraft.condition,
          quantity: qty,
          priceInr: price,
          dealerBaselineInr: baseline,
          priceRuleLabel: sellDraft.anonymous ? "Anonymous surplus listing" : "Fixed cluster lot price",
          sellerId: "mem_kaveri_plastics",
          sellerName: "Kaveri Polymer Extrusions",
          sellerType: "factory",
          sellerRating: 4.9,
          zone: sellDraft.zone,
          distanceKm: sellDraft.zone === "Hingna" ? 2.4 : 7.8,
          deliveryEtaMinutes: sellDraft.zone === "Hingna" ? 45 : 85,
          returnPolicy: "24-hour wrong-part return",
          visibility: sellDraft.anonymous ? "anonymous" : "public",
          anonymousLabel: `A verified unit in ${sellDraft.zone} • ${sellDraft.zone === "Hingna" ? 2.4 : 7.8} km`,
          lastCheckedEpochMs: Date.now(),
          active: true,
        };
        const matched = ctx.addLotAndCheckAlerts(newLot);
        setSellDraft({ partName: "", category: "bearing", brand: "", modelNumber: "", sizeSpec: "", condition: "new", zone: "Hingna", quantity: "1", priceInr: "", baseline: 0, anonymous: false, photoUrl: "" });
        showToast(matched > 0 ? `Lot listed! Triggered ${matched} watch alert(s).` : "Lot listed! Fresh for 30 days.");
        render();
      },
    }),
  ]);
  wrap.appendChild(uploadCard);

  // CSV Bulk Import card
  const csvInput = el("input", {
    type: "file",
    accept: ".csv,.txt",
    class: "input",
    onchange: (e) => {
      const f = e.target.files?.[0];
      if (!f) return;
      const reader = new FileReader();
      reader.onload = () => {
        const rows = parseCsvLots(String(reader.result || ""), "Hingna");
        if (!rows.length) {
          showToast("No valid CSV rows found.");
          return;
        }
        let alertHits = 0;
        rows.forEach((r, idx) => {
          alertHits += ctx.addLotAndCheckAlerts({
            id: `lot_csv_${Date.now()}_${idx}`,
            partName: r.partName,
            category: r.category,
            brand: r.brand,
            modelNumber: r.modelNumber,
            sizeSpec: r.sizeSpec,
            equivalents: parsePartSpec(`${r.partName} ${r.brand} ${r.modelNumber}`).equivalents,
            condition: r.condition,
            quantity: r.quantity,
            priceInr: r.priceInr,
            dealerBaselineInr: Math.round(r.priceInr * 1.1),
            priceRuleLabel: "Bulk CSV import",
            sellerId: "mem_vidarbha_bearings",
            sellerName: "Vidarbha Bearings & Seals",
            sellerType: "dealer",
            sellerRating: 4.8,
            zone: r.zone,
            distanceKm: r.zone === "Hingna" ? 1.8 : 8.4,
            deliveryEtaMinutes: r.zone === "Hingna" ? 40 : 90,
            returnPolicy: "24-hour wrong-part return",
            visibility: "public",
            anonymousLabel: "",
            lastCheckedEpochMs: Date.now(),
            active: true,
          });
        });
        showToast(`Imported ${rows.length} lots (${alertHits} alert matches)!`);
        render();
      };
      reader.readAsText(f);
    },
  });

  wrap.appendChild(el("section", { class: "card stack" }, [
    el("h3", { class: "title-md", text: "Bulk Excel / Tally CSV Import" }),
    el("p", { class: "muted", text: "Columns: partName, category, brand, model, size, condition, qty, price, zone" }),
    csvInput,
  ]));

  // 30-day stock check list
  const checkList = el("section", { class: "card stack" }, [
    el("h3", { class: "title-md", text: `Catalog & 30-Day Stock Checks (${state.lots.length})` }),
    ...state.lots.map((lot) => {
      const f = lotFreshness(lot);
      return el("div", { class: "card card-muted stack", style: "padding:12px;" }, [
        el("div", { class: "row-between" }, [
          el("div", { class: "min-w-0" }, [
            el("div", { class: "title-sm", text: lot.partName }),
            el("div", { class: "muted", text: `${lot.brand} ${lot.modelNumber} • ${formatInr(lot.priceInr)} • Qty ${lot.quantity}` }),
          ]),
          freshnessPill(f, t),
        ]),
        el("div", { class: "row" }, [
          el("button", {
            type: "button",
            class: "btn btn-sm btn-emerald",
            text: `✓ ${t.confirmInStock}`,
            onclick: () => {
              lot.lastCheckedEpochMs = Date.now();
              lot.active = true;
              save();
              showToast("Confirmed in stock for 30 more days!");
              render();
            },
          }),
          el("button", {
            type: "button",
            class: "btn btn-sm btn-outline",
            text: lot.active ? "Mark Sold / Pause" : "Reactivate",
            onclick: () => {
              lot.active = !lot.active;
              save();
              render();
            },
          }),
        ]),
      ]);
    }),
  ]);
  wrap.appendChild(checkList);

  return wrap;
}

export function renderClusterView(ctx) {
  const { state, t, save, render, clusterTab, setClusterTab, resetDemo } = ctx;
  const wrap = el("div", { class: "stack" });

  wrap.appendChild(el("div", { class: "seg-tabs" }, [
    el("button", { type: "button", class: `seg-tab ${clusterTab === "orders" ? "active" : ""}`, text: `${t.tabOrders} (${state.orders.length})`, onclick: () => { setClusterTab("orders"); render(); } }),
    el("button", { type: "button", class: `seg-tab ${clusterTab === "network" ? "active" : ""}`, text: `${t.tabNetwork} (${state.members.length})`, onclick: () => { setClusterTab("network"); render(); } }),
    el("button", { type: "button", class: `seg-tab ${clusterTab === "metrics" ? "active" : ""}`, text: t.tabMetrics, onclick: () => { setClusterTab("metrics"); render(); } }),
  ]));

  if (clusterTab === "orders") {
    state.orders.forEach((ord) => {
      const otpPickIn = el("input", { class: "input mono", placeholder: "4-digit Pickup OTP", maxlength: "6" });
      const otpDelIn = el("input", { class: "input mono", placeholder: "4-digit Delivery OTP", maxlength: "6" });
      const statusPillClass = ord.status === "closed" ? "pill-emerald" : ord.status === "dispatched" ? "pill-amber" : "pill-slate";
      const controls = [];

      if (ord.status === "reserved") {
        controls.push(el("button", {
          type: "button",
          class: "btn btn-primary btn-block",
          text: `📷 ${t.confirmPhoto}`,
          onclick: () => {
            ord.photoConfirmed = true;
            ord.status = "photo_confirmed";
            save();
            showToast("Actual part photo verified! Share Pickup OTP with rider.");
            render();
          },
        }));
      } else if (ord.status === "photo_confirmed") {
        controls.push(el("div", { class: "row" }, [
          otpPickIn,
          el("button", {
            type: "button",
            class: "btn btn-primary",
            text: "Verify Pickup",
            onclick: () => {
              if (otpPickIn.value.trim() !== ord.pickupOtp) {
                showToast(`Demo Pickup OTP is ${ord.pickupOtp}`);
                return;
              }
              ord.status = "dispatched";
              ord.upiStatus = "held";
              save();
              showToast("Pickup verified! Rider dispatched & UPI held.");
              render();
            },
          }),
        ]));
      } else if (ord.status === "dispatched") {
        controls.push(el("div", { class: "row" }, [
          el("a", { class: "btn btn-emerald", href: upiPayHref(ord.totalInr, ord.partTitle), text: t.payViaUpi }),
          otpDelIn,
          el("button", {
            type: "button",
            class: "btn btn-slate",
            text: "Verify Delivery",
            onclick: () => {
              if (otpDelIn.value.trim() !== ord.deliveryOtp) {
                showToast(`Demo Delivery OTP is ${ord.deliveryOtp}`);
                return;
              }
              ord.status = "delivered";
              ord.upiStatus = "released";
              save();
              showToast("Delivered! Payment released — rate the exchange.");
              render();
            },
          }),
        ]));
      } else if (ord.status === "delivered") {
        controls.push(el("div", { class: "stack" }, [
          el("div", { class: "muted", text: "Rate this exchange to update seller trust score:" }),
          el("div", { class: "row" }, [1, 2, 3, 4, 5].map((star) => el("button", {
            type: "button",
            class: "btn btn-sm btn-outline",
            text: `${star}★`,
            onclick: () => {
              ord.buyerRating = star;
              ord.status = "closed";
              const mem = state.members.find((m) => m.id === ord.sellerId);
              if (mem) {
                mem.reliabilityScore = Number((((mem.reliabilityScore * mem.completedExchanges) + star) / (mem.completedExchanges + 1)).toFixed(1));
                mem.completedExchanges += 1;
                mem.sellCount += 1;
              }
              save();
              showToast(`Rated ${star}★ — trust score updated!`);
              render();
            },
          }))),
        ]));
      }

      wrap.appendChild(el("article", { class: "card stack" }, [
        el("div", { class: "row-between" }, [
          el("div", { class: "row" }, [
            el("span", { class: `pill ${statusPillClass}`, text: ord.status.replace("_", " ").toUpperCase() }),
            el("span", { class: "pill pill-slate", text: ord.sourceMode === "mode1_ai" ? "MODE 1" : "MODE 2" }),
          ]),
          el("span", { class: "price", text: formatInr(ord.totalInr) }),
        ]),
        el("div", { class: "title-md", text: `${ord.partTitle} (Qty ${ord.quantity})` }),
        el("div", { class: "muted", text: `${ord.sellerDisplayName} • ${ord.distanceKm} km • Return: ${ord.returnWindowHours}h` }),
        el("div", { class: "muted mono", text: `Part ${formatInr(ord.partPriceInr)} + Rider ${formatInr(ord.riderFeeInr)} + Fee ${formatInr(ord.platformFeeInr)} • UPI: ${ord.upiStatus.toUpperCase()}` }),
        el("div", { class: "row" }, [
          el("div", { class: "otp-box" }, [el("div", { class: "muted", text: t.pickupOtp }), el("div", { class: "otp-code", text: ord.pickupOtp })]),
          el("div", { class: "otp-box" }, [el("div", { class: "muted", text: t.deliveryOtp }), el("div", { class: "otp-code", text: ord.deliveryOtp })]),
        ]),
        el("div", { class: "muted", text: `Rider: ${ord.riderName} (${ord.riderVehicle}) • ${ord.riderPhone}` }),
        ...controls,
        el("button", {
          type: "button",
          class: "btn btn-sm btn-outline-wa",
          text: "Share Dispatch & OTP on WhatsApp",
          onclick: () => openWhatsApp(`*SpareRadar Dispatch*\nPart: ${ord.partTitle}\nRider: ${ord.riderName} (${ord.riderVehicle})\nPickup OTP: ${ord.pickupOtp}\nDelivery OTP: ${ord.deliveryOtp}\nTotal: ${formatInr(ord.totalInr)}`),
        }),
      ]));
    });
  } else if (clusterTab === "network") {
    state.members.forEach((m) => {
      wrap.appendChild(el("article", { class: "card stack" }, [
        el("div", { class: "row-between" }, [
          el("div", {}, [
            el("div", { class: "title-md", text: m.name }),
            el("div", { class: "muted", text: `MIDC ${m.zone} • ${m.distanceKm} km • ${m.memberType.replace("_", " ")}` }),
          ]),
          el("span", { class: "pill pill-emerald", text: `★ ${m.reliabilityScore.toFixed(1)}` }),
        ]),
        el("div", { class: "row" }, [
          el("span", { class: "pill pill-slate mono", text: `GST ${m.gstin}` }),
          el("span", { class: "pill pill-amber", text: `${m.medianResponseMinutes}m reply` }),
          el("span", { class: "pill pill-slate", text: `${m.completedExchanges} done` }),
          m.buyCount > 0 && m.sellCount > 0 ? el("span", { class: "pill pill-emerald", text: "Buy+Sell" }) : null,
        ]),
        el("div", { class: "muted", text: `Likely stock: ${(m.likelihoodCategories || []).join(", ")}` }),
      ]));
    });
  } else {
    const m = computeMetrics(state);
    wrap.appendChild(el("div", { class: "kpi-grid" }, [
      el("div", { class: "kpi-card" }, [el("div", { class: "kpi-label", text: t.medianMatch }), el("div", { class: "kpi-val", text: `${m.medianMatchMinutes}m` }), el("div", { class: "kpi-note", text: "Target < 30m" })]),
      el("div", { class: "kpi-card" }, [el("div", { class: "kpi-label", text: t.localMatchRate }), el("div", { class: "kpi-val", text: `${m.localMatchRatePct}%` }), el("div", { class: "kpi-note", text: "Target > 60%" })]),
      el("div", { class: "kpi-card" }, [el("div", { class: "kpi-label", text: t.downtimeSaved }), el("div", { class: "kpi-val", text: `${m.downtimeHoursAvoided}h` }), el("div", { class: "kpi-note", text: formatInr(m.moneySavedInr) })]),
    ]));
    wrap.appendChild(el("section", { class: "card stack" }, [
      el("h3", { class: "title-md", text: "Cluster Breakdown" }),
      el("div", { class: "row" }, [
        el("span", { class: "pill pill-amber", text: `Mode 1 Orders: ${m.mode1Orders}` }),
        el("span", { class: "pill pill-slate", text: `Mode 2 Orders: ${m.mode2Orders}` }),
        el("span", { class: "pill pill-emerald", text: `Dual-role Members: ${m.dualRoleMembers}/${state.members.length}` }),
        el("span", { class: "pill pill-slate", text: `Active Lots: ${m.activeLotsCount}` }),
      ]),
    ]));

    const w = state.weights;
    const rows = [
      ["Speed / Delivery ETA", w.speedWeight],
      ["Distance", w.distanceWeight],
      ["Price", w.priceWeight],
      ["Seller Reliability", w.reliabilityWeight],
      ["Exact / Substitute Fit", w.fitWeight],
    ];
    wrap.appendChild(el("section", { class: "card stack" }, [
      el("div", { class: "row-between" }, [
        el("h3", { class: "title-md", text: t.adaptiveWeights }),
        el("span", { class: "pill pill-slate", text: `v${w.updateCount}` }),
      ]),
      ...rows.map(([label, val]) => el("div", { class: "weight-row" }, [
        el("div", { class: "row-between muted" }, [el("span", { text: label }), el("span", { class: "mono", text: `${Math.round(val * 100)}%` })]),
        el("div", { class: "weight-track" }, [el("div", { class: "weight-fill", style: `width:${Math.min(100, Math.round(val * 100))}%` })]),
      ])),
      el("div", { class: "muted", text: `Last update: ${w.lastReason}` }),
      el("button", { type: "button", class: "btn btn-outline btn-sm", text: t.resetDemo, onclick: resetDemo }),
    ]));
  }

  return wrap;
}
