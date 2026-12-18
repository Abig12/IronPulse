package com.ironpulse.app.ui;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.Image;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.util.Size;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.camera.core.AspectRatio;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.CameraState;
import androidx.camera.core.ExperimentalGetImage;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.core.ResolutionInfo;
import androidx.camera.core.resolutionselector.AspectRatioStrategy;
import androidx.camera.core.resolutionselector.ResolutionSelector;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.pose.Pose;
import com.google.mlkit.vision.pose.PoseDetection;
import com.google.mlkit.vision.pose.PoseDetector;
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions;
import com.ironpulse.app.R;
import com.ironpulse.app.audio.SoundCoach;
import com.ironpulse.app.camera.PoseFrameMapper;
import com.ironpulse.app.data.AppRepository;
import com.ironpulse.app.logic.PoseFrame;
import com.ironpulse.app.logic.ProgressRules;
import com.ironpulse.app.logic.RepCounter;
import com.ironpulse.app.model.Exercise;
import com.ironpulse.app.model.WorkoutSession;
import com.ironpulse.app.ui.views.ConfettiView;
import com.ironpulse.app.ui.views.PoseOverlayView;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Camera trainer. CameraX feeds ML Kit pose detection; RepCounter turns landmarks
 * into reps; milestone and nickname events drive the banner, confetti, sound and voice.
 */
public class TrainFragment extends Fragment {
    private static final String ARG_EXERCISE = "exercise";
    private static final String ARG_MAX = "max";

    private static final int EVENT_REP = 0;
    private static final int EVENT_TITLE = 1;
    private static final long FRAME_STALL_MS = 5000L;
    private static final String RETRY_TIP = "Tap Try again. If it still fails, try Flip camera.";

    private static final class CelebrationEvent {
        final int kind;
        final String kicker;
        final String title;
        final String message;
        final String voiceText;
        final float titleSizeSp;
        final long durationMs;

        CelebrationEvent(int kind, String kicker, String title, String message,
                         String voiceText, float titleSizeSp, long durationMs) {
            this.kind = kind;
            this.kicker = kicker;
            this.title = title;
            this.message = message;
            this.voiceText = voiceText;
            this.titleSizeSp = titleSizeSp;
            this.durationMs = durationMs;
        }
    }

    // Configuration
    private Exercise exercise = Exercise.PUSH_UP;
    private boolean maxMode;

    // Views
    private PreviewView previewView;
    private PoseOverlayView poseOverlay;
    private ConfettiView confettiView;
    private LinearLayout cameraPlaceholder;
    private LinearLayout celebrationCard;
    private TextView tvPlaceholderTitle;
    private TextView tvPlaceholderBody;
    private TextView tvFeedback;
    private TextView tvReps;
    private TextView tvTimer;
    private TextView tvNextValue;
    private TextView tvModeBadge;
    private TextView tvCameraBadge;
    private TextView tvCameraTip;
    private TextView tvCelebrationKicker;
    private TextView tvCelebrationTitle;
    private TextView tvCelebrationMessage;
    private MaterialButton btnEnableCamera;
    private MaterialButton btnStartSet;
    private MaterialButton btnFinishSet;
    private MaterialButton btnFlipCamera;
    private ChipGroup exerciseChips;
    private MaterialButtonToggleGroup modeGroup;

    // Camera and pose
    private ProcessCameraProvider cameraProvider;
    private ImageAnalysis imageAnalysis;
    private volatile PoseDetector poseDetector;
    private ExecutorService analysisExecutor;
    private Executor mainExecutor;
    private boolean usingFront;
    private boolean cameraReady;
    private boolean cameraBinding;
    private volatile boolean viewDestroyed;
    private boolean permissionBlocked;
    private volatile int cameraGeneration;
    private boolean cameraObservedOpen;
    @Nullable
    private LiveData<CameraState> cameraStateSource;

    // Set state
    private RepCounter repCounter;
    private boolean running;
    private boolean finishing;
    private boolean bannerShowing;
    private int reps;
    private long setStartedAt;
    private long elapsedMs;
    private int lifetimeAtStart;
    private int titlesAnnounced;
    @Nullable
    private String lastFeedback;

    // Sound
    @Nullable
    private SoundCoach soundCoach;

    // Main-thread scheduling
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Deque<CelebrationEvent> eventQueue = new ArrayDeque<>();
    private Runnable timerTick;
    private Runnable frameWatchdog;
    private Runnable bannerTimeout;
    private long lastPoseFrameAt;

    private final Observer<CameraState> cameraStateObserver = state -> {
        if (viewDestroyed || !isAdded() || state == null || cameraBinding) {
            return;
        }
        CameraState.Type type = state.getType();
        if (type == CameraState.Type.OPEN) {
            cameraObservedOpen = true;
            cameraReady = true;
            return;
        }
        if (type == CameraState.Type.CLOSING || type == CameraState.Type.CLOSED) {
            boolean wasOpen = cameraObservedOpen;
            cameraReady = false;
            if (type == CameraState.Type.CLOSED) {
                cameraObservedOpen = false;
            }
            if (!isResumed()) {
                // CameraX closes the camera when the screen goes to the background.
                // onResume starts it again.
                return;
            }
            CameraState.StateError error = state.getError();
            if (error != null) {
                handleCameraLost(cameraErrorTitle(error), cameraErrorTip(error));
            } else if (type == CameraState.Type.CLOSED && wasOpen) {
                handleCameraLost("Camera stopped", "The camera closed unexpectedly. " + RETRY_TIP);
            }
        }
    };

