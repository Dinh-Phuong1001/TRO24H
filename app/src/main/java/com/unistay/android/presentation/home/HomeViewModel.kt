package com.unistay.android.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.unistay.android.domain.model.model.Room
import com.unistay.android.domain.repository.RoomRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: RoomRepository
) : ViewModel() {

    private val _rooms = MutableStateFlow<List<Room>>(emptyList())
    val rooms: StateFlow<List<Room>> = _rooms

    init {
        loadRooms("ALL")
    }

    fun loadRooms(university: String) {
        viewModelScope.launch {
            // 1. Hiển thị ngay dữ liệu cache/seed để không bị màn hình trắng khi mạng chậm
            val cached = repository.getCachedRoomsByUniversity(university)
            if (cached.isNotEmpty()) {
                _rooms.value = cached
            }

            // 2. Đồng bộ dữ liệu mới nhất từ Server API
            val result = if (university == "ALL") {
                repository.getAllRooms()
            } else {
                repository.getRoomsByUniversity(university)
            }
            if (result.isNotEmpty()) {
                _rooms.value = result
            }
        }
    }
}