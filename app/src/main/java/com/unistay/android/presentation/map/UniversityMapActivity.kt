package com.unistay.android.presentation.map

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.location.LocationManager
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import coil.load
import com.unistay.android.R
import com.unistay.android.data.local.UniversityDataSource
import com.unistay.android.databinding.ActivityUniversityMapBinding
import com.unistay.android.domain.model.model.Room
import com.unistay.android.domain.model.model.University
import com.unistay.android.domain.repository.RoomRepository
import com.unistay.android.presentation.home.RoomDetailActivity
import com.unistay.android.utils.RoomLocationHelper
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
class UniversityMapActivity : AppCompatActivity() {

    private lateinit var binding: ActivityUniversityMapBinding

    @Inject
    lateinit var roomRepository: RoomRepository

    private var selectedUniversity: University = UniversityDataSource.universities.first()
    private var allRooms: List<Room> = emptyList()
    private var currentRadiusKm: Double = 2.0 // Mặc định 2km

    private var currentRadiusCircle: Polygon? = null
    private var universityMarker: Marker? = null
    private val roomMarkers = mutableListOf<Marker>()

    private val priceFormatter = DecimalFormat("#,###")

    // Quản lý cấp quyền GPS
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            locateUserLocation()
        } else {
            Toast.makeText(this, "Cần cấp quyền vị trí để định vị GPS", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityUniversityMapBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupMapView()
        setupUniversitySearch()
        setupRadiusChips()
        setupActionButtons()

        // Nhận trường đại học truyền vào từ Intent nếu có
        val targetUniName = intent.getStringExtra("EXTRA_UNIVERSITY_NAME")
        if (!targetUniName.isNullOrBlank()) {
            UniversityDataSource.findByNameOrShortName(targetUniName)?.let {
                selectedUniversity = it
            }
        }

        binding.actvSearchUniversity.setText(
            "${selectedUniversity.name} (${selectedUniversity.shortName})",
            false
        )

        loadRoomsData()
    }

    private fun setupMapView() {
        binding.mapView.setTileSource(TileSourceFactory.MAPNIK)
        binding.mapView.setMultiTouchControls(true)
        binding.mapView.zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)

        val mapController = binding.mapView.controller
        mapController.setZoom(15.5)
        val center = GeoPoint(selectedUniversity.latitude, selectedUniversity.longitude)
        mapController.setCenter(center)
    }

    private fun setupUniversitySearch() {
        val universitySuggestions = UniversityDataSource.universities.map {
            "${it.name} (${it.shortName})"
        }

        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_dropdown_item_1line,
            universitySuggestions
        )
        binding.actvSearchUniversity.setAdapter(adapter)

        binding.actvSearchUniversity.setOnItemClickListener { _, _, position, _ ->
            val selectedText = adapter.getItem(position) ?: ""
            UniversityDataSource.findByNameOrShortName(selectedText)?.let { uni ->
                onUniversitySelected(uni)
            }
            hideKeyboard()
        }

        binding.actvSearchUniversity.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                val query = binding.actvSearchUniversity.text.toString().trim()
                UniversityDataSource.findByNameOrShortName(query)?.let { uni ->
                    onUniversitySelected(uni)
                } ?: run {
                    Toast.makeText(this, "Không tìm thấy trường: $query", Toast.LENGTH_SHORT).show()
                }
                hideKeyboard()
                true
            } else false
        }

        binding.actvSearchUniversity.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                binding.btnClearSearch.visibility = if (s.isNullOrEmpty()) View.GONE else View.VISIBLE
            }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })

        binding.btnClearSearch.setOnClickListener {
            binding.actvSearchUniversity.text.clear()
            binding.actvSearchUniversity.showDropDown()
        }
    }

    private fun onUniversitySelected(university: University) {
        selectedUniversity = university
        binding.actvSearchUniversity.setText(
            "${university.name} (${university.shortName})",
            false
        )

        // Di chuyển camera bản đồ đến trường mới
        val uniPoint = GeoPoint(university.latitude, university.longitude)
        binding.mapView.controller.animateTo(uniPoint, 15.5, 800L)

        // Ẩn popup xem trước nếu đang mở
        binding.layoutRoomPreview.visibility = View.GONE

        // Cập nhật lại các ghim trọ và vòng bán kính
        updateMapOverlays()
    }

    private fun setupRadiusChips() {
        binding.chipGroupRadius.setOnCheckedStateChangeListener { _, checkedIds ->
            currentRadiusKm = when {
                checkedIds.contains(R.id.chipRadius1km) -> 1.0
                checkedIds.contains(R.id.chipRadius2km) -> 2.0
                checkedIds.contains(R.id.chipRadius3km) -> 3.0
                checkedIds.contains(R.id.chipRadius5km) -> 5.0
                else -> 999.0 // Tất cả
            }
            updateMapOverlays()
        }
    }

    private fun setupActionButtons() {
        binding.btnBack.setOnClickListener {
            finish()
        }

        binding.btnRecenterUniversity.setOnClickListener {
            val uniPoint = GeoPoint(selectedUniversity.latitude, selectedUniversity.longitude)
            binding.mapView.controller.animateTo(uniPoint, 15.5, 600L)
        }

        binding.btnMyLocation.setOnClickListener {
            checkAndRequestLocationPermission()
        }

        binding.btnClosePreview.setOnClickListener {
            binding.layoutRoomPreview.visibility = View.GONE
        }
    }

    private fun loadRoomsData() {
        lifecycleScope.launch {
            // 1. Hiển thị ngay phòng từ cache/seed lên bản đồ
            val cached = roomRepository.getCachedOrSeedRooms()
            if (cached.isNotEmpty()) {
                allRooms = RoomLocationHelper.ensureRoomListCoordinates(cached, selectedUniversity)
                updateMapOverlays()
            } else {
                binding.tvResultBadge.text = "📍 Đang tải danh sách phòng trọ..."
            }

            // 2. Cập nhật dữ liệu mới nhất từ Server
            try {
                val roomsFromRepo = roomRepository.getAllRooms()
                if (roomsFromRepo.isNotEmpty()) {
                    allRooms = RoomLocationHelper.ensureRoomListCoordinates(roomsFromRepo, selectedUniversity)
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
        val uniPoint = GeoPoint(selectedUniversity.latitude, selectedUniversity.longitude)

        // 1. Vẽ vòng tròn bán kính xung quanh trường
        currentRadiusCircle?.let { binding.mapView.overlays.remove(it) }
        if (currentRadiusKm <= 20.0) {
            val circle = Polygon(binding.mapView).apply {
                points = Polygon.pointsAsCircle(uniPoint, currentRadiusKm * 1000.0)
                fillPaint.color = Color.parseColor("#1A2563EB") // Xanh lam mờ 10%
                outlinePaint.color = Color.parseColor("#802563EB") // Viền xanh lam 50%
                outlinePaint.strokeWidth = 3f
                title = "Vòng bán kính ${currentRadiusKm.toInt()} km"
            }
            currentRadiusCircle = circle
            binding.mapView.overlays.add(circle)
        }

        // 2. Cập nhật Marker Trường học
        universityMarker?.let { binding.mapView.overlays.remove(it) }
        val schoolMarker = Marker(binding.mapView).apply {
            position = uniPoint
            title = "🎓 ${selectedUniversity.name}"
            snippet = selectedUniversity.address
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            icon = ContextCompat.getDrawable(this@UniversityMapActivity, R.drawable.ic_school_marker)
            setOnMarkerClickListener { _, _ ->
                showInfoWindow()
                Toast.makeText(
                    this@UniversityMapActivity,
                    "📍 Vị trí: ${selectedUniversity.name}",
                    Toast.LENGTH_SHORT
                ).show()
                true
            }
        }
        universityMarker = schoolMarker
        binding.mapView.overlays.add(schoolMarker)

        // 3. Xóa các Marker phòng trọ cũ
        roomMarkers.forEach { binding.mapView.overlays.remove(it) }
        roomMarkers.clear()

        // 4. Lọc các phòng trong bán kính đã chọn so với tọa độ trường
        val nearbyRooms = allRooms.map { room ->
            val distKm = UniversityDataSource.calculateDistanceKm(
                selectedUniversity.latitude, selectedUniversity.longitude,
                room.latitude ?: selectedUniversity.latitude,
                room.longitude ?: selectedUniversity.longitude
            )
            room.copy(distanceToCampusKm = String.format(java.util.Locale.US, "%.1f", distKm).toDouble())
        }.filter { it.distanceToCampusKm <= currentRadiusKm }

        // 5. Thêm Marker cho từng phòng trọ
        for (room in nearbyRooms) {
            val roomPoint = GeoPoint(room.latitude ?: 0.0, room.longitude ?: 0.0)
            val marker = Marker(binding.mapView).apply {
                position = roomPoint
                title = room.title ?: "Phòng trọ"
                snippet = "${priceFormatter.format(room.basePrice)} đ/tháng"
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                icon = ContextCompat.getDrawable(this@UniversityMapActivity, R.drawable.ic_room_pin)

                setOnMarkerClickListener { _, _ ->
                    showRoomPreview(room)
                    true
                }
            }
            roomMarkers.add(marker)
            binding.mapView.overlays.add(marker)
        }

        // Cập nhật Badge số lượng phòng
        val radiusText = if (currentRadiusKm > 20.0) "toàn khu vực" else "bán kính ${currentRadiusKm.toInt()}km"
        binding.tvResultBadge.text = "📍 Có ${nearbyRooms.size} phòng trọ quanh ${selectedUniversity.shortName} ($radiusText)"

        binding.mapView.invalidate()
    }

    private fun showRoomPreview(room: Room) {
        binding.layoutRoomPreview.visibility = View.VISIBLE
        binding.tvPreviewTitle.text = room.title ?: "Phòng trọ"
        binding.tvPreviewPrice.text = "${priceFormatter.format(room.basePrice)} đ/tháng"
        binding.tvPreviewAddress.text = room.address ?: "Hà Nội"

        val distanceMeters = (room.distanceToCampusKm * 1000).toInt()
        val distStr = if (distanceMeters < 1000) {
            "${distanceMeters}m"
        } else {
            "${String.format("%.1f", room.distanceToCampusKm)} km"
        }
        binding.tvPreviewDistance.text = "📍 Cách ${selectedUniversity.shortName}: $distStr"

        // Load ảnh phòng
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
            val intent = Intent(this, RoomDetailActivity::class.java).apply {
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

    private fun checkAndRequestLocationPermission() {
        val fineLocation = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarseLocation = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)

        if (fineLocation == PackageManager.PERMISSION_GRANTED || coarseLocation == PackageManager.PERMISSION_GRANTED) {
            locateUserLocation()
        } else {
            requestPermissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    private fun locateUserLocation() {
        val locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        try {
            val lastKnownGps = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            val lastKnownNet = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            val location = lastKnownGps ?: lastKnownNet

            if (location != null) {
                val userPoint = GeoPoint(location.latitude, location.longitude)
                binding.mapView.controller.animateTo(userPoint, 16.0, 800L)
                Toast.makeText(this, "📍 Đã định vị vị trí hiện tại của bạn", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Không thể lấy vị trí hiện tại. Hãy bật GPS trên thiết bị.", Toast.LENGTH_SHORT).show()
            }
        } catch (e: SecurityException) {
            Toast.makeText(this, "Lỗi bảo mật định vị: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun hideKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(binding.actvSearchUniversity.windowToken, 0)
    }

    override fun onResume() {
        super.onResume()
        binding.mapView.onResume()
    }

    override fun onPause() {
        super.onPause()
        binding.mapView.onPause()
    }
}
