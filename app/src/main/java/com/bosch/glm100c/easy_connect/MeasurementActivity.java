package com.bosch.glm100c.easy_connect;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import com.bosch.glm100c.easy_connect.bluetooth.BLEService;
import com.bosch.glm100c.easy_connect.bluetooth.MTBluetoothDevice;
import com.bosch.mtprotocol.glm100C.connection.MtAsyncConnection;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class MeasurementActivity extends Activity {

    private static final String TAG = "MeasurementActivity";

    private BLEService btService;
    private GLMDeviceController deviceController;

    private Spinner spinnerCandidates, spinnerUnit;
    private Button btnMeasure, btnSave, btnClear, btnBack, btnAddCandidate;
    private TextView tvCurrentMeasurement, tvAttemptCounter, tvStatusMessage, tvDeviceStatus;
    private ListView lvRecentMeasurements;
    private ProgressBar progressMeasuring;
    private Handler measurementTimeoutHandler;
    private Runnable measurementTimeoutRunnable;

    private List<String> candidateList = new ArrayList<>();
    private ArrayAdapter<String> candidateAdapter;
    private List<MeasurementRecord> recentMeasurements = new ArrayList<>();
    private MeasurementRecordAdapter measurementAdapter;

    private float currentMeasurement = 0f;
    private int currentAttempt = 0;
    private String selectedCandidate = "";
    private String selectedUnit = "m"; // Default unit: meters
    private SimpleDateFormat dateFormat = new SimpleDateFormat("HH:mm:ss", Locale.getDefault());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_measurement);

        initializeViews();
        bindBLEService();
        setupListeners();
        loadCandidates();
    }

    private void initializeViews() {
        spinnerCandidates = findViewById(R.id.spinner_candidates);
        spinnerUnit = findViewById(R.id.spinner_unit);
        btnMeasure = findViewById(R.id.btn_measure);
        btnSave = findViewById(R.id.btn_save);
        btnClear = findViewById(R.id.btn_clear);
        btnBack = findViewById(R.id.btn_back);
        btnAddCandidate = findViewById(R.id.btn_add_candidate);
        tvCurrentMeasurement = findViewById(R.id.tv_current_measurement);
        tvAttemptCounter = findViewById(R.id.tv_attempt_counter);
        tvStatusMessage = findViewById(R.id.tv_status_message);
        tvDeviceStatus = findViewById(R.id.tv_device_status);
        lvRecentMeasurements = findViewById(R.id.lv_recent_measurements);
        progressMeasuring = findViewById(R.id.progress_measuring);

        candidateAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, candidateList);
        candidateAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        
        // Setup unit spinner
        List<String> units = new ArrayList<>();
        units.add("cm");
        units.add("m");
        units.add("ft");
        ArrayAdapter<String> unitAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, units);
        unitAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerUnit.setAdapter(unitAdapter);
        spinnerUnit.setSelection(1); // Default to meters
        spinnerCandidates.setAdapter(candidateAdapter);

        measurementAdapter = new MeasurementRecordAdapter(this, recentMeasurements);
        lvRecentMeasurements.setAdapter(measurementAdapter);
    }

    private void setupListeners() {
        btnMeasure.setOnClickListener(v -> triggerMeasurement());
        btnSave.setOnClickListener(v -> saveMeasurement());
        btnClear.setOnClickListener(v -> clearMeasurement());
        btnBack.setOnClickListener(v -> finish());
        btnAddCandidate.setOnClickListener(v -> showAddCandidateDialog());

        spinnerCandidates.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                selectedCandidate = candidateList.get(position);
                loadRecentMeasurements(selectedCandidate);
                currentAttempt = 0;
                updateAttemptCounter();
                
                // Cancel any pending measurement timeout when changing candidates
                if (measurementTimeoutHandler != null && measurementTimeoutRunnable != null) {
                    measurementTimeoutHandler.removeCallbacks(measurementTimeoutRunnable);
                }
                
                // Reset UI state
                btnMeasure.setEnabled(true);
                progressMeasuring.setVisibility(View.GONE);
                clearMeasurement();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                selectedCandidate = "";
            }
        });
        
        spinnerUnit.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                selectedUnit = parent.getItemAtPosition(position).toString();
                // Update display with new unit
                updateMeasurementDisplay();
                // Update recent measurements list with new unit
                measurementAdapter.setUnit(selectedUnit);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                selectedUnit = "m";
            }
        });
    }

    private void bindBLEService() {
        Intent mIntent = new Intent(this, BLEService.class);
        bindService(mIntent, mConnection, BIND_AUTO_CREATE);
    }

    private ServiceConnection mConnection = new ServiceConnection() {
        @Override
        public void onServiceDisconnected(ComponentName name) {
            btService = null;
        }

        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            BLEService.BLELocalBinder mLocalBinder = (BLEService.BLELocalBinder) service;
            btService = mLocalBinder.getService();
            setupDeviceController();
        }
    };

    private void setupDeviceController() {
        if (btService != null && btService.isConnected()) {
            if (deviceController == null) {
                deviceController = new GLMDeviceController(this);
                deviceController.init(btService.getConnection(), btService.getCurrentDevice());
            }
            updateDeviceStatus();
        }
    }

    private void updateDeviceStatus() {
        if (btService != null && btService.isConnected()) {
            MTBluetoothDevice device = btService.getCurrentDevice();
            if (device != null) {
                tvDeviceStatus.setText("✓ " + device.getDisplayName());
                tvDeviceStatus.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
            }
        }
    }

    private void triggerMeasurement() {
        if (selectedCandidate.isEmpty()) {
            showMessage("Please select a candidate first", true);
            return;
        }

        if (currentAttempt >= 3) {
            showMessage("All 3 attempts completed. Clear to start new set.", true);
            return;
        }

        // Show loading state
        btnMeasure.setEnabled(false);
        progressMeasuring.setVisibility(View.VISIBLE);
        showMessage("Measuring...", false);

        // Set timeout to re-enable button if measurement fails or takes too long
        if (measurementTimeoutHandler == null) {
            measurementTimeoutHandler = new Handler(Looper.getMainLooper());
        }
        
        // Cancel any existing timeout
        if (measurementTimeoutRunnable != null) {
            measurementTimeoutHandler.removeCallbacks(measurementTimeoutRunnable);
        }
        
        // Create new timeout (20 seconds - enough for first measurement after candidate change)
        measurementTimeoutRunnable = new Runnable() {
            @Override
            public void run() {
                Log.w(TAG, "Measurement timeout - re-enabling button");
                btnMeasure.setEnabled(true);
                progressMeasuring.setVisibility(View.GONE);
                showMessage("Measurement timeout. Please try again.", true);
            }
        };
        measurementTimeoutHandler.postDelayed(measurementTimeoutRunnable, 20000);

        // Trigger measurement on device
        if (deviceController != null) {
            deviceController.triggerRemoteMeasurement();
            Log.d(TAG, "Remote measurement trigger sent");
        } else {
            showMessage("Device controller not ready", true);
            btnMeasure.setEnabled(true);
            progressMeasuring.setVisibility(View.GONE);
            // Cancel timeout since we're not actually measuring
            if (measurementTimeoutRunnable != null) {
                measurementTimeoutHandler.removeCallbacks(measurementTimeoutRunnable);
            }
        }
    }

    private void saveMeasurement() {
        if (currentMeasurement == 0f) {
            showMessage("No measurement to save", true);
            return;
        }

        if (selectedCandidate.isEmpty()) {
            showMessage("Please select a candidate", true);
            return;
        }

        currentAttempt++;
        MeasurementRecord record = new MeasurementRecord(
            selectedCandidate,
            currentMeasurement,
            currentAttempt,
            dateFormat.format(new Date())
        );
        recentMeasurements.add(0, record);
        measurementAdapter.notifyDataSetChanged();

        updateAttemptCounter();
        clearMeasurement();
        showMessage("Measurement saved! Attempt " + currentAttempt + "/3", false);

        if (currentAttempt >= 3) {
            btnMeasure.setEnabled(false);
            showMessage("All 3 attempts completed!", false);
        }
    }

    private void clearMeasurement() {
        currentMeasurement = 0f;
        tvCurrentMeasurement.setText("-- m");
        btnMeasure.setEnabled(true);
        progressMeasuring.setVisibility(View.GONE);
        
        // Cancel any pending timeout
        if (measurementTimeoutHandler != null && measurementTimeoutRunnable != null) {
            measurementTimeoutHandler.removeCallbacks(measurementTimeoutRunnable);
        }
    }

    private void updateAttemptCounter() {
        tvAttemptCounter.setText(currentAttempt + "/3");
    }
    
    private void updateMeasurementDisplay() {
        if (currentMeasurement == 0f) {
            tvCurrentMeasurement.setText("-- " + selectedUnit);
            return;
        }
        
        float displayValue;
        String formatString;
        
        switch (selectedUnit) {
            case "cm":
                displayValue = currentMeasurement * 100; // meters to centimeters
                formatString = "%.2f cm";
                break;
            case "ft":
                displayValue = currentMeasurement * 3.28084f; // meters to feet
                formatString = "%.3f ft";
                break;
            case "m":
            default:
                displayValue = currentMeasurement;
                formatString = "%.3f m";
                break;
        }
        
        tvCurrentMeasurement.setText(String.format(formatString, displayValue));
    }

    private void loadCandidates() {
        candidateList.clear();
        candidateList.add("Select a candidate...");
        candidateList.add("Candidate 1");
        candidateList.add("Candidate 2");
        candidateList.add("Candidate 3");
        candidateAdapter.notifyDataSetChanged();
    }

    private void loadRecentMeasurements(String candidate) {
        recentMeasurements.clear();
        // TODO: Load from database
        measurementAdapter.notifyDataSetChanged();
    }

    private void showAddCandidateDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Add New Candidate");

        final android.widget.EditText inputName = new android.widget.EditText(this);
        inputName.setHint("Candidate Name");
        final android.widget.EditText inputID = new android.widget.EditText(this);
        inputID.setHint("Candidate ID");

        android.widget.LinearLayout layout = new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.addView(inputName);
        layout.addView(inputID);
        layout.setPadding(16, 16, 16, 16);

        builder.setView(layout);
        builder.setPositiveButton("Add", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                String name = inputName.getText().toString().trim();
                String id = inputID.getText().toString().trim();

                if (name.isEmpty() || id.isEmpty()) {
                    showMessage("Please fill all fields", true);
                    return;
                }

                candidateList.add(name + " (ID: " + id + ")");
                candidateAdapter.notifyDataSetChanged();
                showMessage("Candidate added successfully", false);
            }
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void showMessage(String message, boolean isError) {
        tvStatusMessage.setText(message);
        if (isError) {
            tvStatusMessage.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
        } else {
            tvStatusMessage.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        IntentFilter filter = new IntentFilter(GLMDeviceController.ACTION_SYNC_CONTAINER_RECEIVED);
        registerReceiver(mReceiver, filter);
        updateDeviceStatus();
    }

    @Override
    protected void onPause() {
        super.onPause();
        unregisterReceiver(mReceiver);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        
        // Clean up timeout handler
        if (measurementTimeoutHandler != null && measurementTimeoutRunnable != null) {
            measurementTimeoutHandler.removeCallbacks(measurementTimeoutRunnable);
        }
        
        if (deviceController != null) {
            deviceController.destroy();
        }
        unbindService(mConnection);
    }

    private final BroadcastReceiver mReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent != null && GLMDeviceController.ACTION_SYNC_CONTAINER_RECEIVED.equals(intent.getAction())) {
                if (!Objects.requireNonNull(intent.getExtras()).isEmpty()) {
                    // Cancel timeout since measurement was received
                    if (measurementTimeoutHandler != null && measurementTimeoutRunnable != null) {
                        measurementTimeoutHandler.removeCallbacks(measurementTimeoutRunnable);
                    }
                    
                    currentMeasurement = intent.getFloatExtra(GLMDeviceController.EXTRA_MEASUREMENT, 0);
                    updateMeasurementDisplay();
                    btnMeasure.setEnabled(true);
                    progressMeasuring.setVisibility(View.GONE);
                    showMessage("Measurement received", false);
                }
            }
        }
    };

    // Inner class for measurement record
    public static class MeasurementRecord {
        public String candidateName;
        public float distance;
        public int attempt;
        public String timestamp;

        public MeasurementRecord(String candidateName, float distance, int attempt, String timestamp) {
            this.candidateName = candidateName;
            this.distance = distance;
            this.attempt = attempt;
            this.timestamp = timestamp;
        }
    }
}