    private final ActivityResultLauncher<String> permissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (viewDestroyed) {
                    return;
                }
                if (granted) {
                    permissionBlocked = false;
                    showCameraStarting();
                    startCamera();
                } else {
                    permissionBlocked = !shouldShowRequestPermissionRationale();
                    showPermissionPlaceholder(permissionBlocked);
                }
            });

    public static TrainFragment newInstance(Exercise exercise, boolean maxMode) {
        TrainFragment fragment = new TrainFragment();
        Bundle args = new Bundle();
        args.putString(ARG_EXERCISE, exercise.id);
        args.putBoolean(ARG_MAX, maxMode);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            Exercise parsed = Exercise.fromId(getArguments().getString(ARG_EXERCISE));
            if (parsed != null) {
                exercise = parsed;
            }
            maxMode = getArguments().getBoolean(ARG_MAX, false);
        }
        repCounter = new RepCounter(exercise);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        viewDestroyed = false;
        return inflater.inflate(R.layout.fragment_train, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        bindViews(view);
        mainExecutor = ContextCompat.getMainExecutor(requireContext().getApplicationContext());
        timerTick = new Runnable() {
            @Override
            public void run() {
                if (!running || viewDestroyed || tvTimer == null) {
                    return;
                }
                elapsedMs = Math.max(0L, SystemClock.elapsedRealtime() - setStartedAt);
                tvTimer.setText(UiUtils.duration((int) (elapsedMs / 1000L)));
                mainHandler.postDelayed(this, 250L);
            }
        };

        frameWatchdog = new Runnable() {
            @Override
            public void run() {
                if (!running || viewDestroyed || !isAdded()) {
                    return;
                }
                if (SystemClock.elapsedRealtime() - lastPoseFrameAt >= FRAME_STALL_MS) {
                    handleCameraLost("Camera stopped sending frames",
                            "Close other apps that use the camera. " + RETRY_TIP);
                    return;
                }
                mainHandler.postDelayed(this, 1000L);
            }
        };

        try {
            soundCoach = new SoundCoach(requireContext().getApplicationContext());
        } catch (RuntimeException | LinkageError error) {
            soundCoach = null;
        }
        applySoundSettings();

        setupSelectors();
        setupButtons();
        updateBadges();
        updateCameraTip();
        updateIdleCounters();
        tvFeedback.setText("Camera off. Enable the camera to start.");
        lastFeedback = tvFeedback.getText().toString();
        btnStartSet.setEnabled(false);
        btnFinishSet.setEnabled(false);

        if (hasCameraPermission()) {
            showCameraStarting();
            startCamera();
        } else {
            showPermissionPlaceholder(false);
        }
    }

    private void bindViews(View view) {
        previewView = view.findViewById(R.id.preview_view);
        poseOverlay = view.findViewById(R.id.pose_overlay);
        confettiView = view.findViewById(R.id.confetti_view);
        cameraPlaceholder = view.findViewById(R.id.camera_placeholder);
        celebrationCard = view.findViewById(R.id.celebration_card);
        tvPlaceholderTitle = view.findViewById(R.id.tv_camera_placeholder_title);
        tvPlaceholderBody = view.findViewById(R.id.tv_camera_placeholder_body);
        tvFeedback = view.findViewById(R.id.tv_feedback);
        tvReps = view.findViewById(R.id.tv_reps);
        tvTimer = view.findViewById(R.id.tv_timer);
        tvNextValue = view.findViewById(R.id.tv_next_value);
        tvModeBadge = view.findViewById(R.id.tv_mode_badge);
        tvCameraBadge = view.findViewById(R.id.tv_camera_badge);
        tvCameraTip = view.findViewById(R.id.tv_camera_tip);
        tvCelebrationKicker = view.findViewById(R.id.tv_celebration_kicker);
        tvCelebrationTitle = view.findViewById(R.id.tv_celebration_title);
        tvCelebrationMessage = view.findViewById(R.id.tv_celebration_message);
        btnEnableCamera = view.findViewById(R.id.btn_enable_camera);
        btnStartSet = view.findViewById(R.id.btn_start_set);
        btnFinishSet = view.findViewById(R.id.btn_finish_set);
        btnFlipCamera = view.findViewById(R.id.btn_flip_camera);
        exerciseChips = view.findViewById(R.id.chip_group_exercise);
        modeGroup = view.findViewById(R.id.mode_group);
    }

    private void setupSelectors() {
        // Set the saved choices before listeners so setup does not trigger a reset.
        int chipId = chipIdFor(exercise);
        if (chipId != -1) {
            exerciseChips.check(chipId);
        }
        modeGroup.check(maxMode ? R.id.btn_mode_max : R.id.btn_mode_quick);

        exerciseChips.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (running || checkedIds.isEmpty()) {
                return;
            }
            Exercise selected = exerciseForChip(checkedIds.get(0));
            if (selected != null && selected != exercise) {
                exercise = selected;
                repCounter = new RepCounter(exercise);
                updateCameraTip();
                clearCelebrations();
                finishSetUiIdle("Switch to " + exercise.displayName + ". Tap Start set when ready.");
                updateBadges();
            }
        });

        modeGroup.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked || running) {
                return;
            }
            boolean newMax = checkedId == R.id.btn_mode_max;
            if (newMax != maxMode) {
                maxMode = newMax;
                updateBadges();
                if (cameraReady) {
                    setFeedback(maxMode
                            ? "Max Challenge on. One all-out set for the board."
                            : "Quick set on. Train at your own pace.", false);
                }
            }
        });
    }

    private void setupButtons() {
        btnEnableCamera.setOnClickListener(v -> {
            if (permissionBlocked) {
                openAppSettings();
            } else if (hasCameraPermission()) {
                showCameraStarting();
                startCamera();
            } else {
                permissionLauncher.launch(Manifest.permission.CAMERA);
            }
        });

        btnFlipCamera.setOnClickListener(v -> {
            if (running || cameraBinding) {
                return;
            }
            usingFront = !usingFront;
            updateBadges();
            if (hasCameraPermission()) {
                showCameraStarting();
                startCamera();
            } else {
                showPermissionPlaceholder(false);
            }
        });

        btnStartSet.setOnClickListener(v -> startSet());
        btnFinishSet.setOnClickListener(v -> finishSet());
    }

    // ---------------------------------------------------------------------
    // Camera
    // ---------------------------------------------------------------------

    private boolean hasCameraPermission() {
        Context context = getContext();
        return context != null && ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED;
    }

    private boolean shouldShowRequestPermissionRationale() {
        return isAdded() && shouldShowRequestPermissionRationale(Manifest.permission.CAMERA);
    }

    private void showCameraStarting() {
        if (cameraPlaceholder == null) {
            return;
        }
        cameraReady = false;
        cameraPlaceholder.setVisibility(View.VISIBLE);
        tvPlaceholderTitle.setText("Starting camera…");
        tvPlaceholderBody.setText("Loading on-device pose detection. No internet is needed.");
        btnEnableCamera.setVisibility(View.GONE);
        btnFlipCamera.setEnabled(false);
        poseOverlay.clearPose();
        btnStartSet.setEnabled(false);
        setFeedback("Starting camera…", false);
    }

    private void showPermissionPlaceholder(boolean blocked) {
        if (cameraPlaceholder == null) {
            return;
        }
        cameraReady = false;
        cameraPlaceholder.setVisibility(View.VISIBLE);
        tvPlaceholderTitle.setText(blocked ? "Camera permission is blocked" : getString(R.string.camera_permission_title));
        tvPlaceholderBody.setText(blocked
                ? "Open app settings, allow Camera, then return here to start counting."
                : getString(R.string.camera_permission_body));
        btnEnableCamera.setVisibility(View.VISIBLE);
        btnEnableCamera.setText(blocked ? "Open settings" : getString(R.string.enable_camera));
        poseOverlay.clearPose();
        btnStartSet.setEnabled(false);
        btnFlipCamera.setEnabled(false);
        setFeedback("Enable the camera to count reps.", false);
    }

    private void showCameraError(String title, String body) {
        if (cameraPlaceholder == null) {
            return;
        }
        cameraReady = false;
        cameraPlaceholder.setVisibility(View.VISIBLE);
        tvPlaceholderTitle.setText(title);
        tvPlaceholderBody.setText(body);
        btnEnableCamera.setVisibility(View.VISIBLE);
        btnEnableCamera.setText("Try again");
        poseOverlay.clearPose();
        btnStartSet.setEnabled(false);
        // Keep Flip available so the other lens can be tried if one fails.
        btnFlipCamera.setEnabled(hasCameraPermission());
        setFeedback("Camera is not available.", false);
    }

    private void startCamera() {
        if (viewDestroyed || !isAdded() || previewView == null || cameraBinding) {
            return;
        }
        if (!hasCameraPermission()) {
            showPermissionPlaceholder(false);
            return;
        }
        cameraBinding = true;
        cameraReady = false;
        final int generation = ++cameraGeneration;
        ensurePoseDetector();
        if (poseDetector == null) {
            cameraBinding = false;
            showCameraError("Pose detection could not start",
                    "Restart the app. If it still fails, check that Google ML Kit is available on this phone.");
            return;
        }
        if (analysisExecutor == null) {
            analysisExecutor = Executors.newSingleThreadExecutor();
        }

        final Context appContext = requireContext().getApplicationContext();
        final ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(appContext);
        future.addListener(() -> {
            if (generation != cameraGeneration) {
                return;
            }
            if (viewDestroyed || !isAdded()) {
                cameraBinding = false;
                return;
            }
            try {
                cameraProvider = future.get();
                bindCameraUseCases(generation);
            } catch (Exception exception) {
                if (generation != cameraGeneration) {
                    return;
                }
                cameraBinding = false;
                cameraProvider = null;
                showCameraError("Camera could not start",
                        "Check that no other app is using the camera, then try again.");
            }
        }, mainExecutor);
    }

    private void ensurePoseDetector() {
        if (poseDetector != null) {
            return;
        }
        try {
            PoseDetectorOptions options = new PoseDetectorOptions.Builder()
                    .setDetectorMode(PoseDetectorOptions.STREAM_MODE)
                    .build();
            poseDetector = PoseDetection.getClient(options);
        } catch (RuntimeException | LinkageError error) {
            poseDetector = null;
        }
    }

    @SuppressWarnings("deprecation")
    private void bindCameraUseCases(int generation) {
        if (viewDestroyed || cameraProvider == null || previewView == null || generation != cameraGeneration) {
            if (generation == cameraGeneration) {
                cameraBinding = false;
            }
            return;
        }
        try {
            removeCameraStateObserver();
            cameraObservedOpen = false;
            if (cameraProvider != null) {
                cameraProvider.unbindAll();
            }
            if (imageAnalysis != null) {
                imageAnalysis.clearAnalyzer();
                imageAnalysis = null;
            }
            CameraSelector cameraSelector = usingFront
                    ? CameraSelector.DEFAULT_FRONT_CAMERA : CameraSelector.DEFAULT_BACK_CAMERA;

            ResolutionSelector resolutionSelector = new ResolutionSelector.Builder()
                    .setAspectRatioStrategy(new AspectRatioStrategy(
                            AspectRatio.RATIO_4_3, AspectRatioStrategy.FALLBACK_RULE_AUTO))
                    .build();

            Preview preview = new Preview.Builder()
                    .setResolutionSelector(resolutionSelector)
                    .build();
            preview.setSurfaceProvider(previewView.getSurfaceProvider());

            ImageAnalysis analysis = new ImageAnalysis.Builder()
                    .setResolutionSelector(resolutionSelector)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build();
            final boolean frontCamera = usingFront;
            analysis.setAnalyzer(analysisExecutor, imageProxy ->
                    analyzeImage(imageProxy, generation, frontCamera));
            imageAnalysis = analysis;

            Camera camera = cameraProvider.bindToLifecycle(getViewLifecycleOwner(), cameraSelector,
                    preview, analysis);

            cameraBinding = false;
            cameraReady = true;
            updatePreviewGeometry(preview);
            if (cameraPlaceholder != null) {
                cameraPlaceholder.setVisibility(View.GONE);
            }
            poseOverlay.clearPose();
            btnFlipCamera.setEnabled(true);
            btnStartSet.setEnabled(!running);
            lastFeedback = null;
            setFeedback("Camera ready. Tap Start set.", false);
            observeCameraState(camera, generation);
        } catch (RuntimeException exception) {
            if (generation != cameraGeneration) {
                return;
            }
            releaseCameraUseCases();
            showCameraError("Camera could not start",
                    "This phone could not open that camera. " + RETRY_TIP);
        }
    }

    private void removeCameraStateObserver() {
        if (cameraStateSource != null) {
            cameraStateSource.removeObserver(cameraStateObserver);
            cameraStateSource = null;
        }
    }

    private void observeCameraState(Camera camera, int generation) {
        if (camera == null || generation != cameraGeneration || viewDestroyed || !isAdded()) {
            return;
        }
        removeCameraStateObserver();
        cameraObservedOpen = false;
        cameraStateSource = camera.getCameraInfo().getCameraState();
        cameraStateSource.observe(getViewLifecycleOwner(), cameraStateObserver);
    }

    private void updatePreviewGeometry(Preview preview) {
        if (poseOverlay == null) {
            return;
        }
        ResolutionInfo info = preview.getResolutionInfo();
        Size size = info == null ? null : info.getResolution();
        if (size == null || size.getWidth() <= 0 || size.getHeight() <= 0) {
            poseOverlay.setPreviewResolution(0, 0);
        } else {
            poseOverlay.setPreviewResolution(size.getWidth(), size.getHeight());
        }
    }

    /** Stops CameraX, rejects late frames and removes callbacks from the old camera. Main thread only. */
    private void releaseCameraUseCases() {
        removeCameraStateObserver();
        cameraGeneration++;
        cameraObservedOpen = false;
        cameraReady = false;
        cameraBinding = false;
        if (cameraProvider != null) {
            try {
                cameraProvider.unbindAll();
            } catch (RuntimeException ignored) {
                // The camera may already be released.
            }
        }
        if (imageAnalysis != null) {
            try {
                imageAnalysis.clearAnalyzer();
            } catch (RuntimeException ignored) {
                // The use case may already be unbound.
            }
            imageAnalysis = null;
        }
    }

    private void handleCameraLost(String title, String recoveryTip) {
        if (viewDestroyed || !isAdded()) {
            return;
        }
        int lostReps = reps;
        boolean wasRunning = running;
        String prefix = "";
        releaseCameraUseCases();
        if (wasRunning) {
            if (lostReps > 0) {
                boolean saved = false;
                try {
                    // The return value only says whether this is a new Max Challenge best.
                    // A positive set is always written, so success is tracked separately here.
                    saveOpenSet();
                    saved = true;
                } catch (RuntimeException error) {
                    saved = false;
                }
                prefix = saved
                        ? "Set saved with " + UiUtils.number(lostReps) + " reps. "
                        : "The set could not be saved. ";
            } else {
                prefix = "No reps were counted. ";
            }
            finishSetUiIdle(prefix + "Camera stopped.");
        }
        showCameraError(title, prefix + recoveryTip);
    }

    private static String cameraErrorTitle(CameraState.StateError error) {
        switch (error.getCode()) {
            case CameraState.ERROR_CAMERA_IN_USE:
            case CameraState.ERROR_MAX_CAMERAS_IN_USE:
                return "Camera is busy";
            case CameraState.ERROR_CAMERA_DISABLED:
                return "Camera is turned off";
            case CameraState.ERROR_DO_NOT_DISTURB_MODE_ENABLED:
                return "Camera is blocked";
            default:
                return "Camera stopped";
        }
    }

    private static String cameraErrorTip(CameraState.StateError error) {
        switch (error.getCode()) {
            case CameraState.ERROR_CAMERA_IN_USE:
            case CameraState.ERROR_MAX_CAMERAS_IN_USE:
                return "Close other apps that use the camera, then tap Try again. " + RETRY_TIP;
            case CameraState.ERROR_CAMERA_DISABLED:
                return "Turn the camera back on in Quick Settings, then tap Try again.";
            case CameraState.ERROR_DO_NOT_DISTURB_MODE_ENABLED:
                return "Turn off Do Not Disturb for the camera, then tap Try again.";
            default:
                return RETRY_TIP;
        }
    }

    @OptIn(markerClass = ExperimentalGetImage.class)
    private void analyzeImage(ImageProxy imageProxy, int generation, boolean frontCamera) {
        if (generation != cameraGeneration || viewDestroyed) {
            imageProxy.close();
            return;
        }
        Image mediaImage = imageProxy.getImage();
        PoseDetector detector = poseDetector;
        if (mediaImage == null || detector == null) {
            imageProxy.close();
            return;
        }
        final int rotation = imageProxy.getImageInfo().getRotationDegrees();
        final int rawWidth = imageProxy.getWidth();
        final int rawHeight = imageProxy.getHeight();
        final InputImage inputImage;
        try {
            inputImage = InputImage.fromMediaImage(mediaImage, rotation);
        } catch (RuntimeException exception) {
            imageProxy.close();
            return;
        }
        // InputImage width/height can be the raw buffer size. The mapper swaps them
        // for 90/270 degree rotation, so give it the original buffer dimensions.
        try {
            detector.process(inputImage)
                    .addOnSuccessListener(mainExecutor, pose ->
                            onPoseResult(pose, rawWidth, rawHeight, rotation, frontCamera, generation))
                    .addOnFailureListener(mainExecutor, error ->
                            onPoseResult(null, rawWidth, rawHeight, rotation, frontCamera, generation))
                    .addOnCompleteListener(mainExecutor, task -> imageProxy.close());
        } catch (RuntimeException exception) {
            // A detector can be closing while the last frame arrives. Always release the frame.
            imageProxy.close();
        }
    }

    private void onPoseResult(@Nullable Pose pose, int rawWidth, int rawHeight, int rotation,
                              boolean frontCamera, int generation) {
        if (generation != cameraGeneration || viewDestroyed || !isAdded() || poseOverlay == null) {
            return;
        }
        long timestamp = SystemClock.elapsedRealtime();
        lastPoseFrameAt = timestamp;
        PoseFrame frame = PoseFrameMapper.fromMlKit(pose, rawWidth, rawHeight, rotation, timestamp);
        poseOverlay.setPose(frame.hasPose ? frame : null, frontCamera);
        if (!running || repCounter == null) {
            return;
        }
        RepCounter.Update update = repCounter.update(frame);
        if (update.repCounted) {
            handleRepCounted();
        }
        setFeedback(update.feedback, !update.poseValid);
    }

    private void openAppSettings() {
        if (!isAdded()) {
            return;
        }
        try {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + requireContext().getPackageName()));
            startActivity(intent);
        } catch (ActivityNotFoundException exception) {
            Toast.makeText(requireContext(), "Open phone Settings and allow Camera for IronPulse.",
                    Toast.LENGTH_LONG).show();
        }
    }

    // ---------------------------------------------------------------------
    // Set flow
    // ---------------------------------------------------------------------

    private void startSet() {
        if (running || finishing || !cameraReady || repCounter == null) {
            return;
        }
        clearCelebrations();
        AppRepository repository = AppRepository.getInstance(requireContext());
        lifetimeAtStart = repository.getLifetimeReps(exercise);
        titlesAnnounced = 0;
        reps = 0;
        elapsedMs = 0L;
        setStartedAt = SystemClock.elapsedRealtime();
        repCounter.reset();
        running = true;
        tvReps.setText("0");
        tvTimer.setText("00:00");
        tvNextValue.setText(UiUtils.number(ProgressRules.nextRepMilestone(0)));
        btnStartSet.setEnabled(false);
        btnStartSet.setText("Set running");
        btnFinishSet.setEnabled(true);
        setControlsEnabled(false);
        lastFeedback = null;
        setFeedback("Set started. Get into position.", false);
        stopSetTimers();
        lastPoseFrameAt = SystemClock.elapsedRealtime();
        mainHandler.post(timerTick);
        mainHandler.postDelayed(frameWatchdog, 1000L);
    }

    private void stopSetTimers() {
        if (timerTick != null) {
            mainHandler.removeCallbacks(timerTick);
        }
        if (frameWatchdog != null) {
            mainHandler.removeCallbacks(frameWatchdog);
        }
    }

    private void handleRepCounted() {
        reps++;
        tvReps.setText(UiUtils.number(reps));
        tvNextValue.setText(UiUtils.number(ProgressRules.nextRepMilestone(reps)));
        if (soundCoach != null) {
            soundCoach.playTick();
        }
        if (ProgressRules.isRepMilestone(reps)) {
            queueRepMilestone(reps);
        }
        int lifetimeNow = lifetimeAtStart + reps;
        List<ProgressRules.TitleTier> unlocked = ProgressRules.unlockedBetween(exercise, lifetimeAtStart, lifetimeNow);
        while (titlesAnnounced < unlocked.size()) {
            ProgressRules.TitleTier tier = unlocked.get(titlesAnnounced++);
            queueTitleUnlock(tier);
        }
        processNextCelebration();
    }

    private void queueRepMilestone(int count) {
        String phrase = ProgressRules.phraseFor(count);
        String kicker = "Milestone · " + exercise.displayName;
        String title = UiUtils.number(count) + " reps";
        String voice = count + " " + exercise.pluralLowerSpaced() + "! " + phrase;
        eventQueue.add(new CelebrationEvent(EVENT_REP, kicker, title, phrase,
                voice, 30f, 1900L));
    }

    private void queueTitleUnlock(ProgressRules.TitleTier tier) {
        float size = tier.title.length() > 20 ? 21f : tier.title.length() > 13 ? 24f : 30f;
        String message = "Earned at " + UiUtils.number(tier.reps) + " lifetime reps";
        String voice = "New title unlocked: " + tier.title + "!";
        eventQueue.add(new CelebrationEvent(EVENT_TITLE, "New title", tier.title, message,
                voice, size, 2100L));
    }

    private void processNextCelebration() {
        if (bannerShowing || eventQueue.isEmpty() || celebrationCard == null || viewDestroyed) {
            return;
        }
        CelebrationEvent event = eventQueue.poll();
        bannerShowing = true;

        tvCelebrationKicker.setText(event.kicker);
        tvCelebrationTitle.setText(event.title);
        tvCelebrationTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, event.titleSizeSp);
        tvCelebrationMessage.setText(event.message);
        celebrationCard.animate().cancel();
        celebrationCard.setVisibility(View.VISIBLE);
        celebrationCard.setAlpha(0f);
        celebrationCard.setTranslationY(-UiUtils.dp(requireContext(), 8));
        celebrationCard.setScaleX(0.98f);
        celebrationCard.setScaleY(0.98f);
        celebrationCard.animate()
                .alpha(1f)
                .translationY(0f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(200L)
                .setInterpolator(new DecelerateInterpolator())
                .start();

        if (confettiView != null) {
            confettiView.burst();
        }
        if (soundCoach != null) {
            soundCoach.playCheer();
            soundCoach.announce(event.voiceText);
        }
        vibrateForCelebration();

        bannerTimeout = () -> {
            if (viewDestroyed || celebrationCard == null) {
                return;
            }
            celebrationCard.animate()
                    .alpha(0f)
                    .translationY(-UiUtils.dp(requireContext(), 8))
                    .setDuration(160L)
                    .withEndAction(() -> {
                        if (viewDestroyed || celebrationCard == null) {
                            return;
                        }
                        celebrationCard.setVisibility(View.GONE);
                        celebrationCard.setAlpha(1f);
                        celebrationCard.setTranslationY(0f);
                        celebrationCard.setScaleX(1f);
                        celebrationCard.setScaleY(1f);
                        bannerShowing = false;
                        mainHandler.postDelayed(this::processNextCelebration, 200L);
                    })
                    .start();
        };
        mainHandler.postDelayed(bannerTimeout, event.durationMs);
    }

    private void clearCelebrations() {
        if (bannerTimeout != null) {
            mainHandler.removeCallbacks(bannerTimeout);
            bannerTimeout = null;
        }
        eventQueue.clear();
        bannerShowing = false;
        if (celebrationCard != null) {
            celebrationCard.animate().cancel();
            celebrationCard.setVisibility(View.GONE);
            celebrationCard.setAlpha(1f);
            celebrationCard.setTranslationY(0f);
            celebrationCard.setScaleX(1f);
            celebrationCard.setScaleY(1f);
        }
    }

    private void vibrateForCelebration() {
        if (!isAdded()) {
            return;
        }
        AppRepository repository = AppRepository.getInstance(requireContext());
        if (!repository.isHapticsEnabled()) {
            return;
        }
        try {
            Vibrator vibrator = (Vibrator) requireContext().getSystemService(Context.VIBRATOR_SERVICE);
            if (vibrator != null && vibrator.hasVibrator()) {
                vibrator.vibrate(VibrationEffect.createOneShot(70L, VibrationEffect.DEFAULT_AMPLITUDE));
            }
        } catch (RuntimeException ignored) {
            // Haptics are optional.
        }
    }

    private int durationSecondsForOpenSet() {
        long elapsed = Math.max(0L, SystemClock.elapsedRealtime() - setStartedAt);
        return Math.max(1, Math.round(elapsed / 1000f));
    }

    /** Saves the open set if it has at least one rep. Returns true for a new Max Challenge best. */
    private boolean saveOpenSet() {
        if (reps <= 0 || !isAdded()) {
            return false;
        }
        long now = System.currentTimeMillis();
        WorkoutSession session = new WorkoutSession(now, exercise, reps, durationSecondsForOpenSet(),
                maxMode ? WorkoutSession.Mode.MAX : WorkoutSession.Mode.QUICK, now);
        return AppRepository.getInstance(requireContext()).saveSession(session);
    }

    private void finishSet() {
        if (!running || finishing) {
            return;
        }
        finishing = true;
        running = false;
        stopSetTimers();
        btnFinishSet.setEnabled(false);
        clearCelebrations();

        if (reps <= 0) {
            finishing = false;
            finishSetUiIdle("No reps counted. Check your camera view and try again.");
            Toast.makeText(requireContext(), "No reps counted.", Toast.LENGTH_SHORT).show();
            return;
        }

        final Exercise completedExercise = exercise;
        final boolean wasMax = maxMode;
        final int completedReps = reps;
        final int durationSeconds = durationSecondsForOpenSet();
        AppRepository repository = AppRepository.getInstance(requireContext());
        int lifetimeBefore = repository.getLifetimeReps(completedExercise);
        List<ProgressRules.TitleTier> unlocked = ProgressRules.unlockedBetween(
                completedExercise, lifetimeBefore, lifetimeBefore + completedReps);
        boolean newBest = saveOpenSet();
        int personalBest = repository.getBest(completedExercise);
        int lifetimeAfter = lifetimeBefore + completedReps;

        finishing = false;
        prepareIdleButtons();

        String message;
        if (wasMax && newBest) {
            message = "New personal best. Strong set.";
        } else if (!unlocked.isEmpty()) {
            message = "New title unlocked. Strong set.";
        } else {
            message = "Set saved. Strong work.";
        }
        String voice = (wasMax && newBest ? "New personal best! " : "")
                + completedReps + " " + completedExercise.pluralLowerSpaced() + "! " + message;

        if (soundCoach != null) {
            soundCoach.playFinish();
            soundCoach.announce(voice);
        }
        vibrateForCelebration();
        showSummaryDialog(completedExercise, wasMax, completedReps, durationSeconds, newBest,
                personalBest, lifetimeAfter, unlocked, message);
    }

    private void showSummaryDialog(Exercise completedExercise, boolean wasMax, int completedReps,
                                   int durationSeconds, boolean newBest, int personalBest,
                                   int lifetimeAfter, List<ProgressRules.TitleTier> unlocked,
                                   String message) {
        if (!isAdded()) {
            resetSetUi();
            return;
        }
        View content = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_summary, null, false);
        TextView kicker = content.findViewById(R.id.tv_dialog_kicker);
        TextView repsView = content.findViewById(R.id.tv_dialog_reps);
        TextView unitView = content.findViewById(R.id.tv_dialog_unit);
        TextView timeView = content.findViewById(R.id.tv_dialog_time);
        TextView modeView = content.findViewById(R.id.tv_dialog_mode);
        TextView bestView = content.findViewById(R.id.tv_dialog_best);
        LinearLayout titlesBox = content.findViewById(R.id.dialog_titles_box);
        TextView titlesLabel = content.findViewById(R.id.tv_dialog_titles_label);
        TextView titlesView = content.findViewById(R.id.tv_dialog_titles);
        TextView messageView = content.findViewById(R.id.tv_dialog_message);
        TextView submessageView = content.findViewById(R.id.tv_dialog_submessage);

        kicker.setText(wasMax && newBest ? "New personal best" : "Set complete");
        repsView.setText(UiUtils.number(completedReps));
        unitView.setText(pluralLabel(completedExercise));
        timeView.setText("Time " + UiUtils.duration(durationSeconds));
        modeView.setText(wasMax ? "Max Challenge" : "Quick set");
        if (wasMax) {
            bestView.setVisibility(View.VISIBLE);
            if (newBest) {
                bestView.setTextColor(requireContext().getColor(R.color.accent));
                bestView.setText("New personal best");
            } else {
                bestView.setTextColor(requireContext().getColor(R.color.text_muted));
                bestView.setText("Personal best: " + UiUtils.number(personalBest) + " reps");
            }
        } else {
            bestView.setVisibility(View.GONE);
        }

        if (unlocked.isEmpty()) {
            titlesBox.setVisibility(View.GONE);
        } else {
            titlesBox.setVisibility(View.VISIBLE);
            titlesLabel.setText(unlocked.size() == 1 ? "New title unlocked" : "New titles unlocked");
            StringBuilder builder = new StringBuilder();
            for (int i = 0; i < unlocked.size(); i++) {
                if (i > 0) {
                    builder.append('\n');
                }
                ProgressRules.TitleTier tier = unlocked.get(i);
                builder.append("• ").append(tier.title).append("  ·  ")
                        .append(UiUtils.number(tier.reps)).append(" reps");
            }
            titlesView.setText(builder.toString());
        }
        messageView.setText(message);
        submessageView.setText("Lifetime " + completedExercise.displayName + ": "
                + UiUtils.number(lifetimeAfter) + " reps");

        final boolean[] openRanksAfter = {false};
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext())
                .setView(content)
                .setCancelable(false)
                .setPositiveButton("Continue", null);
        if (wasMax) {
            builder.setNeutralButton("View ranks", (dialog, which) -> openRanksAfter[0] = true);
        }
        androidx.appcompat.app.AlertDialog dialog = builder.create();
        dialog.setOnDismissListener(d -> {
            resetSetUi();
            if (openRanksAfter[0] && isAdded() && getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openRanks(completedExercise);
            }
        });
        dialog.show();
    }

    private void finishSetUiIdle(String feedback) {
        clearCelebrations();
        running = false;
        finishing = false;
        stopSetTimers();
        if (repCounter != null) {
            repCounter.reset();
        }
        updateIdleCounters();
        prepareIdleButtons();
        if (cvFeedbackExists()) {
            lastFeedback = null;
            setFeedback(feedback, false);
        }
    }

    /** Full reset after a summary dialog is closed. */
    private void resetSetUi() {
        if (viewDestroyed) {
            return;
        }
        finishSetUiIdle("Set saved. Ready for another set.");
    }

    private boolean cvFeedbackExists() {
        return tvFeedback != null;
    }

    private void prepareIdleButtons() {
        if (btnStartSet == null) {
            return;
        }
        btnStartSet.setText(R.string.start_set);
        btnStartSet.setEnabled(cameraReady && !running);
        btnFinishSet.setEnabled(false);
        setControlsEnabled(true);
        btnFlipCamera.setEnabled(!cameraBinding);
    }

    private void updateIdleCounters() {
        if (tvReps == null) {
            return;
        }
        reps = 0;
        elapsedMs = 0L;
        tvReps.setText("0");
        tvTimer.setText("00:00");
        tvNextValue.setText(UiUtils.number(ProgressRules.nextRepMilestone(0)));
    }

    private void setControlsEnabled(boolean enabled) {
        if (exerciseChips != null) {
            for (int i = 0; i < exerciseChips.getChildCount(); i++) {
                View child = exerciseChips.getChildAt(i);
                child.setEnabled(enabled);
                child.setAlpha(enabled ? 1f : 0.55f);
            }
        }
        if (modeGroup != null) {
            for (int i = 0; i < modeGroup.getChildCount(); i++) {
                View child = modeGroup.getChildAt(i);
                child.setEnabled(enabled);
                child.setAlpha(enabled ? 1f : 0.55f);
            }
        }
        if (btnFlipCamera != null) {
            btnFlipCamera.setEnabled(enabled && cameraReady);
            btnFlipCamera.setAlpha(enabled ? 1f : 0.55f);
        }
    }

    private void setFeedback(String text, boolean warning) {
        if (tvFeedback == null || viewDestroyed) {
            return;
        }
        if (text.equals(lastFeedback)) {
            return;
        }
        lastFeedback = text;
        tvFeedback.setText(text);
        tvFeedback.setTextColor(requireContext().getColor(warning ? R.color.gold : R.color.camera_text));
    }

    private void updateBadges() {
        if (tvModeBadge == null) {
            return;
        }
        tvModeBadge.setText(maxMode ? "Max challenge" : "Quick set");
        tvCameraBadge.setText(usingFront ? "Front camera" : "Back camera");
    }

    private void updateCameraTip() {
        if (tvCameraTip != null) {
            tvCameraTip.setText(exercise.cameraTip);
        }
    }

    private void applySoundSettings() {
        if (soundCoach == null || !isAdded()) {
            return;
        }
        AppRepository repository = AppRepository.getInstance(requireContext());
        soundCoach.setVoiceEnabled(repository.isVoiceEnabled());
        soundCoach.setSoundEnabled(repository.isSoundEnabled());
    }

    private static String pluralLabel(Exercise selected) {
        return selected == Exercise.DIPS ? "Dips" : selected.displayName + "s";
    }

    private int chipIdFor(Exercise selected) {
        switch (selected) {
            case PULL_UP:
                return R.id.chip_pull_up;
            case DIPS:
                return R.id.chip_dips;
            case SIT_UP:
                return R.id.chip_sit_up;
            case SQUAT:
                return R.id.chip_squat;
            case PUSH_UP:
            default:
                return R.id.chip_push_up;
        }
    }

    @Nullable
    private Exercise exerciseForChip(int chipId) {
        if (chipId == R.id.chip_push_up) {
            return Exercise.PUSH_UP;
        } else if (chipId == R.id.chip_pull_up) {
            return Exercise.PULL_UP;
        } else if (chipId == R.id.chip_dips) {
            return Exercise.DIPS;
        } else if (chipId == R.id.chip_sit_up) {
            return Exercise.SIT_UP;
        } else if (chipId == R.id.chip_squat) {
            return Exercise.SQUAT;
        }
        return null;
    }

    // ---------------------------------------------------------------------
    // Lifecycle
    // ---------------------------------------------------------------------

    @Override
    public void onResume() {
        super.onResume();
        if (viewDestroyed || previewView == null) {
            return;
        }
        applySoundSettings();
        if (hasCameraPermission()) {
            if (!cameraReady && !cameraBinding) {
                showCameraStarting();
                startCamera();
            } else if (cameraReady && cameraPlaceholder != null) {
                cameraPlaceholder.setVisibility(View.GONE);
            }
        } else if (cameraReady || cameraPlaceholder.getVisibility() != View.VISIBLE) {
            showPermissionPlaceholder(false);
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        if (running) {
            // Leaving the screen mid-set: keep the reps the athlete already earned.
            saveOpenSet();
            finishSetUiIdle("Set saved when you left the screen.");
        }
    }

    @Override
    public void onDestroyView() {
        viewDestroyed = true;
        if (running) {
            saveOpenSet();
            running = false;
        }
        stopSetTimers();
        clearCelebrations();
        releaseCameraUseCases();
        cameraProvider = null;
        if (poseDetector != null) {
            try {
                poseDetector.close();
            } catch (RuntimeException ignored) {
                // Detector is already closed.
            }
            poseDetector = null;
        }
        if (poseOverlay != null) {
            poseOverlay.setPreviewResolution(0, 0);
            poseOverlay.clearPose();
        }
        if (analysisExecutor != null) {
            analysisExecutor.shutdownNow();
            analysisExecutor = null;
        }
        if (soundCoach != null) {
            soundCoach.release();
            soundCoach = null;
        }
        cameraReady = false;
        cameraBinding = false;
        super.onDestroyView();
    }
}
