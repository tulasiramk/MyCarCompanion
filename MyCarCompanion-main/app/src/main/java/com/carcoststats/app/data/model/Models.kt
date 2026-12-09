package com.carcoststats.app.data.model

import java.time.LocalDate
import kotlin.math.pow
import com.carcoststats.app.domain.costs.EmiSchedule
import com.carcoststats.app.domain.costs.VehicleCostSummary
import com.carcoststats.app.domain.fuel.fuelCostPerKm

enum class ExpenseCategory(val label: String) {
    SERVICE("Service"),
    MAINTENANCE("Maintenance"),
    SPARES("Spares"),
    REPAIR("Repair"),
    ACCESSORIES("Accessories"),
    INSURANCE("Insurance"),
    TOLL("Toll"),
    PARKING("Parking"),
    FINES("Fines / Challan"),
    FOOD("Food"),
    ACCOMMODATION("Accommodation"),
    OTHER("Tax / Other");

    /** Categories where an insurance claim can reduce what the owner pays. */
    val claimable: Boolean get() = this == REPAIR || this == SPARES || this == MAINTENANCE ||
        this == SERVICE || this == ACCESSORIES || this == OTHER
}

enum class InsuranceTermUnit(val label: String) {
    MONTHS("Months"),
    YEARS("Years")
}

/**
 * Date display format, taken from the phone's region/language (no manual setting).
 * e.g. India -> dd/MM/yyyy, USA -> MM/dd/yyyy, Germany -> dd.MM.yyyy, Sweden/Canada -> yyyy-MM-dd.
 */
class DateFormatOption private constructor(val pattern: String) {
    val label: String get() = pattern.uppercase()

    override fun equals(other: Any?) = other is DateFormatOption && other.pattern == pattern
    override fun hashCode() = pattern.hashCode()

    companion object {
        private const val FALLBACK = "yyyy-MM-dd"

        /** Format for the phone's current region. Always returns a usable 4-digit-year, zero-padded pattern. */
        fun deviceDefault(locale: java.util.Locale = java.util.Locale.getDefault()): DateFormatOption {
            val raw = runCatching {
                java.time.format.DateTimeFormatterBuilder.getLocalizedDateTimePattern(
                    java.time.format.FormatStyle.SHORT, null, java.time.chrono.IsoChronology.INSTANCE, locale
                )
            }.getOrNull() ?: return DateFormatOption(FALLBACK)
            val normalised = raw
                .replace(Regex("y+"), "yyyy")
                .replace(Regex("d+"), "dd")
                .replace(Regex("M+"), "MM")
                .trim()
            val ok = runCatching { java.time.format.DateTimeFormatter.ofPattern(normalised); true }.getOrDefault(false)
            return DateFormatOption(if (ok && normalised.contains("yyyy")) normalised else FALLBACK)
        }
    }
}

enum class AppThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class AppColorScheme(val label: String) {
    SLATE_BLUE("Slate Blue"),
    EMERALD("Emerald"),
    INDIGO("Indigo"),
    AMBER("Amber"),
    ROSE("Rose"),
    DYNAMIC("Wallpaper")
}

enum class AppTextSize(val label: String, val scale: Float) {
    STANDARD("Standard", 1.0f),
    LARGE("Large", 1.12f)
}

enum class ReminderType(val label: String) {
    SERVICE("Service"),
    INSURANCE("Insurance"),
    PUC("PUC / Emission"),
    TYRES("Tyres / Alignment"),
    BATTERY("Battery"),
    CHALLAN("Fine / Challan"),
    OTHER("Other")
}

enum class ValuationBasis(val label: String) {
    AUTO("Automatic (original if known, else acquisition)"),
    ORIGINAL_PURCHASE("Original vehicle purchase price"),
    CURRENT_ACQUISITION("Current owner acquisition price")
}

