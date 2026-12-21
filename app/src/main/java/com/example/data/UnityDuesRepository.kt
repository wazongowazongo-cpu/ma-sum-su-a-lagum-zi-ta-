package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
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
import java.util.UUID

class UnityDuesRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    private fun userRoot(uid: String) = db.collection("users").document(uid)

    private inline fun <reified T> observeCollection(
        subcollection: String,
        targetUid: String
    ): Flow<List<T>> = flow {
        val path = "users/$targetUid/$subcollection"
        emitAll(
            userRoot(targetUid).collection(subcollection)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == targetUid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeGroupSettings(uid: String): Flow<GroupSettings> = flow {
        val path = "users/$uid/settings/group"
        emitAll(
            userRoot(uid).collection("settings").document("group")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(GroupSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: GroupSettings()
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMembers(uid: String): Flow<List<Member>> = observeCollection("members", uid)

    fun observeWeeklyDues(uid: String): Flow<List<WeeklyDueRecord>> = observeCollection("weekly_dues", uid)

    fun observeSupportCycles(uid: String): Flow<List<MonthlySupportCycle>> = observeCollection("support_cycles", uid)

    fun observeSupportContributions(uid: String): Flow<List<SupportContribution>> =
        observeCollection("support_contributions", uid)

    fun observeSupportPayouts(uid: String): Flow<List<SupportPayout>> = observeCollection("support_payouts", uid)

    fun observeMeetings(uid: String): Flow<List<SundayMeeting>> = observeCollection("meetings", uid)

    fun observeAttendance(uid: String): Flow<List<AttendanceRecord>> = observeCollection("attendance", uid)

    fun observeAnnouncements(uid: String): Flow<List<Announcement>> = observeCollection("announcements", uid)

    // --- Group Settings ---

    suspend fun saveGroupSettings(
        groupName: String,
        defaultWeeklyDuePesewas: Long,
        monthlySavingsDeductionPesewas: Long = CurrencyAndDateUtils.MONTHLY_SAVINGS_DEDUCTION_PESEWAS,
        monthlyPocketContributionPesewas: Long = CurrencyAndDateUtils.MONTHLY_POCKET_CONTRIBUTION_PESEWAS
    ): Result<Unit> {
        var path = "users/unauthenticated/settings/group"
        return try {
            val uid = requireUserId()
            val cleanName = groupName.trim()
            require(cleanName.length in 2..80) { "Group name must be between 2 and 80 characters." }
            require(defaultWeeklyDuePesewas in 0L..100_000_000L) { "Weekly dues amount is out of range." }
            require(monthlySavingsDeductionPesewas in 0L..100_000_000L) { "Monthly deduction amount is out of range." }
            require(monthlyPocketContributionPesewas in 0L..100_000_000L) { "Pocket contribution amount is out of range." }

            val docRef = userRoot(uid).collection("settings").document("group")
            path = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "groupName" to cleanName,
                        "defaultWeeklyDuePesewas" to defaultWeeklyDuePesewas,
                        "monthlySavingsDeductionPesewas" to monthlySavingsDeductionPesewas,
                        "monthlyPocketContributionPesewas" to monthlyPocketContributionPesewas,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "groupName" to cleanName,
                        "defaultWeeklyDuePesewas" to defaultWeeklyDuePesewas,
                        "monthlySavingsDeductionPesewas" to monthlySavingsDeductionPesewas,
                        "monthlyPocketContributionPesewas" to monthlyPocketContributionPesewas,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Members ---

    suspend fun addMember(
        fullName: String,
        phone: String,
        memberCode: String,
        role: MemberRole,
        status: MemberStatus,
        openingSavingsPesewas: Long,
        notes: String
    ): Result<String> {
        var path = "users/unauthenticated/members"
        return try {
            val uid = requireUserId()
            val cleanName = fullName.trim()
            val cleanPhone = phone.trim().take(30)
            val cleanCode = memberCode.trim().take(20)
            val cleanNotes = notes.trim().take(300)

            require(cleanName.length in 2..100) { "Full name must be between 2 and 100 characters." }
            require(cleanCode.isNotEmpty()) { "Member code is required." }
            require(openingSavingsPesewas in 0L..10_000_000_000L) { "Opening savings must be zero or greater." }

            val docRef = userRoot(uid).collection("members").document("mem_${UUID.randomUUID().toString().take(12)}")
            path = docRef.path
            docRef.set(
                mapOf(
                    "fullName" to cleanName,
                    "phone" to cleanPhone,
                    "memberCode" to cleanCode,
                    "roleTitle" to role.name,
                    "status" to status.name,
                    "savingsBalancePesewas" to openingSavingsPesewas,
                    "totalDepositedPesewas" to openingSavingsPesewas,
                    "totalSupportContributedPesewas" to 0L,
                    "totalSupportReceivedPesewas" to 0L,
                    "notes" to cleanNotes,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMember(
        memberId: String,
        fullName: String,
        phone: String,
        memberCode: String,
        role: MemberRole,
        status: MemberStatus,
        notes: String
    ): Result<Unit> {
        var path = "users/unauthenticated/members/$memberId"
        return try {
            val uid = requireUserId()
            val cleanName = fullName.trim()
            val cleanPhone = phone.trim().take(30)
            val cleanCode = memberCode.trim().take(20)
            val cleanNotes = notes.trim().take(300)

            require(memberId.isNotBlank()) { "Member ID is required." }
            require(cleanName.length in 2..100) { "Full name must be between 2 and 100 characters." }
            require(cleanCode.isNotEmpty()) { "Member code is required." }

            val docRef = userRoot(uid).collection("members").document(memberId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "fullName" to cleanName,
                    "phone" to cleanPhone,
                    "memberCode" to cleanCode,
                    "roleTitle" to role.name,
                    "status" to status.name,
                    "notes" to cleanNotes,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMember(memberId: String): Result<Unit> {
        var path = "users/unauthenticated/members/$memberId"
        return try {
            val uid = requireUserId()
            require(memberId.isNotBlank()) { "Member ID is required." }
            val docRef = userRoot(uid).collection("members").document(memberId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Weekly Sunday Dues ---

    suspend fun recordWeeklyDue(
        member: Member,
        sundayDate: String,
        amountPesewas: Long,
        status: DueStatus,
        paymentMethod: PaymentMethod,
        notes: String,
        existingRecord: WeeklyDueRecord?
    ): Result<Unit> {
        var path = "users/unauthenticated/weekly_dues"
        return try {
            val uid = requireUserId()
            require(member.id.isNotBlank()) { "Invalid member." }
            require(amountPesewas in 0L..100_000_000L) { "Amount is out of valid range." }

            val dueId = existingRecord?.id?.takeIf { it.isNotBlank() }
                ?: "${CurrencyAndDateUtils.sanitizeIdPart(sundayDate)}_${CurrencyAndDateUtils.sanitizeIdPart(member.id)}"
            val monthKey = CurrencyAndDateUtils.monthKeyFromDate(sundayDate)
            val cleanMethod = if (status == DueStatus.PAID) {
                if (paymentMethod == PaymentMethod.NONE) PaymentMethod.CASH else paymentMethod
            } else PaymentMethod.NONE
            val cleanNotes = notes.trim().take(200)

            val prevPaidAmount = if (existingRecord?.status == DueStatus.PAID.name) existingRecord.amountPesewas else 0L
            val newPaidAmount = if (status == DueStatus.PAID) amountPesewas else 0L
            val savingsDelta = newPaidAmount - prevPaidAmount

            if (savingsDelta < 0L && member.savingsBalancePesewas + savingsDelta < 0L) {
                throw IllegalArgumentException(
                    "Cannot reverse payment: ${member.fullName}'s savings balance (${CurrencyAndDateUtils.formatGhs(member.savingsBalancePesewas)}) is lower than ${CurrencyAndDateUtils.formatGhs(-savingsDelta)}."
                )
            }

            val dueRef = userRoot(uid).collection("weekly_dues").document(dueId)
            val memberRef = userRoot(uid).collection("members").document(member.id)
            path = dueRef.path

            val batch = db.batch()
            if (existingRecord != null) {
                batch.update(
                    dueRef,
                    mapOf(
                        "sundayDate" to sundayDate,
                        "monthKey" to monthKey,
                        "memberName" to member.fullName,
                        "amountPesewas" to amountPesewas,
                        "status" to status.name,
                        "paymentMethod" to cleanMethod.name,
                        "notes" to cleanNotes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    dueRef,
                    mapOf(
                        "sundayDate" to sundayDate,
                        "monthKey" to monthKey,
                        "memberId" to member.id,
                        "memberName" to member.fullName,
                        "amountPesewas" to amountPesewas,
                        "status" to status.name,
                        "paymentMethod" to cleanMethod.name,
                        "notes" to cleanNotes,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            if (savingsDelta != 0L) {
                val updatedBalance = (member.savingsBalancePesewas + savingsDelta).coerceAtLeast(0L)
                val updatedDeposited = (member.totalDepositedPesewas + savingsDelta).coerceAtLeast(0L)
                batch.update(
                    memberRef,
                    mapOf(
                        "savingsBalancePesewas" to updatedBalance,
                        "totalDepositedPesewas" to updatedDeposited,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordAllPendingWeeklyDues(
        members: List<Member>,
        existingDuesForSunday: Map<String, WeeklyDueRecord>,
        sundayDate: String,
        amountPesewas: Long,
        paymentMethod: PaymentMethod
    ): Result<Int> {
        var path = "users/unauthenticated/weekly_dues"
        return try {
            val uid = requireUserId()
            require(amountPesewas > 0L && amountPesewas <= 100_000_000L) { "Please set a valid weekly dues amount." }
            val monthKey = CurrencyAndDateUtils.monthKeyFromDate(sundayDate)
            val targets = members.filter {
                it.status == MemberStatus.ACTIVE.name &&
                    existingDuesForSunday[it.id]?.status != DueStatus.PAID.name &&
                    existingDuesForSunday[it.id]?.status != DueStatus.EXEMPT.name
            }
            if (targets.isEmpty()) return Result.success(0)

            val batch = db.batch()
            targets.take(200).forEach { member ->
                val existing = existingDuesForSunday[member.id]
                val dueId = existing?.id?.takeIf { it.isNotBlank() }
                    ?: "${CurrencyAndDateUtils.sanitizeIdPart(sundayDate)}_${CurrencyAndDateUtils.sanitizeIdPart(member.id)}"
                val dueRef = userRoot(uid).collection("weekly_dues").document(dueId)
                val memberRef = userRoot(uid).collection("members").document(member.id)
                path = dueRef.path
                val cleanMethod = if (paymentMethod == PaymentMethod.NONE) PaymentMethod.CASH else paymentMethod

                if (existing != null) {
                    batch.update(
                        dueRef,
                        mapOf(
                            "sundayDate" to sundayDate,
                            "monthKey" to monthKey,
                            "memberName" to member.fullName,
                            "amountPesewas" to amountPesewas,
                            "status" to DueStatus.PAID.name,
                            "paymentMethod" to cleanMethod.name,
                            "notes" to "Bulk Sunday collection",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    batch.set(
                        dueRef,
                        mapOf(
                            "sundayDate" to sundayDate,
                            "monthKey" to monthKey,
                            "memberId" to member.id,
                            "memberName" to member.fullName,
                            "amountPesewas" to amountPesewas,
                            "status" to DueStatus.PAID.name,
                            "paymentMethod" to cleanMethod.name,
                            "notes" to "Bulk Sunday collection",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.update(
                    memberRef,
                    mapOf(
                        "savingsBalancePesewas" to member.savingsBalancePesewas + amountPesewas,
                        "totalDepositedPesewas" to member.totalDepositedPesewas + amountPesewas,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(targets.size.coerceAtMost(200))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Monthly Member Support System (under Weekly Dues) ---

    suspend fun recordSupportContribution(
        member: Member,
        monthKey: String,
        absent: Boolean,
        savingsDeductionPesewas: Long = CurrencyAndDateUtils.MONTHLY_SAVINGS_DEDUCTION_PESEWAS,
        pocketContributionPesewas: Long = CurrencyAndDateUtils.MONTHLY_POCKET_CONTRIBUTION_PESEWAS,
        notes: String,
        existingContribution: SupportContribution?,
        existingCycle: MonthlySupportCycle?
    ): Result<Unit> {
        var path = "users/unauthenticated/support_contributions"
        return try {
            val uid = requireUserId()
            require(member.id.isNotBlank()) { "Invalid member." }
            val extraPocket = if (absent) 0L else pocketContributionPesewas
            val absentDeduction = if (absent) pocketContributionPesewas else 0L
            val totalContribution = savingsDeductionPesewas + extraPocket + absentDeduction
            val totalSavingsDeducted = savingsDeductionPesewas + absentDeduction

            val prevSavingsDeducted = if (existingContribution?.deductionApplied == true) {
                existingContribution.savingsDeductionPesewas + existingContribution.absentSavingsDeductionPesewas
            } else 0L
            val prevTotalContribution = existingContribution?.totalContributionPesewas ?: 0L

            val additionalSavingsNeeded = totalSavingsDeducted - prevSavingsDeducted
            if (additionalSavingsNeeded > member.savingsBalancePesewas) {
                val shortfall = additionalSavingsNeeded - member.savingsBalancePesewas
                throw IllegalArgumentException(
                    "${member.fullName} needs ${CurrencyAndDateUtils.formatGhs(additionalSavingsNeeded)} in savings " +
                        "(current: ${CurrencyAndDateUtils.formatGhs(member.savingsBalancePesewas)}, short by ${CurrencyAndDateUtils.formatGhs(shortfall)})."
                )
            }

            val contribId = existingContribution?.id?.takeIf { it.isNotBlank() }
                ?: "${CurrencyAndDateUtils.sanitizeIdPart(monthKey)}_${CurrencyAndDateUtils.sanitizeIdPart(member.id)}"
            val contribRef = userRoot(uid).collection("support_contributions").document(contribId)
            val memberRef = userRoot(uid).collection("members").document(member.id)
            val cycleRef = userRoot(uid).collection("support_cycles").document(monthKey)
            path = contribRef.path

            val defaultNote = if (absent) {
                "Absent: GH₵50 extra deducted from savings"
            } else {
                "Present: GH₵50 paid from pocket"
            }
            val cleanNotes = notes.trim().ifEmpty { defaultNote }.take(200)

            val batch = db.batch()
            if (existingContribution != null) {
                batch.update(
                    contribRef,
                    mapOf(
                        "memberName" to member.fullName,
                        "savingsDeductionPesewas" to savingsDeductionPesewas,
                        "extraPocketPesewas" to extraPocket,
                        "absentSavingsDeductionPesewas" to absentDeduction,
                        "totalContributionPesewas" to totalContribution,
                        "absent" to absent,
                        "deductionApplied" to true,
                        "notes" to cleanNotes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    contribRef,
                    mapOf(
                        "monthKey" to monthKey,
                        "memberId" to member.id,
                        "memberName" to member.fullName,
                        "savingsDeductionPesewas" to savingsDeductionPesewas,
                        "extraPocketPesewas" to extraPocket,
                        "absentSavingsDeductionPesewas" to absentDeduction,
                        "totalContributionPesewas" to totalContribution,
                        "absent" to absent,
                        "deductionApplied" to true,
                        "notes" to cleanNotes,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val updatedBalance = (member.savingsBalancePesewas - additionalSavingsNeeded).coerceAtLeast(0L)
            val contribDelta = totalContribution - prevTotalContribution
            val updatedTotalContributed = (member.totalSupportContributedPesewas + contribDelta).coerceAtLeast(0L)
            batch.update(
                memberRef,
                mapOf(
                    "savingsBalancePesewas" to updatedBalance,
                    "totalSupportContributedPesewas" to updatedTotalContributed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val newCycleCollected = ((existingCycle?.totalCollectedPesewas ?: 0L) + contribDelta).coerceAtLeast(0L)
            val newParticipating = if (existingContribution == null) {
                (existingCycle?.participatingCount ?: 0L) + 1L
            } else {
                existingCycle?.participatingCount ?: 1L
            }

            if (existingCycle != null) {
                batch.update(
                    cycleRef,
                    mapOf(
                        "savingsDeductionPesewas" to savingsDeductionPesewas,
                        "pocketContributionPesewas" to pocketContributionPesewas,
                        "totalCollectedPesewas" to newCycleCollected,
                        "participatingCount" to newParticipating,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    cycleRef,
                    mapOf(
                        "monthKey" to monthKey,
                        "savingsDeductionPesewas" to savingsDeductionPesewas,
                        "pocketContributionPesewas" to pocketContributionPesewas,
                        "totalCollectedPesewas" to newCycleCollected,
                        "totalDisbursedPesewas" to 0L,
                        "participatingCount" to newParticipating,
                        "status" to SupportCycleStatus.OPEN.name,
                        "notes" to "Monthly member support cycle",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun runMonthlySupportBatch(
        members: List<Member>,
        existingContributions: Map<String, SupportContribution>,
        absentMemberIds: Set<String>,
        monthKey: String,
        existingCycle: MonthlySupportCycle?,
        savingsDeductionPesewas: Long = CurrencyAndDateUtils.MONTHLY_SAVINGS_DEDUCTION_PESEWAS,
        pocketContributionPesewas: Long = CurrencyAndDateUtils.MONTHLY_POCKET_CONTRIBUTION_PESEWAS
    ): Result<Pair<Int, List<String>>> {
        var path = "users/unauthenticated/support_contributions"
        return try {
            val uid = requireUserId()
            val activeMembers = members.filter {
                it.status == MemberStatus.ACTIVE.name && !existingContributions.containsKey(it.id)
            }
            if (activeMembers.isEmpty()) return Result.success(0 to emptyList())

            val skippedLowBalance = mutableListOf<String>()
            val eligible = mutableListOf<Pair<Member, Boolean>>()

            for (member in activeMembers) {
                val isAbsent = absentMemberIds.contains(member.id)
                val neededFromSavings = savingsDeductionPesewas + if (isAbsent) pocketContributionPesewas else 0L
                if (member.savingsBalancePesewas >= neededFromSavings) {
                    eligible.add(member to isAbsent)
                } else {
                    skippedLowBalance.add(member.fullName)
                }
            }

            if (eligible.isEmpty()) {
                return Result.success(0 to skippedLowBalance)
            }

            val batch = db.batch()
            var addedCollected = 0L
            eligible.take(150).forEach { (member, isAbsent) ->
                val extraPocket = if (isAbsent) 0L else pocketContributionPesewas
                val absentDeduction = if (isAbsent) pocketContributionPesewas else 0L
                val totalContribution = savingsDeductionPesewas + extraPocket + absentDeduction
                val totalSavingsDeducted = savingsDeductionPesewas + absentDeduction
                addedCollected += totalContribution

                val contribId = "${CurrencyAndDateUtils.sanitizeIdPart(monthKey)}_${CurrencyAndDateUtils.sanitizeIdPart(member.id)}"
                val contribRef = userRoot(uid).collection("support_contributions").document(contribId)
                val memberRef = userRoot(uid).collection("members").document(member.id)
                path = contribRef.path

                batch.set(
                    contribRef,
                    mapOf(
                        "monthKey" to monthKey,
                        "memberId" to member.id,
                        "memberName" to member.fullName,
                        "savingsDeductionPesewas" to savingsDeductionPesewas,
                        "extraPocketPesewas" to extraPocket,
                        "absentSavingsDeductionPesewas" to absentDeduction,
                        "totalContributionPesewas" to totalContribution,
                        "absent" to isAbsent,
                        "deductionApplied" to true,
                        "notes" to if (isAbsent) "Absent: GH₵50 deducted from savings" else "Present: GH₵50 from personal pocket",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                batch.update(
                    memberRef,
                    mapOf(
                        "savingsBalancePesewas" to (member.savingsBalancePesewas - totalSavingsDeducted).coerceAtLeast(0L),
                        "totalSupportContributedPesewas" to member.totalSupportContributedPesewas + totalContribution,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val cycleRef = userRoot(uid).collection("support_cycles").document(monthKey)
            val newCollected = (existingCycle?.totalCollectedPesewas ?: 0L) + addedCollected
            val newParticipating = (existingCycle?.participatingCount ?: 0L) + eligible.size.coerceAtMost(150).toLong()
            if (existingCycle != null) {
                batch.update(
                    cycleRef,
                    mapOf(
                        "savingsDeductionPesewas" to savingsDeductionPesewas,
                        "pocketContributionPesewas" to pocketContributionPesewas,
                        "totalCollectedPesewas" to newCollected,
                        "participatingCount" to newParticipating,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    cycleRef,
                    mapOf(
                        "monthKey" to monthKey,
                        "savingsDeductionPesewas" to savingsDeductionPesewas,
                        "pocketContributionPesewas" to pocketContributionPesewas,
                        "totalCollectedPesewas" to newCollected,
                        "totalDisbursedPesewas" to 0L,
                        "participatingCount" to newParticipating,
                        "status" to SupportCycleStatus.OPEN.name,
                        "notes" to "Monthly member support cycle",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(eligible.size.coerceAtMost(150) to skippedLowBalance)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordSupportPayout(
        member: Member,
        monthKey: String,
        amountPesewas: Long,
        payoutDate: String,
        reason: String,
        paymentMethod: PayoutMethod,
        notes: String,
        existingCycle: MonthlySupportCycle?
    ): Result<Unit> {
        var path = "users/unauthenticated/support_payouts"
        return try {
            val uid = requireUserId()
            require(member.id.isNotBlank()) { "Please select a member." }
            require(amountPesewas in 1L..1_000_000_000L) { "Payout amount must be greater than GH₵0." }
            val cleanReason = reason.trim().ifEmpty { "End-of-month member support" }.take(200)
            val cleanNotes = notes.trim().take(300)

            val payoutRef = userRoot(uid).collection("support_payouts")
                .document("pay_${UUID.randomUUID().toString().take(12)}")
            val memberRef = userRoot(uid).collection("members").document(member.id)
            val cycleRef = userRoot(uid).collection("support_cycles").document(monthKey)
            path = payoutRef.path

            val batch = db.batch()
            batch.set(
                payoutRef,
                mapOf(
                    "monthKey" to monthKey,
                    "memberId" to member.id,
                    "memberName" to member.fullName,
                    "amountPesewas" to amountPesewas,
                    "payoutDate" to payoutDate,
                    "reason" to cleanReason,
                    "paymentMethod" to paymentMethod.name,
                    "notes" to cleanNotes,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                memberRef,
                mapOf(
                    "totalSupportReceivedPesewas" to member.totalSupportReceivedPesewas + amountPesewas,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val newDisbursed = (existingCycle?.totalDisbursedPesewas ?: 0L) + amountPesewas
            if (existingCycle != null) {
                batch.update(
                    cycleRef,
                    mapOf(
                        "totalDisbursedPesewas" to newDisbursed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    cycleRef,
                    mapOf(
                        "monthKey" to monthKey,
                        "savingsDeductionPesewas" to CurrencyAndDateUtils.MONTHLY_SAVINGS_DEDUCTION_PESEWAS,
                        "pocketContributionPesewas" to CurrencyAndDateUtils.MONTHLY_POCKET_CONTRIBUTION_PESEWAS,
                        "totalCollectedPesewas" to 0L,
                        "totalDisbursedPesewas" to newDisbursed,
                        "participatingCount" to 0L,
                        "status" to SupportCycleStatus.OPEN.name,
                        "notes" to "Monthly member support cycle",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSupportPayout(
        payout: SupportPayout,
        member: Member?,
        existingCycle: MonthlySupportCycle?
    ): Result<Unit> {
        var path = "users/unauthenticated/support_payouts/${payout.id}"
        return try {
            val uid = requireUserId()
            val payoutRef = userRoot(uid).collection("support_payouts").document(payout.id)
            path = payoutRef.path
            val batch = db.batch()
            batch.delete(payoutRef)
            if (member != null) {
                batch.update(
                    userRoot(uid).collection("members").document(member.id),
                    mapOf(
                        "totalSupportReceivedPesewas" to (member.totalSupportReceivedPesewas - payout.amountPesewas).coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            if (existingCycle != null) {
                batch.update(
                    userRoot(uid).collection("support_cycles").document(payout.monthKey),
                    mapOf(
                        "totalDisbursedPesewas" to (existingCycle.totalDisbursedPesewas - payout.amountPesewas).coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Meetings & Attendance ---

    suspend fun saveMeeting(
        meetingId: String?,
        meetingDate: String,
        title: String,
        location: String,
        agenda: String,
        minutesSummary: String,
        status: MeetingStatus
    ): Result<String> {
        var path = "users/unauthenticated/meetings"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            val cleanLocation = location.trim().take(120)
            val cleanAgenda = agenda.trim().take(1000)
            val cleanMinutes = minutesSummary.trim().take(2000)
            require(cleanTitle.length in 2..120) { "Meeting title must be between 2 and 120 characters." }

            val id = meetingId?.takeIf { it.isNotBlank() }
                ?: "mtg_${CurrencyAndDateUtils.sanitizeIdPart(meetingDate)}_${UUID.randomUUID().toString().take(6)}"
            val docRef = userRoot(uid).collection("meetings").document(id)
            path = docRef.path

            if (meetingId != null && meetingId.isNotBlank()) {
                docRef.update(
                    mapOf(
                        "meetingDate" to meetingDate,
                        "title" to cleanTitle,
                        "location" to cleanLocation,
                        "agenda" to cleanAgenda,
                        "minutesSummary" to cleanMinutes,
                        "status" to status.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "meetingDate" to meetingDate,
                        "title" to cleanTitle,
                        "location" to cleanLocation,
                        "agenda" to cleanAgenda,
                        "minutesSummary" to cleanMinutes,
                        "status" to status.name,
                        "presentCount" to 0L,
                        "absentCount" to 0L,
                        "excusedCount" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMeeting(meetingId: String): Result<Unit> {
        var path = "users/unauthenticated/meetings/$meetingId"
        return try {
            val uid = requireUserId()
            val docRef = userRoot(uid).collection("meetings").document(meetingId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveAttendanceBatch(
        meeting: SundayMeeting,
        members: List<Member>,
        statusesByMemberId: Map<String, AttendanceStatus>,
        existingByMemberId: Map<String, AttendanceRecord>
    ): Result<Unit> {
        var path = "users/unauthenticated/attendance"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            var present = 0L
            var absent = 0L
            var excused = 0L

            members.take(200).forEach { member ->
                val status = statusesByMemberId[member.id] ?: AttendanceStatus.PRESENT
                when (status) {
                    AttendanceStatus.PRESENT -> present++
                    AttendanceStatus.ABSENT -> absent++
                    AttendanceStatus.EXCUSED -> excused++
                }
                val existing = existingByMemberId[member.id]
                val recId = existing?.id?.takeIf { it.isNotBlank() }
                    ?: "${CurrencyAndDateUtils.sanitizeIdPart(meeting.id)}_${CurrencyAndDateUtils.sanitizeIdPart(member.id)}"
                val recRef = userRoot(uid).collection("attendance").document(recId)
                path = recRef.path
                if (existing != null) {
                    batch.update(
                        recRef,
                        mapOf(
                            "meetingDate" to meeting.meetingDate,
                            "memberName" to member.fullName,
                            "status" to status.name,
                            "notes" to existing.notes.take(200),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    batch.set(
                        recRef,
                        mapOf(
                            "meetingId" to meeting.id,
                            "meetingDate" to meeting.meetingDate,
                            "memberId" to member.id,
                            "memberName" to member.fullName,
                            "status" to status.name,
                            "notes" to "",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            batch.update(
                userRoot(uid).collection("meetings").document(meeting.id),
                mapOf(
                    "presentCount" to present,
                    "absentCount" to absent,
                    "excusedCount" to excused,
                    "status" to if (meeting.status == MeetingStatus.SCHEDULED.name) MeetingStatus.COMPLETED.name else meeting.status,
                    "updatedAt" to FieldValue.serverTimestamp()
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

    // --- Announcements ---

    suspend fun saveAnnouncement(
        announcementId: String?,
        title: String,
        body: String,
        category: AnnouncementCategory,
        pinned: Boolean,
        authorName: String
    ): Result<Unit> {
        var path = "users/unauthenticated/announcements"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            val cleanBody = body.trim()
            val cleanAuthor = authorName.trim().ifEmpty { "Administrator" }.take(100)
            require(cleanTitle.length in 2..120) { "Headline must be between 2 and 120 characters." }
            require(cleanBody.length in 2..2000) { "Message must be between 2 and 2,000 characters." }

            val col = userRoot(uid).collection("announcements")
            if (announcementId != null && announcementId.isNotBlank()) {
                val docRef = col.document(announcementId)
                path = docRef.path
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "body" to cleanBody,
                        "category" to category.name,
                        "pinned" to pinned,
                        "authorName" to cleanAuthor,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val docRef = col.document("ann_${UUID.randomUUID().toString().take(12)}")
                path = docRef.path
                docRef.set(
                    mapOf(
                        "title" to cleanTitle,
                        "body" to cleanBody,
                        "category" to category.name,
                        "pinned" to pinned,
                        "authorName" to cleanAuthor,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleAnnouncementPinned(announcement: Announcement): Result<Unit> {
        var path = "users/unauthenticated/announcements/${announcement.id}"
        return try {
            val uid = requireUserId()
            val docRef = userRoot(uid).collection("announcements").document(announcement.id)
            path = docRef.path
            docRef.update(
                mapOf(
                    "pinned" to !announcement.pinned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAnnouncement(announcementId: String): Result<Unit> {
        var path = "users/unauthenticated/announcements/$announcementId"
        return try {
            val uid = requireUserId()
            val docRef = userRoot(uid).collection("announcements").document(announcementId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
