package com.servicelink.app.activities;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.Manifest;
import android.annotation.SuppressLint;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.servicelink.app.R;
import com.servicelink.app.models.Category;
import com.servicelink.app.models.LocationApiDtos;
import com.servicelink.app.models.Provider;
import com.servicelink.app.repositories.ProviderRepository;
import com.servicelink.app.repositories.ServiceRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.LocationUtils;
import com.servicelink.app.utils.NavigationHelper;

import org.osmdroid.config.Configuration;
import org.osmdroid.events.MapEventsReceiver;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.MapEventsOverlay;
import org.osmdroid.views.overlay.Marker;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;

/**
 * Dual-mode Map screen powered by OpenStreetMap (osmdroid) + FusedLocationProviderClient:
 * 1. Customer nearby verified provider discovery with radius & category filters, Map/List toggle, and directions.
 * 2. Provider public service-area coordinate picker with tap/drag pin and explicit save.
 */
public class ProviderMapActivity extends AppCompatActivity {

    private static final GeoPoint DEFAULT_DEBRE_BERHAN = new GeoPoint(9.6795, 39.5326);
    private static final String STATE_LAT = "state_lat";
    private static final String STATE_LNG = "state_lng";
    private static final String STATE_RADIUS = "state_radius";
    private static final String STATE_CATEGORY = "state_category";
    private static final String STATE_LIST_MODE = "state_list_mode";
    private static final String STATE_PICKED_LAT = "state_picked_lat";
    private static final String STATE_PICKED_LNG = "state_picked_lng";

    private boolean isPickerMode = false;
    private MapView mapView;
    private FusedLocationProviderClient fusedLocationClient;
    private ServiceRepository serviceRepository;
    private ProviderRepository providerRepository;

    private LinearProgressIndicator progressIndicator;
    private MaterialCardView cardBanner;
    private TextView tvBanner;
    private MaterialButton btnBannerAction;
    private TextView tvEmpty;

    private LinearLayout layoutCustomerControls;
    private TextInputEditText etSearch;
    private MaterialCardView cardPreview;
    private TextView tvPreviewName;
    private TextView tvPreviewMeta;
    private MaterialButton btnDirections;
    private MaterialButton btnViewDetails;

    private MaterialCardView cardPicker;
    private TextView tvPickerCoords;
    private TextInputEditText etPickerLocationName;
    private MaterialButton btnSaveLocation;

    private double currentLat = DEFAULT_DEBRE_BERHAN.getLatitude();
    private double currentLng = DEFAULT_DEBRE_BERHAN.getLongitude();
    private double selectedRadiusKm = 10.0;
    private String selectedCategoryId = "";
    private boolean isListViewMode = false;
    private Double pickedLat = null;
    private Double pickedLng = null;

    private MaterialButton btnViewToggle;
    private RecyclerView rvProvidersList;
    private ChipGroup chipGroupCategory;
    private final NearbyListAdapter listAdapter = new NearbyListAdapter();
    private CancellationTokenSource locationCancelSource;

    private Provider selectedProvider;
    private Marker pickerMarker;