data class CarProfile(
    val id: Long = 0L,
    val name: String = "My Car",
    val registrationNumber: String = "",
    val purchaseDate: String = LocalDate.now().toString(),
    val exShowroomPrice: Double = 0.0,
    val registrationAndTax: Double = 0.0,
    val initialInsurance: Double = 0.0,
    val accessoriesCost: Double = 0.0,
    val initialOdometerKm: Int = 0,
    val currencySymbol: String = "₹",
    // Reworked Loan / EMI & Depreciation
    val downPayment: Double = 0.0,
    val loanPrincipal: Double = 0.0,
    val annualInterestRate: Double = 0.0,
    val monthlyEmi: Double = 0.0,
    val emiMonthsTotal: Int = 0,
    val emiMonthsPaid: Int = 0,
    /** When true, EMIs paid are counted from [emiFirstDate] and the calendar instead of [emiMonthsPaid]. */
    val emiAutoTrack: Boolean = false,
    /** First EMI due date (yyyy-MM-dd); its day-of-month is the due day of every later EMI. */
    val emiFirstDate: String = "",
    val estimatedResaleValue: Double = 0.0,
    // Flexible Insurance Renewal (Months / Years)
    val insuranceProvider: String = "",
    val insuranceTermValue: Int = 1,
    val insuranceTermUnit: InsuranceTermUnit = InsuranceTermUnit.YEARS,
    val insuranceLastDate: String = "",
    val insuranceNextDueDate: String = "",
    val insurancePremium: Double = 0.0,
    val isArchived: Boolean = false,
    val fuelType: FuelType = FuelType.PETROL,
    // Initial vehicle age & ownership history for 15-year depreciation
    val manufacturingYear: Int = 0,
    val manufacturingMonth: Int = 0,
    val registrationDate: String = "",
    val isUsedPurchase: Boolean = false,
    val previousOwnersCount: Int = 0,
    val originalPurchaseDate: String = "",
    val originalPurchasePrice: Double = 0.0,
    val valuationBasis: ValuationBasis = ValuationBasis.AUTO,
    /** Manufacturer chosen by the user (e.g. "Hyundai"); blank means "work it out from the name". */
    val make: String = ""
) {
    val totalPurchaseCost: Double
        get() = exShowroomPrice + registrationAndTax + initialInsurance + accessoriesCost

    val insuranceTermLabel: String
        get() = "$insuranceTermValue ${insuranceTermUnit.label.lowercase()}"

    fun withInsuranceExpense(log: ExpenseLog, insuranceEndDate: String): CarProfile {
        val endDate = insuranceEndDate.trim()
        if (log.category != ExpenseCategory.INSURANCE || endDate.isBlank()) return this
        return copy(
            insuranceLastDate = log.date.trim().ifBlank { insuranceLastDate },
            insuranceNextDueDate = endDate,
            insurancePremium = log.billAmount.takeIf { it > 0.0 } ?: insurancePremium,
            insuranceProvider = log.vendor.trim().ifBlank { insuranceProvider }
        )
    }

    val effectiveMonthlyEmi: Double
        get() {
            if (monthlyEmi > 0) return monthlyEmi
            if (loanPrincipal <= 0 || emiMonthsTotal <= 0) return 0.0
            val r = (annualInterestRate / 100.0) / 12.0
            if (r <= 0.0) return loanPrincipal / emiMonthsTotal
            val factor = (1.0 + r).pow(emiMonthsTotal)
            return loanPrincipal * r * factor / (factor - 1.0)
        }

    /** First EMI due date when auto-tracking is on and the date is valid; otherwise null. */
    val emiFirstDueDate: LocalDate?
        get() = if (!emiAutoTrack) null else runCatching { LocalDate.parse(emiFirstDate.trim()) }.getOrNull()

    /**
     * EMIs counted as paid on [today]: worked out from the first due date when auto-tracking is on
     * (a due date counts on the day itself, capped at the tenure), otherwise the manual [emiMonthsPaid].
     */
    fun emisPaidOn(today: LocalDate): Int {
        val first = emiFirstDueDate ?: return emiMonthsPaid
        return EmiSchedule.countPaid(first, today, emiMonthsTotal)
    }

    val effectiveEmisPaid: Int get() = emisPaidOn(LocalDate.now())

    /** The next EMI due date (auto-tracking only); null when not tracking or the loan is fully paid. */
    fun nextEmiDueDate(today: LocalDate = LocalDate.now()): LocalDate? {
        val first = emiFirstDueDate ?: return null
        return EmiSchedule.nextDue(first, today, emiMonthsTotal)
    }

    fun calculateEmiInterestPaid(today: LocalDate = LocalDate.now()): Double {
        val emi = effectiveMonthlyEmi
        val paid = emisPaidOn(today)
        if (paid <= 0 || emi <= 0.0 || loanPrincipal <= 0.0) return 0.0
        val months = paid.coerceAtMost(if (emiMonthsTotal > 0) emiMonthsTotal else paid)
        val r = (annualInterestRate / 100.0) / 12.0
        if (r > 0.0) {
            var balance = loanPrincipal
            var interestPaid = 0.0
            for (m in 1..months) {
                if (balance <= 0.0) break
                val interest = balance * r
                val principalPart = (emi - interest).coerceAtLeast(0.0)
                interestPaid += interest
                balance = (balance - principalPart).coerceAtLeast(0.0)
            }
            return interestPaid
        }
        val totalPayable = emi * (if (emiMonthsTotal > 0) emiMonthsTotal else months)
        val totalInterest = (totalPayable - loanPrincipal).coerceAtLeast(0.0)
        return if (emiMonthsTotal > 0) (totalInterest / emiMonthsTotal) * months else 0.0
    }

    fun calculateRemainingLoanBalance(today: LocalDate = LocalDate.now()): Double {
        val emi = effectiveMonthlyEmi
        if (loanPrincipal <= 0.0) return 0.0
        val paid = emisPaidOn(today)
        if (paid <= 0 || emi <= 0.0) return loanPrincipal
        val months = paid.coerceAtMost(if (emiMonthsTotal > 0) emiMonthsTotal else paid)
        val r = (annualInterestRate / 100.0) / 12.0
        if (r > 0.0) {
            var balance = loanPrincipal
            for (m in 1..months) {
                if (balance <= 0.0) break
                val interest = balance * r
                val principalPart = (emi - interest).coerceAtLeast(0.0)
                balance = (balance - principalPart).coerceAtLeast(0.0)
            }
            return balance
        }
        return (loanPrincipal - (emi * months)).coerceAtLeast(0.0)
    }

    val totalLoanPaid: Double
        get() = downPayment + (effectiveMonthlyEmi * effectiveEmisPaid)
}

