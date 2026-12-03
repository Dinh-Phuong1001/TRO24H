package com.unistay.android.presentation.search

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import coil.load
import com.google.android.material.chip.Chip
import com.unistay.android.R
import com.unistay.android.data.local.UniversityDataSource
import com.unistay.android.databinding.FragmentSearchBinding
import com.unistay.android.domain.model.model.Room
import com.unistay.android.domain.model.model.University
import com.unistay.android.domain.repository.RoomRepository
import com.unistay.android.presentation.home.RoomDetailActivity
import com.unistay.android.utils.RoomLocationHelper
import com.unistay.android.utils.VietnameseTextUtils
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import java.text.DecimalFormat
import javax.inject.Inject

@AndroidEntryPoint
class SearchFragment : Fragment() {

    private var _binding: FragmentSearchBinding? = null
    private val binding get() = _binding!!

    @Inject
    lateinit var roomRepository: RoomRepository

    private var selectedUniversity: University = UniversityDataSource.universities.first()
    private var devicePoint: GeoPoint? = null
    private var keywordFocusPoint: GeoPoint? = null
    private var isDeviceCenterMode: Boolean = true
    private var hasUserSearched: Boolean = false

    private var allRooms: List<Room> = emptyList()
    private var currentRadiusKm: Double = 2.0

    // Filter state
    private var filterKeyword: String = ""
    private var filterDistrict: String = ""
    private var filterMinPrice: Double = 0.0
    private var filterMaxPrice: Double = Double.MAX_VALUE
    private var filterAmenities: List<String> = emptyList()

    private var currentRadiusCircle: Polygon? = null
    private var deviceMarker: Marker? = null
    private val universityMarkers = mutableListOf<Marker>()
    private val roomMarkers = mutableListOf<Marker>()

