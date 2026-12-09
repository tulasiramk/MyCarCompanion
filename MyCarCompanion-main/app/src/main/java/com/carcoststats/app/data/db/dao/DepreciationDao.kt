package com.carcoststats.app.data.db.dao

import android.content.ContentValues
import android.database.sqlite.SQLiteOpenHelper
import com.carcoststats.app.data.db.Schema
import com.carcoststats.app.domain.depreciation.DepreciationAssumptions
import com.carcoststats.app.domain.depreciation.DepreciationFrequency
import com.carcoststats.app.domain.depreciation.DepreciationMethod
import com.carcoststats.app.domain.depreciation.DepreciationProfile
import com.carcoststats.app.domain.depreciation.PartialYearTreatment

internal class DepreciationDao(private val dbProvider: SQLiteOpenHelper) {
    fun getDepreciation(vehicleId: Long): DepreciationAssumptions? {
        dbProvider.readableDatabase.rawQuery(
            "SELECT * FROM ${Schema.TABLE_DEPRECIATION} WHERE vehicle_id = ?", arrayOf(vehicleId.toString())
        ).use { c ->
            if (!c.moveToFirst()) return null
            val rawRates = c.str("annual_rates_json")
            val parsedRates = if (rawRates.isBlank()) emptyList() else {
                rawRates.split(",").mapNotNull { it.trim().toDoubleOrNull() }.takeIf { it.size == 15 } ?: emptyList()
            }
            return DepreciationAssumptions(
                method = runCatching { DepreciationMethod.valueOf(c.str("method")) }
                    .getOrDefault(DepreciationMethod.DECLINING_BALANCE),
                firstYearDropPercent = c.dbl("first_year_percent"),
                annualRatePercent = c.dbl("annual_percent"),
                floorPercent = c.dbl("floor_percent"),
                expectedKmPerYear = c.int("expected_km_per_year"),
                extraKmPenaltyPercentPer10k = c.dbl("extra_km_penalty_percent"),
                profile = runCatching { DepreciationProfile.valueOf(c.str("profile")) }
                    .getOrDefault(DepreciationProfile.STANDARD_15_YEAR),
                annualRates = parsedRates,
                postYear15RatePercent = c.dbl("post_y15_rate"),
                minResidualValue = c.dbl("min_residual_value"),
                maxDepreciationPercent = c.dbl("max_dep_percent"),
                annualCapPercent = c.dbl("annual_cap_percent"),
                startDateOverride = c.str("start_date_override"),
                frequency = runCatching { DepreciationFrequency.valueOf(c.str("frequency")) }
                    .getOrDefault(DepreciationFrequency.DAILY),
                partialYearTreatment = runCatching { PartialYearTreatment.valueOf(c.str("partial_year")) }
                    .getOrDefault(PartialYearTreatment.PRORATED_EXACT),
                hasVehicleOverride = c.int("has_override") == 1,
                conservativeAdjustPercent = c.dbl("conservative_adjust"),
                averageAdjustPercent = c.dbl("average_adjust"),
                optimisticAdjustPercent = c.dbl("optimistic_adjust")
            ).sanitized()
        }
    }

    fun saveDepreciation(vehicleId: Long, a: DepreciationAssumptions) {
        val s = a.sanitized()
        val cv = ContentValues().apply {
            put("vehicle_id", vehicleId)
            put("method", s.method.name)
            put("first_year_percent", s.firstYearDropPercent)
            put("annual_percent", s.annualRatePercent)
            put("floor_percent", s.floorPercent)
            put("expected_km_per_year", s.expectedKmPerYear)
            put("extra_km_penalty_percent", s.extraKmPenaltyPercentPer10k)
            put("profile", s.profile.name)
            put("annual_rates_json", if (s.annualRates.size == 15) s.annualRates.joinToString(",") else "")
            put("post_y15_rate", s.postYear15RatePercent)
            put("min_residual_value", s.minResidualValue)
            put("max_dep_percent", s.maxDepreciationPercent)
            put("annual_cap_percent", s.annualCapPercent)
            put("start_date_override", s.startDateOverride)
            put("frequency", s.frequency.name)
            put("partial_year", s.partialYearTreatment.name)
            put("has_override", if (s.hasVehicleOverride) 1 else 0)
            put("conservative_adjust", s.conservativeAdjustPercent)
            put("average_adjust", s.averageAdjustPercent)
            put("optimistic_adjust", s.optimisticAdjustPercent)
        }
        dbProvider.writableDatabase.replace(Schema.TABLE_DEPRECIATION, null, cv)
    }

    fun deleteDepreciation(vehicleId: Long) {
        dbProvider.writableDatabase.delete(Schema.TABLE_DEPRECIATION, "vehicle_id = ?", arrayOf(vehicleId.toString()))
    }
}
