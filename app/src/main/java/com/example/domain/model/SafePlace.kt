package com.example.domain.model

enum class PlaceType(val labelEn: String, val labelBn: String) {
  POLICE_STATION("Police", "পুলিশ"),
  HOSPITAL("Hospital", "হাসপাতাল"),
  WOMEN_SUPPORT_CENTER("Crisis support", "নারী সহায়তা"),
  SAFE_ZONE("Safe zone", "নিরাপদ স্থান"),
  FIRE_SERVICE("Fire service", "ফায়ার সার্ভিস"),
  SHELTER("Shelter", "আশ্রয়কেন্দ্র"),
  PHARMACY("Pharmacy", "ফার্মেসি")
}

data class SafePlace(
  val id: String,
  val name: String,
  val type: PlaceType,
  val address: String,
  val area: String,
  val phoneNumber: String,
  val latitude: Double,
  val longitude: Double,
  val isOpen24x7: Boolean = true,
  val distanceKm: Double = 1.2
)
