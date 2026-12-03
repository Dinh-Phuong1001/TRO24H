package com.unistay.android.domain.repository

import android.util.Log
import com.unistay.android.data.local.dao.RoomDao
import com.unistay.android.data.remote.RetrofitClient // Đảm bảo import đúng đường dẫn của bạn
import com.unistay.android.domain.model.model.Room
import javax.inject.Inject

class RoomRepository @Inject constructor(
    private val dao: RoomDao
) {
    // ==========================================
    // PHẦN 1: DỮ LIỆU ONLINE & CACHE OFFLINE THÔNG MINH
    // ==========================================

    suspend fun getCachedOrSeedRooms(): List<Room> {
        return fetchLocalOrSeed()
    }

    suspend fun getCachedRoomsByUniversity(university: String): List<Room> {
        val all = fetchLocalOrSeed()
        if (university == "ALL" || university.isBlank() || university.startsWith("Tất cả")) {
            return all
        }
        val filtered = all.filter {
            val target = it.targetUniversity ?: ""
            target.contains(university, ignoreCase = true) ||
                university.contains(target, ignoreCase = true)
        }
        return if (filtered.isNotEmpty()) filtered else all
    }

    suspend fun getAllRooms(): List<Room> {
        val roomsWithCoords: List<Room> = try {
            val remoteRooms = RetrofitClient.instance.getRooms()
            if (remoteRooms.isNotEmpty()) {
                val withCoords = com.unistay.android.utils.RoomLocationHelper.ensureRoomListCoordinates(remoteRooms)
                try { dao.insertRooms(withCoords) } catch (e: Exception) { Log.e("RoomRepository", "Lỗi lưu cache: ${e.message}") }
                withCoords
            } else {
                fetchLocalOrSeed()
            }
        } catch (e: Exception) {
            Log.e("RoomRepository", "Lỗi lấy danh sách phòng từ API, chuyển sang cache: ${e.message}")
            fetchLocalOrSeed()
        }
        return roomsWithCoords
    }

    private suspend fun fetchLocalOrSeed(): List<Room> {
        return try {
            val localRooms = dao.getAllRooms()
            if (localRooms.isNotEmpty()) {
                com.unistay.android.utils.RoomLocationHelper.ensureRoomListCoordinates(localRooms)
            } else {
                val seeds = com.unistay.android.data.local.SeedRoomData.getRooms()
                try { dao.insertRooms(seeds) } catch (_: Exception) {}
                seeds
            }
        } catch (e: Exception) {
            com.unistay.android.data.local.SeedRoomData.getRooms()
        }
    }

    suspend fun getMyRooms(userId: String): List<Room> {
        return try {
            RetrofitClient.instance.getRooms(userId = userId)
        } catch (e: Exception) {
            Log.e("RoomRepository", "Lỗi lấy phòng đã đăng: ${e.message}")
            emptyList()
        }
    }

    suspend fun getRoomsByUniversity(university: String): List<Room> {
        if (university == "ALL" || university.isBlank() || university.startsWith("Tất cả")) {
            return getAllRooms()
        }
        val all = getAllRooms()
        val filtered = all.filter {
            val target = it.targetUniversity ?: ""
            target.contains(university, ignoreCase = true) ||
            university.contains(target, ignoreCase = true)
        }
        return if (filtered.isNotEmpty()) filtered else all
    }

    // Thêm hàm này để gọi API Đăng phòng mới
    suspend fun createRoom(room: Room): Room {
        return RetrofitClient.instance.createRoom(room)
    }


    // =============== ===========================
    // PHẦN 2: DỮ LIỆU OFFLINE (LƯU TẠI ĐIỆN THOẠI)
    // ==========================================

    // Giữ nguyên hàm này nếu bạn muốn lưu cache nội bộ
    suspend fun insertRooms(rooms: List<Room>) = dao.insertRooms(rooms)

    // Các tính năng Cá nhân (Lịch sử, Thả tim)
    suspend fun getSavedRoomsByUser(userId: String): List<Room> {
        return try {
            RetrofitClient.instance.getSavedRooms(userId)
        } catch (e: Exception) {
            Log.e("RoomRepository", "Lỗi lấy phòng đã lưu từ API: ${e.message}")
            emptyList()
        }
    }

    suspend fun insertViewHistory(history: com.unistay.android.domain.model.model.ViewHistory) {
        try {
            RetrofitClient.instance.recordViewHistory(history.userId, history.roomId)
        } catch (e: Exception) {
            Log.e("RoomRepository", "Lỗi lưu lịch sử lên API: ${e.message}")
        }
    }

    suspend fun getViewHistoryByUser(userId: String): List<Room> {
        return try {
            RetrofitClient.instance.getViewHistory(userId)
        } catch (e: Exception) {
            Log.e("RoomRepository", "Lỗi lấy lịch sử từ API: ${e.message}")
            emptyList()
        }
    }

    // Chúng ta không có API isRoomSaved riêng biệt, nên sẽ gọi getSavedRooms và kiểm tra danh sách
    suspend fun isRoomSaved(userId: String, roomId: String): Boolean {
        return try {
            val savedRooms = RetrofitClient.instance.getSavedRooms(userId)
            savedRooms.any { it.roomId == roomId }
        } catch (e: Exception) {
            Log.e("RoomRepository", "Lỗi kiểm tra phòng đã lưu: ${e.message}")
            false
        }
    }

    suspend fun saveRoom(savedRoom: com.unistay.android.domain.model.model.SavedRoom) {
        try {
            RetrofitClient.instance.saveRoom(savedRoom.userId, savedRoom.roomId)
        } catch (e: Exception) {
            Log.e("RoomRepository", "Lỗi lưu phòng lên API: ${e.message}")
        }
    }

    suspend fun unsaveRoom(userId: String, roomId: String) {
        try {
            RetrofitClient.instance.unsaveRoom(userId, roomId)
        } catch (e: Exception) {
            Log.e("RoomRepository", "Lỗi xóa phòng khỏi API: ${e.message}")
        }
    }
}