enum class ChargerType(val label: String) {
    HOME_AC("Home AC"),
    PUBLIC_AC("Public AC"),
    DC_FAST("DC fast");

    companion object {
        fun fromName(raw: String?): ChargerType? = when (raw?.trim()?.uppercase()) {
            "HOME_AC", "HOME AC" -> HOME_AC
            "PUBLIC_AC", "PUBLIC AC" -> PUBLIC_AC
            "DC_FAST", "DC FAST" -> DC_FAST
            else -> entries.firstOrNull {
                it.name.equals(raw?.trim(), ignoreCase = true) ||
                    it.label.equals(raw?.trim(), ignoreCase = true)
            }
        }
    }
}

data class FuelLog(
    val id: Long = 0L,
    val vehicleId: Long = 1L,
    val date: String,
    val odometerKm: Int,
    val liters: Double,
    val totalCost: Double,
    val isFullTank: Boolean = true,
    val station: String = "",
    val notes: String = "",
    val receiptUri: String = "",
    val isKwh: Boolean = false,
    val chargerType: String = "",
    val batteryStartPercent: Int? = null,
    val batteryEndPercent: Int? = null,
    /** The person did not log one or more fill-ups before this one, so mileage cannot be measured back to the previous full tank. */
    val missedBefore: Boolean = false
) {
    val pricePerLiter: Double
        get() = if (liters > 0) totalCost / liters else 0.0

    val chargerTypeEnum: ChargerType?
        get() = ChargerType.fromName(chargerType)
}

data class FuelLogWithEconomy(
    val log: FuelLog,
    val distanceSincePreviousKm: Int?,
    val economyKmPerLiter: Double?,
    /** Number of fill-ups combined into [economyKmPerLiter] (more than 1 when partial fills were involved). */
    val fillsInSpan: Int = 1
)

data class ExpenseLog(
    val id: Long = 0L,
    val vehicleId: Long = 1L,
    val date: String,
    val odometerKm: Int,
    val category: ExpenseCategory,
    val title: String,
    val cost: Double,
    val vendor: String = "",
    val notes: String = "",
    val receiptUri: String = "",
    /** Part of the bill paid by the insurer. [cost] is only what the owner paid (and is the running cost). */
    val insuranceClaim: Double = 0.0,
    /** 3-level Smart Cost Catalogue fields (empty on legacy records). */
    val catalogueItemId: String = "",
    val catalogueMainCategory: String = "",
    val catalogueSubcategory: String = "",
    val accountingClass: String = "",
    val transactionPurpose: String = "",
    /** Shared identifier linking multiple ExpenseLog items entered on the same bill. */
    val billId: String = ""
) {
    /** The full bill: what the owner paid plus what the insurer paid. */
    val billAmount: Double get() = cost + insuranceClaim
}