    private var activeLocationListener: LocationListener? = null
    private val priceFormatter = DecimalFormat("#,###")

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            locateUserLocation(showToast = false)
        } else {
            isDeviceCenterMode = false
            updateSearchPlaceholder()
            updateMapOverlays()
            Toast.makeText(
                requireContext(),
                "Chưa cấp quyền vị trí, đang hiển thị khu vực ${selectedUniversity.shortName}",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSearchBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupMapView()
        setupTopSearchBar()
        setupRadiusChips()
        setupFilterOverlay()
        setupActionButtons()
        loadRoomsData()

        // Tự động định vị vị trí thiết bị ngay khi mở bản đồ
        checkAndRequestLocationPermission(showToast = false)
    }

    private fun setupMapView() {
        binding.mapView.setTileSource(TileSourceFactory.MAPNIK)
        binding.mapView.setMultiTouchControls(true)
        binding.mapView.zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)

        val mapController = binding.mapView.controller
        mapController.setZoom(15.0)
        val initialCenter = devicePoint ?: GeoPoint(selectedUniversity.latitude, selectedUniversity.longitude)
        mapController.setCenter(initialCenter)
    }

    private fun setupTopSearchBar() {
        updateSearchPlaceholder()

        // Bấm vào thanh tìm kiếm trên đỉnh -> Mở Bộ lọc tìm phòng
        binding.cardSearchBarTop.setOnClickListener {
            binding.layoutFilterOverlay.visibility = View.VISIBLE
        }

        binding.btnOpenFilterForm.setOnClickListener {
            binding.layoutFilterOverlay.visibility = View.VISIBLE
        }
    }

    private fun updateSearchPlaceholder() {
        if (_binding == null) return
        if (!hasUserSearched) {
            binding.tvSearchPlaceholder.text = "Tìm kiếm..."
            binding.tvSearchPlaceholder.setTextColor(Color.parseColor("#64748B"))
        } else {
            binding.tvSearchPlaceholder.setTextColor(Color.parseColor("#0F172A"))
            binding.tvSearchPlaceholder.text = when {
                !isDeviceCenterMode -> "🎓 ${selectedUniversity.name} (${selectedUniversity.shortName})"
                filterKeyword.isNotBlank() -> "🔍 $filterKeyword"
                else -> "📍 Đã áp dụng bộ lọc tìm kiếm"
            }
        }
    }

    private fun setupRadiusChips() {
        binding.chipGroupRadius.setOnCheckedStateChangeListener { _, checkedIds ->
            currentRadiusKm = when {
                checkedIds.contains(R.id.chipRadius1km) -> 1.0
                checkedIds.contains(R.id.chipRadius2km) -> 2.0
                checkedIds.contains(R.id.chipRadius3km) -> 3.0
                checkedIds.contains(R.id.chipRadius5km) -> 5.0
                else -> 999.0
            }
            updateMapOverlays()
        }
    }

    private fun setupFilterOverlay() {
        val uniNames = UniversityDataSource.universities.map { "${it.name} (${it.shortName})" }
        val uniAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, uniNames)
        binding.actvUniversityFilter.setAdapter(uniAdapter)

        val districts = listOf(
            "Tất cả quận/huyện", "Cầu Giấy", "Đống Đa", "Hai Bà Trưng",
            "Thanh Xuân", "Ba Đình", "Nam Từ Liêm", "Bắc Từ Liêm", "Hà Đông"
        )
        binding.actvDistrictFilter.setAdapter(
            ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, districts)
        )

        binding.btnCloseFilterOverlay.setOnClickListener {
            binding.layoutFilterOverlay.visibility = View.GONE
        }

        binding.tvResetFilter.setOnClickListener {
            binding.edtKeywordFilter.text?.clear()
            binding.actvUniversityFilter.setText("", false)
            binding.actvDistrictFilter.setText("Tất cả quận/huyện", false)
            binding.chipPriceAll.isChecked = true
            binding.chipGroupAmenities.clearCheck()
            filterKeyword = ""
            filterDistrict = ""
            filterMinPrice = 0.0
            filterMaxPrice = Double.MAX_VALUE
            filterAmenities = emptyList()
            keywordFocusPoint = null
            hasUserSearched = false
            if (devicePoint != null) {
                isDeviceCenterMode = true
            }
            updateSearchPlaceholder()
            updateMapOverlays()
            Toast.makeText(requireContext(), "Đã đặt lại bộ lọc", Toast.LENGTH_SHORT).show()
        }

        binding.edtKeywordFilter.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                applyFilter()
                true
            } else {
                false
            }
        }

        binding.btnApplyFilter.setOnClickListener {
            applyFilter()
        }
    }

    private fun hideKeyboard() {
        val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(binding.edtKeywordFilter.windowToken, 0)
    }

    private fun matchesKeyword(room: Room, keyword: String): Boolean {
        if (keyword.isBlank()) return true
        return VietnameseTextUtils.containsIgnoreAccent(room.title, keyword) ||
                VietnameseTextUtils.containsIgnoreAccent(room.address, keyword) ||
                VietnameseTextUtils.containsIgnoreAccent(room.district, keyword) ||
                VietnameseTextUtils.containsIgnoreAccent(room.targetUniversity, keyword) ||
                VietnameseTextUtils.containsIgnoreAccent(room.roomType, keyword) ||
                VietnameseTextUtils.containsIgnoreAccent(room.amenities, keyword) ||
                VietnameseTextUtils.containsIgnoreAccent(room.description, keyword)
    }

    private fun applyFilter() {
        hideKeyboard()
        filterKeyword = binding.edtKeywordFilter.text.toString().trim()
        val selectedUniStr = binding.actvUniversityFilter.text.toString().trim()
        filterDistrict = binding.actvDistrictFilter.text.toString().trim()
        keywordFocusPoint = null

        when (binding.chipGroupPrice.checkedChipId) {
            R.id.chipPriceUnder2 -> { filterMinPrice = 0.0; filterMaxPrice = 2000000.0 }
            R.id.chipPrice2to3 -> { filterMinPrice = 2000000.0; filterMaxPrice = 3000000.0 }
            R.id.chipPrice3to4 -> { filterMinPrice = 3000000.0; filterMaxPrice = 4000000.0 }
            R.id.chipPrice4to6 -> { filterMinPrice = 4000000.0; filterMaxPrice = 6000000.0 }
            R.id.chipPriceAbove6 -> { filterMinPrice = 6000000.0; filterMaxPrice = Double.MAX_VALUE }
            else -> { filterMinPrice = 0.0; filterMaxPrice = Double.MAX_VALUE }
        }

        val amenities = mutableListOf<String>()
        for (id in binding.chipGroupAmenities.checkedChipIds) {
            val chip = binding.chipGroupAmenities.findViewById<Chip>(id)
            chip?.text?.toString()?.trim()?.let { amenities.add(it) }
        }
        filterAmenities = amenities

        val pickedUni = UniversityDataSource.findByNameOrShortName(selectedUniStr)
        if (pickedUni != null) {
            selectedUniversity = pickedUni
            isDeviceCenterMode = false
        } else if (filterKeyword.isNotBlank()) {
            // Nếu từ khóa khớp tên trường ĐH (có dấu hoặc không dấu), đưa bản đồ tới trường đó
            val uniFromKeyword = UniversityDataSource.findByNameOrShortName(filterKeyword)
            if (uniFromKeyword != null) {
                selectedUniversity = uniFromKeyword
                isDeviceCenterMode = false
                filterKeyword = ""
            } else {
                // Nếu từ khóa khớp phòng ở khu vực khác, tự động đưa bản đồ tới phòng khớp đầu tiên
                val currentCenterLat = if (isDeviceCenterMode && devicePoint != null) devicePoint!!.latitude else selectedUniversity.latitude
                val currentCenterLon = if (isDeviceCenterMode && devicePoint != null) devicePoint!!.longitude else selectedUniversity.longitude
                val keywordMatches = allRooms.filter { matchesKeyword(it, filterKeyword) }
                val hasNearbyMatch = keywordMatches.any { room ->
                    val d = UniversityDataSource.calculateDistanceKm(
                        currentCenterLat, currentCenterLon,
                        room.latitude ?: currentCenterLat, room.longitude ?: currentCenterLon
                    )
                    d <= currentRadiusKm
                }
                if (!hasNearbyMatch && keywordMatches.isNotEmpty()) {
                    val first = keywordMatches.first()
                    if (first.latitude != null && first.longitude != null) {
                        keywordFocusPoint = GeoPoint(first.latitude, first.longitude)
                    }
                }
            }
        }

        hasUserSearched = true
        updateSearchPlaceholder()
        binding.layoutFilterOverlay.visibility = View.GONE

        val centerPoint = keywordFocusPoint
            ?: if (isDeviceCenterMode && devicePoint != null) {
                devicePoint!!
            } else {
                GeoPoint(selectedUniversity.latitude, selectedUniversity.longitude)
            }
        binding.mapView.controller.animateTo(centerPoint, 15.0, 700L)

        updateMapOverlays()
    }

    private fun setupActionButtons() {
        binding.btnRecenterUniversity.setOnClickListener {
            isDeviceCenterMode = false
            keywordFocusPoint = null
            updateSearchPlaceholder()
            val uniPoint = GeoPoint(selectedUniversity.latitude, selectedUniversity.longitude)
            binding.mapView.controller.animateTo(uniPoint, 15.0, 600L)
            updateMapOverlays()
        }

        binding.btnMyLocation.setOnClickListener {
            isDeviceCenterMode = true
            keywordFocusPoint = null
            checkAndRequestLocationPermission(showToast = true)
        }

        binding.btnClosePreview.setOnClickListener {
            binding.layoutRoomPreview.visibility = View.GONE
        }
    }

    private fun loadRoomsData() {
        viewLifecycleOwner.lifecycleScope.launch {
            val cached = roomRepository.getCachedOrSeedRooms()
            if (cached.isNotEmpty()) {
                allRooms = RoomLocationHelper.ensureRoomListCoordinates(cached, selectedUniversity)
                updateMapOverlays()
            } else {
                binding.tvResultBadge.text = "📍 Đang tải danh sách phòng trọ..."
            }

            try {
                val remote = roomRepository.getAllRooms()
                if (remote.isNotEmpty()) {
                    allRooms = RoomLocationHelper.ensureRoomListCoordinates(remote, selectedUniversity)
                    updateMapOverlays()
                }
            } catch (e: Exception) {
                if (allRooms.isEmpty()) {
                    binding.tvResultBadge.text = "⚠️ Không thể kết nối dữ liệu phòng"
                }
            }
        }
    }

    private fun updateMapOverlays() {
        if (_binding == null) return

        val useDeviceCenter = keywordFocusPoint == null && isDeviceCenterMode && devicePoint != null
        val centerLat = keywordFocusPoint?.latitude
            ?: if (useDeviceCenter) devicePoint!!.latitude else selectedUniversity.latitude
        val centerLon = keywordFocusPoint?.longitude
            ?: if (useDeviceCenter) devicePoint!!.longitude else selectedUniversity.longitude
        val centerPoint = GeoPoint(centerLat, centerLon)

        // 1. Vòng tròn bán kính quanh tâm (thiết bị hoặc trường đã chọn)
        currentRadiusCircle?.let { binding.mapView.overlays.remove(it) }
        if (currentRadiusKm <= 20.0) {
            val circle = Polygon(binding.mapView).apply {
                points = Polygon.pointsAsCircle(centerPoint, currentRadiusKm * 1000.0)
                fillPaint.color = Color.parseColor("#1A2563EB")
                outlinePaint.color = Color.parseColor("#802563EB")
                outlinePaint.strokeWidth = 3f
                title = "Vòng bán kính ${currentRadiusKm.toInt()} km"
            }
            currentRadiusCircle = circle
            binding.mapView.overlays.add(circle)
        }

        // 2. Marker Vị trí hiện tại của thiết bị
        deviceMarker?.let { binding.mapView.overlays.remove(it) }
        devicePoint?.let { myPoint ->
            val myMarker = Marker(binding.mapView).apply {
                position = myPoint
                title = "📍 Vị trí hiện tại của bạn"
                snippet = String.format(java.util.Locale.US, "%.5f, %.5f", myPoint.latitude, myPoint.longitude)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                icon = ContextCompat.getDrawable(requireContext(), R.drawable.ic_device_marker)
                setOnMarkerClickListener { _, _ ->
                    showInfoWindow()
                    true
                }
            }
            deviceMarker = myMarker
            binding.mapView.overlays.add(myMarker)
        }

        // 3. Marker các Trường đại học xung quanh bán kính
        universityMarkers.forEach { binding.mapView.overlays.remove(it) }
        universityMarkers.clear()

        val nearbyUniversities = UniversityDataSource.universities.filter { uni ->
            val distKm = UniversityDataSource.calculateDistanceKm(centerLat, centerLon, uni.latitude, uni.longitude)
            distKm <= currentRadiusKm || (!useDeviceCenter && uni.id == selectedUniversity.id)
        }

        for (uni in nearbyUniversities) {
            val distKm = UniversityDataSource.calculateDistanceKm(centerLat, centerLon, uni.latitude, uni.longitude)
            val distText = if (distKm < 1.0) "${(distKm * 1000).toInt()}m" else "${String.format("%.1f", distKm)} km"
            val schoolMarker = Marker(binding.mapView).apply {
                position = GeoPoint(uni.latitude, uni.longitude)
                title = "🎓 ${uni.name} (${uni.shortName})"
                snippet = if (useDeviceCenter) "Cách bạn $distText • ${uni.address}" else uni.address
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                icon = ContextCompat.getDrawable(requireContext(), R.drawable.ic_school_marker)
                setOnMarkerClickListener { _, _ ->
                    showInfoWindow()
                    true
                }
            }
            universityMarkers.add(schoolMarker)
            binding.mapView.overlays.add(schoolMarker)
        }

        // 4. Lọc & hiển thị Marker phòng trọ xung quanh bán kính
        roomMarkers.forEach { binding.mapView.overlays.remove(it) }
        roomMarkers.clear()

        val matchingRooms = allRooms.map { room ->
            val distKm = UniversityDataSource.calculateDistanceKm(
                centerLat, centerLon,
                room.latitude ?: centerLat,
                room.longitude ?: centerLon
            )
            room.copy(distanceToCampusKm = String.format(java.util.Locale.US, "%.1f", distKm).toDouble())
        }.filter { room ->
            val distOk = room.distanceToCampusKm <= currentRadiusKm
            val keywordOk = matchesKeyword(room, filterKeyword)
            val districtOk = filterDistrict.isBlank() ||
                    filterDistrict.startsWith("Tất cả") ||
                    VietnameseTextUtils.containsIgnoreAccent(room.district, filterDistrict) ||
                    VietnameseTextUtils.containsIgnoreAccent(room.address, filterDistrict)
            val priceOk = room.basePrice in filterMinPrice..filterMaxPrice
            val amenitiesOk = if (filterAmenities.isEmpty()) true else {
                filterAmenities.all { VietnameseTextUtils.containsIgnoreAccent(room.amenities, it) }
            }

            distOk && keywordOk && districtOk && priceOk && amenitiesOk
        }

        for (room in matchingRooms) {
            val roomPoint = GeoPoint(room.latitude ?: 0.0, room.longitude ?: 0.0)
            val marker = Marker(binding.mapView).apply {
                position = roomPoint
                title = room.title ?: "Phòng trọ"
                snippet = "${priceFormatter.format(room.basePrice)} đ/tháng"
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                icon = ContextCompat.getDrawable(requireContext(), R.drawable.ic_room_pin)

                setOnMarkerClickListener { _, _ ->
                    showRoomPreview(room, useDeviceCenter)
                    true
                }
            }
            roomMarkers.add(marker)
            binding.mapView.overlays.add(marker)
        }

        val radiusStr = if (currentRadiusKm > 20.0) "toàn khu vực" else "bán kính ${currentRadiusKm.toInt()}km"
        binding.tvResultBadge.text = when {
            keywordFocusPoint != null -> "🔍 Từ khóa \"$filterKeyword\": ${matchingRooms.size} trọ & ${nearbyUniversities.size} trường"
            useDeviceCenter -> "📍 Quanh bạn ($radiusStr): ${matchingRooms.size} trọ & ${nearbyUniversities.size} trường"
            else -> "📍 Quanh ${selectedUniversity.shortName} ($radiusStr): ${matchingRooms.size} trọ & ${nearbyUniversities.size} trường"
        }

        binding.mapView.invalidate()
    }

    private fun showRoomPreview(room: Room, isFromDevice: Boolean) {
        binding.layoutRoomPreview.visibility = View.VISIBLE
        binding.tvPreviewTitle.text = room.title ?: "Phòng trọ"
        binding.tvPreviewPrice.text = "${priceFormatter.format(room.basePrice)} đ/tháng"
        binding.tvPreviewAddress.text = room.address ?: "Hà Nội"

        val distanceMeters = (room.distanceToCampusKm * 1000).toInt()
        val distStr = if (distanceMeters < 1000) "${distanceMeters}m" else "${String.format("%.1f", room.distanceToCampusKm)} km"
        binding.tvPreviewDistance.text = when {
            keywordFocusPoint != null -> "📍 Gần khu vực tìm kiếm ($distStr)"
            isFromDevice -> "📍 Cách vị trí của bạn: $distStr"
            else -> "📍 Cách ${selectedUniversity.shortName}: $distStr"
        }

        if (!room.imageUrl.isNullOrBlank()) {
            binding.ivPreviewRoom.load(room.imageUrl) {
                crossfade(true)
                placeholder(R.drawable.bg_search_bar)
                error(R.drawable.bg_search_bar)
            }
        } else {
            binding.ivPreviewRoom.setImageResource(R.drawable.bg_search_bar)
        }

        binding.btnViewRoomDetail.setOnClickListener {
            val intent = Intent(requireContext(), RoomDetailActivity::class.java).apply {
                putExtra("ROOM_ID", room.roomId)
                putExtra("TARGET_UNIVERSITY", room.targetUniversity ?: selectedUniversity.shortName)
                putExtra("DISTANCE", room.distanceToCampusKm)
                putExtra("ROOM_TITLE", room.title ?: "Phòng trọ sinh viên")
                putExtra("OWNER_NAME", room.ownerName ?: "Chủ nhà")
                putExtra("ROOM_ADDRESS", room.address ?: "")
                putExtra("ROOM_PRICE", room.basePrice)
                putExtra("ROOM_AMENITIES", room.amenities ?: "")
                putExtra("ROOM_IMAGE", room.imageUrl ?: "")
                putExtra("ROOM_PHONE", room.contactPhone ?: "")
                putExtra("ROOM_TYPE", room.roomType ?: "Phòng trọ")
                putExtra("MAX_OCCUPANCY", room.maxOccupancy)
                putExtra("CURRENT_OCCUPANCY", room.currentOccupancy)
                putExtra("OWNER_ID", room.ownerId ?: "")
                putExtra("ROOM_DESCRIPTION", room.description ?: "")
            }
            startActivity(intent)
        }
    }

    private fun checkAndRequestLocationPermission(showToast: Boolean) {
        val fineLocation = ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
        val coarseLocation = ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_COARSE_LOCATION)

        if (fineLocation == PackageManager.PERMISSION_GRANTED || coarseLocation == PackageManager.PERMISSION_GRANTED) {
            locateUserLocation(showToast)
        } else {
            requestPermissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    private fun locateUserLocation(showToast: Boolean) {
        val locationManager = requireContext().getSystemService(Context.LOCATION_SERVICE) as LocationManager
        try {
            val lastKnownGps = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            val lastKnownNet = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            val lastKnownPassive = locationManager.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
            val bestLast = listOfNotNull(lastKnownGps, lastKnownNet, lastKnownPassive)
                .minByOrNull { it.accuracy }

            if (bestLast != null) {
                onDeviceLocationFound(bestLast, showToast)
            } else {
                // Nếu máy chưa có tọa độ cache, đăng ký lắng nghe 1 lần từ GPS/Network
                removeLocationListener(locationManager)
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        removeLocationListener(locationManager)
                        if (_binding != null && isAdded) {
                            onDeviceLocationFound(location, showToast)
                        }
                    }

                    override fun onProviderDisabled(provider: String) {}
                    override fun onProviderEnabled(provider: String) {}
                }
                activeLocationListener = listener

                var requested = false
                if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                    locationManager.requestLocationUpdates(
                        LocationManager.GPS_PROVIDER, 1000L, 5f, listener, Looper.getMainLooper()
                    )
                    requested = true
                }
                if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                    locationManager.requestLocationUpdates(
                        LocationManager.NETWORK_PROVIDER, 1000L, 5f, listener, Looper.getMainLooper()
                    )
                    requested = true
                }

                if (!requested && showToast) {
                    Toast.makeText(requireContext(), "Hãy bật GPS trên thiết bị để định vị", Toast.LENGTH_SHORT).show()
                }
            }
        } catch (e: SecurityException) {
            if (showToast) {
                Toast.makeText(requireContext(), "Lỗi định vị: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun onDeviceLocationFound(location: Location, showToast: Boolean) {
        val userPoint = GeoPoint(location.latitude, location.longitude)
        devicePoint = userPoint
        isDeviceCenterMode = true
        updateSearchPlaceholder()
        binding.mapView.controller.animateTo(userPoint, 15.0, 800L)
        updateMapOverlays()
        if (showToast) {
            Toast.makeText(requireContext(), "📍 Đã định vị vị trí hiện tại của bạn", Toast.LENGTH_SHORT).show()
        }
    }

    private fun removeLocationListener(locationManager: LocationManager) {
        activeLocationListener?.let {
            try {
                locationManager.removeUpdates(it)
            } catch (_: Exception) {
            }
        }
        activeLocationListener = null
    }

    override fun onResume() {
        super.onResume()
        binding.mapView.onResume()
        loadRoomsData()
    }

    override fun onPause() {
        super.onPause()
        binding.mapView.onPause()
        val locationManager = requireContext().getSystemService(Context.LOCATION_SERVICE) as LocationManager
        removeLocationListener(locationManager)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
