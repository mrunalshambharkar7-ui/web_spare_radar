package com.example.data

object MidcDemoSeed {

    fun defaultWeights(userId: String): Map<String, Any> = mapOf(
        "userId" to userId,
        "speedWeight" to 0.30,
        "distanceWeight" to 0.20,
        "priceWeight" to 0.20,
        "reliabilityWeight" to 0.15,
        "fitWeight" to 0.15,
        "updateCount" to 1L,
        "lastReason" to "Pilot baseline (Line Down boosts speed & delivery ETA)",
    )

    data class SeedMember(val docId: String, val data: ClusterMember)
    data class SeedLot(val docId: String, val data: PartLot)
    data class SeedRequest(val docId: String, val data: PartRequest)
    data class SeedReply(val docId: String, val data: BroadcastReply)
    data class SeedOrder(val docId: String, val data: PartOrder)
    data class SeedAlert(val docId: String, val data: WatchAlert)

    fun members(uid: String): List<SeedMember> = listOf(
        SeedMember(
            "mem_vidarbha_bearings",
            ClusterMember(
                userId = uid, name = "Vidarbha Bearings & Seals", memberType = "dealer",
                zone = "Hingna", distanceKm = 1.8, gstin = "27AABCV4512F1Z9",
                gstVerified = true, visitVerified = true, reliabilityScore = 4.8,
                medianResponseMinutes = 6, completedExchanges = 42, dealerTier = "pro",
                buyCount = 4, sellCount = 38,
                likelihoodCategories = listOf("bearing", "belt", "valve"), phoneMask = "+91 98221 ••014",
            )
        ),
        SeedMember(
            "mem_orange_auto_drives",
            ClusterMember(
                userId = uid, name = "Orange City Drives & Automation", memberType = "dealer",
                zone = "Butibori", distanceKm = 8.4, gstin = "27AADCO8891M1Z2",
                gstVerified = true, visitVerified = true, reliabilityScore = 4.7,
                medianResponseMinutes = 9, completedExchanges = 29, dealerTier = "pro",
                buyCount = 2, sellCount = 27,
                likelihoodCategories = listOf("drive", "plc", "sensor"), phoneMask = "+91 98230 ••771",
            )
        ),
        SeedMember(
            "mem_deccan_pneumatics",
            ClusterMember(
                userId = uid, name = "Deccan Pneumatics Hub", memberType = "dealer",
                zone = "Hingna", distanceKm = 2.6, gstin = "27ABCFD1209K1Z4",
                gstVerified = true, visitVerified = true, reliabilityScore = 4.6,
                medianResponseMinutes = 11, completedExchanges = 21, dealerTier = "standard",
                buyCount = 3, sellCount = 18,
                likelihoodCategories = listOf("valve", "sensor"), phoneMask = "+91 94221 ••310",
            )
        ),
        SeedMember(
            "mem_satpura_spares",
            ClusterMember(
                userId = uid, name = "Satpura Industrial Mill Stores", memberType = "dealer",
                zone = "Kalmeshwar", distanceKm = 12.1, gstin = "27AAECS7741B1Z8",
                gstVerified = true, visitVerified = true, reliabilityScore = 4.4,
                medianResponseMinutes = 16, completedExchanges = 15, dealerTier = "standard",
                buyCount = 5, sellCount = 10,
                likelihoodCategories = listOf("bearing", "belt", "other"), phoneMask = "+91 97650 ••992",
            )
        ),
        SeedMember(
            "mem_kaveri_plastics",
            ClusterMember(
                userId = uid, name = "Kaveri Polymer Extrusions", memberType = "factory",
                zone = "Hingna", distanceKm = 3.2, gstin = "27AAFCK6621H1Z1",
                gstVerified = true, visitVerified = true, reliabilityScore = 4.9,
                medianResponseMinutes = 8, completedExchanges = 14, dealerTier = "none",
                buyCount = 8, sellCount = 6,
                likelihoodCategories = listOf("bearing", "drive", "sensor"), phoneMask = "+91 98225 ••118",
            )
        ),
        SeedMember(
            "mem_nagpur_forging",
            ClusterMember(
                userId = uid, name = "Nagpur Precision Forgings", memberType = "factory",
                zone = "Butibori", distanceKm = 9.5, gstin = "27AABCN9034P1Z6",
                gstVerified = true, visitVerified = true, reliabilityScore = 4.5,
                medianResponseMinutes = 14, completedExchanges = 11, dealerTier = "none",
                buyCount = 7, sellCount = 4,
                likelihoodCategories = listOf("bearing", "belt", "valve"), phoneMask = "+91 93700 ••552",
            )
        ),
        SeedMember(
            "mem_mihan_pharma",
            ClusterMember(
                userId = uid, name = "MIHAN CleanPack Systems", memberType = "factory",
                zone = "MIHAN", distanceKm = 11.2, gstin = "27AACCM3308R1Z3",
                gstVerified = true, visitVerified = true, reliabilityScore = 4.8,
                medianResponseMinutes = 12, completedExchanges = 9, dealerTier = "none",
                buyCount = 5, sellCount = 4,
                likelihoodCategories = listOf("sensor", "plc", "valve"), phoneMask = "+91 98901 ••204",
            )
        ),
        SeedMember(
            "mem_mahal_rewind",
            ClusterMember(
                userId = uid, name = "Mahal Motor Rewinding Works", memberType = "repair_shop",
                zone = "Hingna", distanceKm = 2.1, gstin = "27AGPPM1120E1Z5",
                gstVerified = true, visitVerified = true, reliabilityScore = 4.7,
                medianResponseMinutes = 7, completedExchanges = 19, dealerTier = "none",
                buyCount = 4, sellCount = 15,
                likelihoodCategories = listOf("bearing", "drive"), phoneMask = "+91 98233 ••641",
            )
        ),
    )

