package com.unistay.android.data.local

import com.unistay.android.domain.model.model.University
import com.unistay.android.utils.VietnameseTextUtils
import kotlin.math.*

object UniversityDataSource {

    val universities: List<University> = listOf(
        University(
            id = "UTC",
            name = "Đại học Giao thông Vận tải",
            shortName = "UTC",
            latitude = 21.02787,
            longitude = 105.80285,
            address = "Số 3 Cầu Giấy, Láng Thượng, Đống Đa, Hà Nội",
            district = "Đống Đa"
        ),
        University(
            id = "FTU",
            name = "Đại học Ngoại Thương",
            shortName = "FTU",
            latitude = 21.02353,
            longitude = 105.80552,
            address = "91 Chùa Láng, Láng Thượng, Đống Đa, Hà Nội",
            district = "Đống Đa"
        ),
        University(
            id = "HUST",
            name = "Đại học Bách Khoa Hà Nội",
            shortName = "BKHN",
            latitude = 21.00445,
            longitude = 105.84345,
            address = "Số 1 Đại Cồ Việt, Bách Khoa, Hai Bà Trưng, Hà Nội",
            district = "Hai Bà Trưng"
        ),
        University(
            id = "NEU",
            name = "Đại học Kinh Tế Quốc Dân",
            shortName = "NEU",
            latitude = 21.00042,
            longitude = 105.84271,
            address = "207 Giải Phóng, Đồng Tâm, Hai Bà Trưng, Hà Nội",
            district = "Hai Bà Trưng"
        ),
        University(
            id = "HUCE",
            name = "Đại học Xây Dựng Hà Nội",
            shortName = "HUCE",
            latitude = 21.00282,
            longitude = 105.84155,
            address = "55 Giải Phóng, Đồng Tâm, Hai Bà Trưng, Hà Nội",
            district = "Hai Bà Trưng"
        ),
        University(
            id = "VNU",
            name = "Đại học Quốc Gia Hà Nội",
            shortName = "VNU",
            latitude = 21.03780,
            longitude = 105.78252,
            address = "144 Xuân Thủy, Dịch Vọng Hậu, Cầu Giấy, Hà Nội",
            district = "Cầu Giấy"
        ),
        University(
            id = "HNUE",
            name = "Đại học Sư Phạm Hà Nội",
            shortName = "HNUE",
            latitude = 21.03662,
            longitude = 105.78440,
            address = "136 Xuân Thủy, Dịch Vọng Hậu, Cầu Giấy, Hà Nội",
            district = "Cầu Giấy"
        ),
        University(
            id = "AJC",
            name = "Học viện Báo chí và Tuyên truyền",
            shortName = "AJC",
            latitude = 21.03720,
            longitude = 105.79035,
            address = "36 Xuân Thủy, Dịch Vọng Hậu, Cầu Giấy, Hà Nội",
            district = "Cầu Giấy"
        ),
        University(
            id = "TMU",
            name = "Đại học Thương Mại",
            shortName = "TMU",
            latitude = 21.03650,
            longitude = 105.77450,
            address = "79 Hồ Tùng Mậu, Mai Dịch, Cầu Giấy, Hà Nội",
            district = "Cầu Giấy"
        ),
        University(
            id = "DAV",
            name = "Học viện Ngoại Giao",
            shortName = "DAV",
            latitude = 21.02102,
            longitude = 105.80802,
            address = "69 Chùa Láng, Láng Thượng, Đống Đa, Hà Nội",
            district = "Đống Đa"
        ),
        University(
            id = "HLU",
            name = "Đại học Luật Hà Nội",
            shortName = "HLU",
            latitude = 21.01872,
            longitude = 105.80932,
            address = "87 Nguyễn Chí Thanh, Láng Thượng, Đống Đa, Hà Nội",
            district = "Đống Đa"
        ),
        University(
            id = "BA",
            name = "Học viện Ngân Hàng",
            shortName = "BA",
            latitude = 21.00890,
            longitude = 105.82850,
            address = "12 Chùa Bộc, Quang Trung, Đống Đa, Hà Nội",
            district = "Đống Đa"
        ),
        University(
            id = "TLU",
            name = "Đại học Thủy Lợi",
            shortName = "TLU",
            latitude = 21.00760,
            longitude = 105.82420,
            address = "175 Tây Sơn, Trung Liệt, Đống Đa, Hà Nội",
            district = "Đống Đa"
        ),
        University(
            id = "HMU",
            name = "Đại học Y Hà Nội",
            shortName = "HMU",
            latitude = 21.00220,
            longitude = 105.83060,
            address = "1 Tôn Thất Tùng, Kim Liên, Đống Đa, Hà Nội",
            district = "Đống Đa"
        ),
        University(
            id = "HaUI",
            name = "Đại học Công Nghiệp Hà Nội",
            shortName = "HaUI",
            latitude = 21.05380,
            longitude = 105.73520,
            address = "298 Cầu Diễn, Minh Khai, Bắc Từ Liêm, Hà Nội",
            district = "Bắc Từ Liêm"
        ),
        University(
            id = "AOF",
            name = "Học viện Tài Chính",
            shortName = "AOF",
            latitude = 21.07720,
            longitude = 105.77250,
            address = "58 Lê Văn Hiến, Đức Thắng, Bắc Từ Liêm, Hà Nội",
            district = "Bắc Từ Liêm"
        ),
        University(
            id = "PTIT",
            name = "Học viện Công nghệ Bưu chính Viễn thông",
            shortName = "PTIT",
            latitude = 20.98060,
            longitude = 105.78770,
            address = "Km10 Trần Phú, Mộ Lao, Hà Đông, Hà Nội",
            district = "Hà Đông"
        ),
        University(
            id = "HAU",
            name = "Đại học Kiến Trúc Hà Nội",
            shortName = "HAU",
            latitude = 20.98350,
            longitude = 105.79040,
            address = "Km10 Nguyễn Trãi, Văn Quán, Hà Đông, Hà Nội",
            district = "Hà Đông"
        ),
        University(
            id = "HANU",
            name = "Đại học Hà Nội",
            shortName = "HANU",
            latitude = 20.98750,
            longitude = 105.79420,
            address = "Km9 Nguyễn Trãi, Trung Văn, Nam Từ Liêm, Hà Nội",
            district = "Nam Từ Liêm"
        ),
        University(
            id = "HUS",
            name = "ĐH Khoa học Tự nhiên & Xã hội Nhân văn",
            shortName = "HUS/USSH",
            latitude = 20.99950,
            longitude = 105.80780,
            address = "334 Nguyễn Trãi, Thanh Xuân Trung, Thanh Xuân, Hà Nội",
            district = "Thanh Xuân"
        ),
        University(
            id = "TLU_DL",
            name = "Đại học Thăng Long",
            shortName = "TLU",
            latitude = 20.97850,
            longitude = 105.81750,
            address = "Đường Nghiêm Xuân Yêm, Đại Kim, Hoàng Mai, Hà Nội",
            district = "Hoàng Mai"
        )
    )

    fun search(query: String): List<University> {
        if (query.isBlank()) return universities
        return universities.filter {
            VietnameseTextUtils.containsIgnoreAccent(it.name, query) ||
                VietnameseTextUtils.containsIgnoreAccent(it.shortName, query) ||
                VietnameseTextUtils.containsIgnoreAccent(it.address, query) ||
                VietnameseTextUtils.containsIgnoreAccent(it.district, query)
        }
    }

    fun findByNameOrShortName(query: String): University? {
        if (query.isBlank()) return null
        val cleanQuery = VietnameseTextUtils.normalizeForSearch(query)
        if (cleanQuery.isEmpty()) return null
        return universities.firstOrNull { uni ->
            val normName = VietnameseTextUtils.normalizeForSearch(uni.name)
            val normShort = VietnameseTextUtils.normalizeForSearch(uni.shortName)
            normName.contains(cleanQuery) ||
                cleanQuery.contains(normName) ||
                normShort == cleanQuery ||
                cleanQuery.contains(normShort)
        }
    }

    /**
     * Tính khoảng cách Haversine giữa 2 tọa độ GPS (trả về km)
     */
    fun calculateDistanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val earthRadius = 6371.0 // Bán kính trái đất (km)
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return earthRadius * c
    }
}
