package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.roundToLong
import kotlin.random.Random

class ClusterRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun userRoot(uid: String) = db.collection("users").document(uid)

    private inline fun <reified T> observeSubcollection(
        subcollection: String,
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/$subcollection"
        emitAll(
            userRoot(uid).collection(subcollection)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMembers(): Flow<List<ClusterMember>> = observeSubcollection("members")
    fun observeLots(): Flow<List<PartLot>> = observeSubcollection("lots")
    fun observeRequests(): Flow<List<PartRequest>> = observeSubcollection("requests")
    fun observeReplies(): Flow<List<BroadcastReply>> = observeSubcollection("replies")
    fun observeOrders(): Flow<List<PartOrder>> = observeSubcollection("orders")
    fun observeWatchAlerts(): Flow<List<WatchAlert>> = observeSubcollection("watchAlerts")

    fun observeRankingWeights(): Flow<RankingWeights> = flow {
        val uid = requireUserId()
        val path = "users/$uid/rankingWeights/current"
        emitAll(
            userRoot(uid).collection("rankingWeights").document("current")
                .snapshots()
                .map { snap ->
                    snap.toObject(RankingWeights::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: RankingWeights(userId = uid)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMeta(): Flow<UserMeta?> = flow {
        val uid = requireUserId()
        val path = "users/$uid/profile/meta"
        emitAll(
            userRoot(uid).collection("profile").document("meta")
                .snapshots()
                .map { snap ->
                    snap.toObject(UserMeta::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensurePilotClusterSeeded(): Result<Unit> {
        val path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/profile/meta"
        return try {
            val uid = requireUserId()
            val metaRef = userRoot(uid).collection("profile").document("meta")
            val existingMeta = metaRef.get().await()
            if (existingMeta.exists() && existingMeta.getBoolean("seeded") == true) {
                return Result.success(Unit)
            }

            val nowMs = System.currentTimeMillis()
            val batch = db.batch()

            // Seed cluster members first
            MidcDemoSeed.members(uid).forEach { (docId, m) ->
                val ref = userRoot(uid).collection("members").document(docId)
                batch.set(ref, memberToCreateMap(uid, m))
            }

            // Pilot strategy: seed Mode 2 uploaded lots FIRST so Mode 1 works from Day 1
            MidcDemoSeed.lots(uid, nowMs).forEach { (docId, lot) ->
                val ref = userRoot(uid).collection("lots").document(docId)
                batch.set(ref, lotToCreateMap(uid, lot))
            }

            // Seed adaptive ranking weights
            val weightsMap = MidcDemoSeed.defaultWeights(uid).toMutableMap().apply {
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            batch.set(userRoot(uid).collection("rankingWeights").document("current"), weightsMap)

            // Seed requests & broadcast replies
            MidcDemoSeed.requests(uid).forEach { (docId, req) ->
                batch.set(userRoot(uid).collection("requests").document(docId), requestToCreateMap(uid, req))
            }
            MidcDemoSeed.replies(uid).forEach { (docId, rep) ->
                batch.set(userRoot(uid).collection("replies").document(docId), replyToCreateMap(uid, rep))
            }

            // Seed orders (1 dispatched with OTP, 1 closed showing downtime/money saved)
            MidcDemoSeed.orders(uid).forEach { (docId, ord) ->
                batch.set(userRoot(uid).collection("orders").document(docId), orderToCreateMap(uid, ord))
            }

            // Seed passive Mode 2 watch alerts
            MidcDemoSeed.watchAlerts(uid).forEach { (docId, alert) ->
                batch.set(userRoot(uid).collection("watchAlerts").document(docId), alertToCreateMap(uid, alert))
            }

            batch.set(
                metaRef,
                mapOf(
                    "userId" to uid,
                    "seeded" to true,
                    "preferredLang" to "en",
                    "defaultZone" to "Hingna",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun savePreferredLanguage(langCode: String): Result<Unit> {
        val safeLang = if (langCode in listOf("en", "hi", "mr")) langCode else "en"
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = userRoot(uid).collection("profile").document("meta")
        return try {
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(mapOf("preferredLang" to safeLang, "updatedAt" to FieldValue.serverTimestamp())).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "seeded" to false,
                        "preferredLang" to safeLang,
                        "defaultZone" to "Hingna",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun addLot(lot: PartLot, currentAlerts: List<WatchAlert> = emptyList()): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/lots"
        return try {
            val uid = requireUserId()
            require(lot.partName.trim().length >= 2) { "Part name must be at least 2 characters." }
            val ref = userRoot(uid).collection("lots").document()
            docPath = ref.path
            val safeLot = lot.copy(
                userId = uid,
                partName = lot.partName.trim().take(140),
                brand = lot.brand.trim().ifBlank { "Generic" }.take(80),
                modelNumber = lot.modelNumber.trim().take(80),
                sizeSpec = lot.sizeSpec.trim().take(80),
                category = lot.category.lowercase().ifBlank { "other" }.take(40),
                lastCheckedEpochMs = System.currentTimeMillis(),
                active = true,
            )
            ref.set(lotToCreateMap(uid, safeLot)).await()

            // Evaluate passive Watch Alerts immediately on new lot listing
            val createdLotWithId = safeLot.copy(id = ref.id)
            currentAlerts.filter { RankingEngine.lotMatchesAlert(createdLotWithId, it) }.forEach { alert ->
                if (alert.id.isNotBlank() && ref.id !in alert.matchedLotIds) {
                    val updatedMatches = (alert.matchedLotIds + ref.id).distinct().take(50)
                    userRoot(uid).collection("watchAlerts").document(alert.id)
                        .update(mapOf("matchedLotIds" to updatedMatches, "updatedAt" to FieldValue.serverTimestamp()))
                        .await()
                }
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun refreshLotStockCheck(lotId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/lots/$lotId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("lots").document(lotId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "lastCheckedEpochMs" to System.currentTimeMillis(),
                    "active" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleLotActive(lotId: String, active: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/lots/$lotId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("lots").document(lotId)
            docPath = ref.path
            ref.update(mapOf("active" to active, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createRequestWithBroadcast(
        request: PartRequest,
        recipients: List<ClusterMember>,
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/requests"
        return try {
            val uid = requireUserId()
            val reqRef = userRoot(uid).collection("requests").document()
            docPath = reqRef.path
            val batch = db.batch()
            val reqWithIds = request.copy(
                userId = uid,
                originalNote = request.originalNote.trim().take(1000).ifBlank { request.partType },
                partType = request.partType.trim().take(120).ifBlank { "Spare Part" },
                broadcastRecipientIds = recipients.take(10).map { it.id }.filter { it.isNotBlank() },
                recommendedLotIds = request.recommendedLotIds.take(10),
                status = "open",
            )
            batch.set(reqRef, requestToCreateMap(uid, reqWithIds))

            recipients.take(5).forEach { member ->
                val repRef = userRoot(uid).collection("replies").document()
                val reply = BroadcastReply(
                    userId = uid,
                    requestId = reqRef.id,
                    memberId = member.id,
                    memberName = member.name,
                    memberType = member.memberType,
                    zone = member.zone,
                    distanceKm = member.distanceKm,
                    reliabilityScore = member.reliabilityScore,
                    replyStatus = "pending",
                    etaHours = 0,
                    quotedPriceInr = 0,
                    responseMinutes = 0,
                    note = "",
                    convertedLotId = "",
                )
                batch.set(repRef, replyToCreateMap(uid, reply))
            }
            batch.commit().await()
            Result.success(reqRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitBroadcastReply(
        replyId: String,
        status: String,
        etaHours: Long,
        quotedPriceInr: Long,
        note: String,
        requestId: String,
        memberId: String,
        category: String,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/replies/$replyId"
        return try {
            val uid = requireUserId()
            val repRef = userRoot(uid).collection("replies").document(replyId)
            docPath = repRef.path
            val respMins = Random.nextLong(3L, 14L)
            repRef.update(
                mapOf(
                    "replyStatus" to status,
                    "etaHours" to etaHours.coerceIn(0L, 168L),
                    "quotedPriceInr" to quotedPriceInr.coerceIn(0L, 50_000_000L),
                    "responseMinutes" to respMins,
                    "note" to note.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            // First "Have it" reply moves request to matched & boosts member likelihood map
            if (status == "have_it") {
                if (requestId.isNotBlank()) {
                    userRoot(uid).collection("requests").document(requestId)
                        .update(
                            mapOf(
                                "status" to "matched",
                                "matchedMinutes" to respMins,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                }
                if (memberId.isNotBlank() && category.isNotBlank()) {
                    val memRef = userRoot(uid).collection("members").document(memberId)
                    val memSnap = memRef.get().await()
                    val existingCats = (memSnap.get("likelihoodCategories") as? List<*>)
                        ?.filterIsInstance<String>().orEmpty()
                    val updatedCats = (existingCats + category.lowercase()).distinct().take(20)
                    memRef.update(
                        mapOf(
                            "likelihoodCategories" to updatedCats,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun convertReplyToLot(
        reply: BroadcastReply,
        request: PartRequest,
        visibility: String,
        alerts: List<WatchAlert>,
    ): Result<String> {
        return try {
            val uid = requireUserId()
            val price = if (reply.quotedPriceInr > 0L) reply.quotedPriceInr else 650L
            val newLot = PartLot(
                userId = uid,
                partName = "${request.partType} ${request.modelNumber}".trim().take(140),
                category = request.category.ifBlank { "other" },
                brand = request.brand.ifBlank { "Standard" },
                modelNumber = request.modelNumber,
                sizeSpec = request.sizeSpec,
                equivalents = request.equivalents,
                condition = "new",
                quantity = 1L,
                priceInr = price,
                dealerBaselineInr = (price * 1.08).roundToLong(),
                priceRuleLabel = "Converted from live 'Have it' reply",
                sellerId = reply.memberId,
                sellerName = reply.memberName,
                sellerType = reply.memberType,
                sellerRating = reply.reliabilityScore,
                sellerGstVerified = true,
                zone = reply.zone,
                distanceKm = reply.distanceKm,
                deliveryEtaMinutes = (reply.etaHours.coerceAtLeast(1L) * 45L).coerceIn(25L, 240L),
                returnPolicy = "24-hour wrong-part return",
                visibility = visibility,
                anonymousLabel = "A verified unit in ${reply.zone} • ${reply.distanceKm} km",
                source = "reply_convert",
                aiConfidence = "Confirmed",
                imageKey = when (request.category.lowercase()) {
                    "drive", "plc" -> "drive"
                    "valve", "sensor" -> "valve"
                    else -> "bearing"
                },
                lastCheckedEpochMs = System.currentTimeMillis(),
                active = true,
            )
            val lotIdResult = addLot(newLot, alerts)
            val lotId = lotIdResult.getOrThrow()
            userRoot(uid).collection("replies").document(reply.id)
                .update(mapOf("convertedLotId" to lotId, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(lotId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "replies/${reply.id}")
            Result.failure(e)
        }
    }

    suspend fun createOrderFromLot(
        lot: PartLot,
        quantity: Long,
        sourceMode: String,
        requestId: String,
        hourlyDowntimeCostInr: Long,
        normalProcurementHours: Long,
        currentWeights: RankingWeights,
        referenceTopLot: PartLot?,
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/orders"
        return try {
            val uid = requireUserId()
            val safeQty = quantity.coerceIn(1L, lot.quantity.coerceAtLeast(1L))
            val partPrice = lot.priceInr * safeQty
            val baselineTotal = lot.dealerBaselineInr.coerceAtLeast(lot.priceInr) * safeQty
            val discount = (baselineTotal - partPrice).coerceAtLeast(0L)
            val riderFee = (90L + (lot.distanceKm * 18.0).roundToLong()).coerceIn(90L, 650L)
            val platformFee = (partPrice * 0.02).roundToLong().coerceIn(40L, 750L)
            val total = partPrice + riderFee + platformFee

            val deliveryHours = lot.deliveryEtaMinutes / 60.0
            val savedHours = (normalProcurementHours.toDouble() - deliveryHours).coerceAtLeast(1.5)
            val moneySaved = (savedHours * hourlyDowntimeCostInr.toDouble()).roundToLong()

            val pickupOtp = Random.nextInt(1000, 9999).toString()
            val deliveryOtp = Random.nextInt(1000, 9999).toString()
            val riders = listOf(
                Triple("Suresh Deshmukh", "MH-31-CR-4412 • Two-Wheeler", "+91 98230 ••419"),
                Triple("Rakesh Pawar", "MH-31-EM-8824 • Bike", "+91 98231 ••905"),
                Triple("Prakash Thakre", "MH-31-AT-1934 • Mini-Van", "+91 94225 ••120"),
            )
            val rider = riders[Random.nextInt(riders.size)]

            val orderRef = userRoot(uid).collection("orders").document()
            docPath = orderRef.path
            val order = PartOrder(
                userId = uid,
                sourceMode = sourceMode,
                requestId = requestId,
                lotId = lot.id,
                partTitle = lot.partName.take(160),
                category = lot.category,
                brandModel = "${lot.brand} ${lot.modelNumber}".trim().take(120),
                quantity = safeQty,
                sellerId = lot.sellerId,
                sellerDisplayName = lot.displaySellerName().take(140),
                zone = lot.zone,
                distanceKm = lot.distanceKm,
                anonymous = lot.visibility == "anonymous",
                photoConfirmed = false,
                partPriceInr = partPrice,
                discountInr = discount,
                riderFeeInr = riderFee,
                platformFeeInr = platformFee,
                totalInr = total,
                riderName = rider.first,
                riderVehicle = rider.second,
                riderPhone = rider.third,
                pickupOtp = pickupOtp,
                deliveryOtp = deliveryOtp,
                upiStatus = "pending",
                returnWindowHours = 24L,
                status = "reserved",
                buyerRating = 0L,
                sellerRating = 0L,
                downtimeHoursAvoided = (savedHours * 10).roundToLong() / 10.0,
                moneySavedInr = moneySaved,
                matchMinutes = if (sourceMode == "mode1_ai") Random.nextLong(6L, 22L) else 0L,
            )
            orderRef.set(orderToCreateMap(uid, order)).await()

            // Mark linked Mode 1 request matched if applicable
            if (requestId.isNotBlank()) {
                userRoot(uid).collection("requests").document(requestId)
                    .update(
                        mapOf(
                            "status" to "matched",
                            "matchedMinutes" to order.matchMinutes,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
            }

            // Cross-mode learning loop: adapt Mode 1 ranking weights from this choice
            val sourceLabel = if (sourceMode == "mode2_browse") "Mode 2 manual choice" else "Mode 1 selection"
            val updatedWeights = RankingEngine.adaptWeightsFromChoice(
                current = currentWeights,
                chosenLot = lot,
                referenceTopLot = referenceTopLot,
                sourceLabel = sourceLabel,
            )
            saveRankingWeights(uid, updatedWeights)

            Result.success(orderRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun saveRankingWeights(uid: String, w: RankingWeights) {
        val ref = userRoot(uid).collection("rankingWeights").document("current")
        val snap = ref.get().await()
        if (snap.exists()) {
            ref.update(
                mapOf(
                    "speedWeight" to w.speedWeight,
                    "distanceWeight" to w.distanceWeight,
                    "priceWeight" to w.priceWeight,
                    "reliabilityWeight" to w.reliabilityWeight,
                    "fitWeight" to w.fitWeight,
                    "updateCount" to w.updateCount,
                    "lastReason" to w.lastReason,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } else {
            ref.set(
                mapOf(
                    "userId" to uid,
                    "speedWeight" to w.speedWeight,
                    "distanceWeight" to w.distanceWeight,
                    "priceWeight" to w.priceWeight,
                    "reliabilityWeight" to w.reliabilityWeight,
                    "fitWeight" to w.fitWeight,
                    "updateCount" to w.updateCount,
                    "lastReason" to w.lastReason,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
    }

    suspend fun advanceOrder(
        orderId: String,
        updates: Map<String, Any>,
        sellerIdForRating: String? = null,
        ratingGiven: Long? = null,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/orders/$orderId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("orders").document(orderId)
            docPath = ref.path
            val payload = updates.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            ref.update(payload).await()

            if (!sellerIdForRating.isNullOrBlank() && ratingGiven != null && ratingGiven in 1L..5L) {
                val memRef = userRoot(uid).collection("members").document(sellerIdForRating)
                val memSnap = memRef.get().await()
                if (memSnap.exists()) {
                    val prevScore = (memSnap.get("reliabilityScore") as? Number)?.toDouble() ?: 4.5
                    val prevCount = (memSnap.get("completedExchanges") as? Number)?.toLong() ?: 1L
                    val prevSell = (memSnap.get("sellCount") as? Number)?.toLong() ?: 0L
                    val newScore = (((prevScore * prevCount) + ratingGiven) / (prevCount + 1))
                        .coerceIn(1.0, 5.0)
                    val rounded = (newScore * 10).roundToLong() / 10.0
                    memRef.update(
                        mapOf(
                            "reliabilityScore" to rounded,
                            "completedExchanges" to (prevCount + 1L),
                            "sellCount" to (prevSell + 1L),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addWatchAlert(
        query: String,
        category: String,
        zone: String,
        maxPriceInr: Long,
        existingLots: List<PartLot>,
    ): Result<Int> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/watchAlerts"
        return try {
            val uid = requireUserId()
            require(query.trim().isNotBlank() || category != "all") { "Enter a part keyword or pick a category." }
            val ref = userRoot(uid).collection("watchAlerts").document()
            docPath = ref.path
            val draft = WatchAlert(
                userId = uid,
                query = query.trim().ifBlank { category }.take(120),
                category = category.ifBlank { "all" },
                zone = zone.ifBlank { "All" },
                maxPriceInr = maxPriceInr.coerceAtLeast(0L),
                active = true,
            )
            val matches = existingLots.filter { RankingEngine.lotMatchesAlert(it, draft) }
                .map { it.id }.filter { it.isNotBlank() }.take(50)
            ref.set(alertToCreateMap(uid, draft.copy(matchedLotIds = matches))).await()
            Result.success(matches.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteWatchAlert(alertId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/watchAlerts/$alertId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("watchAlerts").document(alertId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // ---- 1:1 Rule-Aligned Write Maps (no "id", no nulls, server timestamps) ----

    private fun memberToCreateMap(uid: String, m: ClusterMember): Map<String, Any> = mapOf(
        "userId" to uid,
        "name" to m.name,
        "memberType" to m.memberType,
        "zone" to m.zone,
        "distanceKm" to m.distanceKm,
        "gstin" to m.gstin,
        "gstVerified" to m.gstVerified,
        "visitVerified" to m.visitVerified,
        "reliabilityScore" to m.reliabilityScore,
        "medianResponseMinutes" to m.medianResponseMinutes,
        "completedExchanges" to m.completedExchanges,
        "dealerTier" to m.dealerTier,
        "buyCount" to m.buyCount,
        "sellCount" to m.sellCount,
        "likelihoodCategories" to m.likelihoodCategories,
        "phoneMask" to m.phoneMask,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    private fun lotToCreateMap(uid: String, l: PartLot): Map<String, Any> = mapOf(
        "userId" to uid,
        "partName" to l.partName,
        "category" to l.category,
        "brand" to l.brand,
        "modelNumber" to l.modelNumber,
        "sizeSpec" to l.sizeSpec,
        "equivalents" to l.equivalents.take(15),
        "condition" to l.condition,
        "quantity" to l.quantity,
        "priceInr" to l.priceInr,
        "dealerBaselineInr" to l.dealerBaselineInr,
        "priceRuleLabel" to l.priceRuleLabel,
        "sellerId" to l.sellerId,
        "sellerName" to l.sellerName,
        "sellerType" to l.sellerType,
        "sellerRating" to l.sellerRating,
        "sellerGstVerified" to l.sellerGstVerified,
        "zone" to l.zone,
        "distanceKm" to l.distanceKm,
        "deliveryEtaMinutes" to l.deliveryEtaMinutes,
        "returnPolicy" to l.returnPolicy,
        "visibility" to l.visibility,
        "anonymousLabel" to l.anonymousLabel,
        "source" to l.source,
        "aiConfidence" to l.aiConfidence,
        "imageKey" to l.imageKey,
        "lastCheckedEpochMs" to l.lastCheckedEpochMs,
        "active" to l.active,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    private fun requestToCreateMap(uid: String, r: PartRequest): Map<String, Any> = mapOf(
        "userId" to uid,
        "originalNote" to r.originalNote,
        "inputLang" to if (r.inputLang in listOf("en", "hi", "mr")) r.inputLang else "en",
        "urgency" to r.urgency,
        "zone" to r.zone,
        "hourlyDowntimeCostInr" to r.hourlyDowntimeCostInr,
        "normalProcurementHours" to r.normalProcurementHours,
        "anonymousMode" to r.anonymousMode,
        "partType" to r.partType,
        "brand" to r.brand,
        "modelNumber" to r.modelNumber,
        "sizeSpec" to r.sizeSpec,
        "category" to r.category,
        "equivalents" to r.equivalents.take(15),
        "searchSummary" to r.searchSummary,
        "recommendedLotIds" to r.recommendedLotIds.take(10),
        "broadcastRecipientIds" to r.broadcastRecipientIds.take(30),
        "status" to r.status,
        "matchedMinutes" to r.matchedMinutes,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    private fun replyToCreateMap(uid: String, rep: BroadcastReply): Map<String, Any> = mapOf(
        "userId" to uid,
        "requestId" to rep.requestId,
        "memberId" to rep.memberId,
        "memberName" to rep.memberName,
        "memberType" to rep.memberType,
        "zone" to rep.zone,
        "distanceKm" to rep.distanceKm,
        "reliabilityScore" to rep.reliabilityScore,
        "replyStatus" to rep.replyStatus,
        "etaHours" to rep.etaHours,
        "quotedPriceInr" to rep.quotedPriceInr,
        "responseMinutes" to rep.responseMinutes,
        "note" to rep.note,
        "convertedLotId" to rep.convertedLotId,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    private fun orderToCreateMap(uid: String, o: PartOrder): Map<String, Any> = mapOf(
        "userId" to uid,
        "sourceMode" to o.sourceMode,
        "requestId" to o.requestId,
        "lotId" to o.lotId,
        "partTitle" to o.partTitle,
        "category" to o.category,
        "brandModel" to o.brandModel,
        "quantity" to o.quantity,
        "sellerId" to o.sellerId,
        "sellerDisplayName" to o.sellerDisplayName,
        "zone" to o.zone,
        "distanceKm" to o.distanceKm,
        "anonymous" to o.anonymous,
        "photoConfirmed" to o.photoConfirmed,
        "partPriceInr" to o.partPriceInr,
        "discountInr" to o.discountInr,
        "riderFeeInr" to o.riderFeeInr,
        "platformFeeInr" to o.platformFeeInr,
        "totalInr" to o.totalInr,
        "riderName" to o.riderName,
        "riderVehicle" to o.riderVehicle,
        "riderPhone" to o.riderPhone,
        "pickupOtp" to o.pickupOtp,
        "deliveryOtp" to o.deliveryOtp,
        "upiStatus" to o.upiStatus,
        "returnWindowHours" to o.returnWindowHours,
        "status" to o.status,
        "buyerRating" to o.buyerRating,
        "sellerRating" to o.sellerRating,
        "downtimeHoursAvoided" to o.downtimeHoursAvoided,
        "moneySavedInr" to o.moneySavedInr,
        "matchMinutes" to o.matchMinutes,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    private fun alertToCreateMap(uid: String, a: WatchAlert): Map<String, Any> = mapOf(
        "userId" to uid,
        "query" to a.query,
        "category" to a.category,
        "zone" to a.zone,
        "maxPriceInr" to a.maxPriceInr,
        "active" to a.active,
        "matchedLotIds" to a.matchedLotIds.take(50),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}