    // Pilot-first: seed Mode 2 uploaded lots FIRST so Mode 1 immediately has ranked recommendations!
    fun lots(uid: String, nowMs: Long): List<SeedLot> {
        val dayMs = 86_400_000L
        return listOf(
            SeedLot(
                "lot_skf_6205_vb",
                PartLot(
                    userId = uid, partName = "Deep Groove Ball Bearing 6205-2RS",
                    category = "bearing", brand = "SKF", modelNumber = "6205-2RS1",
                    sizeSpec = "25×52×15 mm", equivalents = listOf("FAG 6205-2RSR", "NBC 6205-2RS", "NSK 6205DDU"),
                    condition = "new", quantity = 14, priceInr = 460, dealerBaselineInr = 490,
                    priceRuleLabel = "6% below MRP (cluster dealer rate)",
                    sellerId = "mem_vidarbha_bearings", sellerName = "Vidarbha Bearings & Seals",
                    sellerType = "dealer", sellerRating = 4.8, sellerGstVerified = true,
                    zone = "Hingna", distanceKm = 1.8, deliveryEtaMinutes = 35,
                    returnPolicy = "24-hour wrong-part return", visibility = "public", anonymousLabel = "",
                    source = "ai_photo", aiConfidence = "High", imageKey = "bearing",
                    lastCheckedEpochMs = nowMs - (3 * dayMs), active = true,
                )
            ),
            SeedLot(
                "lot_nbc_6205_kaveri",
                PartLot(
                    userId = uid, partName = "Ball Bearing 6205-2RS (Surplus)",
                    category = "bearing", brand = "NBC", modelNumber = "6205-2RS",
                    sizeSpec = "25×52×15 mm", equivalents = listOf("SKF 6205-2RS1", "FAG 6205-2RSR"),
                    condition = "new", quantity = 6, priceInr = 340, dealerBaselineInr = 420,
                    priceRuleLabel = "Agreed 19% surplus factory discount",
                    sellerId = "mem_kaveri_plastics", sellerName = "Kaveri Polymer Extrusions",
                    sellerType = "factory", sellerRating = 4.9, sellerGstVerified = true,
                    zone = "Hingna", distanceKm = 3.2, deliveryEtaMinutes = 55,
                    returnPolicy = "48-hour exchange if unused", visibility = "anonymous",
                    anonymousLabel = "A verified factory in Hingna • 3.2 km",
                    source = "shelf_scan", aiConfidence = "High", imageKey = "bearing",
                    lastCheckedEpochMs = nowMs - (6 * dayMs), active = true,
                )
            ),
            SeedLot(
                "lot_fag_6205_mahal",
                PartLot(
                    userId = uid, partName = "Bearing 6205-2RSR C3",
                    category = "bearing", brand = "FAG", modelNumber = "6205-2RSR",
                    sizeSpec = "25×52×15 mm", equivalents = listOf("SKF 6205-2RS1", "NBC 6205-2RS"),
                    condition = "new", quantity = 4, priceInr = 410, dealerBaselineInr = 460,
                    priceRuleLabel = "Repair workshop fixed rate",
                    sellerId = "mem_mahal_rewind", sellerName = "Mahal Motor Rewinding Works",
                    sellerType = "repair_shop", sellerRating = 4.7, sellerGstVerified = true,
                    zone = "Hingna", distanceKm = 2.1, deliveryEtaMinutes = 40,
                    returnPolicy = "24-hour wrong-part return", visibility = "public", anonymousLabel = "",
                    source = "manual", aiConfidence = "High", imageKey = "bearing",
                    lastCheckedEpochMs = nowMs - (26 * dayMs), active = true, // Check due!
                )
            ),
            SeedLot(
                "lot_delta_vfd_orange",
                PartLot(
                    userId = uid, partName = "VFD Inverter Drive 2.2 kW (3HP)",
                    category = "drive", brand = "Delta", modelNumber = "VFD022EL43A",
                    sizeSpec = "3-Phase 415V", equivalents = listOf("ABB ACS150-03E", "Siemens V20 2.2kW"),
                    condition = "new", quantity = 2, priceInr = 14800, dealerBaselineInr = 16200,
                    priceRuleLabel = "Pro dealer rate (fixed)",
                    sellerId = "mem_orange_auto_drives", sellerName = "Orange City Drives & Automation",
                    sellerType = "dealer", sellerRating = 4.7, sellerGstVerified = true,
                    zone = "Butibori", distanceKm = 8.4, deliveryEtaMinutes = 95,
                    returnPolicy = "48-hour sealed box return", visibility = "public", anonymousLabel = "",
                    source = "csv_import", aiConfidence = "High", imageKey = "drive",
                    lastCheckedEpochMs = nowMs - (4 * dayMs), active = true,
                )
            ),
            SeedLot(
                "lot_abb_vfd_kaveri",
                PartLot(
                    userId = uid, partName = "ABB AC Drive 2.2 kW (Retired Line)",
                    category = "drive", brand = "ABB", modelNumber = "ACS150-03E-05A6-4",
                    sizeSpec = "3-Phase 415V • 5.6A", equivalents = listOf("Delta VFD022EL43A", "Siemens V20"),
                    condition = "used", quantity = 1, priceInr = 8900, dealerBaselineInr = 16500,
                    priceRuleLabel = "Surplus idle stock • 46% off",
                    sellerId = "mem_kaveri_plastics", sellerName = "Kaveri Polymer Extrusions",
                    sellerType = "factory", sellerRating = 4.9, sellerGstVerified = true,
                    zone = "Hingna", distanceKm = 3.2, deliveryEtaMinutes = 65,
                    returnPolicy = "72-hour bench test guarantee", visibility = "anonymous",
                    anonymousLabel = "A verified factory in Hingna • 3.2 km",
                    source = "ai_photo", aiConfidence = "High", imageKey = "drive",
                    lastCheckedEpochMs = nowMs - (9 * dayMs), active = true,
                )
            ),
            SeedLot(
                "lot_festo_valve_deccan",
                PartLot(
                    userId = uid, partName = "5/2 Pneumatic Solenoid Valve 24V DC",
                    category = "valve", brand = "Janatics", modelNumber = "DS255SR61",
                    sizeSpec = "1/4\" BSP • 24V DC", equivalents = listOf("Festo MFH-5-1/4", "SMC SY5120"),
                    condition = "new", quantity = 8, priceInr = 1180, dealerBaselineInr = 1320,
                    priceRuleLabel = "Fixed dealer price",
                    sellerId = "mem_deccan_pneumatics", sellerName = "Deccan Pneumatics Hub",
                    sellerType = "dealer", sellerRating = 4.6, sellerGstVerified = true,
                    zone = "Hingna", distanceKm = 2.6, deliveryEtaMinutes = 45,
                    returnPolicy = "24-hour wrong-part return", visibility = "public", anonymousLabel = "",
                    source = "csv_import", aiConfidence = "High", imageKey = "valve",
                    lastCheckedEpochMs = nowMs - (5 * dayMs), active = true,
                )
            ),
            SeedLot(
                "lot_omron_sensor_mihan",
                PartLot(
                    userId = uid, partName = "Inductive Proximity Sensor M12 NPN",
                    category = "sensor", brand = "Omron", modelNumber = "E2E-X3D1-N",
                    sizeSpec = "M12 • 3-Wire NO", equivalents = listOf("Pepperl+Fuchs NBB2-12GM", "Autonics PR12-4DN"),
                    condition = "new", quantity = 10, priceInr = 760, dealerBaselineInr = 850,
                    priceRuleLabel = "Cluster surplus fixed price",
                    sellerId = "mem_mihan_pharma", sellerName = "MIHAN CleanPack Systems",
                    sellerType = "factory", sellerRating = 4.8, sellerGstVerified = true,
                    zone = "MIHAN", distanceKm = 11.2, deliveryEtaMinutes = 110,
                    returnPolicy = "24-hour wrong-part return", visibility = "public", anonymousLabel = "",
                    source = "shelf_scan", aiConfidence = "Medium", imageKey = "valve",
                    lastCheckedEpochMs = nowMs - (2 * dayMs), active = true,
                )
            ),
            SeedLot(
                "lot_siemens_plc_orange",
                PartLot(
                    userId = uid, partName = "PLC Digital I/O Expansion Module SM1223",
                    category = "plc", brand = "Siemens", modelNumber = "6ES7223-1BL32",
                    sizeSpec = "16DI / 16DO 24V DC", equivalents = listOf("Delta DVP16SP", "Mitsubishi FX3U-16EYT"),
                    condition = "refurbished", quantity = 2, priceInr = 9400, dealerBaselineInr = 14900,
                    priceRuleLabel = "Tested refurbished rate",
                    sellerId = "mem_orange_auto_drives", sellerName = "Orange City Drives & Automation",
                    sellerType = "dealer", sellerRating = 4.7, sellerGstVerified = true,
                    zone = "Butibori", distanceKm = 8.4, deliveryEtaMinutes = 100,
                    returnPolicy = "7-day bench warranty", visibility = "public", anonymousLabel = "",
                    source = "ai_photo", aiConfidence = "High", imageKey = "drive",
                    lastCheckedEpochMs = nowMs - (7 * dayMs), active = true,
                )
            ),
            SeedLot(
                "lot_fenner_belt_forging",
                PartLot(
                    userId = uid, partName = "Cogged V-Belt B-52 (Matched Set)",
                    category = "belt", brand = "Fenner", modelNumber = "B-52 PB",
                    sizeSpec = "B-Section • 1320 mm", equivalents = listOf("Gates B52", "Pix B52"),
                    condition = "new", quantity = 9, priceInr = 390, dealerBaselineInr = 440,
                    priceRuleLabel = "Factory surplus rate",
                    sellerId = "mem_nagpur_forging", sellerName = "Nagpur Precision Forgings",
                    sellerType = "factory", sellerRating = 4.5, sellerGstVerified = true,
                    zone = "Butibori", distanceKm = 9.5, deliveryEtaMinutes = 90,
                    returnPolicy = "24-hour wrong-part return", visibility = "public", anonymousLabel = "",
                    source = "manual", aiConfidence = "High", imageKey = "bearing",
                    lastCheckedEpochMs = nowMs - (31 * dayMs), active = true, // Expired check demo!
                )
            ),
            SeedLot(
                "lot_autonics_sensor_deccan",
                PartLot(
                    userId = uid, partName = "Photoelectric Sensor M18 Diffuse",
                    category = "sensor", brand = "Autonics", modelNumber = "BRQM400-DDTA",
                    sizeSpec = "M18 • 400mm NPN", equivalents = listOf("Omron E3Z-D62", "Sick WTB12"),
                    condition = "new", quantity = 5, priceInr = 1290, dealerBaselineInr = 1480,
                    priceRuleLabel = "Dealer fixed rate",
                    sellerId = "mem_deccan_pneumatics", sellerName = "Deccan Pneumatics Hub",
                    sellerType = "dealer", sellerRating = 4.6, sellerGstVerified = true,
                    zone = "Hingna", distanceKm = 2.6, deliveryEtaMinutes = 50,
                    returnPolicy = "24-hour wrong-part return", visibility = "public", anonymousLabel = "",
                    source = "ai_photo", aiConfidence = "High", imageKey = "valve",
                    lastCheckedEpochMs = nowMs - (1 * dayMs), active = true,
                )
            ),
        )
    }

