package com.unistay.android.utils

import com.unistay.android.data.local.UniversityDataSource
import com.unistay.android.domain.model.model.Room
import com.unistay.android.domain.model.model.University
import kotlin.math.cos

object RoomLocationHelper {

    /**
     * Đảm bảo mọi phòng trọ đều có tọa độ GPS hợp lệ.
     * Nếu phòng chưa có tọa độ từ API/Database, tự động ánh xạ quanh trường mục tiêu (targetUniversity)
     * hoặc quận của phòng một cách chân thực và cố định (dựa theo hash của roomId).
     */
    fun ensureRoomCoordinates(room: Room, defaultUni: University? = null): Room {
        if (room.latitude != null && room.longitude != null &&
            room.latitude != 0.0 && room.longitude != 0.0
        ) {
            return room
        }

        // Tìm trường mục tiêu của phòng
        val uni = (room.targetUniversity?.takeIf { it.isNotBlank() }?.let {
            UniversityDataSource.findByNameOrShortName(it)
        }) ?: defaultUni ?: UniversityDataSource.universities.first()

        // Sử dụng mã băm của roomId để tạo vị trí cố định, phân tán tự nhiên quanh trường
        val hash = (room.roomId.ifBlank { room.title ?: "tro24h" }).hashCode()
        val absHash = kotlin.math.abs(hash)

        // Bán kính từ 0.25km (250m) đến 1.8km quanh trường
        val distanceKm = 0.25 + ((absHash % 1550).toDouble() / 1000.0)
        // Góc ngẫu nhiên từ 0 đến 360 độ
        val angleRad = Math.toRadians((absHash % 360).toDouble())

        val deltaLat = (distanceKm * kotlin.math.sin(angleRad)) / 111.32
        val deltaLon = (distanceKm * kotlin.math.cos(angleRad)) / (111.32 * cos(Math.toRadians(uni.latitude)))

        val calculatedLat = uni.latitude + deltaLat
        val calculatedLon = uni.longitude + deltaLon

        return room.copy(
            latitude = calculatedLat,
            longitude = calculatedLon,
            distanceToCampusKm = if (room.distanceToCampusKm <= 0.0) {
                String.format(java.util.Locale.US, "%.1f", distanceKm).toDouble()
            } else {
                room.distanceToCampusKm
            }
        )
    }

    fun ensureRoomListCoordinates(rooms: List<Room>, defaultUni: University? = null): List<Room> {
        return rooms.map { ensureRoomCoordinates(it, defaultUni) }
    }
}