data class ReminderItem(
    val id: Long = 0L,
    val vehicleId: Long = 1L,
    val title: String,
    val type: ReminderType = ReminderType.SERVICE,
    val dueDate: String = "",
    val dueOdometerKm: Int = 0,
    val notes: String = "",
    // Optional repeat: when marked done, the next due date / odometer is scheduled automatically
    val repeatEveryKm: Int = 0,
    val repeatEveryMonths: Int = 0
)

data class MonthlyCostSummary(
    val monthKey: String,
    val fuelCost: Double,
    val maintenanceCost: Double,
    val totalCost: Double
)

data class YearlyCostSummary(
    val year: String,
    val fuelCost: Double,
    val otherCost: Double
) {
    val totalCost: Double get() = fuelCost + otherCost
}

data class DashboardStats(
    val currentOdometerKm: Int = 0,
    val totalDistanceKm: Int = 0,
    val totalPurchaseCost: Double = 0.0,
    val totalFuelCost: Double = 0.0,
    /** Fuel cost per km from complete full-tank spans (same figure the fuel tiles show); null until a span exists. */
    val fuelCostPerKmFromSpans: Double? = null,
    val totalFuelLiters: Double = 0.0,
    val avgPricePerLiter: Double = 0.0,
    val latestPricePerLiter: Double? = null,
    val totalServiceCost: Double = 0.0,
    val totalMaintenanceCost: Double = 0.0,
    val totalSparesCost: Double = 0.0,
    val totalRepairCost: Double = 0.0,
    val totalAccessoriesCost: Double = 0.0,
    val totalInsuranceCost: Double = 0.0,
    val totalOtherCost: Double = 0.0,
    val totalTollCost: Double = 0.0,
    val totalParkingCost: Double = 0.0,
    val totalFinesCost: Double = 0.0,
    val totalFoodCost: Double = 0.0,
    val totalAccommodationCost: Double = 0.0,
    val totalEmiInterestCost: Double = 0.0,
    /** Total the insurer paid on claims. Not part of running cost: it is money the owner did not spend. */
    val totalInsuranceBenefit: Double = 0.0,
    val averageFuelEconomyKmPerL: Double = 0.0,
    val latestFuelEconomyKmPerL: Double? = null,
    val estimatedDepreciation: Double = 0.0,
    val estimatedResaleValue: Double = 0.0,
    val totalLoanPaid: Double = 0.0,
    val remainingLoanBalance: Double = 0.0,
    val monthlyBreakdown: List<MonthlyCostSummary> = emptyList(),
    val yearlyBreakdown: List<YearlyCostSummary> = emptyList(),
    val costSummary: VehicleCostSummary? = null
) {
    /** Running Cost: Fuel + Maintenance + Periodic Service + Repairs + Spare Parts (+ optional Parking & Tolls). */
    val totalRunningCost: Double
        get() = costSummary?.runningCost ?: (
            totalFuelCost + totalServiceCost + totalMaintenanceCost + totalSparesCost +
                totalRepairCost + totalTollCost + totalParkingCost
            )

    /** Gross acquisition + financing + operating + ownership expenses before resale deduction. */
    val totalOwnershipCost: Double
        get() = totalPurchaseCost + totalEmiInterestCost +
            totalFuelCost + totalServiceCost + totalMaintenanceCost + totalSparesCost +
            totalRepairCost + totalTollCost + totalParkingCost +
            totalInsuranceCost + totalOtherCost + totalAccessoriesCost +
            totalFinesCost + totalFoodCost + totalAccommodationCost

    /** Net Ownership Cost = Purchase Cost + Loan Interest + Running Cost + Ownership Extras - Resale Value. */
    val netOwnershipCost: Double
        get() = costSummary?.netOwnershipCost ?: (totalOwnershipCost - estimatedResaleValue)

    /** Total Cost of Ownership (TCO) = Depreciation + Loan Interest + Running Cost + Ownership Extras. */
    val tco: Double
        get() = costSummary?.tco ?: (
            estimatedDepreciation + totalEmiInterestCost + totalRunningCost +
                totalInsuranceCost + totalOtherCost + totalAccessoriesCost +
                totalFinesCost + totalFoodCost + totalAccommodationCost
            )

    /**
     * One definition everywhere: fuel spent over complete full-tank spans divided by the distance of those spans.
     * Falls back to total fuel / total distance only while no complete span exists yet.
     */
    val fuelCostPerKm: Double
        get() = fuelCostPerKmFromSpans ?: if (totalDistanceKm > 0) totalFuelCost / totalDistanceKm else 0.0

    val runningCostPerKm: Double
        get() = costSummary?.runningCostPerKm ?: (if (totalDistanceKm > 0) totalRunningCost / totalDistanceKm else 0.0)

    val netOwnershipCostPerKm: Double?
        get() = costSummary?.netOwnershipCostPerKm ?: (if (totalDistanceKm > 0) netOwnershipCost / totalDistanceKm else null)

    val tcoPerKm: Double?
        get() = costSummary?.tcoPerKm ?: (if (totalDistanceKm > 0) tco / totalDistanceKm else null)

    val totalCostPerKm: Double
        get() = if (totalDistanceKm > 0) totalOwnershipCost / totalDistanceKm else 0.0

}