    fun requests(uid: String): List<SeedRequest> = listOf(
        SeedRequest(
            "req_line_down_6205",
            PartRequest(
                userId = uid,
                originalNote = "Line down! Hingna E-sector conveyor motor ka 6205 sealed bearing chahiye turant.",
                inputLang = "hi", urgency = "line_down", zone = "Hingna",
                hourlyDowntimeCostInr = 18000, normalProcurementHours = 24,
                anonymousMode = false, partType = "Deep Groove Ball Bearing",
                brand = "SKF", modelNumber = "6205-2RS", sizeSpec = "25×52×15 mm",
                category = "bearing", equivalents = listOf("FAG 6205-2RSR", "NBC 6205-2RS", "NSK 6205DDU"),
                searchSummary = "6205 sealed bearing (25×52×15 mm) for conveyor motor — cross-brand ok",
                recommendedLotIds = listOf("lot_skf_6205_vb", "lot_fag_6205_mahal", "lot_nbc_6205_kaveri"),
                broadcastRecipientIds = listOf("mem_vidarbha_bearings", "mem_mahal_rewind", "mem_kaveri_plastics", "mem_satpura_spares"),
                status = "open", matchedMinutes = 11,
            )
        ),
        SeedRequest(
            "req_vfd_butibori",
            PartRequest(
                userId = uid,
                originalNote = "2.2 kW 3-phase VFD drive urgent hava aahe, packaging line band aahe.",
                inputLang = "mr", urgency = "today", zone = "Butibori",
                hourlyDowntimeCostInr = 12000, normalProcurementHours = 36,
                anonymousMode = true, partType = "VFD Inverter Drive",
                brand = "Delta", modelNumber = "VFD022EL43A", sizeSpec = "2.2 kW 415V",
                category = "drive", equivalents = listOf("ABB ACS150", "Siemens V20 2.2kW"),
                searchSummary = "3-phase 415V 2.2 kW (3HP) variable frequency drive",
                recommendedLotIds = listOf("lot_delta_vfd_orange", "lot_abb_vfd_kaveri"),
                broadcastRecipientIds = listOf("mem_orange_auto_drives", "mem_kaveri_plastics", "mem_mahal_rewind"),
                status = "matched", matchedMinutes = 19,
            )
        ),
    )

