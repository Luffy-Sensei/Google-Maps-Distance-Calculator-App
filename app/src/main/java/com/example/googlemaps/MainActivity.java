package com.example.googlemaps;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.Polyline;
import com.google.android.gms.maps.model.PolylineOptions;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.snackbar.Snackbar;

import java.util.Locale;

public class MainActivity extends AppCompatActivity
        implements OnMapReadyCallback, GoogleMap.OnMapClickListener, GoogleMap.OnMarkerDragListener {

    private static final int LOCATION_PERMISSION_REQUEST_CODE = 1001;
    private static final double SAME_POINT_THRESHOLD = 0.00001;
    private static final int DISTANCE_OVERLAY_DURATION_MS = 3000;

    private GoogleMap mMap;
    private FusedLocationProviderClient fusedLocationClient;

    private TextView distanceTextView, pointStatusTextView, coordinatesTextView, liveDistanceTextView;
    private Button clearButton, showDistanceButton, undoButton;
    private FloatingActionButton fabMyLocation;
    private ProgressBar locationProgressBar;
    private View distanceOverlay;

    private Marker pointAMarker, pointBMarker, currentLocationMarker;
    private Polyline currentPolyline;

    private LatLng pointA, pointB;
    private float currentDistanceInMeters = 0f;
    private boolean waitingForPointA = true;
    private boolean locationPermissionDeniedPermanently = false;
    private Animation fadeOutAnimation;
    private Handler overlayHandler = new Handler(Looper.getMainLooper());
    private Runnable hideOverlayRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initViews();
        initAnimations();
        initHideOverlayRunnable();
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        SupportMapFragment mapFragment =
                (SupportMapFragment) getSupportFragmentManager().findFragmentById(R.id.map);

        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }

        setupListeners();

        // Restore state on rotation if needed
        if (savedInstanceState != null) {
            restoreState(savedInstanceState);
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);

        // Save points for rotation handling
        if (pointA != null) {
            outState.putDouble("pointA_lat", pointA.latitude);
            outState.putDouble("pointA_lng", pointA.longitude);
        }
        if (pointB != null) {
            outState.putDouble("pointB_lat", pointB.latitude);
            outState.putDouble("pointB_lng", pointB.longitude);
        }
        outState.putBoolean("waitingForPointA", waitingForPointA);
        outState.putFloat("currentDistance", currentDistanceInMeters);
    }

    private void restoreState(Bundle savedInstanceState) {
        if (savedInstanceState.containsKey("pointA_lat")) {
            double lat = savedInstanceState.getDouble("pointA_lat");
            double lng = savedInstanceState.getDouble("pointA_lng");
            pointA = new LatLng(lat, lng);
            waitingForPointA = savedInstanceState.getBoolean("waitingForPointA");
            currentDistanceInMeters = savedInstanceState.getFloat("currentDistance");
        }
        if (savedInstanceState.containsKey("pointB_lat")) {
            double lat = savedInstanceState.getDouble("pointB_lat");
            double lng = savedInstanceState.getDouble("pointB_lng");
            pointB = new LatLng(lat, lng);
        }
    }

    private void initViews() {
        distanceTextView = findViewById(R.id.distanceTextView);
        pointStatusTextView = findViewById(R.id.pointStatusTextView);
        coordinatesTextView = findViewById(R.id.coordinatesTextView);
        clearButton = findViewById(R.id.clearButton);
        showDistanceButton = findViewById(R.id.showDistanceButton);
        undoButton = findViewById(R.id.undoButton);
        fabMyLocation = findViewById(R.id.fabMyLocation);
        locationProgressBar = findViewById(R.id.locationProgressBar);
        distanceOverlay = findViewById(R.id.distanceOverlay);
        liveDistanceTextView = findViewById(R.id.liveDistanceTextView);

        showDistanceButton.setEnabled(false);
        undoButton.setEnabled(false);

        if (distanceOverlay != null) {
            distanceOverlay.setVisibility(View.GONE);
        }
    }

    private void initAnimations() {
        fadeOutAnimation = AnimationUtils.loadAnimation(this, android.R.anim.fade_out);
        fadeOutAnimation.setDuration(DISTANCE_OVERLAY_DURATION_MS);
    }

    private void initHideOverlayRunnable() {
        hideOverlayRunnable = () -> {
            if (distanceOverlay != null && distanceOverlay.getVisibility() == View.VISIBLE) {
                distanceOverlay.setVisibility(View.GONE);
            }
        };
    }

    private void setupListeners() {
        clearButton.setOnClickListener(v -> clearAllMarkers());
        showDistanceButton.setOnClickListener(v -> showDistanceDialog());
        undoButton.setOnClickListener(v -> undoLastPoint());

        fabMyLocation.setOnClickListener(v -> {
            if (checkLocationPermission()) {
                getCurrentLocation(true, true);
            } else {
                requestLocationPermission();
            }
        });
    }

    private void undoLastPoint() {
        if (pointB != null) {
            if (pointBMarker != null) {
                pointBMarker.remove();
                pointBMarker = null;
            }
            pointB = null;
            clearPolyline();
            hideDistanceOverlayWithAnimation();
            distanceTextView.setText(R.string.distance_default);
            showDistanceButton.setEnabled(false);

            waitingForPointA = false;
            pointStatusTextView.setText(R.string.select_point_b);
            coordinatesTextView.setText(String.format(Locale.getDefault(), "Point A: %.4f, %.4f",
                    pointA.latitude, pointA.longitude));

            Toast.makeText(this, R.string.last_point_undone, Toast.LENGTH_SHORT).show();
            undoButton.setEnabled(false);

        } else if (pointA != null && pointB == null) {
            if (pointAMarker != null) {
                pointAMarker.remove();
                pointAMarker = null;
            }
            pointA = null;
            waitingForPointA = true;
            pointStatusTextView.setText(R.string.select_point_a);
            coordinatesTextView.setText("");
            distanceTextView.setText(R.string.distance_default);
            showDistanceButton.setEnabled(false);
            undoButton.setEnabled(false);
            hideDistanceOverlayWithAnimation();

            Toast.makeText(this, R.string.point_a_removed, Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, R.string.nothing_to_undo, Toast.LENGTH_SHORT).show();
        }
    }

    private void hideDistanceOverlayWithAnimation() {
        if (distanceOverlay != null && distanceOverlay.getVisibility() == View.VISIBLE) {
            distanceOverlay.startAnimation(fadeOutAnimation);
            distanceOverlay.setVisibility(View.GONE);
            overlayHandler.removeCallbacks(hideOverlayRunnable);
        }
    }

    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        mMap = googleMap;
        mMap.setOnMapClickListener(this);
        mMap.setOnMarkerDragListener(this);
        mMap.setOnMapLongClickListener(latLng -> {
            clearAllMarkers();
            Toast.makeText(this, R.string.map_cleared, Toast.LENGTH_SHORT).show();
        });

        mMap.getUiSettings().setZoomControlsEnabled(true);
        mMap.getUiSettings().setMyLocationButtonEnabled(false);
        mMap.getUiSettings().setZoomGesturesEnabled(true);
        mMap.getUiSettings().setScrollGesturesEnabled(true);

        enableMyLocation();

        // Restore markers after map is ready
        restoreMarkersAfterMapReady();
    }

    private void restoreMarkersAfterMapReady() {
        if (pointA != null) {
            pointAMarker = mMap.addMarker(new MarkerOptions()
                    .position(pointA)
                    .title(getString(R.string.point_a_title))
                    .snippet(String.format(Locale.getDefault(), "Lat: %.4f, Lng: %.4f",
                            pointA.latitude, pointA.longitude))
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN))
                    .draggable(true));

            pointStatusTextView.setText(R.string.select_point_b);
            coordinatesTextView.setText(String.format(Locale.getDefault(), "Point A: %.4f, %.4f",
                    pointA.latitude, pointA.longitude));
            undoButton.setEnabled(true);
        }

        if (pointB != null) {
            pointBMarker = mMap.addMarker(new MarkerOptions()
                    .position(pointB)
                    .title(getString(R.string.point_b_title))
                    .snippet(String.format(Locale.getDefault(), "Lat: %.4f, Lng: %.4f",
                            pointB.latitude, pointB.longitude))
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED))
                    .draggable(true));

            drawPolyline();
            calculateAndShowDistance();
            showDistanceButton.setEnabled(true);
            waitingForPointA = true;
            pointStatusTextView.setText(R.string.select_point_a);
            coordinatesTextView.setText(String.format(Locale.getDefault(), "A: %.4f, %.4f | B: %.4f, %.4f",
                    pointA.latitude, pointA.longitude,
                    pointB.latitude, pointB.longitude));
        }
    }

    private boolean checkLocationPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void requestLocationPermission() {
        ActivityCompat.requestPermissions(this,
                new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                LOCATION_PERMISSION_REQUEST_CODE);
    }

    private void enableMyLocation() {
        if (checkLocationPermission()) {
            if (mMap != null) {
                mMap.setMyLocationEnabled(true);
            }
            checkGPSAndFetchLocation();
        } else {
            requestLocationPermission();
        }
    }

    private void checkGPSAndFetchLocation() {
        LocationManager locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);

        if (locationManager != null && !locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            showGPSDisabledDialog();
        } else {
            getCurrentLocation(false, false);
        }
    }

    private void showGPSDisabledDialog() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.gps_disabled)
                .setMessage(R.string.enable_gps)
                .setPositiveButton(R.string.settings, (d, w) -> {
                    startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void getCurrentLocation(boolean showProgress, boolean animateCamera) {
        if (!checkLocationPermission()) {
            return;
        }

        if (showProgress && locationProgressBar != null) {
            locationProgressBar.setVisibility(View.VISIBLE);
        }

        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener(this, location -> {
                    if (location != null) {
                        showCurrentLocationMarker(location, animateCamera);
                    } else {
                        fusedLocationClient.getLastLocation()
                                .addOnSuccessListener(this, lastLocation -> {
                                    if (lastLocation != null) {
                                        showCurrentLocationMarker(lastLocation, animateCamera);
                                        Toast.makeText(this, R.string.using_last_location, Toast.LENGTH_SHORT).show();
                                    } else {
                                        Toast.makeText(this, R.string.could_not_get_location, Toast.LENGTH_LONG).show();
                                    }
                                });
                    }
                    if (showProgress && locationProgressBar != null) {
                        locationProgressBar.setVisibility(View.GONE);
                    }
                })
                .addOnFailureListener(e -> {
                    if (showProgress && locationProgressBar != null) {
                        locationProgressBar.setVisibility(View.GONE);
                    }
                    Toast.makeText(this, R.string.error_getting_location, Toast.LENGTH_SHORT).show();
                });
    }

    private void showCurrentLocationMarker(Location location, boolean animateCamera) {
        LatLng latLng = new LatLng(location.getLatitude(), location.getLongitude());

        if (currentLocationMarker != null) {
            currentLocationMarker.remove();
            currentLocationMarker = null;
        }

        currentLocationMarker = mMap.addMarker(new MarkerOptions()
                .position(latLng)
                .title(getString(R.string.my_location))
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE))
                .draggable(false));

        if (animateCamera) {
            mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, 15f));
        }

        Snackbar.make(findViewById(android.R.id.content),
                R.string.location_found, Snackbar.LENGTH_SHORT).show();
    }

    private void vibrate() {
        Vibrator vibrator = (Vibrator) getSystemService(VIBRATOR_SERVICE);
        if (vibrator != null && vibrator.hasVibrator()) {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE));
            } else {
                vibrator.vibrate(50);
            }
        }
    }

    private boolean isSamePoint(LatLng point1, LatLng point2) {
        if (point1 == null || point2 == null) return false;
        return Math.abs(point1.latitude - point2.latitude) < SAME_POINT_THRESHOLD &&
                Math.abs(point1.longitude - point2.longitude) < SAME_POINT_THRESHOLD;
    }

    @Override
    public void onMapClick(@NonNull LatLng latLng) {
        vibrate();

        if (waitingForPointA) {
            clearPolyline();
            if (pointBMarker != null) {
                pointBMarker.remove();
                pointBMarker = null;
            }
            pointB = null;

            if (pointAMarker != null) pointAMarker.remove();

            pointA = latLng;
            pointAMarker = mMap.addMarker(new MarkerOptions()
                    .position(pointA)
                    .title(getString(R.string.point_a_title))
                    .snippet(String.format(Locale.getDefault(), "Lat: %.4f, Lng: %.4f",
                            pointA.latitude, pointA.longitude))
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN))
                    .draggable(true));

            waitingForPointA = false;
            pointStatusTextView.setText(R.string.select_point_b);
            coordinatesTextView.setText(String.format(Locale.getDefault(), "Point A: %.4f, %.4f",
                    pointA.latitude, pointA.longitude));

            undoButton.setEnabled(true);
            hideDistanceOverlayWithAnimation();
            distanceTextView.setText(R.string.distance_default);
            showDistanceButton.setEnabled(false);

            Toast.makeText(this, R.string.point_a_selected, Toast.LENGTH_SHORT).show();

        } else {
            if (isSamePoint(latLng, pointA)) {
                Toast.makeText(this, R.string.same_point_error, Toast.LENGTH_SHORT).show();
                return;
            }

            if (pointBMarker != null) pointBMarker.remove();

            pointB = latLng;
            pointBMarker = mMap.addMarker(new MarkerOptions()
                    .position(pointB)
                    .title(getString(R.string.point_b_title))
                    .snippet(String.format(Locale.getDefault(), "Lat: %.4f, Lng: %.4f",
                            pointB.latitude, pointB.longitude))
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED))
                    .draggable(true));

            calculateAndShowDistance();
            drawPolyline();
            zoomToFitPoints();

            waitingForPointA = true;
            pointStatusTextView.setText(R.string.select_point_a);
            coordinatesTextView.setText(String.format(Locale.getDefault(), "A: %.4f, %.4f | B: %.4f, %.4f",
                    pointA.latitude, pointA.longitude,
                    pointB.latitude, pointB.longitude));

            showDistanceButton.setEnabled(true);
            undoButton.setEnabled(true);

            Toast.makeText(this, R.string.point_b_selected, Toast.LENGTH_SHORT).show();
        }
    }

    private void calculateAndShowDistance() {
        if (pointA == null || pointB == null) return;

        float[] results = new float[1];
        Location.distanceBetween(pointA.latitude, pointA.longitude,
                pointB.latitude, pointB.longitude, results);

        currentDistanceInMeters = results[0];
        String formattedDistance = formatDistance(currentDistanceInMeters);

        distanceTextView.setText(formattedDistance);

        if (liveDistanceTextView != null) {
            liveDistanceTextView.setText(formattedDistance);
        }

        if (distanceOverlay != null) {
            distanceOverlay.setVisibility(View.VISIBLE);
            overlayHandler.removeCallbacks(hideOverlayRunnable);
            overlayHandler.postDelayed(hideOverlayRunnable, DISTANCE_OVERLAY_DURATION_MS);
        }
    }

    private String formatDistance(float meters) {
        if (meters >= 1000) {
            return String.format(Locale.getDefault(), "%.2f km", meters / 1000f);
        } else {
            return String.format(Locale.getDefault(), "%.0f m", meters);
        }
    }

    private void drawPolyline() {
        clearPolyline();

        if (pointA != null && pointB != null) {
            currentPolyline = mMap.addPolyline(new PolylineOptions()
                    .add(pointA, pointB)
                    .width(12f)
                    .color(Color.parseColor("#1976D2"))
                    .geodesic(true));
        }
    }

    private void clearPolyline() {
        if (currentPolyline != null) {
            currentPolyline.remove();
            currentPolyline = null;
        }
    }

    private void zoomToFitPoints() {
        if (pointA == null || pointB == null) return;

        LatLngBounds bounds = new LatLngBounds.Builder()
                .include(pointA)
                .include(pointB)
                .build();

        mMap.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 100));
    }

    private void showDistanceDialog() {
        if (pointA == null || pointB == null) {
            Toast.makeText(this, R.string.select_both_points_first, Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            View dialogView = getLayoutInflater().inflate(R.layout.dialog_distance, null);
            TextView dialogDistanceText = dialogView.findViewById(R.id.dialogDistanceText);
            TextView dialogPointACoords = dialogView.findViewById(R.id.dialogPointACoords);
            TextView dialogPointBCoords = dialogView.findViewById(R.id.dialogPointBCoords);

            if (dialogDistanceText != null) {
                dialogDistanceText.setText(formatDistance(currentDistanceInMeters));
            }
            if (dialogPointACoords != null) {
                dialogPointACoords.setText(String.format(Locale.getDefault(), "Point A: %.4f, %.4f",
                        pointA.latitude, pointA.longitude));
            }
            if (dialogPointBCoords != null) {
                dialogPointBCoords.setText(String.format(Locale.getDefault(), "Point B: %.4f, %.4f",
                        pointB.latitude, pointB.longitude));
            }

            new AlertDialog.Builder(this)
                    .setTitle(R.string.distance_info_title)
                    .setView(dialogView)
                    .setPositiveButton(R.string.ok, null)
                    .setNeutralButton(R.string.share, (d, w) -> {
                        Intent shareIntent = new Intent(Intent.ACTION_SEND);
                        shareIntent.setType("text/plain");
                        shareIntent.putExtra(Intent.EXTRA_TEXT,
                                getString(R.string.distance_share_text) + formatDistance(currentDistanceInMeters));
                        startActivity(Intent.createChooser(shareIntent, getString(R.string.share_distance_title)));
                    })
                    .show();
        } catch (Exception e) {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.distance_info_title)
                    .setMessage(String.format(Locale.getDefault(),
                            "Distance: %s\n\nPoint A: %.4f, %.4f\nPoint B: %.4f, %.4f",
                            formatDistance(currentDistanceInMeters),
                            pointA.latitude, pointA.longitude,
                            pointB.latitude, pointB.longitude))
                    .setPositiveButton(R.string.ok, null)
                    .setNeutralButton(R.string.share, (d, w) -> {
                        Intent shareIntent = new Intent(Intent.ACTION_SEND);
                        shareIntent.setType("text/plain");
                        shareIntent.putExtra(Intent.EXTRA_TEXT,
                                getString(R.string.distance_share_text) + formatDistance(currentDistanceInMeters));
                        startActivity(Intent.createChooser(shareIntent, getString(R.string.share_distance_title)));
                    })
                    .show();
        }
    }

    private void clearAllMarkers() {
        mMap.clear();

        pointA = null;
        pointB = null;
        pointAMarker = null;
        pointBMarker = null;
        currentLocationMarker = null;
        waitingForPointA = true;
        currentDistanceInMeters = 0f;

        clearPolyline();
        hideDistanceOverlayWithAnimation();

        distanceTextView.setText(R.string.distance_default);
        pointStatusTextView.setText(R.string.select_point_a);
        coordinatesTextView.setText("");
        showDistanceButton.setEnabled(false);
        undoButton.setEnabled(false);

        if (checkLocationPermission()) {
            if (mMap != null) {
                mMap.setMyLocationEnabled(true);
            }
            getCurrentLocation(false, false);
        }

        Toast.makeText(this, R.string.map_cleared, Toast.LENGTH_SHORT).show();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.map_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();

        if (id == R.id.action_clear_all) {
            clearAllMarkers();
            return true;
        } else if (id == R.id.action_zoom_to_points) {
            if (pointA != null && pointB != null) {
                zoomToFitPoints();
            } else if (pointA != null) {
                mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(pointA, 15f));
            } else {
                Toast.makeText(this, R.string.no_points_selected, Toast.LENGTH_SHORT).show();
            }
            return true;
        }

        return super.onOptionsItemSelected(item);
    }

    @Override
    public void onMarkerDragStart(@NonNull Marker marker) {
        vibrate();
    }

    @Override
    public void onMarkerDrag(@NonNull Marker marker) {
        LatLng newPosition = marker.getPosition();
        if (marker.equals(pointAMarker)) {
            pointA = newPosition;
        } else if (marker.equals(pointBMarker)) {
            pointB = newPosition;
        }

        if (pointA != null && pointB != null) {
            drawPolyline();
            calculateAndShowDistance();
        }
    }

    @Override
    public void onMarkerDragEnd(@NonNull Marker marker) {
        LatLng newPosition = marker.getPosition();

        if (marker.equals(pointAMarker)) {
            pointA = newPosition;
            marker.setTitle(getString(R.string.point_a_title));
        } else if (marker.equals(pointBMarker)) {
            pointB = newPosition;
            marker.setTitle(getString(R.string.point_b_title));
        }

        updateUIAfterDrag();
    }

    private void updateUIAfterDrag() {
        if (pointA != null && pointB != null) {
            drawPolyline();
            calculateAndShowDistance();
            coordinatesTextView.setText(String.format(Locale.getDefault(),
                    "A: %.4f, %.4f | B: %.4f, %.4f",
                    pointA.latitude, pointA.longitude,
                    pointB.latitude, pointB.longitude));
            showDistanceButton.setEnabled(true);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {

        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                enableMyLocation();
            } else {
                if (!ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.ACCESS_FINE_LOCATION)) {
                    locationPermissionDeniedPermanently = true;
                    new AlertDialog.Builder(this)
                            .setTitle(R.string.permission_required)
                            .setMessage(R.string.permission_message)
                            .setPositiveButton(R.string.settings, (dialog, which) -> {
                                Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                                intent.setData(Uri.parse("package:" + getPackageName()));
                                startActivity(intent);
                            })
                            .setNegativeButton(R.string.cancel, null)
                            .show();
                } else {
                    Toast.makeText(this, R.string.location_permission_denied, Toast.LENGTH_LONG).show();
                }
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (overlayHandler != null && hideOverlayRunnable != null) {
            overlayHandler.removeCallbacks(hideOverlayRunnable);
        }
    }
}