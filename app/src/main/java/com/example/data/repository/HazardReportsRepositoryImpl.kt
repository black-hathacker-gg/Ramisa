package com.example.data.repository

import android.content.Context
import android.util.AtomicFile
import com.example.domain.model.HazardCategory
import com.example.domain.model.HazardReport
import com.example.domain.model.HazardVerificationStatus
import com.example.domain.repository.HazardReportsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.util.UUID
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Stores only time-limited, user-reported hazard observations on-device.
 * Expired reports are automatically pruned, and a report reaches
 * COMMUNITY_CONFIRMED status only at >= 2 confirmations.
 */
class HazardReportsRepositoryImpl(
  context: Context,
  private val clock: () -> Long = System::currentTimeMillis
) : HazardReportsRepository {

  private val reportFile = AtomicFile(File(context.noBackupFilesDir, "hazard-reports.json"))
  private val _hazardReports = MutableStateFlow<List<HazardReport>>(emptyList())
  override val hazardReports: StateFlow<List<HazardReport>> = _hazardReports.asStateFlow()

  fun loadLocalReports() = synchronized(reportsLock) {
    val now = clock()
    val stored = readLocalReports() ?: return@synchronized
    val active = stored.filter { it.isActive(now) }
    if (active.size != stored.size) {
      writeReports(active)
    }
    _hazardReports.value = active
  }

  override suspend fun getActiveHazardReports(nowMillis: Long): List<HazardReport> =
    synchronized(reportsLock) {
      pruneExpired(nowMillis)
      _hazardReports.value
    }

  override suspend fun searchHazardReports(
    query: String,
    verificationFilter: HazardVerificationStatus?,
    categoryFilter: HazardCategory?,
    nowMillis: Long
  ): List<HazardReport> = synchronized(reportsLock) {
    pruneExpired(nowMillis)
    val q = query.trim().lowercase()
    _hazardReports.value.filter { report ->
      val matchesQuery = q.isEmpty() ||
        report.title.lowercase().contains(q) ||
        report.areaName.lowercase().contains(q) ||
        report.observation.lowercase().contains(q)
      val matchesVerification = verificationFilter == null || report.verificationStatus == verificationFilter
      val matchesCategory = categoryFilter == null || report.category == categoryFilter
      matchesQuery && matchesVerification && matchesCategory
    }
  }

  override suspend fun submitHazardReport(
    title: String,
    areaName: String,
    observation: String,
    category: HazardCategory,
    ttlHours: Int,
    lat: Double,
    lng: Double,
    nowMillis: Long
  ): Boolean = synchronized(reportsLock) {
    val clampedTtlHours = ttlHours.coerceIn(1, 72)
    if (title.isBlank() || observation.isBlank() || lat !in -90.0..90.0 || lng !in -180.0..180.0) {
      return@synchronized false
    }
    val newReport = HazardReport(
      id = UUID.randomUUID().toString(),
      title = title.trim(),
      areaName = areaName.trim(),
      category = category,
      verificationStatus = HazardVerificationStatus.UNVERIFIED_REPORT,
      latitude = lat,
      longitude = lng,
      observation = observation.trim(),
      reportedAtMillis = nowMillis,
      expiresAtMillis = nowMillis + clampedTtlHours * 3_600_000L,
      confirmationsCount = 1,
      isLocalDeviceReport = true
    )
    val current = (readLocalReports() ?: _hazardReports.value).filter { it.isActive(nowMillis) }
    val updated = listOf(newReport) + current
    if (!writeReports(updated)) return@synchronized false
    _hazardReports.value = updated
    true
  }

  /**
   * Finds an existing active report that is semantically similar and geographically
   * close to a candidate submission, so the UI can offer one-tap corroboration
   * instead of creating a duplicate observation.
   */
  suspend fun findDuplicateHazardReport(
    title: String,
    areaName: String,
    observation: String,
    category: HazardCategory,
    lat: Double,
    lng: Double,
    nowMillis: Long = System.currentTimeMillis()
  ): com.example.core.ai.RamisaSafetyEngine.DuplicateHazardMatch? = synchronized(reportsLock) {
    pruneExpired(nowMillis)
    val active = _hazardReports.value.ifEmpty { readLocalReports()?.filter { it.isActive(nowMillis) }.orEmpty() }
    com.example.core.ai.RamisaSafetyEngine.findDuplicateHazardReport(
      title = "$title $areaName",
      observation = observation,
      category = category,
      latitude = lat,
      longitude = lng,
      existing = active,
      nowMillis = nowMillis
    )
  }

  override suspend fun confirmHazardReport(reportId: String, nowMillis: Long): Boolean =
    synchronized(reportsLock) {
      val current = (readLocalReports() ?: _hazardReports.value).filter { it.isActive(nowMillis) }
      var changed = false
      val updated = current.map { report ->
        if (report.id != reportId) report
        else {
          changed = true
          val nextCount = report.confirmationsCount + 1
          report.copy(
            confirmationsCount = nextCount,
            verificationStatus = if (nextCount >= CONFIRMATIONS_THRESHOLD) {
              HazardVerificationStatus.COMMUNITY_CONFIRMED
            } else {
              HazardVerificationStatus.UNVERIFIED_REPORT
            }
          )
        }
      }
      if (!changed) return@synchronized false
      if (!writeReports(updated)) return@synchronized false
      _hazardReports.value = updated
      true
    }

  override suspend fun resolveHazardReport(reportId: String): Boolean =
    synchronized(reportsLock) {
      val now = clock()
      val current = (readLocalReports() ?: _hazardReports.value).filter { it.isActive(now) }
      val updated = current.filterNot { it.id == reportId }
      if (updated.size == current.size) return@synchronized false
      if (!writeReports(updated)) return@synchronized false
      _hazardReports.value = updated
      true
    }

  private fun pruneExpired(nowMillis: Long) {
    val active = _hazardReports.value.filter { it.isActive(nowMillis) }
    if (active.size != _hazardReports.value.size) {
      writeReports(active)
      _hazardReports.value = active
    }
  }

  private fun readLocalReports(): List<HazardReport>? = try {
    val json = JSONArray(reportFile.readFully().toString(Charsets.UTF_8))
    (0 until json.length()).map { index ->
      val item = json.getJSONObject(index)
      val count = item.optInt("confirmationsCount", 1).coerceAtLeast(1)
      val statusName = item.optString("verificationStatus", "")
      val status = HazardVerificationStatus.entries.firstOrNull { it.name == statusName }
        ?: if (count >= CONFIRMATIONS_THRESHOLD) HazardVerificationStatus.COMMUNITY_CONFIRMED
        else HazardVerificationStatus.UNVERIFIED_REPORT
      val categoryName = item.optString("category", "")
      val category = HazardCategory.entries.firstOrNull { it.name == categoryName }
        ?: HazardCategory.HARASSMENT_REPORTED
      val reportedAt = item.optLong("reportedAtMillis", clock())
      val expiresAt = item.optLong("expiresAtMillis", reportedAt + 24 * 3_600_000L)
      HazardReport(
        id = item.getString("id"),
        title = item.getString("title"),
        areaName = item.optString("areaName", ""),
        category = category,
        verificationStatus = status,
        latitude = item.getDouble("latitude"),
        longitude = item.getDouble("longitude"),
        observation = item.getString("observation"),
        reportedAtMillis = reportedAt,
        expiresAtMillis = expiresAt,
        confirmationsCount = count,
        nearestPoliceContact = item.optString("nearestPoliceContact", ""),
        isLocalDeviceReport = item.optBoolean("isLocalDeviceReport", true)
      )
    }
  } catch (_: FileNotFoundException) {
    emptyList()
  } catch (_: IOException) {
    null
  } catch (_: org.json.JSONException) {
    null
  }

  private fun writeReports(reports: List<HazardReport>): Boolean {
    val json = JSONArray()
    reports.forEach { report ->
      json.put(JSONObject().apply {
        put("id", report.id)
        put("title", report.title)
        put("areaName", report.areaName)
        put("category", report.category.name)
        put("verificationStatus", report.verificationStatus.name)
        put("latitude", report.latitude)
        put("longitude", report.longitude)
        put("observation", report.observation)
        put("reportedAtMillis", report.reportedAtMillis)
        put("expiresAtMillis", report.expiresAtMillis)
        put("confirmationsCount", report.confirmationsCount)
        put("nearestPoliceContact", report.nearestPoliceContact)
        put("isLocalDeviceReport", report.isLocalDeviceReport)
      })
    }
    val stream = try {
      reportFile.startWrite()
    } catch (_: IOException) {
      return false
    }
    return try {
      stream.write(json.toString().toByteArray(Charsets.UTF_8))
      reportFile.finishWrite(stream)
      true
    } catch (_: IOException) {
      reportFile.failWrite(stream)
      false
    }
  }

  companion object {
    const val CONFIRMATIONS_THRESHOLD = 2
    private val reportsLock = Any()

    fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
      val r = 6371.0
      val dLat = Math.toRadians(lat2 - lat1)
      val dLon = Math.toRadians(lon2 - lon1)
      val a = (sin(dLat / 2) * sin(dLat / 2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
        sin(dLon / 2) * sin(dLon / 2)).coerceIn(0.0, 1.0)
      return r * 2 * atan2(sqrt(a), sqrt(1 - a))
    }
  }
}