    fun replies(uid: String): List<SeedReply> = listOf(
        SeedReply(
            "rep_vb_6205",
            BroadcastReply(
                userId = uid, requestId = "req_line_down_6205",
                memberId = "mem_vidarbha_bearings", memberName = "Vidarbha Bearings & Seals",
                memberType = "dealer", zone = "Hingna", distanceKm = 1.8, reliabilityScore = 4.8,
                replyStatus = "have_it", etaHours = 1, quotedPriceInr = 460, responseMinutes = 5,
                note = "14 pcs SKF 6205-2RS1 ready on counter, can hand over to rider immediately.",
                convertedLotId = "lot_skf_6205_vb",
            )
        ),
        SeedReply(
            "rep_mahal_6205",
            BroadcastReply(
                userId = uid, requestId = "req_line_down_6205",
                memberId = "mem_mahal_rewind", memberName = "Mahal Motor Rewinding Works",
                memberType = "repair_shop", zone = "Hingna", distanceKm = 2.1, reliabilityScore = 4.7,
                replyStatus = "have_it", etaHours = 1, quotedPriceInr = 410, responseMinutes = 7,
                note = "FAG C3 fresh sealed bearing available right now.",
                convertedLotId = "",
            )
        ),
        SeedReply(
            "rep_satpura_6205",
            BroadcastReply(
                userId = uid, requestId = "req_line_down_6205",
                memberId = "mem_satpura_spares", memberName = "Satpura Industrial Mill Stores",
                memberType = "dealer", zone = "Kalmeshwar", distanceKm = 12.1, reliabilityScore = 4.4,
                replyStatus = "can_get", etaHours = 3, quotedPriceInr = 445, responseMinutes = 16,
                note = "Can arrange from city depot in ~3 hrs.",
                convertedLotId = "",
            )
        ),
        SeedReply(
            "rep_orange_vfd",
            BroadcastReply(
                userId = uid, requestId = "req_vfd_butibori",
                memberId = "mem_orange_auto_drives", memberName = "Orange City Drives & Automation",
                memberType = "dealer", zone = "Butibori", distanceKm = 8.4, reliabilityScore = 4.7,
                replyStatus = "have_it", etaHours = 2, quotedPriceInr = 14800, responseMinutes = 9,
                note = "Sealed Delta 2.2 kW box in stock, 48h return window.",
                convertedLotId = "lot_delta_vfd_orange",
            )
        ),
    )