    private Call<LocationApiDtos.NearbyProvidersResponse> nearbyCall;
    private Call<LocationApiDtos.UpdateLocationResponse> saveCall;

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                Boolean fine = result.get(Manifest.permission.ACCESS_FINE_LOCATION);
                Boolean coarse = result.get(Manifest.permission.ACCESS_COARSE_LOCATION);
                if (Boolean.TRUE.equals(fine) || Boolean.TRUE.equals(coarse)) {
                    cardBanner.setVisibility(View.GONE);
                    fetchCurrentLocationAndRefresh();
                } else {
                    boolean canAskAgain = shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)
                            || shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_COARSE_LOCATION);
                    showPermissionDeniedBanner(!canAskAgain);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String mode = getIntent().getStringExtra(Constants.EXTRA_MAP_MODE);
        isPickerMode = Constants.MAP_MODE_PROVIDER_PICKER.equals(mode);

        if (isPickerMode) {
            if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_PROVIDER) == null) {
                return;
            }
        } else {
            if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_CUSTOMER, Constants.ROLE_PROVIDER) == null) {
                return;
            }
        }

        Configuration.getInstance().load(
                getApplicationContext(),
                PreferenceManager.getDefaultSharedPreferences(getApplicationContext())
        );
        Configuration.getInstance().setUserAgentValue(getPackageName());

        setContentView(R.layout.activity_provider_map);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        serviceRepository = new ServiceRepository(this);
        providerRepository = new ProviderRepository(this);

        ImageButton btnBack = findViewById(R.id.btnMapBack);
        TextView tvTitle = findViewById(R.id.tvMapTitle);
        btnViewToggle = findViewById(R.id.btnMapViewToggle);
        MaterialButton btnUseLocation = findViewById(R.id.btnMapUseLocation);
        progressIndicator = findViewById(R.id.progressMap);
        cardBanner = findViewById(R.id.cardMapBanner);
        tvBanner = findViewById(R.id.tvMapBanner);
        btnBannerAction = findViewById(R.id.btnMapBannerAction);
        tvEmpty = findViewById(R.id.tvMapEmpty);

        layoutCustomerControls = findViewById(R.id.layoutMapCustomerControls);
        etSearch = findViewById(R.id.etMapSearch);
        chipGroupCategory = findViewById(R.id.chipGroupMapCategory);
        ChipGroup chipGroupRadius = findViewById(R.id.chipGroupRadius);
        rvProvidersList = findViewById(R.id.rvMapProvidersList);
        cardPreview = findViewById(R.id.cardMapPreview);
        tvPreviewName = findViewById(R.id.tvMapPreviewName);
        tvPreviewMeta = findViewById(R.id.tvMapPreviewMeta);
        btnDirections = findViewById(R.id.btnMapDirections);
        btnViewDetails = findViewById(R.id.btnMapViewDetails);

        cardPicker = findViewById(R.id.cardMapPicker);
        tvPickerCoords = findViewById(R.id.tvMapPickerCoords);
        etPickerLocationName = findViewById(R.id.etMapPickerLocationName);
        btnSaveLocation = findViewById(R.id.btnMapSaveLocation);

        mapView = findViewById(R.id.osmMapView);
        if (mapView != null) {
            mapView.setTileSource(TileSourceFactory.MAPNIK);
            mapView.setMultiTouchControls(true);
            mapView.getController().setZoom(13.0);
            mapView.getController().setCenter(new GeoPoint(currentLat, currentLng));
        }

        btnBack.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        btnUseLocation.setOnClickListener(v -> requestLocationFlow());

        com.google.android.material.bottomnavigation.BottomNavigationView bottomNavMap =
                findViewById(R.id.bottomNavMap);
        if (isPickerMode) {
            if (bottomNavMap != null) {
                bottomNavMap.setVisibility(View.GONE);
            }
            tvTitle.setText(R.string.map_picker_title);
            layoutCustomerControls.setVisibility(View.GONE);
            cardPreview.setVisibility(View.GONE);
            cardPicker.setVisibility(View.VISIBLE);

            String initialArea = getIntent().getStringExtra("extra_location_name");
            if (initialArea != null && !initialArea.trim().isEmpty()) {
                etPickerLocationName.setText(initialArea.trim());
            }
            if (getIntent().hasExtra("extra_latitude") && getIntent().hasExtra("extra_longitude")) {
                double lat = getIntent().getDoubleExtra("extra_latitude", Double.NaN);
                double lng = getIntent().getDoubleExtra("extra_longitude", Double.NaN);
                if (LocationUtils.isValidCoordinate(lat, lng)) {
                    pickedLat = lat;
                    pickedLng = lng;
                    currentLat = lat;
                    currentLng = lng;
                    updatePickerCoordsUi(lat, lng);
                }
            }
            btnSaveLocation.setOnClickListener(v -> saveProviderLocation());
        } else {
            if (bottomNavMap != null) {
                String role = new com.servicelink.app.utils.SessionManager(this).getRole();
                if (Constants.ROLE_CUSTOMER.equals(role) || role.isEmpty()) {
                    bottomNavMap.setVisibility(View.VISIBLE);
                    NavigationHelper.setupBottomNavigation(this, bottomNavMap, Constants.ROLE_CUSTOMER, R.id.nav_customer_map);
                } else {
                    bottomNavMap.setVisibility(View.GONE);
                }
            }
            tvTitle.setText(R.string.map_nearby_title);
            layoutCustomerControls.setVisibility(View.VISIBLE);
            cardPicker.setVisibility(View.GONE);
            if (btnViewToggle != null) {
                btnViewToggle.setVisibility(View.VISIBLE);
                btnViewToggle.setOnClickListener(v -> toggleMapListMode());
            }
            if (rvProvidersList != null) {
                rvProvidersList.setLayoutManager(new LinearLayoutManager(this));
                rvProvidersList.setAdapter(listAdapter);
            }
            loadMapCategories();

            chipGroupRadius.setOnCheckedStateChangeListener((group, checkedIds) -> {
                if (checkedIds.isEmpty()) return;
                int id = checkedIds.get(0);
                if (id == R.id.chipRadius1) selectedRadiusKm = 1.0;
                else if (id == R.id.chipRadius5) selectedRadiusKm = 5.0;
                else if (id == R.id.chipRadius10) selectedRadiusKm = 10.0;
                else if (id == R.id.chipRadius20) selectedRadiusKm = 20.0;
                else if (id == R.id.chipRadius25) selectedRadiusKm = 25.0;
                else if (id == R.id.chipRadius50) selectedRadiusKm = 50.0;
                loadNearbyProviders();
            });

            etSearch.setOnEditorActionListener((v, actionId, event) -> {
                if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                    loadNearbyProviders();
                    return true;
                }
                return false;
            });

            btnDirections.setOnClickListener(v -> openDirectionsToSelected());
            btnViewDetails.setOnClickListener(v -> openSelectedProviderDetails());
        }

        if (savedInstanceState != null) {
            currentLat = savedInstanceState.getDouble(STATE_LAT, currentLat);
            currentLng = savedInstanceState.getDouble(STATE_LNG, currentLng);
            selectedRadiusKm = savedInstanceState.getDouble(STATE_RADIUS, selectedRadiusKm);
            selectedCategoryId = savedInstanceState.getString(STATE_CATEGORY, "");
            boolean restoreList = savedInstanceState.getBoolean(STATE_LIST_MODE, false);
            if (restoreList && !isPickerMode && !isListViewMode) {
                toggleMapListMode();
            }
            if (savedInstanceState.containsKey(STATE_PICKED_LAT) && savedInstanceState.containsKey(STATE_PICKED_LNG)) {
                pickedLat = savedInstanceState.getDouble(STATE_PICKED_LAT);
                pickedLng = savedInstanceState.getDouble(STATE_PICKED_LNG);
                if (isPickerMode && LocationUtils.isValidCoordinate(pickedLat, pickedLng)) {
                    updatePickerCoordsUi(pickedLat, pickedLng);
                }
            }
        }

        setupMapInteractions();
    }

    private void setupMapInteractions() {
        if (mapView == null) return;
        mapView.getController().setCenter(new GeoPoint(currentLat, currentLng));

        if (isPickerMode) {
            MapEventsOverlay eventsOverlay = new MapEventsOverlay(new MapEventsReceiver() {
                @Override
                public boolean singleTapConfirmedHelper(GeoPoint p) {
                    pickedLat = p.getLatitude();
                    pickedLng = p.getLongitude();
                    placePickerMarker(p);
                    updatePickerCoordsUi(pickedLat, pickedLng);
                    return true;
                }

                @Override
                public boolean longPressHelper(GeoPoint p) {
                    return false;
                }
            });
            mapView.getOverlays().add(eventsOverlay);
            if (pickedLat != null && pickedLng != null) {
                placePickerMarker(new GeoPoint(pickedLat, pickedLng));
            }
        } else {
            loadNearbyProviders();
            requestLocationFlow();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mapView != null) {
            mapView.onResume();
        }
    }

    @Override
    protected void onPause() {
        if (mapView != null) {
            mapView.onPause();
        }
        super.onPause();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putDouble(STATE_LAT, currentLat);
        outState.putDouble(STATE_LNG, currentLng);
        outState.putDouble(STATE_RADIUS, selectedRadiusKm);
        outState.putString(STATE_CATEGORY, selectedCategoryId);
        outState.putBoolean(STATE_LIST_MODE, isListViewMode);
        if (pickedLat != null && pickedLng != null) {
            outState.putDouble(STATE_PICKED_LAT, pickedLat);
            outState.putDouble(STATE_PICKED_LNG, pickedLng);
        }
    }

    @Override
    protected void onDestroy() {
        if (nearbyCall != null) nearbyCall.cancel();
        if (saveCall != null) saveCall.cancel();
        if (locationCancelSource != null) locationCancelSource.cancel();
        if (mapView != null) mapView.onDetach();
        super.onDestroy();
    }

    private void requestLocationFlow() {
        if (LocationUtils.hasLocationPermission(this)) {
            fetchCurrentLocationAndRefresh();
            return;
        }
        if (shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.map_nearby_title)
                    .setMessage(R.string.map_permission_rationale)
                    .setPositiveButton(android.R.string.ok, (d, w) -> launchPermissionRequest())
                    .setNegativeButton(android.R.string.cancel, (d, w) -> showPermissionDeniedBanner(false))
                    .show();
        } else {
            launchPermissionRequest();
        }
    }

    private void launchPermissionRequest() {
        locationPermissionLauncher.launch(new String[]{
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
        });
    }

    @SuppressLint("MissingPermission")
    private void fetchCurrentLocationAndRefresh() {
        if (!LocationUtils.isLocationEnabled(this)) {
            showGpsDisabledBanner();
            if (!isPickerMode) {
                currentLat = DEFAULT_DEBRE_BERHAN.getLatitude();
                currentLng = DEFAULT_DEBRE_BERHAN.getLongitude();
                if (mapView != null) {
                    mapView.getController().setCenter(DEFAULT_DEBRE_BERHAN);
                }
                loadNearbyProviders();
            }
            return;
        }
        cardBanner.setVisibility(View.GONE);
        progressIndicator.setVisibility(View.VISIBLE);
        if (locationCancelSource != null) {
            locationCancelSource.cancel();
        }
        locationCancelSource = new CancellationTokenSource();
        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, locationCancelSource.getToken())
                .addOnSuccessListener(this, location -> {
                    progressIndicator.setVisibility(View.GONE);
                    if (location != null && LocationUtils.isValidCoordinate(location.getLatitude(), location.getLongitude())) {
                        currentLat = location.getLatitude();
                        currentLng = location.getLongitude();
                        GeoPoint pos = new GeoPoint(currentLat, currentLng);
                        if (mapView != null) {
                            mapView.getController().animateTo(pos);
                            mapView.getController().setZoom(13.5);
                        }
                        if (isPickerMode) {
                            pickedLat = currentLat;
                            pickedLng = currentLng;
                            placePickerMarker(pos);
                            updatePickerCoordsUi(currentLat, currentLng);
                        } else {
                            loadNearbyProviders();
                        }
                    } else if (!isPickerMode) {
                        loadNearbyProviders();
                    }
                })
                .addOnFailureListener(this, e -> {
                    progressIndicator.setVisibility(View.GONE);
                    if (!isPickerMode) {
                        loadNearbyProviders();
                    }
                });
    }

    private void loadNearbyProviders() {
        if (nearbyCall != null) {
            nearbyCall.cancel();
        }
        cardBanner.setVisibility(View.GONE);
        tvEmpty.setVisibility(View.GONE);
        progressIndicator.setVisibility(View.VISIBLE);

        String search = etSearch.getText() == null ? "" : etSearch.getText().toString().trim();
        nearbyCall = serviceRepository.getNearbyProviders(
                currentLat,
                currentLng,
                selectedRadiusKm,
                selectedCategoryId,
                search,
                new ServiceRepository.NearbyProvidersCallback() {
                    @Override
                    public void onSuccess(List<Provider> providers) {
                        nearbyCall = null;
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        progressIndicator.setVisibility(View.GONE);
                        renderNearbyMarkers(providers);
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        nearbyCall = null;
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        progressIndicator.setVisibility(View.GONE);
                        tvBanner.setText(message);
                        btnBannerAction.setText(R.string.action_retry);
                        btnBannerAction.setOnClickListener(v -> loadNearbyProviders());
                        cardBanner.setVisibility(View.VISIBLE);
                    }
                }
        );
    }

    private void renderNearbyMarkers(List<Provider> providers) {
        if (mapView == null) {
            return;
        }
        mapView.getOverlays().clear();
        cardPreview.setVisibility(View.GONE);
        selectedProvider = null;

        Marker centerMarker = new Marker(mapView);
        centerMarker.setPosition(new GeoPoint(currentLat, currentLng));
        centerMarker.setTitle("Your Search Center");
        centerMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        mapView.getOverlays().add(centerMarker);

        if (providers == null || providers.isEmpty()) {
            listAdapter.submitList(new ArrayList<>());
            tvEmpty.setVisibility(View.VISIBLE);
            mapView.invalidate();
            return;
        }

        listAdapter.submitList(providers);
        tvEmpty.setVisibility(View.GONE);
        List<double[]> placedCoords = new ArrayList<>();
        for (Provider provider : providers) {
            if (!provider.hasCoordinates()) {
                continue;
            }
            int nearbyCount = 0;
            for (double[] c : placedCoords) {
                if (Math.abs(c[0] - provider.getLatitude()) < 0.0012
                        && Math.abs(c[1] - provider.getLongitude()) < 0.0012) {
                    nearbyCount++;
                }
            }
            placedCoords.add(new double[]{provider.getLatitude(), provider.getLongitude()});

            Marker marker = new Marker(mapView);
            marker.setPosition(new GeoPoint(provider.getLatitude(), provider.getLongitude()));
            marker.setTitle(provider.getName());
            marker.setSnippet(provider.getSpecialty());
            marker.setIcon(createProviderMarkerDrawable(provider, nearbyCount));
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            marker.setOnMarkerClickListener((m, mv) -> {
                showProviderPreview(provider);
                m.showInfoWindow();
                return true;
            });
            mapView.getOverlays().add(marker);
        }
        mapView.invalidate();
    }

    private BitmapDrawable createProviderMarkerDrawable(Provider provider, int overlapIndex) {
        View markerView = getLayoutInflater().inflate(R.layout.view_provider_map_marker, null, false);
        TextView tvName = markerView.findViewById(R.id.tvMapMarkerName);
        ImageView ivVerified = markerView.findViewById(R.id.ivMapMarkerVerified);
        View stem = markerView.findViewById(R.id.viewMarkerStem);

        tvName.setText(provider.getName());
        ivVerified.setVisibility(provider.isVerified() ? View.VISIBLE : View.GONE);

        if (overlapIndex > 0 && stem != null) {
            int extraPx = Math.round(getResources().getDisplayMetrics().density * (4 + (overlapIndex % 3) * 14));
            android.view.ViewGroup.LayoutParams lp = stem.getLayoutParams();
            lp.height = extraPx;
            stem.setLayoutParams(lp);
        }

        int spec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        markerView.measure(spec, spec);
        int width = Math.max(1, markerView.getMeasuredWidth());
        int height = Math.max(1, markerView.getMeasuredHeight());
        markerView.layout(0, 0, width, height);

        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        markerView.draw(canvas);
        return new BitmapDrawable(getResources(), bitmap);
    }

    private void showProviderPreview(Provider provider) {
        selectedProvider = provider;
        tvPreviewName.setText(provider.getName());
        String distText = provider.getDistanceKm() != null
                ? getString(R.string.map_distance_km, provider.getDistanceKm())
                : provider.getLocation();
        tvPreviewMeta.setText(String.format(
                Locale.US,
                "%s • %.1f (%d) • %s",
                provider.getSpecialty().isEmpty() ? "Verified Provider" : provider.getSpecialty(),
                provider.getRating(),
                provider.getReviewCount(),
                distText
        ));
        cardPreview.setVisibility(View.VISIBLE);
    }

    private void openDirectionsToSelected() {
        if (selectedProvider == null || !selectedProvider.hasCoordinates()) {
            return;
        }
        Uri uri = LocationUtils.buildGoogleMapsDirectionsUri(
                selectedProvider.getLatitude(),
                selectedProvider.getLongitude()
        );
        Intent intent = new Intent(Intent.ACTION_VIEW, uri);
        try {
            if (intent.resolveActivity(getPackageManager()) != null) {
                startActivity(intent);
            } else {
                Toast.makeText(this, R.string.map_no_directions_app, Toast.LENGTH_SHORT).show();
            }
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.map_no_directions_app, Toast.LENGTH_SHORT).show();
        }
    }

    private void openSelectedProviderDetails() {
        if (selectedProvider == null) {
            return;
        }
        if (!selectedProvider.getPrimaryServiceId().isEmpty()) {
            Intent intent = new Intent(this, ServiceDetailsActivity.class);
            intent.putExtra(Constants.EXTRA_SERVICE_ID, selectedProvider.getPrimaryServiceId());
            startActivity(intent);
            return;
        }
        Intent intent = new Intent(this, ProviderProfileActivity.class);
        intent.putExtra(Constants.EXTRA_PROVIDER_ID, selectedProvider.getId());
        startActivity(intent);
    }

    private void placePickerMarker(GeoPoint point) {
        if (mapView == null) {
            return;
        }
        if (pickerMarker != null) {
            mapView.getOverlays().remove(pickerMarker);
        }
        pickerMarker = new Marker(mapView);
        pickerMarker.setPosition(point);
        pickerMarker.setTitle("Public Service Area");
        pickerMarker.setDraggable(true);
        pickerMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        pickerMarker.setOnMarkerDragListener(new Marker.OnMarkerDragListener() {
            @Override
            public void onMarkerDrag(Marker marker) {
            }

            @Override
            public void onMarkerDragEnd(Marker marker) {
                GeoPoint pos = marker.getPosition();
                pickedLat = pos.getLatitude();
                pickedLng = pos.getLongitude();
                updatePickerCoordsUi(pickedLat, pickedLng);
            }

            @Override
            public void onMarkerDragStart(Marker marker) {
            }
        });
        mapView.getOverlays().add(pickerMarker);
        mapView.invalidate();
    }

    private void toggleMapListMode() {
        isListViewMode = !isListViewMode;
        if (rvProvidersList != null) {
            rvProvidersList.setVisibility(isListViewMode ? View.VISIBLE : View.GONE);
        }
        if (btnViewToggle != null) {
            btnViewToggle.setText(isListViewMode ? R.string.map_view_map : R.string.map_view_list);
        }
        if (isListViewMode) {
            cardPreview.setVisibility(View.GONE);
        }
    }

    private void loadMapCategories() {
        if (chipGroupCategory == null) return;
        serviceRepository.getCategories(new ServiceRepository.CategoriesCallback() {
            @Override
            public void onSuccess(List<Category> categories) {
                if (isFinishing() || isDestroyed()) return;
                chipGroupCategory.removeAllViews();
                Chip allChip = new Chip(ProviderMapActivity.this);
                allChip.setText(R.string.all_categories);
                allChip.setCheckable(true);
                allChip.setChecked(true);
                allChip.setOnClickListener(v -> {
                    selectedCategoryId = "";
                    loadNearbyProviders();
                });
                chipGroupCategory.addView(allChip);

                if (categories != null) {
                    for (Category cat : categories) {
                        Chip chip = new Chip(ProviderMapActivity.this);
                        chip.setText(cat.getName());
                        chip.setCheckable(true);
                        chip.setOnClickListener(v -> {
                            selectedCategoryId = cat.getId();
                            loadNearbyProviders();
                        });
                        chipGroupCategory.addView(chip);
                    }
                }
            }

            @Override
            public void onError(String message, int statusCode) {
            }
        });
    }

    private class NearbyListAdapter extends RecyclerView.Adapter<NearbyListAdapter.ViewHolder> {
        private final List<Provider> items = new ArrayList<>();

        void submitList(List<Provider> list) {
            items.clear();
            if (list != null) items.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            MaterialCardView card = new MaterialCardView(parent.getContext());
            RecyclerView.LayoutParams lp = new RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            int margin = (int) (8 * parent.getResources().getDisplayMetrics().density);
            lp.setMargins(0, 0, 0, margin);
            card.setLayoutParams(lp);
            card.setCardBackgroundColor(getColor(R.color.surface_card));
            card.setRadius(12 * parent.getResources().getDisplayMetrics().density);
            card.setStrokeColor(getColor(R.color.border_subtle));
            card.setStrokeWidth((int) parent.getResources().getDisplayMetrics().density);

            LinearLayout container = new LinearLayout(parent.getContext());
            container.setOrientation(LinearLayout.VERTICAL);
            int pad = (int) (14 * parent.getResources().getDisplayMetrics().density);
            container.setPadding(pad, pad, pad, pad);

            TextView tvName = new TextView(parent.getContext());
            tvName.setId(View.generateViewId());
            tvName.setTextColor(getColor(R.color.text_primary));
            tvName.setTextSize(15f);
            tvName.setTypeface(null, android.graphics.Typeface.BOLD);

            TextView tvMeta = new TextView(parent.getContext());
            tvMeta.setId(View.generateViewId());
            tvMeta.setTextColor(getColor(R.color.text_secondary));
            tvMeta.setTextSize(13f);

            container.addView(tvName);
            container.addView(tvMeta);
            card.addView(container);
            return new ViewHolder(card, tvName, tvMeta);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            Provider p = items.get(position);
            holder.tvName.setText(p.getName());
            String dist = p.getDistanceKm() != null
                    ? getString(R.string.map_distance_km, p.getDistanceKm())
                    : p.getLocation();
            holder.tvMeta.setText(String.format(Locale.US, "%s • %.1f (%d) • %s",
                    p.getSpecialty().isEmpty() ? "Verified Provider" : p.getSpecialty(),
                    p.getRating(), p.getReviewCount(), dist));
            holder.itemView.setOnClickListener(v -> {
                selectedProvider = p;
                openSelectedProviderDetails();
            });
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            final TextView tvName;
            final TextView tvMeta;

            ViewHolder(@NonNull View itemView, TextView tvName, TextView tvMeta) {
                super(itemView);
                this.tvName = tvName;
                this.tvMeta = tvMeta;
            }
        }
    }

    private void updatePickerCoordsUi(double lat, double lng) {
        tvPickerCoords.setText(getString(R.string.map_coords_preview, lat, lng));
        btnSaveLocation.setEnabled(LocationUtils.isValidCoordinate(lat, lng));
    }

    private void saveProviderLocation() {
        if (pickedLat == null || pickedLng == null || !LocationUtils.isValidCoordinate(pickedLat, pickedLng)) {
            return;
        }
        if (saveCall != null) {
            saveCall.cancel();
        }
        progressIndicator.setVisibility(View.VISIBLE);
        btnSaveLocation.setEnabled(false);
        String areaName = etPickerLocationName.getText() == null
                ? ""
                : etPickerLocationName.getText().toString().trim();

        saveCall = providerRepository.updateLocation(
                pickedLat,
                pickedLng,
                areaName,
                new ProviderRepository.LocationUpdateCallback() {
                    @Override
                    public void onSuccess(LocationApiDtos.UpdateLocationResponse response) {
                        saveCall = null;
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        progressIndicator.setVisibility(View.GONE);
                        btnSaveLocation.setEnabled(true);
                        Toast.makeText(ProviderMapActivity.this, R.string.map_location_saved, Toast.LENGTH_SHORT).show();
                        Intent result = new Intent();
                        result.putExtra("extra_latitude", response.getLatitude() != null ? response.getLatitude() : pickedLat);
                        result.putExtra("extra_longitude", response.getLongitude() != null ? response.getLongitude() : pickedLng);
                        result.putExtra("extra_location_name", response.getLocation());
                        setResult(RESULT_OK, result);
                        finish();
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        saveCall = null;
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        progressIndicator.setVisibility(View.GONE);
                        btnSaveLocation.setEnabled(true);
                        tvBanner.setText(message);
                        btnBannerAction.setText(R.string.action_retry);
                        btnBannerAction.setOnClickListener(v -> saveProviderLocation());
                        cardBanner.setVisibility(View.VISIBLE);
                    }
                }
        );
    }

    private void showPermissionDeniedBanner(boolean permanentlyDenied) {
        tvBanner.setText(R.string.map_permission_denied);
        if (permanentlyDenied) {
            btnBannerAction.setText(R.string.map_open_settings);
            btnBannerAction.setOnClickListener(v -> {
                Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", getPackageName(), null));
                startActivity(intent);
            });
        } else {
            btnBannerAction.setText(R.string.action_retry);
            btnBannerAction.setOnClickListener(v -> launchPermissionRequest());
        }
        cardBanner.setVisibility(View.VISIBLE);
        if (!isPickerMode) {
            currentLat = DEFAULT_DEBRE_BERHAN.getLatitude();
            currentLng = DEFAULT_DEBRE_BERHAN.getLongitude();
            if (mapView != null) {
                mapView.getController().setCenter(DEFAULT_DEBRE_BERHAN);
            }
            loadNearbyProviders();
        }
    }

    private void showGpsDisabledBanner() {
        tvBanner.setText(R.string.map_gps_disabled);
        btnBannerAction.setText(R.string.map_open_settings);
        btnBannerAction.setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)));
        cardBanner.setVisibility(View.VISIBLE);
    }
}
