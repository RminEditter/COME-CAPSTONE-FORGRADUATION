package com.example.capstone2026;

import android.Manifest;
import android.content.Intent;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.PointF;
import android.content.res.ColorStateList;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.RadioGroup;
import android.widget.RadioButton;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Bundle;
import android.os.Looper;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import org.maplibre.android.MapLibre;
import org.maplibre.android.annotations.Marker;
import org.maplibre.android.annotations.MarkerOptions;
import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.MapView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MapActivity extends AppCompatActivity {

    private static final int LOCATION_PERMISSION_REQUEST_CODE = 1001;

    private MapTagIcons tagIcons;
    private TextView markerLegend;
    private MapView mapView;
    private MapLibreMap mapLibreMap;

    private Spinner spinnerDistrict;
    private Button btnMyLocation;
    private Button btnTagFilter;
    private boolean matchAllTags = true;

    // 바텀시트 관련 UI
    private BottomSheetBehavior<View> bottomSheetBehavior;
    private androidx.recyclerview.widget.RecyclerView cafeList;
    private MapCafeListAdapter listAdapter;
    private TextView resultCount, resultHint, resultEmpty;
    private Button searchArea;
    private final List<CafeMapItem> searchResults = new ArrayList<>();
    private double[] searchBounds;
    private double distanceLat, distanceLng;
    private boolean dataLoaded, styleReady, searchAfterMove, userMovedMap;
    private int dataGeneration;
    private String restoredSelection;
    private Marker selectedMarker;
    private CafeMapItem selectedCafeItem;

    private FirebaseFirestore db;
    private FusedLocationProviderClient fusedLocationClient;
    private LocationCallback locationCallback;
    private Marker currentLocationMarker;

    private final List<Marker> cafeMarkers = new ArrayList<>();
    private final List<CafeMapItem> allCafeItems = new ArrayList<>();
    private final Map<Long, CafeMapItem> markerCafeMap = new HashMap<>();

    private final android.os.Handler markerHandler = new android.os.Handler(Looper.getMainLooper());
    private int markerGeneration;

    private String selectedDistrict = "전체";
    private final List<Tag> selectedTagFilters = new ArrayList<>(); // 선택된 태그 필터
    private Location lastKnownLocation;
    private boolean movedToCurrentLocation = false;

    private final String[] districtItems = {"전체", "유성구", "서구", "중구", "동구", "대덕구"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        MapLibre.getInstance(this);
        setContentView(R.layout.activity_map);

        ProfileUi.applyInsets(findViewById(R.id.mapRoot));
        searchArea = findViewById(R.id.btnSearchMapArea);
        searchArea.setOnClickListener(v -> { if (dataLoaded) searchThisArea(); else if (styleReady) loadCafeData(); });
        if (savedInstanceState != null) {
            searchBounds = savedInstanceState.getDoubleArray("mapSearchBounds");
            selectedDistrict = savedInstanceState.getString("mapDistrict", "전체");
            matchAllTags = savedInstanceState.getBoolean("mapMatchAll", true);
            userMovedMap = true;
            restoredSelection = savedInstanceState.getString("mapSelection");
            java.util.ArrayList<String> savedTags = savedInstanceState.getStringArrayList("mapTags");
            if (savedTags != null) for (String value : savedTags) {
                Tag tag = SurveyPreferences.parseTag(value); if (tag != null) selectedTagFilters.add(tag);
            }
        }
        db = FirebaseFirestore.getInstance();
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        tagIcons = new MapTagIcons(this);
        markerLegend = findViewById(R.id.mapMarkerLegend);
        setupBackButton();
        initBottomSheet();

        spinnerDistrict = findViewById(R.id.spinnerDistrict);
        btnMyLocation = findViewById(R.id.btnMyLocation);
        btnTagFilter = findViewById(R.id.btnTagFilter);
        mapView = findViewById(R.id.mapView);

        mapView.onCreate(savedInstanceState);

        setupDistrictSpinner();
        setupTagFilter();
        setupLocationCallback();

        mapView.getMapAsync(map -> {
            mapLibreMap = map;
            mapLibreMap.getUiSettings().setRotateGesturesEnabled(false);
            mapLibreMap.getUiSettings().setTiltGesturesEnabled(false);

            if (savedInstanceState == null) mapLibreMap.setCameraPosition(
                    new org.maplibre.android.camera.CameraPosition.Builder()
                            .target(new LatLng(36.3504, 127.3845))
                            .zoom(12.0)
                            .build()
            );

            mapLibreMap.setStyle("https://tiles.openfreemap.org/styles/liberty", style -> {
                styleReady = true;
                loadCafeData();
                checkLocationPermission();
            });

            // 지도 이동/확대가 끝나면 현재 화면에 맞게 마커를 다시 계산합니다.
            mapLibreMap.addOnCameraIdleListener(() -> {
                if (!dataLoaded) return;
                if (searchAfterMove || searchBounds == null) { searchAfterMove = false; searchThisArea(); }
                else { renderMarkers(); searchArea.setText("이 지역에서 검색"); }
            });
            mapLibreMap.addOnCameraMoveStartedListener(reason -> {
                if (reason == 1) userMovedMap = true;
            });

            // 💡 [2번 기능] 마커 터치 시 바텀시트 오픈
            mapLibreMap.setOnMarkerClickListener(marker -> {
                if (marker.equals(currentLocationMarker)) {
                    return true;
                }

                CafeMapItem cafe = markerCafeMap.get(marker.getId());
                if (cafe != null) {
                    selectCafe(cafe, false);
                }
                return true;
            });

            // 지도 바탕을 터치하면 바텀시트 내리기
            mapLibreMap.addOnMapClickListener(point -> {
                if (bottomSheetBehavior != null) {
                    bottomSheetBehavior.setState(BottomSheetBehavior.STATE_COLLAPSED);
                }
                return false;
            });
        });

        btnMyLocation.setOnClickListener(v -> moveToCurrentLocation());
        findViewById(R.id.btnMapZoomIn).setOnClickListener(v -> {
            if (mapLibreMap != null) mapLibreMap.animateCamera(CameraUpdateFactory.zoomIn());
        });
        findViewById(R.id.btnMapZoomOut).setOnClickListener(v -> {
            if (mapLibreMap != null) mapLibreMap.animateCamera(CameraUpdateFactory.zoomOut());
        });
    }

    private void initBottomSheet() {
        View sheet = findViewById(R.id.mapResultsSheet);
        bottomSheetBehavior = BottomSheetBehavior.from(sheet);
        bottomSheetBehavior.setHideable(false);
        bottomSheetBehavior.setPeekHeight(dp(176));
        bottomSheetBehavior.setState(BottomSheetBehavior.STATE_COLLAPSED);
        sheet.post(() -> {
            if (isDestroyed()) return;
            android.view.ViewGroup.LayoutParams params = sheet.getLayoutParams();
            params.height = (int) (((View) sheet.getParent()).getHeight() * .68f);
            sheet.setLayoutParams(params);
        });
        resultCount = findViewById(R.id.mapResultCount);
        resultHint = findViewById(R.id.mapResultHint);
        resultEmpty = findViewById(R.id.mapResultEmpty);
        cafeList = findViewById(R.id.mapCafeList);
        cafeList.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(this));
        listAdapter = new MapCafeListAdapter(new MapCafeListAdapter.Listener() {
            public void select(CafeMapItem cafe) { selectCafe(cafe, true); }
            public void detail(CafeMapItem cafe) { openCafeDetail(cafe); }
        });
        cafeList.setAdapter(listAdapter);
        Button toggle = findViewById(R.id.mapListToggle);
        toggle.setOnClickListener(v -> bottomSheetBehavior.setState(
                bottomSheetBehavior.getState() == BottomSheetBehavior.STATE_EXPANDED
                        ? BottomSheetBehavior.STATE_COLLAPSED : BottomSheetBehavior.STATE_EXPANDED));
        bottomSheetBehavior.addBottomSheetCallback(new BottomSheetBehavior.BottomSheetCallback() {
            @Override public void onStateChanged(@NonNull View view, int state) {
                toggle.setText(state == BottomSheetBehavior.STATE_EXPANDED ? "목록 접기 ▾" : "목록 펼치기 ▴");
            }
            @Override public void onSlide(@NonNull View view, float offset) { }
        });
    }

    private void selectCafe(CafeMapItem cafe, boolean fromList) {
        userMovedMap = true;
        selectedCafeItem = cafe;
        int position = listAdapter.select(cafe.id);
        if (fromList) {
            bottomSheetBehavior.setState(BottomSheetBehavior.STATE_COLLAPSED);
            // Move the selected pin into the uncovered portion of the map.
            mapLibreMap.setPadding(0, 0, 0, dp(176));
            mapLibreMap.animateCamera(CameraUpdateFactory.newLatLngZoom(
                    new LatLng(cafe.latitude, cafe.longitude), Math.max(15, mapLibreMap.getCameraPosition().zoom)));
        } else {
            bottomSheetBehavior.setState(BottomSheetBehavior.STATE_EXPANDED);
        }
        if (position >= 0) ((androidx.recyclerview.widget.LinearLayoutManager)cafeList.getLayoutManager())
                .scrollToPositionWithOffset(position, 0);
        renderMarkers();
    }

    private void searchThisArea() {
        if (!styleReady || !dataLoaded || mapView.getWidth() == 0 || mapView.getHeight() == 0) return;
        LatLng nw = mapLibreMap.getProjection().fromScreenLocation(new PointF(0,0));
        LatLng se = mapLibreMap.getProjection().fromScreenLocation(new PointF(mapView.getWidth(),
                Math.max(1, mapView.getHeight() - dp(176))));
        searchBounds = new double[]{se.getLatitude(), nw.getLongitude(), nw.getLatitude(), se.getLongitude()};
        showFilteredCafeMarkers();
        searchArea.setText("현재 지역 다시 검색");
    }

    private String buildMapRecommendationReason(CafeMapItem cafe) {
        List<String> matched = new ArrayList<>();
        List<String> features = new ArrayList<>();
        if (cafe.rawTags != null) {
            for (Tag tag : cafe.rawTags) {
                if (tag == null) continue;
                String label = tag.getKoreanLabel();
                if (selectedTagFilters.contains(tag)) matched.add(label);
                else features.add(label);
            }
        }

        StringBuilder reason = new StringBuilder();
        if (!matched.isEmpty()) {
            int limit = Math.min(2, matched.size());
            reason.append("✓ 선택한 '")
                    .append(android.text.TextUtils.join("', '", matched.subList(0, limit)))
                    .append("' 조건과 일치해요.");
            if (matched.size() > limit) reason.append(" (외 ").append(matched.size() - limit).append("개 조건)");
        } else if (!selectedTagFilters.isEmpty()) {
            reason.append("선택한 태그와 직접 일치하는 특징은 없어요.");
        } else if (!features.isEmpty()) {
            reason.append("이 카페는 '").append(features.get(0)).append("' 태그가 등록되어 있어요.");
        } else {
            reason.append("등록된 카페 특징이 아직 없어요.");
        }

        if (lastKnownLocation != null) {
            float[] results = new float[1];
            Location.distanceBetween(lastKnownLocation.getLatitude(), lastKnownLocation.getLongitude(),
                    cafe.latitude, cafe.longitude, results);
            if (!Float.isNaN(results[0]) && !Float.isInfinite(results[0])) {
                int meters = Math.round(results[0]);
                String distance = meters >= 1000
                        ? String.format(java.util.Locale.KOREA, "%.1fkm", meters / 1000.0)
                        : meters + "m";
                reason.append("\n• 현재 위치에서 약 ").append(distance).append(" 거리에 있어요.");
            }
        }
        return reason.toString();
    }

    // 상세 필터: 기존 태그 enum 18개를 분류해 표시한다.
    private void setupTagFilter() {
        btnTagFilter.setOnClickListener(v -> showTagFilterDialog());
        updateMarkerLegend();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void showTagFilterDialog() {
        final Tag[][] groups = {
                {Tag.BEAN_NUTTY, Tag.BEAN_ACIDIC},
                {Tag.INTERIOR_PRETTY, Tag.DRINK_TASTY, Tag.HIP, Tag.WORK_FRIENDLY},
                {Tag.DESSERT, Tag.SPECIALTY_DRIP, Tag.OUTLET_MANY, Tag.WIFI_FAST, Tag.LAPTOP_OK},
                {Tag.SMALL_CAFE, Tag.LARGE_CAFE},
                {Tag.SOLO, Tag.COUPLE, Tag.FRIEND, Tag.FAMILY, Tag.COLLEAGUE}
        };
        final String[] groupNames = {"원두 취향", "카페 분위기", "메뉴 및 편의시설", "카페 규모", "동반자"};
        final List<Tag> pending = new ArrayList<>(selectedTagFilters);
        final boolean[] pendingAnd = {matchAllTags};

        ScrollView scroll = new ScrollView(this);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(12), dp(20), dp(12));
        scroll.addView(content);

        TextView modeTitle = new TextView(this);
        modeTitle.setText("여러 조건을 선택했을 때");
        modeTitle.setTextColor(Color.rgb(60, 43, 33));
        modeTitle.setTextSize(15);
        content.addView(modeTitle);

        RadioGroup modes = new RadioGroup(this);
        modes.setOrientation(LinearLayout.VERTICAL);
        RadioButton and = new RadioButton(this);
        and.setText("AND · 모든 조건 만족");
        RadioButton or = new RadioButton(this);
        or.setText("OR · 하나 이상 만족");
        modes.addView(and);
        modes.addView(or);
        (matchAllTags ? and : or).setChecked(true);
        modes.setOnCheckedChangeListener((group, checkedId) -> pendingAnd[0] = and.isChecked());
        content.addView(modes);

        for (int i = 0; i < groups.length; i++) {
            TextView title = new TextView(this);
            title.setText(groupNames[i]);
            title.setTextSize(16);
            title.setTextColor(Color.rgb(80, 53, 36));
            title.setPadding(0, dp(18), 0, dp(6));
            content.addView(title);
            ChipGroup chipGroup = new ChipGroup(this);
            chipGroup.setSingleSelection(false);
            chipGroup.setSingleLine(false);
            for (Tag tag : groups[i]) {
                Chip chip = new Chip(this);
                chip.setText(tag.getKoreanLabel());
                chip.setCheckable(true);
                chip.setEnsureMinTouchTargetSize(true);
                chip.setTextSize(13f);
                chip.setChipCornerRadius(dp(18));
                chip.setChipStrokeColor(ColorStateList.valueOf(Color.rgb(217, 210, 204)));
                chip.setCheckedIconVisible(false);
                chip.setChecked(pending.contains(tag));
                styleFilterChip(chip, chip.isChecked());
                chip.setOnCheckedChangeListener((button, checked) -> {
                    if (checked && !pending.contains(tag)) pending.add(tag);
                    if (!checked) pending.remove(tag);
                    styleFilterChip(chip, checked);
                });
                chipGroup.addView(chip);
            }
            content.addView(chipGroup);
        }

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("카페 상세 필터")
                .setView(scroll)
                .setNeutralButton("초기화", null)
                .setNegativeButton("취소", (d, w) -> {})
                .setPositiveButton("적용", (d, w) -> {
                    selectedTagFilters.clear();
                    selectedTagFilters.addAll(pending);
                    matchAllTags = pendingAnd[0];
                    updateMarkerLegend();
                    showFilteredCafeMarkers();
                }).create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
                .setOnClickListener(v -> {
                    selectedTagFilters.clear();
                    matchAllTags = true;
                    updateMarkerLegend();
                    showFilteredCafeMarkers();
                    dialog.dismiss();
                }));
        dialog.show();
    }

    // 선택한 태그는 진한 테두리와 브라운 배경으로 확실하게 강조
    private void styleFilterChip(Chip chip, boolean selected) {
        int border = selected ? Color.rgb(135, 82, 54) : Color.rgb(217, 210, 204);
        int background = selected ? Color.rgb(247, 228, 213) : Color.WHITE;
        int foreground = selected ? Color.rgb(117, 67, 41) : Color.rgb(65, 57, 52);
        chip.setChipBackgroundColor(ColorStateList.valueOf(background));
        chip.setChipStrokeColor(ColorStateList.valueOf(border));
        chip.setChipStrokeWidth(dp(selected ? 3 : 1));
        chip.setTextColor(foreground);
        chip.setTypeface(null, selected ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        chip.setChipStartPadding(dp(10));
        chip.setChipEndPadding(dp(10));
    }

    private void updateMarkerLegend() {
        if (markerLegend == null) return;
        if (selectedTagFilters.isEmpty()) {
            markerLegend.setText("전체 카페 표시 · 상세 필터에서 취향을 선택하세요");
            btnTagFilter.setText("☰ 상세 필터");
        } else {
            markerLegend.setText((matchAllTags ? "모든 조건(AND)" : "하나 이상(OR)")
                    + " · " + selectedTagFilters.size() + "개 태그 선택됨");
            btnTagFilter.setText("☰ 필터 " + selectedTagFilters.size() + "개");
        }
    }

    private void setupBackButton() {
        AppCompatButton btnBack = findViewById(R.id.btnBack);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }
    }

    private void setupDistrictSpinner() {
        ArrayAdapter<String> districtAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, districtItems
        );
        districtAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerDistrict.setAdapter(districtAdapter);
        spinnerDistrict.setSelection(java.util.Arrays.asList(districtItems).indexOf(selectedDistrict));

        spinnerDistrict.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                String next = districtItems[position];
                if (next.equals(selectedDistrict)) return;
                selectedDistrict = next;
                userMovedMap = true;
                searchAfterMove = true;
                moveCameraToDistrict(selectedDistrict);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void loadCafeData() {
        final int generation = ++dataGeneration;
        resultCount.setText("카페 불러오는 중…");
        searchArea.setEnabled(false);
        db.collection("cafes").get().continueWith(RecommendationLoader.COMPUTATION, task -> {
            if (!task.isSuccessful()) throw task.getException();
            List<CafeMapItem> items = new ArrayList<>();
            for (Recommender.CafeModel model : RecommendationLoader.models(task.getResult())) {
                if (!Double.isFinite(model.lat) || !Double.isFinite(model.lng)
                        || Math.abs(model.lat)>90 || Math.abs(model.lng)>180 || (model.lat==0 && model.lng==0)) continue;
                StringBuilder tags = new StringBuilder();
                for (Tag tag : model.tags) tags.append("#").append(tag.getKoreanLabel()).append(" ");
                items.add(new CafeMapItem(model.id,model.name,model.address == null ? "" : model.address,
                        tags.toString(),java.util.Arrays.asList(model.tags),model.lat,model.lng));
            }
            return items;
        }).addOnCompleteListener(task -> {
            if (isFinishing() || isDestroyed() || generation != dataGeneration) return;
            searchArea.setEnabled(true);
            if (!task.isSuccessful()) {
                resultCount.setText("카페 정보를 불러오지 못했어요");
                resultEmpty.setText("연결 상태를 확인하고 다시 불러오기를 눌러주세요.");
                resultEmpty.setVisibility(View.VISIBLE);
                searchArea.setText("카페 다시 불러오기"); return;
            }
            allCafeItems.clear(); allCafeItems.addAll(task.getResult()); dataLoaded = true;
            if (searchBounds == null) searchThisArea(); else showFilteredCafeMarkers();
            if (restoredSelection != null) {
                for (CafeMapItem cafe : searchResults) if (cafe.id.equals(restoredSelection)) selectedCafeItem = cafe;
                restoredSelection = null; showFilteredCafeMarkers();
            }
            loadRatings();
            if (searchBounds == null) mapView.post(this::searchThisArea);
        });
    }

    private void loadRatings() {
        List<Recommender.CafeModel> models = new ArrayList<>();
        for (CafeMapItem cafe : allCafeItems) models.add(new Recommender.CafeModel(cafe.id,cafe.name,cafe.address,
                cafe.rawTags.toArray(new Tag[0]),cafe.latitude,cafe.longitude));
        db.collection("visit_records").get().continueWith(RecommendationLoader.COMPUTATION, task -> {
            if (!task.isSuccessful()) throw task.getException();
            return new CafeIdentity(models).aggregate(VisitRecordRepository.records(task.getResult()));
        }).addOnCompleteListener(task -> {
            if (isFinishing() || isDestroyed()) return;
            listAdapter.ratings(task.isSuccessful() ? task.getResult() : new HashMap<>(), task.isSuccessful());
        });
    }

    private void showFilteredCafeMarkers() {
        if (!dataLoaded || searchBounds == null) return;
        distanceLat = lastKnownLocation == null ? (searchBounds[0]+searchBounds[2])/2 : lastKnownLocation.getLatitude();
        distanceLng = lastKnownLocation == null ? (searchBounds[1]+searchBounds[3])/2 : lastKnownLocation.getLongitude();
        searchResults.clear();
        searchResults.addAll(MapSearchResults.select(allCafeItems, selectedDistrict, selectedTagFilters, matchAllTags,
                searchBounds[0], searchBounds[1], searchBounds[2], searchBounds[3], distanceLat, distanceLng));
        if (selectedCafeItem != null && !searchResults.contains(selectedCafeItem)) selectedCafeItem = null;
        resultCount.setText("검색한 지역의 카페 " + searchResults.size() + "곳");
        resultHint.setText("거리순 · " + (lastKnownLocation == null ? "검색 지역 중심 기준" : "내 위치 기준")
                + " · 마커가 겹쳐도 목록에는 모두 표시");
        resultEmpty.setText("조건에 맞는 카페가 없어요. 필터를 줄이거나 다른 지역에서 검색해보세요.");
        resultEmpty.setVisibility(searchResults.isEmpty() ? View.VISIBLE : View.GONE);
        listAdapter.submit(searchResults,distanceLat,distanceLng,selectedCafeItem == null ? null : selectedCafeItem.id);
        renderMarkers();
    }

    private void renderMarkers() {
        if (!styleReady) return;
        final int generation = ++markerGeneration;
        markerHandler.removeCallbacksAndMessages(null);
        if (selectedMarker != null) { markerCafeMap.remove(selectedMarker.getId()); mapLibreMap.removeMarker(selectedMarker); selectedMarker = null; }
        if (selectedCafeItem != null) {
            selectedMarker = mapLibreMap.addMarker(new MarkerOptions().position(new LatLng(selectedCafeItem.latitude,selectedCafeItem.longitude))
                    .title(selectedCafeItem.name).icon(tagIcons.icon(selectedCafeItem.rawTags,selectedTagFilters,true)));
            markerCafeMap.put(selectedMarker.getId(),selectedCafeItem);
        }
        final List<Tag> markerTags = new ArrayList<>(selectedTagFilters);
        List<CafeMapItem> matches = new ArrayList<>(searchResults);
        // 숫자 클러스터 대신 확대 수준에 맞춰 작은 화면 격자당 카페 1개만 표시합니다.
        // 화면 밖 카페는 그리지 않으며, 확대할수록 더 많은 개별 마커가 나타납니다.
        List<CafeMapItem> visible = new ArrayList<>();
        int mapWidth = mapView.getWidth();
        int mapHeight = mapView.getHeight();
        if (mapWidth > 0 && mapHeight > 0) {
            double zoom = mapLibreMap.getCameraPosition().zoom;
            float density = getResources().getDisplayMetrics().density;
            float spacing = (zoom < 12 ? 42f : zoom < 14 ? 32f : zoom < 16 ? 22f : 0f) * density;
            java.util.HashSet<String> usedCells = new java.util.HashSet<>();
            for (CafeMapItem cafe : matches) {
                if (cafe == selectedCafeItem) continue;
                PointF p = mapLibreMap.getProjection().toScreenLocation(
                        new LatLng(cafe.latitude, cafe.longitude));
                if (p.x < 0 || p.y < 0 || p.x > mapWidth || p.y > mapHeight) continue;
                if (selectedCafeItem != null) {
                    PointF selectedPoint = mapLibreMap.getProjection().toScreenLocation(
                            new LatLng(selectedCafeItem.latitude, selectedCafeItem.longitude));
                    if (Math.hypot(p.x-selectedPoint.x,p.y-selectedPoint.y) < dp(30)) continue;
                }
                if (spacing > 0) {
                    String cell = ((int) Math.floor(p.x / spacing)) + ":" +
                            ((int) Math.floor(p.y / spacing));
                    if (!usedCells.add(cell)) continue;
                }
                visible.add(cafe);
            }
        } else {
            visible.addAll(matches);
        }
        final List<CafeMapItem> markersToDraw = visible;
        // Spread native marker operations across frames.
        markerHandler.post(new Runnable() {
            int index;
            boolean removedOldMarkers;
            @Override public void run() {
                if (generation != markerGeneration || isFinishing() || isDestroyed()) return;
                long deadline = android.os.SystemClock.uptimeMillis() + 6;
                int operations = 0;
                while (!removedOldMarkers && !cafeMarkers.isEmpty() && operations++ < 30) {
                    Marker marker = cafeMarkers.remove(cafeMarkers.size() - 1);
                    markerCafeMap.remove(marker.getId());
                    mapLibreMap.removeMarker(marker);
                    if (android.os.SystemClock.uptimeMillis() >= deadline) break;
                }
                if (cafeMarkers.isEmpty()) removedOldMarkers = true;
                if (removedOldMarkers) {
                    while (index < markersToDraw.size() && operations++ < 30) {
                        CafeMapItem cafe = markersToDraw.get(index++);
                        Marker marker = mapLibreMap.addMarker(new MarkerOptions()
                                .position(new LatLng(cafe.latitude, cafe.longitude)).title(cafe.name)
                                .icon(tagIcons.icon(cafe.rawTags, markerTags)));
                        cafeMarkers.add(marker);
                        markerCafeMap.put(marker.getId(), cafe);
                        if (android.os.SystemClock.uptimeMillis() >= deadline) break;
                    }
                }
                if (!removedOldMarkers || index < markersToDraw.size()) markerHandler.postDelayed(this, 16);
            }
        });
    }
    private void moveCameraToDistrict(String district) {
        if (mapLibreMap == null) return;
        double latitude = 36.3504, longitude = 127.3845, zoom = 10.8;

        switch (district) {
            case "유성구": latitude = 36.3622; longitude = 127.3568; zoom = 12.0; break;
            case "서구": latitude = 36.3555; longitude = 127.3837; zoom = 12.0; break;
            case "중구": latitude = 36.3258; longitude = 127.4214; zoom = 12.0; break;
            case "동구": latitude = 36.3503; longitude = 127.4548; zoom = 12.0; break;
            case "대덕구": latitude = 36.3467; longitude = 127.4156; zoom = 12.0; break;
        }

        mapLibreMap.animateCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(latitude, longitude), zoom));
    }

    private void setupLocationCallback() {
        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(@NonNull LocationResult locationResult) {
                Location location = locationResult.getLastLocation();
                if (location == null) return;

                boolean firstLocation = lastKnownLocation == null;
                lastKnownLocation = location;
                updateCurrentLocationMarker(location);

                if (firstLocation && dataLoaded) showFilteredCafeMarkers();
                if (!movedToCurrentLocation && !userMovedMap) {
                    movedToCurrentLocation = true;
                    moveToCurrentLocation();
                }
            }
        };
    }

    private void checkLocationPermission() {
        boolean fineGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        boolean coarseGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;

        if (fineGranted || coarseGranted) {
            startLocationUpdates();
        } else {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION},
                    LOCATION_PERMISSION_REQUEST_CODE);
        }
    }

    private void startLocationUpdates() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
                ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        LocationRequest locationRequest = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5000)
                .setMinUpdateIntervalMillis(2000)
                .build();

        fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, Looper.getMainLooper());
    }

    private void stopLocationUpdates() {
        if (fusedLocationClient != null && locationCallback != null) {
            fusedLocationClient.removeLocationUpdates(locationCallback);
        }
    }

    private void updateCurrentLocationMarker(Location location) {
        if (mapLibreMap == null) return;
        LatLng currentPosition = new LatLng(location.getLatitude(), location.getLongitude());

        if (currentLocationMarker == null) {
            currentLocationMarker = mapLibreMap.addMarker(
                    new MarkerOptions().position(currentPosition).title("현재 위치")
            );
        } else {
            currentLocationMarker.setPosition(currentPosition);
        }
    }

    private void moveToCurrentLocation() {
        if (mapLibreMap == null) return;
        if (lastKnownLocation == null) {
            Toast.makeText(this, "현재 위치를 확인하고 있습니다.", Toast.LENGTH_SHORT).show();
            checkLocationPermission();
            return;
        }

        searchAfterMove = true;
        mapLibreMap.animateCamera(CameraUpdateFactory.newLatLngZoom(
                new LatLng(lastKnownLocation.getLatitude(), lastKnownLocation.getLongitude()), 15.0));
    }

    private void openCafeDetail(CafeMapItem cafe) {
        Intent intent = new Intent(MapActivity.this, CafeDetailActivity.class);
        intent.putExtra("cafe_id", cafe.id);
        intent.putExtra("cafe_name", cafe.name);
        intent.putExtra("cafe_address", cafe.address);
        intent.putExtra("cafe_tags", cafe.tags);
        intent.putExtra("cafe_reason", buildMapRecommendationReason(cafe));
        startActivity(intent);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            boolean granted = false;
            for (int result : grantResults) {
                if (result == PackageManager.PERMISSION_GRANTED) {
                    granted = true;
                    break;
                }
            }
            if (granted) startLocationUpdates();
            else Toast.makeText(this, "위치 권한이 없어 현재 위치를 표시할 수 없습니다.", Toast.LENGTH_SHORT).show();
        }
    }

    @Override protected void onStart() { super.onStart(); mapView.onStart(); }
    @Override protected void onResume() { super.onResume(); mapView.onResume(); if (styleReady) checkLocationPermission(); if (dataLoaded) loadRatings(); }
    @Override protected void onPause() { super.onPause(); stopLocationUpdates(); mapView.onPause(); }
    @Override protected void onStop() { super.onStop(); mapView.onStop(); }
    @Override protected void onSaveInstanceState(@NonNull Bundle outState) { super.onSaveInstanceState(outState); mapView.onSaveInstanceState(outState);
        outState.putDoubleArray("mapSearchBounds",searchBounds); outState.putString("mapDistrict",selectedDistrict);
        outState.putBoolean("mapMatchAll",matchAllTags);
        outState.putString("mapSelection",selectedCafeItem == null ? null : selectedCafeItem.id);
        java.util.ArrayList<String> tags = new java.util.ArrayList<>(); for(Tag tag:selectedTagFilters) tags.add(tag.name());
        outState.putStringArrayList("mapTags",tags); }
    @Override public void onLowMemory() { super.onLowMemory(); mapView.onLowMemory(); }
    @Override protected void onDestroy() { markerGeneration++; markerHandler.removeCallbacksAndMessages(null); super.onDestroy(); stopLocationUpdates(); mapView.onDestroy(); }

}