    fun orders(uid: String): List<SeedOrder> = listOf(
        SeedOrder(
            "ord_active_valve",
            PartOrder(
                userId = uid, sourceMode = "mode2_browse",
                requestId = "", lotId = "lot_festo_valve_deccan",
                partTitle = "5/2 Pneumatic Solenoid Valve 24V DC", category = "valve",
                brandModel = "Janatics DS255SR61", quantity = 2,
                sellerId = "mem_deccan_pneumatics", sellerDisplayName = "Deccan Pneumatics Hub",
                zone = "Hingna", distanceKm = 2.6, anonymous = false,
                photoConfirmed = true, partPriceInr = 2360, discountInr = 280,
                riderFeeInr = 140, platformFeeInr = 70, totalInr = 2570,
                riderName = "Rakesh Pawar", riderVehicle = "MH-31-EM-8824 • Bike",
                riderPhone = "+91 98231 ••905", pickupOtp = "5192", deliveryOtp = "8430",
                upiStatus = "held", returnWindowHours = 24, status = "dispatched",
                buyerRating = 0, sellerRating = 0,
                downtimeHoursAvoided = 18.0, moneySavedInr = 46000, matchMinutes = 14,
            )
        ),
        SeedOrder(
            "ord_closed_bearing",
            PartOrder(
                userId = uid, sourceMode = "mode1_ai",
                requestId = "req_vfd_butibori", lotId = "lot_abb_vfd_kaveri",
                partTitle = "ABB AC Drive 2.2 kW (Surplus)", category = "drive",
                brandModel = "ACS150-03E-05A6-4", quantity = 1,
                sellerId = "mem_kaveri_plastics", sellerDisplayName = "A verified factory in Hingna • 3.2 km",
                zone = "Hingna", distanceKm = 3.2, anonymous = true,
                photoConfirmed = true, partPriceInr = 8900, discountInr = 7600,
                riderFeeInr = 190, platformFeeInr = 180, totalInr = 9270,
                riderName = "Suresh Deshmukh", riderVehicle = "MH-31-CR-4412 • Mini-Van",
                riderPhone = "+91 98230 ••419", pickupOtp = "2740", deliveryOtp = "6615",
                upiStatus = "released", returnWindowHours = 72, status = "closed",
                buyerRating = 5, sellerRating = 5,
                downtimeHoursAvoided = 32.5, moneySavedInr = 148000, matchMinutes = 17,
            )
        ),
    )

    fun watchAlerts(uid: String): List<SeedAlert> = listOf(
        SeedAlert(
            "alert_6205_bearing",
            WatchAlert(
                userId = uid, query = "6205", category = "bearing",
                zone = "All", maxPriceInr = 500, active = true,
                matchedLotIds = listOf("lot_skf_6205_vb", "lot_nbc_6205_kaveri", "lot_fag_6205_mahal"),
            )
        ),
        SeedAlert(
            "alert_m12_sensor",
            WatchAlert(
                userId = uid, query = "M12", category = "sensor",
                zone = "All", maxPriceInr = 1000, active = true,
                matchedLotIds = listOf("lot_omron_sensor_mihan"),
            )
        ),
    )
}