data class CostLineItem(
    val name: String,
    val amount: Double
)

private const val LINE_ITEMS_HEADER = "Breakdown:"

fun sumCostLineItems(items: List<CostLineItem>): Double =
    items.sumOf { it.amount.coerceAtLeast(0.0) }

fun formatCostLineItemsBlock(items: List<CostLineItem>): String {
    val valid = items.filter { it.name.isNotBlank() && it.amount > 0.0 }
    if (valid.isEmpty()) return ""
    return buildString {
        append(LINE_ITEMS_HEADER)
        valid.forEach { item ->
            append("\n• ")
            append(item.name.trim())
            append(": ")
            append(String.format(java.util.Locale.US, "%.2f", item.amount))
        }
    }
}

fun mergeLineItemsIntoNotes(userNotes: String, items: List<CostLineItem>): String {
    val cleanUserNotes = userNotes.trim()
    val block = formatCostLineItemsBlock(items)
    return when {
        block.isBlank() -> cleanUserNotes
        cleanUserNotes.isBlank() -> block
        else -> "$cleanUserNotes\n\n$block"
    }
}

fun parseLineItemsFromNotes(notes: String): Pair<List<CostLineItem>, String> {
    if (notes.isBlank()) return emptyList<CostLineItem>() to ""
    val lines = notes.lines()
    val headerIdx = lines.indexOfFirst { it.trim() == LINE_ITEMS_HEADER }
    if (headerIdx < 0) return emptyList<CostLineItem>() to notes
    val parsed = mutableListOf<CostLineItem>()
    val remaining = mutableListOf<String>()
    lines.forEachIndexed { idx, line ->
        if (idx < headerIdx) {
            remaining.add(line)
        } else if (idx > headerIdx) {
            val trimmed = line.trim()
            if (trimmed.startsWith("• ")) {
                val body = trimmed.removePrefix("• ")
                val sep = body.lastIndexOf(": ")
                val name = if (sep > 0) body.substring(0, sep).trim() else ""
                val amt = if (sep > 0) body.substring(sep + 2).trim().toDoubleOrNull() else null
                if (name.isNotBlank() && amt != null && amt > 0.0) {
                    parsed.add(CostLineItem(name, amt))
                } else {
                    remaining.add(line)
                }
            } else if (trimmed.isNotEmpty()) {
                remaining.add(line)
            }
        }
    }
    return parsed to remaining.joinToString("\n").trim()
}

/** Orders vehicles so the active / most recently used vehicle appears first, followed by recentOrder, then the rest. */
fun orderVehiclesLastUsedFirst(
    vehicles: List<CarProfile>,
    activeVehicleId: Long,
    recentOrder: List<Long> = emptyList()
): List<CarProfile> {
    if (vehicles.size <= 1) return vehicles
    val priority = buildList {
        if (activeVehicleId > 0L) add(activeVehicleId)
        recentOrder.forEach { id -> if (id > 0L && id !in this) add(id) }
    }
    val rank = priority.withIndex().associate { (idx, id) -> id to idx }
    return vehicles.sortedBy { rank[it.id] ?: Int.MAX_VALUE }
}
