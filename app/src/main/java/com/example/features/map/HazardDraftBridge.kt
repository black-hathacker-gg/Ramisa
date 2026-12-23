package com.example.features.map

import com.example.domain.model.MultimodalHazardResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Lightweight in-memory bridge that passes a reviewed draft from
 * Multimodal Hazard Detection to the Safety Map report dialog.
 */
object HazardDraftBridge {
  private val _pendingDraft = MutableStateFlow<MultimodalHazardResult?>(null)
  val pendingDraft: StateFlow<MultimodalHazardResult?> = _pendingDraft.asStateFlow()

  fun setDraft(draft: MultimodalHazardResult) {
    _pendingDraft.value = draft
  }

  fun clear() {
    _pendingDraft.value = null
  }
}
