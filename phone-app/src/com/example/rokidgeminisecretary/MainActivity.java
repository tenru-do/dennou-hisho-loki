package com.example.rokidgeminisecretary;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationManager;
import android.media.AudioFormat;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.os.Handler;
import android.os.Looper;
import android.os.OutcomeReceiver;
import android.health.connect.AggregateRecordsRequest;
import android.health.connect.AggregateRecordsResponse;
import android.health.connect.HealthConnectException;
import android.health.connect.HealthConnectManager;
import android.health.connect.TimeInstantRangeFilter;
import android.health.connect.datatypes.StepsRecord;
import android.provider.CalendarContract;
import android.provider.Settings;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.text.format.DateFormat;
import android.util.Base64;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.MotionEvent;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.view.inputmethod.InputMethodManager;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.net.HttpURLConnection;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.Inet4Address;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MainActivity extends Activity {
    private static final String TAG = "RokidPhoneSecretary";
    private static final int PORT = 8765;
    private static final int MAX_LOGS = 60;
    private static final int MAX_LOG_ENTRY_CHARS = 12000;
    private static final int MAX_MEMORY_ENTRIES = 800;
    private static final int MAX_MEMORY_ENTRY_CHARS = 2400;
    private static final int MAX_MEMORY_RESPONSE_CHARS = 2600;
    private static final int MAX_ARCHIVE_QUESTION_CHARS = 420;
    private static final int MAX_ARCHIVE_ANSWER_CHARS = 620;
    private static final long MEMORY_RETENTION_MS = 90L * 24L * 60L * 60L * 1000L;
    private static final long MAX_MEMORY_FILE_BYTES = 4L * 1024L * 1024L;
    private static final String MEMORY_FILE_NAME = "conversation_memory.jsonl";
    private static final String MEMORY_ARCHIVE_FILE_NAME = "conversation_memory_archive.jsonl";
    private static final Object MEMORY_LOCK = new Object();
    // A 16-second 16 kHz mono PCM turn is about 512 KB before Base64 and
    // roughly 683 KB inside JSON. Keep a bounded 1 MB ceiling so longer VOICE
    // turns fit without allowing arbitrarily large local bridge requests.
    private static final int MAX_REQUEST_BODY_CHARS = 1048576;
    private static final int MAX_STT_BODY_CHARS = 4 * 1024 * 1024;
    private final Object phoneSpeechRecognitionLock = new Object();
    private TextView speechTranscriptView;
    private String lastSpeechTranscript = "";
    private SharedPreferences.OnSharedPreferenceChangeListener radioControlsListener;
    private boolean syncingRadioControls;
    private static final int MAX_COMMAND_CHARS = 3000;
    private static final int MAX_PENDING_COMMANDS = 32;
    private static final int MAX_CUSTOM_CHARS = 12000;
    private static final String PREFS = "phone_secretary";
    private static final String KEY_CUSTOM = "custom_instructions";
    private static final String KEY_CUSTOM_DIRTY = "custom_instructions_dirty";
    private static final String KEY_CUSTOM_REPLACE_BASE = "custom_replace_base";
    private static final String KEY_BRIDGE_TOKEN = "bridge_token";
    private static final String KEY_HEALTH_COMPACT = "health_compact";
    private static final String KEY_HEALTH_TIME = "health_time";
    private static final String KEY_HEALTH_DATE = "health_date";
    private static final String KEY_WEATHER_LOCATION = "weather_location";
    private static final String KEY_WEATHER_CONDITION = "weather_condition";
    private static final String KEY_WEATHER_TEMPERATURE = "weather_temperature";
    private static final String KEY_WEATHER_FEELS_LIKE = "weather_feels_like";
    private static final String KEY_WEATHER_FORECAST = "weather_forecast";
    private static final String KEY_WEATHER_TIME = "weather_time";
    private static final String KEY_PENDING_COMMAND = "pending_command";
    private static final String KEY_PENDING_COMMAND_QUEUE = "pending_command_queue";
    private static final String KEY_LAST_CODEX_NOTIFICATION = "last_codex_notification";
    private static final String KEY_LAST_CODEX_NOTIFICATION_AT = "last_codex_notification_at";
    private static final String KEY_GLASS_RUNTIME_STATE = "glass_runtime_state";
    private static final String KEY_GLASS_RUNTIME_MESSAGE = "glass_runtime_message";
    private static final String KEY_GLASS_WAIT_UNTIL = "glass_wait_until";
    private static final String KEY_GLASS_STATE_SENT_AT = "glass_state_sent_at";
    private static final String KEY_MEMORY_COMPACTED_AT = "memory_compacted_at";
    private static final String KEY_MEMORY_ARCHIVE_VERSION = "memory_archive_version";
    private static final String KEY_GMAIL_LABEL_PERMISSION_REQUESTED =
            "gmail_label_permission_requested";
    private static final String KEY_AMBIENT_RELAY_TRANSCRIPT = "ambient_relay_transcript";
    private static final String KEY_AMBIENT_RELAY_SOURCE = "ambient_relay_source";
    private static final String KEY_AMBIENT_RELAY_ID = "ambient_relay_id";
    private static final String KEY_AMBIENT_RELAY_AT = "ambient_relay_at";
    private static final String KEY_AMBIENT_RELAY_QUEUE = "ambient_relay_queue";
    private static final String KEY_AMBIENT_SOURCE_ACTIVE = "ambient_source_active";
    private static final String KEY_AMBIENT_SOURCE_SEEN_AT = "ambient_source_seen_at";
    private static final String KEY_AMBIENT_CONSUMER_SEEN_AT = "ambient_consumer_seen_at";
    private static final String KEY_MAP_ROUTE_POINTS = "map_route_points";
    private static final String KEY_MAP_ROUTE_MANEUVERS = "map_route_maneuvers";
    private static final String KEY_MAP_ROUTE_DESTINATION = "map_route_destination";
    private static final String KEY_MAP_ROUTE_TIME = "map_route_time";
    private static final String KEY_MAP_ROUTE_ERROR = "map_route_error";
    private static final String KEY_MAP_ROUTE_MODE = "map_route_mode";
    private static final String KEY_MAP_ROUTE_DISTANCE = "map_route_distance";
    private static final String KEY_MAP_ROUTE_DURATION = "map_route_duration";
    private static final String KEY_MAP_ROUTE_DATA_VERSION = "map_route_data_version";
    private static final String KEY_MAP_CURRENT_ROAD = "map_current_road";
    private static final String KEY_MAP_CURRENT_ROAD_TIME = "map_current_road_time";
    private static final String KEY_MAP_CURRENT_ROAD_LATITUDE = "map_current_road_latitude";
    private static final String KEY_MAP_CURRENT_ROAD_LONGITUDE = "map_current_road_longitude";
    private static final String KEY_NAVIGATION_HUD_SUPPRESSED = "navigation_hud_suppressed";
    private static final long MAP_ROUTE_CACHE_MS = 12L * 60L * 60L * 1000L;
    private static final long MAP_ROUTE_PERIODIC_REFRESH_MS = 8L * 60L * 1000L;
    private static final long MAP_ROUTE_REROUTE_COOLDOWN_MS = 60000L;
    private static final long MAP_ROUTE_FAST_REROUTE_COOLDOWN_MS = 120000L;
    private static final long MAP_ROUTE_DEVIATION_CONFIRM_MS = 10000L;
    private static final long MAP_ROUTE_FAST_DEVIATION_CONFIRM_MS = 20000L;
    private static final long MAP_ROAD_REFRESH_MS = 60L * 1000L;
    private static final long MAP_ROAD_CACHE_MS = 10L * 60L * 1000L;
    private static final float MAP_ROAD_CACHE_RADIUS_METERS = 180.0f;
    private static final int MAP_ROUTE_MAX_POINTS = 4096;
    private static final long AMBIENT_CONSUMER_TIMEOUT_MS = 30000L;
    private static final long AMBIENT_RELAY_RETENTION_MS = 180000L;
    private static final int AMBIENT_RELAY_QUEUE_LIMIT = 8;
    private static final int AMBIENT_RELAY_BATCH_CHARS = 2800;
    private static final Object AMBIENT_RELAY_LOCK = new Object();
    private static final List<String> LOGS = new ArrayList<String>();
    private static volatile MainActivity activeActivity;
    private static String pendingCommand = "";
    private static String pendingCustomInstructions = "";
    private static boolean pendingCustomUpdate;
    private static boolean pendingCustomStateRequest;
    private static String pendingCustomStateRequestId = "";
    private static String pendingControl = "";
    private static String glassRuntimeState = "UNKNOWN";
    private static String glassRuntimeMessage = "";
    private static long glassWaitUntilMs;
    private static long glassStateSentAtMs;
    private static long glassContactElapsed,glassStateReceivedElapsed;
    private TextView status;
    private TextView details;
    private TextView glassStateView;
    private TextView logView;
    private TextView customInfo;
    private EditText commandInput;
    private long conversationDraftRevision;
    private boolean recoveryNeedsConfirm;
    private String nativeConversationRequestId="",nativeConversationRequestText="";
    private SharedPreferences.OnSharedPreferenceChangeListener composerReceiptListener;
    private TextView composerReceipts;
    private ImageQuestionComposer imageComposer;
    private ImageReferencePanel imageReferencePanel;
    private long sendReviewDraft=-1,sendReviewAttachments=-1;
    private String imageReferenceDraftKey="",imageReferenceDraftPrefix="",imageReferenceDraftRequestId="";
    private EditText navigationDestinationInput;
    private android.widget.RadioGroup navigationModeButtons;
    private boolean savedNavigationStarting;private String selectedEntryName="",selectedEntryDestination="";
    private Button navigationHudButton;
    private EditText customInput;
    private EditText bridgeTokenInput;
    private LinearLayout customPanel;
    private LinearLayout toolsPanel;
    private ScrollView toolsScroll;
    private ScrollView logScroll;
    private Button toggleCustomButton;
    private Button toolsButton;
    private Button morningCollectionButton;
    private AlertDialog customEditorDialog;
    private boolean customEditorDirty;
    private String customEditorBase = "";
    private String customEditorGlassBase = "";
    private String customEditorRequestId = "";
    private boolean customEditorGlassLoaded;
    private boolean customEditorApplyingRemote;
    private boolean customStateWaiting;
    private static volatile boolean running;
    // The bridge server outlives Activity recreation; its pairing windows must too.
    private static final PairingWindow glassPairingWindow=new PairingWindow();
    private static final PairingWindow pcPairingWindow=new PairingWindow();
    private static ServerSocket serverSocket;
    private final Handler healthHandler = new Handler(Looper.getMainLooper());
    private final Handler weatherHandler = new Handler(Looper.getMainLooper());
    private final Handler glassStateHandler = new Handler(Looper.getMainLooper());
    private volatile boolean weatherRefreshInFlight;
    private volatile boolean navigationRouteFetchInFlight;
    private volatile NavigationRouteDeadline navigationRouteDeadline;
    private boolean navigationRouteTimedOut(){NavigationRouteDeadline d=navigationRouteDeadline;return navigationRouteFetchInFlight&&d!=null&&d.expired();}
    private volatile GoogleRouteCache googleRouteCache;
    private volatile TransitAccess transitAccess;
    private volatile MultimodalJourney multimodalJourney;
    private static final class NavigationStartAck {
        final String id;
        final java.util.concurrent.CountDownLatch done=new java.util.concurrent.CountDownLatch(1);
        boolean routeReady, screenReady; String error=""; volatile long generation=-1; volatile String destination="";
        NavigationStartAck(String id){this.id=id;}
        synchronized void route(long value){if(value!=generation)return;routeReady=true;finish();}
        synchronized void screen(){screenReady=true;finish();}
        synchronized void fail(String message){if(done.getCount()==0)return;error=message==null?"ナビ開始失敗":message;done.countDown();}
        private void finish(){if(routeReady&&screenReady&&error.isEmpty())done.countDown();}
        synchronized JSONObject response() throws Exception {
            return new JSONObject().put("ok",done.getCount()==0&&error.isEmpty()&&routeReady&&screenReady)
                    .put("completed",done.getCount()==0&&error.isEmpty()&&routeReady&&screenReady)
                    .put("id",id).put("error",error.isEmpty()?(done.getCount()==0&&routeReady&&screenReady?"":"ナビ開始タイムアウト"):error);
        }
    }
    private volatile NavigationStartAck navigationStartAck;
    private void failNavigationStart(String reason) { NavigationStartAck ack=navigationStartAck;if(ack!=null)ack.fail(reason); }

    private volatile long googleRouteGeneration;
    private volatile GoogleRouteCache navigationReferenceCache;
    private volatile long navigationCompletedUntil;
    private final NavigationSmoothMetrics navigationSmoothMetrics=new NavigationSmoothMetrics();private final NavigationLatestJob navigationSavedPreviewJob=new NavigationLatestJob();private final NavigationSearchEpoch navigationSavedSearchEpoch=new NavigationSearchEpoch();private AlertDialog navigationLoadingDialog,navigationChoicesDialog,navigationConfirmDialog;private boolean navigationNativeCommitting;private String navigationNativeSearchKey="";
    private volatile JSONObject navigationLastPacket;
    private final NavigationPocketRoute navigationPocketRoute=new NavigationPocketRoute();private TextView navigationRideHeadingLine;private Button navigationConnectionButton;
    private volatile long navigationResumingAt,navigationArrivalPendingAt,navigationArrivalDismissUntil;
    private volatile String navigationArrivalPendingDestination="";
    private boolean sharedChoicesStairs;

    private volatile String navigationCompletedDestination = "";
    private volatile long arrivalCandidateSince;
    private volatile String transitJourneyTarget = "";
    private volatile long transitJourneyTargetUntil;
    private static volatile String confirmedSharedDestination = "";
    private static volatile long confirmedSharedUntil;
    private static volatile boolean confirmedSharedNavigationSeen;
    private static final class GoogleRouteCache {
        final NavigationRouteData data;
        final String destination, mode;
        final String effectiveMode;
        final long generation;
        String scheduledDeparture = "";
        String selectionId="",selectionLabel="",referencePhase="";
        JSONObject phaseOverview;
        final TransitJourney journey;
        final JourneyProgress progress;
        final long time = System.currentTimeMillis();
        GoogleRouteCache(NavigationRouteData data, String destination, String mode, String effectiveMode,
                         TransitJourney journey, long generation) {
            this.data = data; this.destination = destination; this.mode = mode;
            this.effectiveMode = effectiveMode;
            this.journey = journey;
            this.generation = generation;
            this.progress = journey == null ? null : new JourneyProgress(journey);
        }
    }
    private volatile boolean navigationRoadLookupInFlight;
    private volatile long navigationRouteRetryAfterMs;
    private volatile int navigationRouteFailureCount;
    private volatile long navigationRouteDeviationSinceMs;
    private final NavigationDeviation navigationDeviation = new NavigationDeviation();
    private final NavigationWalkProgress navigationWalkProgress=new NavigationWalkProgress();
    private final NavigationProgressLatch navigationProgressLatch=new NavigationProgressLatch();
    private volatile NavigationGeometryCache navigationGeometryCache;
    private final NavigationRouteChange navigationRouteChange=new NavigationRouteChange();
    private volatile double navigationRemainingSeconds=-1,navigationRemainingMetres=-1;
    private volatile long navigationRemainingAt;
    private volatile String navigationChangeReason="経路を再取得",navigationRemainingDestination="",navigationRemainingMode="";

    private volatile long navigationRouteLastRerouteAtMs;
    private final Runnable healthRefresh = new Runnable() {
        @Override public void run() {
            StabilityMetrics.flush(MainActivity.this);ContextSyncPolicy.attempt("STEPS", () -> { refreshHealthConnectSteps(); return true; },
                    false, DailyContextSync.LOG);
            healthHandler.postDelayed(this, 60000L);
        }
    };
    private final Runnable weatherRefresh = new Runnable() {
        @Override public void run() {
            ContextSyncPolicy.attempt("WEATHER", () -> { refreshWeatherAsync(); return true; },
                    false, DailyContextSync.LOG);
            weatherHandler.postDelayed(this, 600000L);
        }
    };
    private final Runnable glassStateRefresh = new Runnable() {
        @Override public void run() {
            refreshGlassStateView();
            ScheduledTransfer.tick(MainActivity.this);
            glassStateHandler.postDelayed(this, 1000L);
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        StabilityJournal.boot(this);
        new Thread(()->{try{ConversationReliability.reconcile(this);}catch(Exception error){android.util.Log.w("LokiRecovery","Saved queue reconciliation unavailable");}},"LokiQueueReconcile").start();
        LocalHealthCheck.start(this,false);
        activeActivity = this;
        ensureBridgeToken();
        try{resumeQueuedPhotoCopy(this,System.currentTimeMillis());}catch(Exception unavailable){Log.w(TAG,"Queued photo copy is retained for retry");}
        ensureConversationMemoryArchive();
        restoreGlassRuntimeState();
        restoreRecentConversationLogs();
        buildUi();
        if(getIntent().getBooleanExtra("openTransferReservation",false)){getIntent().removeExtra("openTransferReservation");new Handler(Looper.getMainLooper()).post(()->{if(!isDestroyed())new MaintenanceDialog(this).schedule();});}
        if(state!=null){imageReferenceDraftRequestId=state.getString("imageReferenceDraftRequestId","");imageReferenceDraftKey=state.getString("imageReferenceDraftKey","");imageReferenceDraftPrefix=state.getString("imageReferenceDraftPrefix","");commandInput.setText(state.getString("conversationDraft",""));imageComposer.restore(state.getBundle("imageComposer"));}
        HirokidLogMonitor.requestPermission(this);
        if(!Settings.canDrawOverlays(this) && !getPreferences().getBoolean("navigation_overlay_prompted",false)) {
            getPreferences().edit().putBoolean("navigation_overlay_prompted",true).apply();
            new Handler(android.os.Looper.getMainLooper()).postDelayed(()-> {if(!isFinishing() && !isDestroyed() && hasWindowFocus())requestNavigationBackgroundPermission();},1500);
        }
        // One-time recheck of the user's existing setup after fixing diagnostic
        // classification. Never runs for a device without a prior manual check.
        final SharedPreferences mapsCheck = getSharedPreferences("loki_maps_secure", MODE_PRIVATE);
        if (mapsCheck.getLong("last_check", 0L) > 0L
                && mapsCheck.getInt("diagnostic_version", 0) < 4) {
            mapsCheck.edit().putInt("diagnostic_version", 4).apply();
            new Thread(new Runnable() {
                @Override public void run() {
                    String result;
                    try { result = GoogleMapsConnectionCheck.verify(MainActivity.this); }
                    catch (Exception ignored) { result = "地図APIの接続確認で通信エラー。キーは保持しています。"; }
                    final String safeResult = result;
                    runOnUiThread(new Runnable() {
                        @Override public void run() { updateStatus("地図API確認結果", safeResult); }
                    });
                }
            }, "MapsSetupRecheck").start();
        }
        startBridgeForegroundService();
        MorningBriefingManager.ensureFreshAsync(this, false);
        if (!getPreferences().getBoolean(KEY_CUSTOM_DIRTY, false)) {
            synchronized (MainActivity.class) {
                pendingCustomStateRequest = true;
            }
        }
        // The bridge must be available even while permission dialogs are still
        // pending. Individual endpoints perform their own permission checks.
        startServer();
        ensureCalendarPermission();
        String oldHealth = getPreferences().getString(KEY_HEALTH_COMPACT, "");
        String savedHealthDate = getPreferences().getString(KEY_HEALTH_DATE, "");
        String today = LocalDate.now(ZoneId.systemDefault()).toString();
        if (oldHealth.startsWith("HEALBE") || !today.equals(savedHealthDate)) {
            getPreferences().edit().remove(KEY_HEALTH_COMPACT).remove(KEY_HEALTH_TIME)
                    .putString(KEY_HEALTH_DATE, today).apply();
        }
        ensureHealthConnectPermission();
        healthHandler.post(healthRefresh);
        glassStateHandler.post(glassStateRefresh);
        weatherHandler.postDelayed(new Runnable() {
            @Override public void run() {
                ensureLocationPermission();
                weatherHandler.post(weatherRefresh);
            }
        }, 1600L);
        handleSharedDestination(getIntent());
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if(intent!=null&&intent.getBooleanExtra("openTransferReservation",false)){intent.removeExtra("openTransferReservation");new MaintenanceDialog(this).schedule();return;}
        handleSharedDestination(intent);
    }

    private void handleSharedDestination(Intent intent) {
        if(imageComposer!=null&&imageComposer.share(intent))return;
        if (intent == null || !Intent.ACTION_SEND.equals(intent.getAction())) return;
        String text = intent.getStringExtra(Intent.EXTRA_TEXT);
        intent.setAction(null); // Do not replay a consumed share after rotation.
        if (text == null || text.length() > 8000) return;
        String candidate = text.replaceAll("https?://\\S+", "").trim();
        final EditText target = new EditText(this);
        target.setSingleLine(true);
        target.setFilters(new InputFilter[]{new InputFilter.LengthFilter(200)});
        target.setHint("施設名または住所（リンクのみの場合は入力）");
        target.setText(candidate.length() <= 200 ? candidate : "");
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL); layout.setPadding(24, 12, 24, 12);
        TextView explanation = new TextView(this);
        explanation.setText("共有内容から目的地を確認してください。短縮リンクだけでは場所を確定できません。ロキが別途計算する経路で、Googleマップの選択経路と異なる場合があります。マップ側で目的地を変更したら再共有してください。");
        layout.addView(explanation); layout.addView(target);
        final android.widget.Spinner mode = new android.widget.Spinner(this);
        mode.setAdapter(new android.widget.ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{"車", "徒歩", "自転車", "公共交通"}));
        layout.addView(mode);
        final AlertDialog dialog = new AlertDialog.Builder(this).setTitle("共有された目的地")
                .setView(layout).setPositiveButton("この目的地でナビ", null).setNegativeButton("キャンセル", null).create();
        dialog.setOnShowListener(new DialogInterface.OnShowListener() { public void onShow(DialogInterface d) {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                String destination = target.getText().toString().trim();
                if (destination.isEmpty() || destination.contains("://")) { target.setError("施設名または住所を確認してください"); return; }
                getPreferences().edit().putString(KEY_MAP_ROUTE_MODE,
                        new String[]{"driving", "walking", "bicycling", "transit"}[mode.getSelectedItemPosition()]).apply();
                navigationDestinationInput.setText(destination);
                if (mode.getSelectedItemPosition() == 0) {
                    try {
                        Class.forName("com.example.rokidgeminisecretary.SdkPhoneBridge")
                                .getMethod("show", android.app.Activity.class, String.class)
                                .invoke(null, MainActivity.this, destination);
                        dialog.dismiss();
                        return;
                    } catch (ClassNotFoundException sdkFreeBuild) {
                        // Preserve the existing Maps flow in SDK-free builds.
                    } catch (Exception failure) {
                        target.setError("車ナビを開けませんでした。もう一度お試しください");
                        return;
                    }
                }
                launchGoogleMapsNavigation();
                confirmedSharedDestination = destination;
                confirmedSharedNavigationSeen = false;
                confirmedSharedUntil = System.currentTimeMillis()
                        + ("transit".equals(navigationMode()) ? MAP_ROUTE_CACHE_MS : 2L * 60L * 60L * 1000L);
                dialog.dismiss();
            }});
        }});
        dialog.show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        JSONObject resumedNavigation=navigationLastPacket;
        if(navigationRideHeadingLine!=null&&resumedNavigation!=null){String heading=resumedNavigation.optString("rideHeading");navigationRideHeadingLine.setText(heading);navigationRideHeadingLine.setVisibility(heading.isEmpty()?View.GONE:View.VISIBLE);}
        refreshCustomInfo();
        inboxSummaryAt=0;refreshInboxSummary();
        updateMorningCollectionButton();
        if (hasLocationPermission()) {
            startBridgeForegroundService();
            weatherHandler.post(new Runnable() {
                @Override public void run() {
                    refreshWeatherAsync();
                }
            });
        }
    }

    private void startBridgeForegroundService() {
        try {
            Intent intent = new Intent(this, BridgeForegroundService.class);
            if (Build.VERSION.SDK_INT >= 26) {
                startForegroundService(intent);
            } else {
                startService(intent);
            }
        } catch (Exception error) {
            Log.w(TAG, "startBridgeForegroundService failed", error);
        }
    }

    @Override
    protected void onDestroy() {
        StabilityJournal.closed(this);disposeNativeNavigationReview();navigationSavedSearchEpoch.cancel();
        speechWarmup.clear();
        if(maintenanceBackup!=null)maintenanceBackup.clear();
        DeviceTuning.restore(this);
        if(composerReceiptListener!=null)getSharedPreferences("loki_web_console",0).unregisterOnSharedPreferenceChangeListener(composerReceiptListener);
        if(imageComposer!=null)imageComposer.close();
        if(generatedImagePanel!=null)generatedImagePanel.close();
        if(generatedVideoPanel!=null)generatedVideoPanel.close();
        if (radioControlsListener != null) getPreferences().unregisterOnSharedPreferenceChangeListener(radioControlsListener);
        healthHandler.removeCallbacks(healthRefresh);
        weatherHandler.removeCallbacksAndMessages(null);
        glassStateHandler.removeCallbacksAndMessages(null);
        // Keep the HTTP bridge owned by the foreground-service process when the
        // activity is backgrounded or removed from Recents. Closing it here
        // made glass voice input silently fall back to Gemini transcription.
        if (activeActivity == this) {
            activeActivity = null;
        }
        super.onDestroy();
    }

    @Override protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);
        if(commandInput!=null)out.putString("conversationDraft",commandInput.getText().toString());
        out.putString("imageReferenceDraftRequestId",imageReferenceDraftRequestId);out.putString("imageReferenceDraftKey",imageReferenceDraftKey);out.putString("imageReferenceDraftPrefix",imageReferenceDraftPrefix);
        if(imageComposer!=null)out.putBundle("imageComposer",imageComposer.save());
    }
    MaintenanceBackupUi maintenanceBackup;
    private NavigationLandmarksUi navigationLandmarksUi;
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(code==NavigationLandmarksUi.PHOTO){if(navigationLandmarksUi!=null)navigationLandmarksUi.result(result,data);return;}
        if(maintenanceBackup!=null&&(code==MaintenanceBackupUi.EXPORT||code==MaintenanceBackupUi.IMPORT)){maintenanceBackup.result(code,result,data);return;}
        if(imageComposer!=null)imageComposer.result(code,result,data);
    }

    private void buildUi() {
        setContentView(getResources().getIdentifier("activity_main", "layout", getPackageName()));
        LinearLayout root = (LinearLayout) findViewById(getResources().getIdentifier("main_content", "id", getPackageName()));
        LinearLayout daily = (LinearLayout) findViewById(getResources().getIdentifier("daily_actions", "id", getPackageName()));
        LinearLayout navigation = (LinearLayout) findViewById(getResources().getIdentifier("navigation_actions", "id", getPackageName()));
        root.removeView(daily); root.removeView(navigation);
        root.setOrientation(LinearLayout.VERTICAL);
        View keyboardSafeArea = (View) root.getParent();
        if(android.os.Build.VERSION.SDK_INT>=30){
            getWindow().setDecorFitsSystemWindows(false);
            android.view.WindowInsetsController bars=getWindow().getInsetsController();
            if(bars!=null)bars.setSystemBarsAppearance(
                android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
        }
        keyboardSafeArea.setOnApplyWindowInsetsListener((view,insets)->{
            if(android.os.Build.VERSION.SDK_INT>=30){
                android.graphics.Insets bars=insets.getInsets(android.view.WindowInsets.Type.systemBars());
                android.graphics.Insets ime=insets.getInsets(android.view.WindowInsets.Type.ime());
                view.setPadding(bars.left,bars.top,bars.right,Math.max(bars.bottom,ime.bottom));
                conversationImeVisible=insets.isVisible(android.view.WindowInsets.Type.ime());
            }else{
                // adjustResize already removes the IME on older Android versions.
                view.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(),insets.getStableInsetBottom());
            }
            updateConversationUtilities();
            return android.os.Build.VERSION.SDK_INT>=30?android.view.WindowInsets.CONSUMED:insets;
        });
        keyboardSafeArea.requestApplyInsets();
        root.addOnLayoutChangeListener((view,l,t,rr,b,ol,ot,or,ob)->{
            if(b-t!=ob-ot)updateConversationUtilities();
        });
        root.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView title = new TextView(this);
        title.setText("電脳秘書ロキ");
        title.setTextSize(18);
        title.setTextColor(Color.BLACK);
        root.addView(title);

        status = new TextView(this);
        status.setTextSize(15);
        status.setTextColor(Color.rgb(30, 120, 30));
        status.setPadding(0, 4, 0, 2);
        root.addView(status);

        details = new TextView(this);
        details.setTextIsSelectable(true);
        details.setTextSize(11);
        details.setTextColor(Color.DKGRAY);
        details.setMaxLines(2);
        root.addView(details);

        glassStateView = new TextView(this);
        glassStateView.setTextSize(14);
        glassStateView.setTextColor(Color.rgb(30, 90, 30));
        glassStateView.setPadding(0, 2, 0, 2);
        glassStateView.setText("グラス: 接続待ち");
        root.addView(glassStateView);
        Button tethering = new Button(this);
        tethering.setText("テザリング設定 / 切替");
        tethering.setMinHeight((int)(48 * getResources().getDisplayMetrics().density));
        tethering.setOnClickListener(view -> TetheringAccess.open(this));
        daily.addView(tethering, new LinearLayout.LayoutParams(-1, -2));
        inboxButton = new Button(this);
        inboxButton.setText("秘書の受信箱（保留案件・引き継ぎ）");
        inboxButton.setOnClickListener(view -> new SecretaryInboxDialog(this).show());
        daily.addView(inboxButton, new LinearLayout.LayoutParams(-1,-2));
        Button updates=new Button(this);updates.setText("アプリ更新・更新前チェック");updates.setOnClickListener(v->LokiUpdateDialog.show(this));daily.addView(updates,new LinearLayout.LayoutParams(-1,-2));
        Button pronunciation=new Button(this);pronunciation.setText("メガネの読み上げ辞書・試聴");pronunciation.setOnClickListener(v->PronunciationDialog.show(this));daily.addView(pronunciation,new LinearLayout.LayoutParams(-1,-2));
        Button referenceSets=new Button(this);referenceSets.setText("仕事・相談ごとの参照セット");referenceSets.setOnClickListener(v->{final String before=commandInput.getText().toString();ReferenceSetsDialog.show(this,text->{Runnable restore=()->{String reason=DraftRestorePolicy.reason(before,commandInput.getText().toString(),imageComposer.attached(),imageComposer.busy());if(!reason.isEmpty()){android.widget.Toast.makeText(this,reason,1).show();return;}homeSpeak();commandInput.setText(text);commandInput.requestFocus();};if(!before.isEmpty())new AlertDialog.Builder(this).setMessage("入力中の文章を参照セットの下書きへ置き換えますか？").setPositiveButton("置き換える",(d,w)->restore.run()).setNegativeButton("戻る",null).show();else restore.run();});});daily.addView(referenceSets,new LinearLayout.LayoutParams(-1,-2));
        Button workspace=new Button(this);workspace.setText("会話の参照先・予約候補・認識文");workspace.setOnClickListener(v->new ConversationWorkspaceDialog(this).show());daily.addView(workspace,new LinearLayout.LayoutParams(-1,-2));Button quiet=new Button(this);quiet.setText("グラスの静かな時間");quiet.setOnClickListener(v->{JSONObject quietState=ConversationWorkspace.snapshot(this);if(!quietState.optBoolean("connected")){updateStatus("グラスの状態を確認できません","接続して開き直してください");return;}QuietHoursDialog.show(this,quietState.optJSONObject("quiet")==null?new JSONObject():quietState.optJSONObject("quiet"),config->{try{ConversationWorkspace.submit(this,new JSONObject().put("requestId",java.util.UUID.randomUUID().toString()).put("action","quiet_config").put("baseRevision",config.getLong("baseRevision")).put("config",QuietHoursPolicy.checked(config)));updateStatus("静かな時間の設定を送信待ち","反映後、開き直して確認してください");}catch(Exception e){throw new IllegalArgumentException("設定を送れません。接続・状態を確認してください");}});});daily.addView(quiet,new LinearLayout.LayoutParams(-1,-2));Button records=new Button(this);records.setText("記録の横断検索・読み取り訂正");records.setOnClickListener(v->UnifiedRecordsDialog.show(this));daily.addView(records,new LinearLayout.LayoutParams(-1,-2));Button departure=new Button(this);departure.setText("出発前チェック（端末内の状態）");departure.setOnClickListener(v->DepartureDialog.show(this));daily.addView(departure,new LinearLayout.LayoutParams(-1,-2));Button tuning=new Button(this);tuning.setText("このスマホの音量・負荷・設定取り消し");tuning.setOnClickListener(v->DeviceTuning.show(this,()->refreshLogs()));daily.addView(tuning,new LinearLayout.LayoutParams(-1,-2));Button maintenance=new Button(this);maintenance.setText("日常操作・更新前チェック・バックアップ");maintenance.setOnClickListener(v->new MaintenanceDialog(this).show());daily.addView(maintenance,new LinearLayout.LayoutParams(-1,-2));Button quickMaintenance=new Button(this);quickMaintenance.setText("よく使う操作を開く");quickMaintenance.setOnClickListener(v->new MaintenanceDialog(this).shortcut());daily.addView(quickMaintenance,new LinearLayout.LayoutParams(-1,-2));Button reliability=new Button(this);reliability.setText("保存・復元・中止・端末権限・日次振り返り");reliability.setOnClickListener(v->new ReliabilityDialog(this).show());daily.addView(reliability,new LinearLayout.LayoutParams(-1,-2));Button assistantReview=new Button(this);assistantReview.setText("ロキの状態・回答診断・メモ・会話の続き");assistantReview.setOnClickListener(v->AssistantReviewDialog.show(this));daily.addView(assistantReview,new LinearLayout.LayoutParams(-1,-2));Button operations=new Button(this);operations.setText("依頼・転送・動作チェック");operations.setOnClickListener(v->OperationOverviewDialog.show(this));daily.addView(operations,new LinearLayout.LayoutParams(-1,-2));
        Button memoryManager = new Button(this);
        memoryManager.setText("記憶マネージャー（メモ一覧）");
        memoryManager.setOnClickListener(view -> new MemoryManagerDialog(this).show());
        daily.addView(memoryManager, new LinearLayout.LayoutParams(-1, -2));
        Button photos=new Button(this);photos.setText("記録写真（KEEP・連続撮影）");
        photos.setOnClickListener(v -> startActivity(new Intent(this,RecorderGalleryActivity.class)));
        daily.addView(photos,new LinearLayout.LayoutParams(-1,-2));
        Button webConsole=new Button(this);webConsole.setText("PC・タブレットで写真・会話を共有");
        webConsole.setOnClickListener(v -> LokiWebConsole.show(this,getWifiIp()));
        daily.addView(webConsole,new LinearLayout.LayoutParams(-1,-2));

        Button notificationAccess = new Button(this);
        notificationAccess.setText("MAIL");
        notificationAccess.setTextSize(12);
        notificationAccess.setMinHeight(0);
        notificationAccess.setPadding(4, 0, 4, 0);
        notificationAccess.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
            }
        });

        speechTranscriptView=new TextView(this);speechTranscriptView.setTextSize(12);speechTranscriptView.setTextColor(Color.LTGRAY);
        speechTranscriptView.setMaxLines(3);speechTranscriptView.setEllipsize(android.text.TextUtils.TruncateAt.END);speechTranscriptView.setVisibility(View.GONE);
        speechTranscriptView.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("音声認識した全文").setMessage(lastSpeechTranscript)
            .setPositiveButton("入力欄で修正",(d,w)->{commandInput.setText(lastSpeechTranscript);commandInput.requestFocus();})
            .setNegativeButton("閉じる",null).show());
        root.addView(speechTranscriptView,new LinearLayout.LayoutParams(-1,-2));
        imageReferencePanel=new ImageReferencePanel(this,(text,key)->{
            if(imageComposer!=null&&imageComposer.attached()){updateStatus("送信前の添付があります","添付を外してから参照を選んでください");return;}
            final String before=commandInput.getText().toString();final boolean keep=ReferenceDraftPolicy.bound(before,imageReferenceDraftPrefix)&&!imageReferenceDraftKey.isEmpty();
            final String replacement;try{replacement=ReferenceDraftPolicy.retarget(before,keep?imageReferenceDraftPrefix:"",text,2800);}catch(Exception tooLong){updateStatus("参照を変更していません",tooLong.getMessage());return;}
            Runnable fill=()->{if(!commandInput.getText().toString().equals(before)){updateStatus("下書きが変わっています","入力は上書きしていません。参照を選び直してください。");return;}commandInput.setText(replacement);imageReferenceDraftKey=key;imageReferenceDraftPrefix=text;imageReferenceDraftRequestId=java.util.UUID.randomUUID().toString();commandInput.requestFocus();};
            if(commandInput.length()>0)new AlertDialog.Builder(this).setMessage(keep?"書いた質問を残して、選んだ添付へ参照先を変更しますか？ 自動送信はしません。":"入力中の文章を、画像への質問の書き出しへ置き換えますか？").setPositiveButton(keep?"本文を残して変更":"置き換える",(d,w)->fill.run()).setNegativeButton("戻る",null).show();else fill.run();
        });
        root.addView(imageReferencePanel.view(),new LinearLayout.LayoutParams(-1,-2));
        commandInput = new EditText(this);
        commandInput.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void onTextChanged(CharSequence s,int start,int before,int count){conversationDraftRevision++;}public void afterTextChanged(android.text.Editable s){}});
        commandInput.setSingleLine(false);
        commandInput.setFilters(new InputFilter[]{new InputFilter.LengthFilter(MAX_COMMAND_CHARS)});
        commandInput.setMinLines(1);
        commandInput.setMaxLines(2);
        commandInput.setHint("スマホからグラスへ質問");
        commandInput.setTextSize(14);
        root.addView(commandInput);

        LinearLayout actionRow = new LinearLayout(this);
        conversationActions = actionRow;
        actionRow.setOrientation(LinearLayout.HORIZONTAL);

        Button sendCommand = new Button(this);
        sendCommand.setText("送信");
        imageComposer=new ImageQuestionComposer(this,()->{
            boolean attached=imageComposer!=null&&imageComposer.attached();
            sendCommand.setText(attached?"画像と質問を送信":"送信");
            sendCommand.setEnabled(imageComposer==null||!imageComposer.busy());
            if(attached&&utilityToggle!=null)utilityToggle.setText("添付あり ▾");

        });
        imageComposer.followUpPicker(()->PhotoFollowUpDialog.show(this,id->preparePhotoFollowUp(id)));
        sendCommand.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                if(recoveryNeedsConfirm){new AlertDialog.Builder(MainActivity.this).setMessage("前の依頼が実行済み・処理中の可能性があります。履歴と送信状況を確認しましたか？ 新しい依頼として送ると、予定登録や生成が重複する場合があります。").setPositiveButton("確認した・新しく送る",(d,w)->{recoveryNeedsConfirm=false;sendCommand.performClick();}).setNegativeButton("戻る",null).show();return;}
                String text = commandInput.getText().toString().trim();
                if(!text.equals(nativeConversationRequestText)||nativeConversationRequestId.isEmpty()){nativeConversationRequestId=java.util.UUID.randomUUID().toString();nativeConversationRequestText=text;}
                if(!imageReferenceDraftKey.isEmpty()){
                    if(!text.startsWith(imageReferenceDraftPrefix)){imageReferenceDraftKey="";imageReferenceDraftPrefix="";}
                    else if((imageComposer!=null&&imageComposer.attached())||!ImageReferenceSummary.matchesKey(imageReferenceDraftKey,ImageReferenceStore.view(MainActivity.this))){updateStatus("参照が更新・失効しています","本文は残しています。最新の参照を選び直してください。まだ送信していません。");return;}
                }
                if(!imageReferenceDraftKey.isEmpty()&&(MediaGenerationContext.video(MainActivity.this,text)||ImageGeneration.handles(MainActivity.this,text))){updateStatus("参照付きの質問です","生成する場合は質問の書き出しを消して新しく依頼してください。まだ送信していません。");return;}
                if(imageComposer!=null&&imageComposer.busy()){updateStatus("添付の準備中です","準備完了後に送信してください");return;}
                try{JSONObject preview=SubmissionReview.preview(MainActivity.this,new JSONObject().put("message",text).put("hasImage",imageComposer!=null&&imageComposer.attached()).put("imageBytes",imageComposer==null?0:imageComposer.reviewBytes()).put("imageCount",imageComposer==null?0:imageComposer.reviewImageCount()));if(preview.optBoolean("requiresReview")&&(sendReviewDraft!=conversationDraftRevision||sendReviewAttachments!=(imageComposer==null?0:imageComposer.revision()))){final long reviewDraft=conversationDraftRevision,reviewAttachments=imageComposer==null?0:imageComposer.revision();new AlertDialog.Builder(MainActivity.this).setTitle("AIへの送信内容").setMessage(preview.optString("message")).setPositiveButton("確認して送信",(d,w)->{if(reviewDraft!=conversationDraftRevision||reviewAttachments!=(imageComposer==null?0:imageComposer.revision())){updateStatus("入力が変わりました","内容を確認して送信し直してください。まだ送信していません");return;}sendReviewDraft=reviewDraft;sendReviewAttachments=reviewAttachments;sendCommand.performClick();}).setNegativeButton("戻る",null).show();return;}}catch(Exception invalid){updateStatus("送信範囲を確認できません",invalid.getMessage());return;}sendReviewDraft=sendReviewAttachments=-1;
                final String submittedDraft=commandInput.getText().toString();final long submittedDraftRevision=conversationDraftRevision;
                if(imageComposer.submit(text,()->completeSubmittedImageDraft(submittedDraft,submittedDraftRevision)))return;
                if (text.length() == 0) {
                    return;
                }
                if(MediaGenerationContext.video(MainActivity.this,text)){try{saveNativeGenerationRecovery(text);VideoGeneration.enqueue(MainActivity.this,nativeConversationRequestId,text,null,"");commandInput.setText("");nativeConversationRequestId="";nativeConversationRequestText="";updateStatus("動画生成を受け付けました","会話を続けられます。生成動画一覧で進捗・結果を確認できます");}catch(Exception e){updateStatus("動画生成を受け付けられません",e.getMessage());}return;}
                if(ImageGeneration.handles(MainActivity.this,text)){try{saveNativeGenerationRecovery(text);ImageGeneration.enqueue(MainActivity.this,nativeConversationRequestId,text,null,"");commandInput.setText("");nativeConversationRequestId="";nativeConversationRequestText="";updateStatus("画像生成を受け付けました","生成画像一覧で進捗・結果を確認できます");}catch(Exception e){updateStatus("画像生成を受け付けられません",e.getMessage());}return;}
                // Use the same persistent queue as background/Codex commands.
                // This makes a foreground send observable in logs and prevents
                // an activity recreation from losing the command before the
                // glasses complete their next poll.
                boolean queued;
                try{if(!text.equals(nativeConversationRequestText)||nativeConversationRequestId.isEmpty()){nativeConversationRequestId=java.util.UUID.randomUUID().toString();nativeConversationRequestText=text;}queued=LokiWebConsole.queueReferenceConversation(MainActivity.this,!imageReferenceDraftKey.isEmpty()?imageReferenceDraftRequestId:nativeConversationRequestId,text,imageReferenceDraftKey);}catch(Exception e){updateStatus("送信を確認できません",e.getMessage());return;}
                if (!queued) {
                    updateStatus("送信失敗", "入力を命令キューへ保存できませんでした");
                    return;
                }
                nativeConversationRequestId="";nativeConversationRequestText="";
                addAiLog("ユーザー: " + text);
                updateStatus("送信待ち", "グラスが受け取るまで保持します: " + shortText(text, 80));
                commandInput.setText("");
            }
        });
        actionRow.addView(sendCommand, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button recovery=new Button(this);recovery.setText("送信状況");recovery.setOnClickListener(v->QueuedConversationDialog.show(this,()->showConversationRecovery()));actionRow.addView(recovery,new LinearLayout.LayoutParams(0,-2,1));
        toggleCustomButton = new Button(this);
        toggleCustomButton.setText("カスタム情報");
        toggleCustomButton.setTextSize(12);
        toggleCustomButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                showCustomEditorDialog();
            }
        });
        actionRow.addView(toggleCustomButton, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        customPanel = new LinearLayout(this);
        customPanel.setOrientation(LinearLayout.VERTICAL);
        customPanel.setVisibility(View.GONE);

        customInfo = new TextView(this);
        customInfo.setTextSize(12);
        customInfo.setTextColor(Color.DKGRAY);
        customInfo.setPadding(0, 6, 0, 4);
        customInfo.setTextIsSelectable(true);
        customPanel.addView(customInfo);

        customInput = new EditText(this);
        customInput.setSingleLine(false);
        customInput.setMinLines(2);
        customInput.setMaxLines(10);
        customInput.setHint("グラスのGeminiへ渡すカスタム指示");
        customInput.setText(getPreferences().getString(KEY_CUSTOM, ""));
        customInput.setTextSize(14);
        customPanel.addView(customInput);

        bridgeTokenInput = new EditText(this);
        bridgeTokenInput.setSingleLine(true);
        bridgeTokenInput.setHint("グラス連携トークン");
        bridgeTokenInput.setText(getPreferences().getString(KEY_BRIDGE_TOKEN, ""));
        bridgeTokenInput.setTextSize(14);
        bridgeTokenInput.setVisibility(View.GONE);
        customPanel.addView(bridgeTokenInput);

        Button pairGlass = new Button(this);
        pairGlass.setText("グラスをペアリング（60秒）");
        pairGlass.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                beginGlassPairing();
            }
        });
        customPanel.addView(pairGlass);

        Button sendCustom = new Button(this);
        sendCustom.setText("保存してグラスへ同期");
        sendCustom.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                saveCustomInstructionsFromPhone(customInput.getText().toString());
            }
        });
        customPanel.addView(sendCustom);
        // The editor dialog is the single entry point; this legacy inline panel
        // would otherwise consume space and offer a second, stale copy of the text.

        Button clearLogs = new Button(this);
        clearLogs.setText("削除");
        clearLogs.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                clearConversationLogs();
            }
        });
        actionRow.addView(clearLogs, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        clearLogs.setVisibility(View.GONE);

        Button stopButton = new Button(this);
        stopButton.setText("停止");
        stopButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                synchronized (MainActivity.class) {
                    pendingControl = "stop";
                    pendingCommand = "";
                    persistPendingCommandsLocked(getPreferences(), new ArrayList<String>());
                }
                addAiLog("操作: 停止 / 次の会話へ");
            }
        });
        actionRow.addView(stopButton, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        toolsButton = new Button(this);
        toolsButton.setText("設定・接続 ▾");
        toolsButton.setTextSize(12);
        toolsButton.setMinHeight(0);
        toolsButton.setPadding(4, 0, 4, 0);
        toolsButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                boolean show = toolsScroll.getVisibility() != View.VISIBLE;
                toolsScroll.setVisibility(show ? View.VISIBLE : View.GONE);

                if (customPanel != null && !show) {
                    customPanel.setVisibility(View.GONE);
                }
                toolsButton.setText(show ? "設定・接続 ▴" : "設定・接続 ▾");
            }
        });

        root.addView(actionRow);
        // Keep conversation controls ahead of utilities as new features are added.
        commandInput.setOnFocusChangeListener((view, focused) -> {
            if (focused) view.post(this::revealConversationComposer);
        });
        root.addOnLayoutChangeListener((view,l,t,r,b,ol,ot,or,ob)-> {
            if(commandInput.hasFocus() && (b-t!=ob-ot || r-l!=or-ol))view.post(this::revealConversationComposer);
        });
        root.addView(daily);
        root.addView(navigation);
        android.widget.Switch radioSwitch = new android.widget.Switch(this);
        radioSwitch.setText("電脳ラジオモード");
        radioSwitch.setChecked(getPreferences().getBoolean(RadioModeManager.ENABLED, false));
        root.addView(radioSwitch);
        android.widget.Spinner radioMode = new android.widget.Spinner(this);
        radioMode.setAdapter(new android.widget.ArrayAdapter<String>(this,
                android.R.layout.simple_spinner_dropdown_item, TopicMode.LABELS));
        String savedMode = TopicMode.normalize(getPreferences().getString(RadioModeManager.MODE, "scheduled"));
        for (int i = 0; i < TopicMode.IDS.length; i++) if (TopicMode.IDS[i].equals(savedMode)) radioMode.setSelection(i);
        root.addView(radioMode);
        android.widget.Spinner radioFrequency = new android.widget.Spinner(this);
        final int[] radioMinutes = {3, 10, 30};
        radioFrequency.setAdapter(new android.widget.ArrayAdapter<String>(this,
                android.R.layout.simple_spinner_dropdown_item,
                new String[]{"多め（約3分）", "普通（約10分）", "少なめ（約30分）"}));
        int savedRadioMinutes = RadioModeManager.minutes(getPreferences().getInt(RadioModeManager.MINUTES, 10));
        radioFrequency.setSelection(savedRadioMinutes == 3 ? 0 : savedRadioMinutes == 30 ? 2 : 1);
        radioFrequency.setEnabled(radioSwitch.isChecked() && "scheduled".equals(savedMode));
        root.addView(radioFrequency);
        TextView radioHelp = new TextView(this);
        radioHelp.setText("定期TOPICは3/10/30分間隔。音・カメラモードは周囲の音・画像をGeminiへ送ります。KEEP中の画像は直近の保存写真を縮小して使い、記録を優先します。折り畳んでもTOPICは継続します。");
        radioHelp.setTextSize(12);
        root.addView(radioHelp);
        radioSwitch.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(android.widget.CompoundButton button, boolean enabled) {
                if (syncingRadioControls) return;
                getPreferences().edit().putBoolean(RadioModeManager.ENABLED, enabled)
                        .putLong(RadioModeManager.REVISION, System.currentTimeMillis()).apply();
                radioFrequency.setEnabled(enabled && "scheduled".equals(getPreferences().getString(RadioModeManager.MODE, "scheduled")));
                if (enabled) {
                    try { new DynamicMemorySync(MainActivity.this).refresh(); } catch (Exception ignored) {}
                    startBridgeForegroundService();
                }
            }
        });
        radioMode.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                if (syncingRadioControls) return;
                String mode = TopicMode.IDS[position];
                if (!mode.equals(getPreferences().getString(RadioModeManager.MODE, "scheduled")))
                    getPreferences().edit().putString(RadioModeManager.MODE, mode)
                            .putLong(RadioModeManager.REVISION, System.currentTimeMillis()).apply();
                radioFrequency.setEnabled(radioSwitch.isChecked() && "scheduled".equals(mode));
            }
            public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        });
        radioFrequency.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                if (syncingRadioControls) return;
                int minutes = radioMinutes[position];
                if (minutes != getPreferences().getInt(RadioModeManager.MINUTES, 10))
                    getPreferences().edit().putInt(RadioModeManager.MINUTES, minutes)
                            .putLong(RadioModeManager.REVISION, System.currentTimeMillis()).apply();
            }
            public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        });
        if (radioControlsListener != null) getPreferences().unregisterOnSharedPreferenceChangeListener(radioControlsListener);
        radioControlsListener = (preferences, key) -> {
            // Android may report null for an all-preferences invalidation.
            if (key != null && !key.startsWith("radio_")) return;
            runOnUiThread(() -> {
                syncingRadioControls = true;
                try {
                    radioSwitch.setChecked(preferences.getBoolean(RadioModeManager.ENABLED, false));
                    String mode = TopicMode.normalize(preferences.getString(RadioModeManager.MODE, "scheduled"));
                    for (int i = 0; i < TopicMode.IDS.length; i++) if (TopicMode.IDS[i].equals(mode)) radioMode.setSelection(i);
                    int minutes = RadioModeManager.minutes(preferences.getInt(RadioModeManager.MINUTES, 10));
                    radioFrequency.setSelection(minutes == 3 ? 0 : minutes == 30 ? 2 : 1);
                    radioFrequency.setEnabled(radioSwitch.isChecked() && "scheduled".equals(mode));
                } finally { syncingRadioControls = false; }
            });
        };
        getPreferences().registerOnSharedPreferenceChangeListener(radioControlsListener);
        Button geminiSettings = new Button(this);
        geminiSettings.setText("Gemini APIキー設定");
        geminiSettings.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showGeminiKeySettings(); }
        });

        toolsPanel = new LinearLayout(this);
        toolsPanel.setOrientation(LinearLayout.VERTICAL);
        toolsPanel.addView(geminiSettings);

        LinearLayout miscRow = new LinearLayout(this);
        miscRow.setOrientation(LinearLayout.HORIZONTAL);

        Button customTool = new Button(this);
        customTool.setText("指示");
        customTool.setTextSize(12);
        customTool.setMinHeight(0);
        customTool.setPadding(4, 0, 4, 0);
        customTool.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                boolean show = customPanel.getVisibility() != View.VISIBLE;
                customPanel.setVisibility(show ? View.VISIBLE : View.GONE);
            }
        });
        miscRow.addView(customTool, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        customTool.setVisibility(View.GONE);

        Button clearTool = new Button(this);
        clearTool.setText("削除");
        clearTool.setTextSize(12);
        clearTool.setMinHeight(0);
        clearTool.setPadding(4, 0, 4, 0);
        clearTool.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                clearConversationLogs();
            }
        });
        miscRow.addView(clearTool, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        toolsPanel.addView(miscRow);

        LinearLayout proRow = new LinearLayout(this);
        proRow.setOrientation(LinearLayout.HORIZONTAL);

        proRow.addView(notificationAccess, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button audioSourcePair = new Button(this);
        audioSourcePair.setText("音声PAIR");
        audioSourcePair.setTextSize(12);
        audioSourcePair.setMinHeight(0);
        audioSourcePair.setPadding(4, 0, 4, 0);
        audioSourcePair.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                beginAudioSourcePairing();
            }
        });
        proRow.addView(audioSourcePair, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        morningCollectionButton = new Button(this);
        morningCollectionButton.setTextSize(12);
        morningCollectionButton.setMinHeight(0);
        morningCollectionButton.setPadding(4, 0, 4, 0);
        morningCollectionButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                boolean enabled = !MorningBriefingManager.isCollectionEnabled(
                        MainActivity.this);
                MorningBriefingManager.setCollectionEnabled(MainActivity.this, enabled);
                updateMorningCollectionButton();
                updateStatus(enabled ? "\u30c8\u30d4\u30c3\u30af\u66f4\u65b0 ON"
                                : "\u30c8\u30d4\u30c3\u30af\u66f4\u65b0 OFF",
                        enabled
                                ? "7\u6642\u30fb12\u6642\u30fb17\u6642\u30fb21\u6642\u306e4\u56de\u3001\u65b0\u7740\u60c5\u5831\u3092\u66f4\u65b0\u3057\u307e\u3059\u3002"
                                : "\u6b21\u56de\u4ee5\u964d\u306e\u81ea\u52d5\u53ce\u96c6\u3092\u505c\u6b62\u3057\u307e\u3057\u305f\u3002");
            }
        });
        updateMorningCollectionButton();
        proRow.addView(morningCollectionButton, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button proactiveOn = new Button(this);
        proactiveOn.setVisibility(View.GONE);
        proactiveOn.setText("PRO ON");
        proactiveOn.setTextSize(12);
        proactiveOn.setMinHeight(0);
        proactiveOn.setPadding(4, 0, 4, 0);
        proactiveOn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                synchronized (MainActivity.class) {
                    pendingControl = "pro_on";
                }
                addAiLog("操作: PRO ON");
            }
        });
        proRow.addView(proactiveOn, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button proactiveOff = new Button(this);
        proactiveOff.setVisibility(View.GONE);
        proactiveOff.setText("PRO OFF");
        proactiveOff.setTextSize(12);
        proactiveOff.setMinHeight(0);
        proactiveOff.setPadding(4, 0, 4, 0);
        proactiveOff.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                synchronized (MainActivity.class) {
                    pendingControl = "pro_off";
                }
                addAiLog("操作: PRO OFF");
            }
        });
        proRow.addView(proactiveOff, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        toolsPanel.addView(proRow);

        LinearLayout wifiRow = new LinearLayout(this);
        wifiRow.setOrientation(LinearLayout.HORIZONTAL);

        Button wifiOn = new Button(this);
        wifiOn.setText("WiFi ON");
        wifiOn.setTextSize(12);
        wifiOn.setMinHeight(0);
        wifiOn.setPadding(4, 0, 4, 0);
        wifiOn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                sendControl("wifi_on", "グラスWiFi ON");
            }
        });
        wifiRow.addView(wifiOn, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button wifiReconnect = new Button(this);
        wifiReconnect.setText("再接続");
        wifiReconnect.setTextSize(12);
        wifiReconnect.setMinHeight(0);
        wifiReconnect.setPadding(4, 0, 4, 0);
        wifiReconnect.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                sendControl("wifi_reconnect", "グラスWiFi再接続");
            }
        });
        wifiRow.addView(wifiReconnect, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button wifiStatus = new Button(this);
        wifiStatus.setText("状態");
        wifiStatus.setTextSize(12);
        wifiStatus.setMinHeight(0);
        wifiStatus.setPadding(4, 0, 4, 0);
        wifiStatus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                sendControl("wifi_status", "グラスWiFi状態確認");
            }
        });
        wifiRow.addView(wifiStatus, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        toolsPanel.addView(wifiRow);

        navigationDestinationInput = new EditText(this);
        navigationDestinationInput.setSingleLine(true);
        navigationDestinationInput.setHint("Googleマップの目的地");
        navigationDestinationInput.setTextSize(14);
        navigationDestinationInput.setMinHeight(0);
        navigationDestinationInput.setPadding(8, 2, 8, 2);
        navigationDestinationInput.setText(
                getPreferences().getString(KEY_MAP_ROUTE_DESTINATION, ""));
        navigationDestinationInput.setSelectAllOnFocus(true);
        navigationDestinationInput.addTextChangedListener(new TextWatcher(){String before="";public void beforeTextChanged(CharSequence t,int start,int count,int after){before=t.toString();}public void onTextChanged(CharSequence t,int start,int beforeCount,int count){if(!destinationRestoring&&!before.equals(t.toString())){long editAt=android.os.SystemClock.elapsedRealtime();if(destinationUndoAfter==null||editAt-destinationEditAt>1500)destinationUndoBefore=before;destinationUndoAfter=t.toString();destinationEditAt=editAt;}}public void afterTextChanged(Editable e){}});

        LinearLayout destinationRow = new LinearLayout(this);
        destinationRow.setOrientation(LinearLayout.HORIZONTAL);
        destinationRow.addView(navigationDestinationInput,
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        Button clearDestination = new Button(this);
        clearDestination.setText("×");
        clearDestination.setContentDescription("目的地を全消去");
        clearDestination.setMinWidth(0); clearDestination.setMinHeight(0);
        clearDestination.setOnClickListener(view -> {
            navigationDestinationInput.setText("");
            navigationDestinationInput.requestFocus();
        });
        destinationRow.addView(clearDestination, new LinearLayout.LayoutParams(
                (int)(48 * getResources().getDisplayMetrics().density), LinearLayout.LayoutParams.WRAP_CONTENT));
        navigation.addView(destinationRow);
        Button undoDestination=new Button(this);undoDestination.setText("目的地入力を戻す");undoDestination.setOnClickListener(v->updateStatus("目的地入力",undoDestinationDraft()));navigation.addView(undoDestination);

        Button entrance=new Button(this);entrance.setText("駅の出口・施設の入口を選ぶ");entrance.setOnClickListener(v->{final String before=navigationDestinationInput.getText().toString();NavigationEntranceDialog.show(this,before,(label,address)->{if(!before.equals(navigationDestinationInput.getText().toString())){updateStatus("目的地を保持しました","検索中に目的地が変わりました。入口を選び直してください");return;}GoogleNavigationClient.rememberDestination(label,address);stagedNavigationRoute=null;stagedNavigationDestination="";navigationDestinationInput.setTag(null);navigationDestinationInput.setText(label);selectedEntryName=label;selectedEntryDestination=label;updateStatus("入口・出口を設定","選んだ地点が目的地です。MAPナビ開始で経路を確認してください。建物内の経路は案内しません。");});});navigation.addView(entrance);
        LinearLayout presetRow = new LinearLayout(this);
        for (String kind : new String[]{"home", "work"}) {
            Button preset = new Button(this);
            preset.setText("home".equals(kind) ? "自宅" : "勤務先");
            preset.setOnClickListener(view -> useDestinationPreset(kind));
            preset.setOnLongClickListener(view -> { showDestinationPresetRegistration(kind); return true; });
            presetRow.addView(preset, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        }
        Button favorites = new Button(this);
        favorites.setText("登録地点");
        favorites.setOnClickListener(view -> showFavoriteDestinations(false));
        presetRow.addView(favorites, new LinearLayout.LayoutParams(0, -2, 1f));
        Button manageFavorites = new Button(this);
        manageFavorites.setText("登録地点の管理");
        manageFavorites.setOnClickListener(view -> showFavoriteDestinations(true));
        navigation.addView(manageFavorites);
        Button registerPreset = new Button(this);
        registerPreset.setText("地点を登録");
        registerPreset.setOnClickListener(view -> new AlertDialog.Builder(this).setTitle("登録先")
                .setItems(new String[]{"自宅", "勤務先"}, (dialog, which) ->
                        showDestinationPresetRegistration(which == 0 ? "home" : "work")).show());
        presetRow.addView(registerPreset, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        navigation.addView(presetRow);

        LinearLayout navigationRow = new LinearLayout(this);
        navigationRow.setOrientation(LinearLayout.HORIZONTAL);

        android.widget.RadioGroup modes = new android.widget.RadioGroup(this);
        navigationModeButtons=modes;
        modes.setOrientation(LinearLayout.HORIZONTAL);
        for (String mode : new String[]{"driving", "walking", "bicycling", "transit"}) {
            android.widget.RadioButton choice = new android.widget.RadioButton(this);
            choice.setId(View.generateViewId());
            choice.setText(navigationModeLabel(mode));
            choice.setTag(mode);
            choice.setTextSize(12);
            modes.addView(choice, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            choice.setChecked(mode.equals(navigationMode()));
        }
        modes.setOnCheckedChangeListener((group, id) -> {
            View selected = group.findViewById(id);
            if (selected == null) return;
            String mode = (String) selected.getTag();
            getPreferences().edit().putString(KEY_MAP_ROUTE_MODE, mode).apply();
            Log.d("LokiGoogleNav", "mode_selected=" + mode);
        });
        navigation.addView(modes);
        final LinearLayout mileOptions = new LinearLayout(this);
        mileOptions.setOrientation(LinearLayout.VERTICAL);
        for (String key : new String[]{"transit_access_mode", "transit_egress_mode"}) {
            boolean access = "transit_access_mode".equals(key);
            android.widget.RadioGroup group = new android.widget.RadioGroup(this);
            group.setOrientation(LinearLayout.HORIZONTAL);
            TextView label = new TextView(this);
            label.setText(access ? "乗車地点まで（駅・バス乗場）" : "降りてから"); mileOptions.addView(label);
            for (String mode : new String[]{"walking", "bicycling"}) {
                android.widget.RadioButton item = new android.widget.RadioButton(this);
                item.setId(View.generateViewId()); item.setText("walking".equals(mode) ? "徒歩" : "自転車");
                item.setTag(mode); group.addView(item);
                item.setChecked(mode.equals(getPreferences().getString(key,"walking")));
            }
            group.setOnCheckedChangeListener((g,id) -> getPreferences().edit()
                    .putString(key,(String)g.findViewById(id).getTag()).apply());
            mileOptions.addView(group);
        }
        for (String action : new String[]{"board", "alight"}) {
            Button button = new Button(this);
            button.setText("board".equals(action) ? "乗車した（電車・バス）" : "降車した（電車・バス）");
            button.setOnClickListener(v -> {if("board".equals(action)){showPhoneBoardingChoices();return;}android.widget.Toast.makeText(this, advanceMultimodal(action)
                    ? "選択経路の次の区間を準備中" : "この操作は現在の区間では使えません", android.widget.Toast.LENGTH_SHORT).show();});
            mileOptions.addView(button);
        }
        Button busSearch=new Button(this);busSearch.setText("バス中心で経路を検索");busSearch.setOnClickListener(v->showSharedNavigationRouteChoices(true,true));mileOptions.addView(busSearch);
        mileOptions.setVisibility("transit".equals(navigationMode()) ? View.VISIBLE : View.GONE);
        modes.setOnCheckedChangeListener((group,id) -> {
            View selected=group.findViewById(id); if(selected==null)return;
            String mode=(String)selected.getTag(); getPreferences().edit().putString(KEY_MAP_ROUTE_MODE,mode).apply();
            mileOptions.setVisibility("transit".equals(mode) ? View.VISIBLE : View.GONE);
        });
        navigation.addView(mileOptions);

        Button startNavigation = new Button(this);
        startNavigation.setText("MAPナビ開始");
        startNavigation.setTextSize(12);
        startNavigation.setMinHeight(0);
        startNavigation.setPadding(4, 0, 4, 0);
        startNavigation.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                if (!prepareNavigationUiSelection()) return;
                android.widget.Toast.makeText(MainActivity.this,"ルート検索中…",android.widget.Toast.LENGTH_SHORT).show();
                launchGoogleMapsNavigation();
            }
        });
        navigationRow.addView(startNavigation, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        navigationHudButton = new Button(this);
        navigationHudButton.setTextSize(12);
        navigationHudButton.setMinHeight(0);
        navigationHudButton.setPadding(4, 0, 4, 0);
        navigationHudButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                boolean suppressed = !isNavigationHudSuppressed();
                setNavigationHudSuppressed(suppressed);
                updateStatus(suppressed ? "ナビHUD停止" : "ナビHUD再開",
                        suppressed
                                ? "Googleマップの案内は継続し、グラス表示だけを隠します"
                                : "グラスへナビ表示を再開します");
            }
        });
        updateNavigationHudButton();
        navigationRow.addView(navigationHudButton, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button searchAddress = new Button(this);
        searchAddress.setText("住所検索");
        searchAddress.setOnClickListener(view -> {
            String query = navigationDestinationInput.getText().toString().trim();
            if (query.isEmpty()) { navigationDestinationInput.setError("住所・施設名を入力してください"); return; }
            Intent search = new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(query)));
            try { startActivity(search.setPackage("com.google.android.apps.maps")); }
            catch (android.content.ActivityNotFoundException | SecurityException unavailable) {
                try { startActivity(search.setPackage(null)); }
                catch (android.content.ActivityNotFoundException | SecurityException noMap) {
                    android.widget.Toast.makeText(this, "住所検索を開ける地図アプリがありません", android.widget.Toast.LENGTH_LONG).show();
                }
            }
        });
        navigationRow.addView(searchAddress, new LinearLayout.LayoutParams(0, -2, 1f));
        navigation.addView(navigationRow);
        LinearLayout commuteShortcuts=new LinearLayout(this);for(String kind:new String[]{"outbound","return"}){Button shortcut=new Button(this);shortcut.setText(kind.equals("return")?"帰りのルート":"行きのルート");shortcut.setOnClickListener(v->navigationFeedback(()->{if(navigationNativeCommitting)return;cancelSavedNavigationPreview();SavedNavigationRoutesDialog.shortcut(this,kind,(id,revision,index)->showSavedNavigationPreview(id,revision,index));}));commuteShortcuts.addView(shortcut,new LinearLayout.LayoutParams(0,-2,1));}navigation.addView(commuteShortcuts,0);navigationRideHeadingLine=new TextView(this);navigationRideHeadingLine.setTextSize(14);navigationRideHeadingLine.setVisibility(View.GONE);navigation.addView(navigationRideHeadingLine,1);Button pocket=new Button(this);pocket.setText("保存経路を確認（通信不要・閲覧専用）");pocket.setOnClickListener(v->navigationFeedback(()->navigationPocketRoute.show(this)));navigation.addView(pocket,2);Button cues=new Button(this);cues.setText("徒歩・自転車の通知タイミングと表示");cues.setOnClickListener(v->navigationFeedback(()->NavigationExperienceSettings.show(this)));navigation.addView(cues,3);Button responseTimes=new Button(this);responseTimes.setText("ナビの応答時間");responseTimes.setOnClickListener(v->navigationSmoothMetrics.show(this));navigation.addView(responseTimes,4);
        Button savedPlans=new Button(this);savedPlans.setText("よく使うルート・区間指定");savedPlans.setOnClickListener(v->navigationFeedback(()->{if(navigationNativeCommitting)return;cancelSavedNavigationPreview();SavedNavigationRoutesDialog.show(this,(id,revision,index)->showSavedNavigationPreview(id,revision,index));}));navigation.addView(savedPlans);
        for(String kind:new String[]{"next","stops","alight"}){Button question=new Button(this);question.setText(kind.equals("next")?"次は？":kind.equals("stops")?"あと何駅？":"どこで降りる？");question.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("現在のナビを確認").setMessage(NavigationQuickAnswer.answer(navigationLastPacket,kind,System.currentTimeMillis())).setPositiveButton("閉じる",null).show());navigation.addView(question);}
        Button places=new Button(this);places.setText("出口・駐輪場所の写真とメモ");places.setOnClickListener(v->{if(navigationLandmarksUi==null)navigationLandmarksUi=new NavigationLandmarksUi(this,()->getBestAvailableLocation());navigationLandmarksUi.show();});navigation.addView(places);
        Button missedSaved=new Button(this);missedSaved.setText("登録区間で乗り遅れた・候補を取り直す");missedSaved.setOnClickListener(v->showMissedSavedNavigation());navigation.addView(missedSaved);
        Button nextSaved=new Button(this);nextSaved.setText("次の登録区間を確認");nextSaved.setOnClickListener(v->showNextSavedNavigation());navigation.addView(nextSaved);
        Button controls=new Button(this);controls.setText("ナビの休憩・到着確認・診断");controls.setOnClickListener(v->showNavigationControls());navigation.addView(controls);
        Button stopover=new Button(this);stopover.setText("立ち寄り・最終目的地");stopover.setOnClickListener(v->showNavigationStopover());navigation.addView(stopover);
        Button navigationPower=new Button(this);navigationPower.setText("ナビの位置更新・省電力");navigationPower.setOnClickListener(v->{boolean adaptive=getSharedPreferences("loki_navigation_power",0).getBoolean("adaptive",true);new AlertDialog.Builder(this).setTitle("ナビの位置更新").setMessage("現在："+(adaptive?"直進中は自動で省電力":"精度優先")+"\n徒歩で次の曲がり角まで500m超、位置と進行方向が確認できるときだけGPSの更新要求を8秒間隔にします。曲がり角・位置不明・再探索時は精度優先です。実際の電池削減量は未測定です。").setPositiveButton(adaptive?"精度優先にする":"自動省電力にする",(d,w)->{getSharedPreferences("loki_navigation_power",0).edit().putBoolean("adaptive",!adaptive).commit();TransitLocationTracker.setNavigationRelaxed(false);}).setNegativeButton("閉じる",null).show();});navigation.addView(navigationPower);
        Button navRecovery=new Button(this);navRecovery.setText("ナビの状態・経路再取得");navRecovery.setOnClickListener(v->showNavigationRecovery());navigation.addView(navRecovery);
        try {
            Class.forName("com.example.rokidgeminisecretary.SdkPhoneBridge");
            Button sdkNavigation = new Button(this);
            sdkNavigation.setText("車ナビ・車線案内 / 状態・停止");
            sdkNavigation.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) {
                    try {
                        Class.forName("com.example.rokidgeminisecretary.SdkPhoneBridge")
                                .getMethod("show", android.app.Activity.class, String.class)
                                .invoke(null, MainActivity.this, navigationDestinationInput.getText().toString());
                    } catch (Exception failure) { updateStatus("SDKナビ", "操作画面を開けませんでした"); }
                }
            });
            navigation.addView(sdkNavigation);
        } catch (ClassNotFoundException manualBuild) { /* Existing SDK-free build remains supported. */ }
        TextView mapHint = new TextView(this);
        mapHint.setText("地図はグラスで描画します。車線案内は『車ナビ・車線案内』でSDK案内中、対象地点の車線データがある場合に表示します。MAPナビのGoogle計算経路はマップアプリの選択経路と異なる場合があります。");
        mapHint.setTextSize(12);
        toolsPanel.addView(mapHint);
        Button mapsSetup = new Button(this);
        mapsSetup.setText("Google地図API設定・接続確認");
        mapsSetup.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { showMapsApiSetup(); }
        });
        toolsPanel.addView(mapsSetup);
        Button navitimeSetup=new Button(this);navitimeSetup.setText("NAVITIME公共交通API設定");navitimeSetup.setOnClickListener(v -> showNavitimeSetup());toolsPanel.addView(navitimeSetup);
        Button pcPair = new Button(this);
        pcPair.setText("PCアプリ専用の接続（60秒間）");
        pcPair.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                ensureBridgeToken();
                pcPairingWindow.open(android.os.SystemClock.elapsedRealtime());
                updateStatus("PC接続待ち", "PCのロキでUSB接続を押し、接続コードを確認してください。"+tlsFingerprintNotice());
            }
        });
        toolsPanel.addView(pcPair);
        Button importMemory = new Button(this);
        importMemory.setText("Gemini会話を取り込む・記憶を確認");
        importMemory.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { showImportedMemoryMenu(); }
        });
        toolsPanel.addView(importMemory);

        LinearLayout launchRow = new LinearLayout(this);
        launchRow.setOrientation(LinearLayout.HORIZONTAL);

        Button openAi = new Button(this);
        openAi.setText("AI起動");
        openAi.setTextSize(12);
        openAi.setMinHeight(0);
        openAi.setPadding(4, 0, 4, 0);
        openAi.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                sendControl("open_ai", "RokidKeyboardAI起動");
            }
        });
        launchRow.addView(openAi, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button openManager = new Button(this);
        openManager.setText("Manager");
        openManager.setTextSize(12);
        openManager.setMinHeight(0);
        openManager.setPadding(4, 0, 4, 0);
        openManager.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                sendControl("open_manager", "RokidManager起動");
            }
        });
        launchRow.addView(openManager, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        toolsPanel.addView(launchRow);
        toolsScroll = new ScrollView(this);
        toolsScroll.setFillViewport(false);
        toolsScroll.addView(toolsPanel);
        toolsScroll.setVisibility(View.GONE);
        root.addView(toolsButton, new LinearLayout.LayoutParams(-1, -2));
        root.addView(toolsScroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        logView = new TextView(this);
        logView.setTextSize(13);
        logView.setTextColor(Color.DKGRAY);
        logView.setPadding(0, 8, 0, 0);
        logView.setTextIsSelectable(true);
        logScroll = new ScrollView(this);
        logScroll.addView(logView);
        logScroll.setVisibility(View.VISIBLE);
        logScroll.setFillViewport(true);
        logScroll.setNestedScrollingEnabled(true);
        // Conversation, navigation, records and settings each own a full page.
        root.removeAllViews();
        root.setBackgroundColor(Color.rgb(247,249,252));
        daily.removeView(tethering);actionRow.removeView(toggleCustomButton);
        toolsPanel.addView(toggleCustomButton,0,new LinearLayout.LayoutParams(-1,-2));
        daily.removeView(inboxButton);
        title.setTextSize(18);title.setGravity(Gravity.START);root.addView(title,new LinearLayout.LayoutParams(-1,-2));
        glassStateView.setTextSize(12);glassStateView.setMaxLines(1);glassStateView.setEllipsize(android.text.TextUtils.TruncateAt.END);root.addView(glassStateView,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout conversationPage=PhoneWorkspaceLayout.panel(this);
        TextView composerHeading=new TextView(this);composerHeading.setText("ロキに質問");composerHeading.setTextSize(16);composerHeading.setTextColor(Color.BLACK);conversationPage.addView(composerHeading);
        commandInput.setHint("質問やお願いを入力");commandInput.setMinHeight(Math.round(52*getResources().getDisplayMetrics().density));PhoneWorkspaceLayout.add(conversationPage,commandInput);
        Button attach=new Button(this);attach.setText("添付");attach.setTextSize(13);attach.setOnClickListener(v->{utilityOpen=!utilityOpen;((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(commandInput.getWindowToken(),0);updateConversationUtilities();});
        actionRow.addView(attach,new LinearLayout.LayoutParams(0,-2,1));sendCommand.setTextSize(13);recovery.setTextSize(12);stopButton.setText("回答中止");stopButton.setTextSize(12);PhoneWorkspaceLayout.add(conversationPage,actionRow);
        composerReceipts=new TextView(this);composerReceipts.setTextSize(11);composerReceipts.setMaxLines(2);composerReceipts.setEllipsize(android.text.TextUtils.TruncateAt.END);composerReceipts.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("直近の送信状況").setMessage(composerReceipts.getText()).setNeutralButton("直近の入力を訂正",(d,w)->beginRecentCorrection()).setPositiveButton("閉じる",null).show());conversationPage.addView(composerReceipts,new LinearLayout.LayoutParams(-1,-2));if(composerReceiptListener==null){composerReceiptListener=(prefs,key)->{if("outbox".equals(key))runOnUiThread(()->{if(!isDestroyed())refreshComposerReceipts();});};getSharedPreferences("loki_web_console",0).registerOnSharedPreferenceChangeListener(composerReceiptListener);}
        LinearLayout attachments=PhoneWorkspaceLayout.panel(this);PhoneWorkspaceLayout.add(attachments,imageComposer.view());PhoneWorkspaceLayout.add(attachments,imageReferencePanel.view());PhoneWorkspaceLayout.add(attachments,speechTranscriptView);
        conversationUtilities=new ScrollView(this);conversationUtilities.setFillViewport(false);conversationUtilities.addView(attachments);conversationUtilities.setVisibility(View.GONE);conversationPage.addView(conversationUtilities,new LinearLayout.LayoutParams(-1,0));
        utilityToggle=attach;
        TextView logHeading=new TextView(this);logHeading.setText("会話履歴");logHeading.setTextSize(15);logHeading.setPadding(0,8,0,4);conversationPage.addView(logHeading);conversationPage.addView(logScroll,new LinearLayout.LayoutParams(-1,0,1));

        LinearLayout navPage=PhoneWorkspaceLayout.panel(this);PhoneWorkspaceLayout.heading(this,navPage,"ナビ","目的地と移動手段を選んで開始します。案内はメガネに表示します。");
        Button calendarDestination=new Button(this);calendarDestination.setText("予定から目的地（今日・明日）");calendarDestination.setOnClickListener(v->showCalendarNavigation());PhoneWorkspaceLayout.add(navPage,calendarDestination);
        PhoneWorkspaceLayout.add(navPage,navigationRideHeadingLine);navigationConnectionButton=new Button(this);navigationConnectionButton.setText("次の便を確認（予定時刻経過）");navigationConnectionButton.setVisibility(View.GONE);navigationConnectionButton.setOnClickListener(v->showNextConnectionReview());PhoneWorkspaceLayout.add(navPage,navigationConnectionButton);Button tripFeedback=new Button(this);tripFeedback.setText("移動の振り返り");tripFeedback.setOnClickListener(v->NavigationFeedbackDialog.show(this));PhoneWorkspaceLayout.add(navPage,tripFeedback);Button undoBoard=new Button(this);undoBoard.setText("直前の乗車確認を取り消す");undoBoard.setOnClickListener(v->{final String trip=multimodalJourney==null?"":multimodalJourney.sessionId;new AlertDialog.Builder(this).setTitle("乗車確認を取り消しますか？").setMessage("間違って乗車したと伝えた場合に、乗車前の案内へ戻します。実際に降車した場合は降車確認を使ってください。").setPositiveButton("乗車前へ戻す",(d,w)->{try{if(multimodalJourney==null||!multimodalJourney.sessionId.equals(trip))throw new Exception("経路が変わりました。開き直してください");JSONObject result=navigationControl("undo_board");updateStatus("乗車確認",result.optString("message"));}catch(Exception e){updateStatus("取り消せません",e.getMessage());}}).setNegativeButton("戻る",null).show();});PhoneWorkspaceLayout.add(navPage,undoBoard);PhoneWorkspaceLayout.add(navPage,destinationRow);PhoneWorkspaceLayout.add(navPage,modes);PhoneWorkspaceLayout.add(navPage,mileOptions);
        startNavigation.setText("この目的地でナビ開始");startNavigation.setTextSize(15);startNavigation.setMinHeight(Math.round(48*getResources().getDisplayMetrics().density));PhoneWorkspaceLayout.add(navPage,startNavigation);PhoneWorkspaceLayout.add(navPage,navigationHudButton);
        LinearLayout savedRoutes=PhoneWorkspaceLayout.panel(this);PhoneWorkspaceLayout.add(savedRoutes,commuteShortcuts);PhoneWorkspaceLayout.add(savedRoutes,savedPlans);PhoneWorkspaceLayout.add(savedRoutes,nextSaved);PhoneWorkspaceLayout.add(savedRoutes,missedSaved);
        addPhoneFoldSection(navPage,"よく使うルート",savedRoutes);
        LinearLayout navOperations=PhoneWorkspaceLayout.panel(this);PhoneWorkspaceLayout.add(navOperations,controls);PhoneWorkspaceLayout.add(navOperations,stopover);PhoneWorkspaceLayout.add(navOperations,navRecovery);PhoneWorkspaceLayout.add(navOperations,searchAddress);
        addPhoneFoldSection(navPage,"案内中の操作・状態",navOperations);
        LinearLayout navDisplay=PhoneWorkspaceLayout.panel(this);PhoneWorkspaceLayout.add(navDisplay,cues);PhoneWorkspaceLayout.add(navDisplay,navigationPower);PhoneWorkspaceLayout.add(navDisplay,responseTimes);addPhoneFoldSection(navPage,"通知・省電力・応答時間",navDisplay);
        LinearLayout navSaved=PhoneWorkspaceLayout.panel(this);PhoneWorkspaceLayout.add(navSaved,pocket);PhoneWorkspaceLayout.add(navSaved,places);addPhoneFoldSection(navPage,"保存経路・出口・駐輪場所",navSaved);
        navigation.removeView(navigationRow);addPhoneFoldSection(navPage,"その他のナビ操作",navigation);

        LinearLayout recordsPage=PhoneWorkspaceLayout.panel(this);PhoneWorkspaceLayout.heading(this,recordsPage,"記録","保存した回答・メモ・写真を確認します。");
        Button allRecords=new Button(this);allRecords.setText("記録を検索・一覧から開く");allRecords.setOnClickListener(v->new ExperienceDialog(this).records());PhoneWorkspaceLayout.add(recordsPage,allRecords);
        Button attention=new Button(this);attention.setText("要対応の依頼を確認");attention.setOnClickListener(v->new ExperienceDialog(this).attention());PhoneWorkspaceLayout.add(recordsPage,attention);PhoneWorkspaceLayout.add(recordsPage,inboxButton);PhoneWorkspaceLayout.add(recordsPage,OfflineAccess.indicator(this));
        Button localNotes=new Button(this);localNotes.setText("端末内メモ・送信待ち");localNotes.setOnClickListener(v->OfflineNotesDialog.show(this,()->commandInput.getText().toString(),()->imageComposer.attached(),()->imageComposer.busy(),text->{homeSpeak();commandInput.setText(text);}));PhoneWorkspaceLayout.add(recordsPage,localNotes);
        LinearLayout savedRecords=PhoneWorkspaceLayout.panel(this);for(View v:new View[]{memoryManager,records,referenceSets,assistantReview})PhoneWorkspaceLayout.add(savedRecords,v);addPhoneFoldSection(recordsPage,"メモ・回答・参照セット",savedRecords);
        LinearLayout mediaRecords=PhoneWorkspaceLayout.panel(this);PhoneWorkspaceLayout.add(mediaRecords,photos);generatedImagePanel=new GeneratedImagePanel(this);PhoneWorkspaceLayout.add(mediaRecords,generatedImagePanel.view());generatedVideoPanel=generatedImagePanel.videoPanel;addPhoneFoldSection(recordsPage,"写真・生成した画像",mediaRecords);

        LinearLayout settingsPage=PhoneWorkspaceLayout.panel(this);PhoneWorkspaceLayout.heading(this,settingsPage,"設定","接続や動作を調整します。会話・ナビからいつでも戻れます。");
        LinearLayout tabletConnection=PhoneWorkspaceLayout.panel(this);
        PhoneWorkspaceLayout.heading(this,tabletConnection,"タブレット・PCとの接続","タブレットのブラウザーで会話・写真・操作を共有できます。同じWi-Fiでも、スマホのテザリング中でも、ここから接続します。");
        webConsole.setText("タブレット・PCを接続する（QR・再接続）");webConsole.setTextColor(android.graphics.Color.WHITE);webConsole.setBackgroundTintList(android.content.res.ColorStateList.valueOf(android.graphics.Color.rgb(24,85,153)));webConsole.setMinHeight(Math.round(52*getResources().getDisplayMetrics().density));PhoneWorkspaceLayout.add(tabletConnection,webConsole);
        Button connectedWeb=new Button(this);connectedWeb.setText("接続済みのタブレット・PCを確認");connectedWeb.setOnClickListener(v->new ReliabilityDialog(this).sessions());PhoneWorkspaceLayout.add(tabletConnection,connectedWeb);PhoneWorkspaceLayout.add(settingsPage,tabletConnection);
        Button readSettings=new Button(this);readSettings.setText("READ：読み取り・回答方針（クイズ優先）");readSettings.setOnClickListener(v->ReadAnswerSettings.show(this));PhoneWorkspaceLayout.add(settingsPage,readSettings);
        Button healthAdvice=new Button(this);healthAdvice.setText("歩数・HEALBEと運動の声かけ");healthAdvice.setOnClickListener(v->HealbeAdviceSettings.show(this));PhoneWorkspaceLayout.add(settingsPage,healthAdvice);
        LinearLayout connectionSettings=PhoneWorkspaceLayout.panel(this);tethering.setText("スマホのテザリング設定");PhoneWorkspaceLayout.add(settingsPage,tethering);TextView tetherHelp=new TextView(this);tetherHelp.setText("スマホでテザリングをオンにし、グラスのSET → Wi-Fiから接続先を選びます。");tetherHelp.setTextSize(12);tetherHelp.setPadding(4,0,4,10);PhoneWorkspaceLayout.add(settingsPage,tetherHelp);Button audioState=new Button(this);audioState.setText("音声・Bluetoothの状態");audioState.setOnClickListener(v->AudioRouteStatusDialog.show(this));PhoneWorkspaceLayout.add(connectionSettings,audioState);Button mediaControl=new Button(this);mediaControl.setText("この端末の音楽・ラジオ：30秒送り／戻し");mediaControl.setOnClickListener(v->LocalMediaDialog.show(this));PhoneWorkspaceLayout.add(connectionSettings,mediaControl);PhoneWorkspaceLayout.add(connectionSettings,pronunciation);PhoneWorkspaceLayout.add(connectionSettings,quiet);addPhoneFoldSection(settingsPage,"接続・音声・読み上げ",connectionSettings);
        LinearLayout topicPanel=PhoneWorkspaceLayout.panel(this);PhoneWorkspaceLayout.add(topicPanel,radioSwitch);PhoneWorkspaceLayout.add(topicPanel,radioMode);PhoneWorkspaceLayout.add(topicPanel,radioFrequency);PhoneWorkspaceLayout.add(topicPanel,radioHelp);addPhoneFoldSection(settingsPage,"自動で話す（TOPIC）",topicPanel);
        LinearLayout upkeep=PhoneWorkspaceLayout.panel(this);Button adopted=new Button(this);adopted.setText("使える機能・復旧・続きを開く");adopted.setOnClickListener(v->AdoptedControls.show(this));PhoneWorkspaceLayout.add(upkeep,adopted);Button stability=new Button(this);stability.setText("安定稼働・復旧の確認");stability.setOnClickListener(v->StabilityOverview.show(this));PhoneWorkspaceLayout.add(upkeep,stability);for(View v:new View[]{updates,departure,tuning,maintenance,quickMaintenance,reliability,operations,workspace})PhoneWorkspaceLayout.add(upkeep,v);addPhoneFoldSection(settingsPage,"更新・バックアップ・動作確認",upkeep);
        PhoneWorkspaceLayout.detach(toolsPanel);phoneAdvancedContent=toolsPanel;addPhoneFoldSection(settingsPage,"詳細設定（API・接続操作）",toolsPanel);
        if(daily.getChildCount()>0)addPhoneFoldSection(settingsPage,"その他の管理機能",daily);
        PhoneWorkspaceLayout.add(settingsPage,details);
        phoneWorkspace=new PhoneWorkspaceLayout(this,root,new View[]{conversationPage,PhoneWorkspaceLayout.scroll(this,navPage),PhoneWorkspaceLayout.scroll(this,recordsPage),PhoneWorkspaceLayout.scroll(this,settingsPage)},index->{if(index!=0){utilityOpen=false;commandInput.clearFocus();((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(commandInput.getWindowToken(),0);}updateConversationUtilities();});
        status.setTextSize(12);status.setMaxLines(2);status.setEllipsize(android.text.TextUtils.TruncateAt.END);root.addView(status,new LinearLayout.LayoutParams(-1,-2));
        updateConversationUtilities();
        root.setFocusableInTouchMode(true);root.requestFocus();


        updateStatus("準備中", "カレンダー権限を確認しています。\nメールは通知アクセス許可後に読めます。");
        refreshCustomInfo();
        refreshLogs();
        LokiUpdates.maybeNotify(this);
    }

    void homeSpeak(){if(phoneWorkspace!=null)phoneWorkspace.show(0);utilityOpen=false;updateConversationUtilities();commandInput.requestFocus();}
    void homeAdvanced(){if(phoneWorkspace!=null)phoneWorkspace.show(3);PhoneFoldSection section=phoneFoldSections.get(phoneAdvancedContent);if(section!=null)section.setOpen(true);}
    void openGeneratedRecords(){if(generatedImagePanel!=null)generatedImagePanel.list();}
    private PhoneWorkspaceLayout phoneWorkspace;private View phoneAdvancedContent;
    private LinearLayout conversationActions;
    private ScrollView conversationUtilities;
    private Button utilityToggle;
    private boolean utilityOpen,conversationImeVisible;
    private void updateConversationUtilities(){
        if(conversationUtilities==null)return;
        if(utilityOpen&&phoneWorkspace!=null&&phoneWorkspace.current()!=0)phoneWorkspace.show(0);
        boolean visible=utilityOpen&&!conversationImeVisible;
        int available=((View)conversationUtilities.getParent()).getHeight();
        int height=visible?Math.max(0,Math.min(Math.round(220*getResources().getDisplayMetrics().density),available/3)):0;
        android.view.ViewGroup.LayoutParams p=conversationUtilities.getLayoutParams();
        if(p!=null&&p.height!=height){p.height=height;conversationUtilities.setLayoutParams(p);}
        conversationUtilities.setVisibility(visible?View.VISIBLE:View.GONE);
        if(utilityToggle!=null)utilityToggle.setText((imageComposer!=null&&imageComposer.attached()?"添付あり":"添付")+(visible?" ▴":" ▾"));
    }
    private void revealConversationComposer(){
        if(commandInput!=null&&commandInput.hasFocus()&&commandInput.getSelectionEnd()>=0)
            commandInput.bringPointIntoView(commandInput.getSelectionEnd());
    }

    private final java.util.Map<View,PhoneFoldSection> phoneFoldSections=new java.util.IdentityHashMap<>();
    private void addPhoneFoldSection(LinearLayout root,String title,View content) {
        PhoneFoldSection section=new PhoneFoldSection(this,title,PhoneFoldSection.description(title),content);phoneFoldSections.put(content,section);
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);params.bottomMargin=Math.round(12*getResources().getDisplayMetrics().density);root.addView(section,params);
    }

    private AlertDialog showNavitimeSetup() {
        android.content.SharedPreferences prefs=getSharedPreferences("loki_navitime_secure",MODE_PRIVATE);
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(24,12,24,12);
        TextView help=new TextView(this);help.setText("NAVITIMEのX-RapidAPI-Keyを端末内へ保存します。空欄では保存済みのキーを維持します。形状がない区間は駅・停留所間の概略線で表示します。");panel.addView(help);
        Button signup=new Button(this);signup.setText("RapidAPIの登録ページを開く");signup.setOnClickListener(v -> {try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(NavitimeNavigationClient.SIGNUP)));}catch(Exception e){updateStatus("NAVITIME","ブラウザを開けません");}});panel.addView(signup);
        EditText key=new EditText(this);key.setSingleLine(true);key.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);key.setHint(NavitimeNavigationClient.enabled(this)?"保存済み（空欄で維持）":"X-RapidAPI-Key");panel.addView(key);
        TextView accessLabel=new TextView(this);accessLabel.setText("乗車地点までの移動手段はナビ欄で選びます（既定は徒歩）。最寄り駅へ自動変更しません。");panel.addView(accessLabel);
        EditText departure=new EditText(this);departure.setSingleLine(true);departure.setHint("出発日時 YYYY-MM-DDTHH:MM（空欄は今）");departure.setText(prefs.getString("departure",""));panel.addView(departure);
        android.widget.ScrollView scroll=new android.widget.ScrollView(this);scroll.addView(panel);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("NAVITIME公共交通").setView(scroll).setNegativeButton("閉じる",null).setPositiveButton("保存",null).create();dialog.show();dialog.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        dialog.getButton(-1).setOnClickListener(v -> {
            String value=key.getText().toString().trim(),time=departure.getText().toString().trim();
            if(!time.isEmpty())try{java.time.LocalDateTime.parse(time);}catch(Exception e){departure.setError("例: 2026-10-03T08:00");return;}
            try {if(!value.isEmpty())NavitimeCredentialStore.save(this,value);if(!NavitimeNavigationClient.enabled(this)){key.setError("キーを入力してください");return;}}
            catch(Exception e){key.setError("キーを保存できません。半角のAPIキーを確認してください");return;}
            prefs.edit().putString("departure",time).apply();
            clearStoredNavigationRoute();noRouteUntil=0;navigationRouteRetryAfterMs=0;dialog.dismiss();updateStatus("NAVITIME","設定保存済み。公共交通を選びナビ開始で検索します");
        });
        return dialog;
    }

    private void showMapsApiSetup() {
        final LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(24, 8, 24, 8);
        TextView steps = new TextView(this);
        steps.setText("① 下のボタンで、このスマホのブラウザを開く\n② Loki Maps Android - Routes and Tiles の「鍵を表示」→「鍵をコピー」\n③ 最近使ったアプリからロキへ戻り、下の欄に貼り付け\n④「保存して接続確認」\n※ Gemini用キーではありません。手入力・キーの新規作成は不要です。");
        panel.addView(steps);
        Button openCloud = new Button(this);
        openCloud.setText("① このスマホで地図用キーを開く");
        openCloud.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent cloud = new Intent(Intent.ACTION_VIEW, Uri.parse("https://console.cloud.google.com/apis/credentials?project=loki-maps"));
                cloud.addCategory(Intent.CATEGORY_BROWSABLE);
                try {
                    cloud.setPackage("com.android.chrome");
                    startActivity(cloud);
                } catch (android.content.ActivityNotFoundException noChrome) {
                    cloud.setPackage(null);
                    try { startActivity(cloud); }
                    catch (android.content.ActivityNotFoundException noBrowser) {
                        android.widget.Toast.makeText(MainActivity.this, "ブラウザをインストールしてからお試しください", android.widget.Toast.LENGTH_LONG).show();
                    }
                }
            }
        });
        panel.addView(openCloud);
        final TextView feedback = new TextView(this);
        feedback.setTextSize(15);
        try {
            String saved = MapsCredentialStore.read(this);
            feedback.setText(saved.length() == 0 ? "キーは未保存です。"
                    : MapsKeyInput.canSend(MapsKeyInput.normalize(saved))
                    ? "キーは暗号化保存済みです。空欄のまま再確認できます。"
                    : "保存された値は形式確認が必要です（" + saved.length() + "文字）。キー自体は再表示しません。");
        } catch (Exception ignored) { feedback.setText("保存済みキーを読み出せません。再設定が必要です。"); }
        String lastResult = getSharedPreferences("loki_maps_secure", MODE_PRIVATE).getString("last_result", "");
        if (lastResult.length() > 0) feedback.append("\n前回: " + lastResult);
        panel.addView(feedback);
        final EditText keyInput = new EditText(this);
        keyInput.setSingleLine(true);
        keyInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        keyInput.setHint("Maps専用キー（Geminiキーではありません）");
        panel.addView(keyInput);
        android.widget.ScrollView setupScroll = new android.widget.ScrollView(this);
        setupScroll.addView(panel);
        final android.app.AlertDialog setup = new android.app.AlertDialog.Builder(this).setTitle("Google地図APIの接続準備")
                .setMessage("キーはこのスマホ内で暗号化保存します。接続確認には公開地点を使用します。確認成功後、ナビ使用時は現在地・目的地をGoogleへ送り、Google地図とAPI計算経路を表示します（マップアプリの選択経路と異なる場合あり）。空欄なら保存済みキーを再確認します。")
                .setView(setupScroll).setNegativeButton("閉じる", null)
                .setPositiveButton("保存して接続確認", null).create();
        setup.show();
        setup.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        setup.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View button) {
                        final String value = MapsKeyInput.normalize(keyInput.getText().toString());
                        if (value.length() > 0 && !MapsKeyInput.canSend(value)) {
                            keyInput.setError("途中に空白・改行・全角文字等があるか、512文字を超えています（" + value.length() + "文字）。保存済みの値は変更していません。");
                            feedback.setText("入力はまだ保存していません。設定画面は閉じずに確認できます。");
                            return;
                        }
                        setup.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setEnabled(false);
                        keyInput.setEnabled(false);
                        feedback.setText("保存状態と接続を確認中…");
                        updateStatus("地図API確認中", "アプリ制限と接続を検証しています");
                        new Thread(new Runnable() {
                            @Override public void run() {
                                String message;
                                try {
                                    if (value.length() > 0) {
                                        MapsCredentialStore.save(MainActivity.this, value);
                                        if (!value.equals(MapsCredentialStore.read(MainActivity.this)))
                                            throw new IllegalStateException("save verification failed");
                                    }
                                    message = GoogleMapsConnectionCheck.verify(MainActivity.this);
                                } catch (Exception error) {
                                    // Never log an exception that might contain the API-key URL.
                                    message = "接続確認に失敗しました。通信・キー設定を確認してください。";
                                }
                                final String result = message;
                                getSharedPreferences("loki_maps_secure", MODE_PRIVATE).edit()
                                        .putString("last_result", result).apply();
                                runOnUiThread(new Runnable() {
                                    @Override public void run() {
                                        updateStatus("地図API確認結果", result);
                                        if (!setup.isShowing()) return;
                                        keyInput.setText("");
                                        keyInput.setEnabled(true);
                                        feedback.setText("確認結果:\n" + result + "\n保存済みキーは安全のため入力欄に再表示しません。");
                                        setup.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setEnabled(true);
                                    }
                                });
                            }
                        }, "MapsConnectionCheck").start();
                    }
                });
    }

    private void showFavoriteDestinations(boolean manage) {
        JSONArray items = FavoriteDestinations.read(this);
        String[] labels = new String[items.length() + (manage ? 1 : 0)];
        for(int i=0;i<items.length();i++) labels[i]=items.optJSONObject(i).optString("name") + " — " + items.optJSONObject(i).optString("query");
        if(manage) labels[items.length()]="＋ 地点を追加";
        if(labels.length==0) { showFavoriteEditor(-1); return; }
        new AlertDialog.Builder(this).setTitle(manage ? "登録地点の管理" : "目的地にセット")
            .setItems(labels,(dialog,index)-> {
                if(manage) { showFavoriteEditor(index==items.length()?-1:index); return; }
                navigationDestinationInput.setText(items.optJSONObject(index).optString("query"));
                navigationDestinationInput.setTag(items.optJSONObject(index));
                navigationDestinationInput.requestFocus();
            }).setNegativeButton("閉じる",null).show();
    }
    private void showFavoriteEditor(int index) {
        JSONArray items=FavoriteDestinations.read(this);
        JSONObject existing=index<0?null:items.optJSONObject(index);
        LinearLayout form=new LinearLayout(this); form.setOrientation(LinearLayout.VERTICAL);
        EditText name=new EditText(this), address=new EditText(this);
        name.setHint("地点名（カフェ・取引先など）"); address.setHint("住所 または 緯度,経度");
        name.setSingleLine(true); address.setSingleLine(true);
        if(existing!=null) { name.setText(existing.optString("name")); address.setText(existing.optString("query")); }
        form.addView(name); form.addView(address);
        AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle(index<0?"地点を追加":"地点を編集")
            .setView(form).setPositiveButton("保存",null).setNegativeButton("キャンセル",null);
        if(existing!=null) builder.setNeutralButton("削除",(d,w)->new AlertDialog.Builder(this).setTitle("この地点を削除しますか？")
            .setMessage(existing.optString("name")).setPositiveButton("削除",(confirm,which)-> {
                items.remove(index);
                if(FavoriteDestinations.save(this,items)) showFavoriteDestinations(true);
                else updateStatus("地点登録","削除できませんでした");
            }).setNegativeButton("キャンセル",null).show());
        AlertDialog dialog=builder.create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String n=name.getText().toString().trim(),q=address.getText().toString().trim();
            if(!FavoriteDestinations.valid(n,q)) { address.setError("名称・住所は各200文字以内。座標は緯度±90、経度±180以内"); return; }
            try {
                JSONObject item=new JSONObject().put("name",n).put("query",q);
                if(index<0) items.put(item); else items.put(index,item);
                if(!FavoriteDestinations.save(this,items)) { address.setError("保存できません（上限100地点）"); return; }
                dialog.dismiss(); showFavoriteDestinations(true);
            } catch(Exception e) { address.setError("保存できません"); }
        })); dialog.show();
    }
    private static String lastGlassNavigationRequest = "";
    private boolean prepareNavigationUiSelection() {
        String text=navigationDestinationInput==null?"":navigationDestinationInput.getText().toString().trim();
        if(text.isEmpty()) {
            if(navigationDestinationInput!=null)navigationDestinationInput.setError("目的地が設定されていません");
            android.widget.Toast.makeText(this,"目的地が設定されていません",android.widget.Toast.LENGTH_SHORT).show();
            return false;
        }
        Object selection=navigationDestinationInput.getTag();
        String name=text,query=text;
        if(selection instanceof DestinationPresets.Place) {
            DestinationPresets.Place place=(DestinationPresets.Place)selection;
            if(text.equals(place.label)){name=place.label;query=place.latitude+","+place.longitude;}
            else navigationDestinationInput.setTag(null);
        } else if(selection instanceof JSONObject) {
            JSONObject place=(JSONObject)selection;
            if(text.equals(place.optString("name"))||text.equals(place.optString("query"))) {
                name=place.optString("name").trim();query=place.optString("query").trim();
            } else navigationDestinationInput.setTag(null);
        }
        if(!FavoriteDestinations.valid(name,query)) {
            navigationDestinationInput.setError("目的地の名称・住所・座標を確認してください");
            android.widget.Toast.makeText(this,"目的地の名称・住所・座標を確認してください",android.widget.Toast.LENGTH_SHORT).show();
            return false;
        }
        if(query.matches("[-+0-9.\\s]+,[-+0-9.\\s]+")) {
            String[] xy=query.split(",");Address coordinate=new Address(Locale.JAPAN);
            coordinate.setLatitude(Double.parseDouble(xy[0].trim()));coordinate.setLongitude(Double.parseDouble(xy[1].trim()));
            GoogleNavigationClient.rememberDestination(name,coordinate);
            navigationDestinationInput.setText(name);
        } else navigationDestinationInput.setText(query);
        Log.d("LokiGoogleNav","ui_destination_validated");
        return true;
    }
    private void useDestinationPreset(String kind) {
        DestinationPresets.Place place = DestinationPresets.read(this, kind);
        if (place == null) { showDestinationPresetRegistration(kind); return; }
        GoogleNavigationClient.rememberDestination(place.label, place.address());
        navigationDestinationInput.setText(place.label);
        navigationDestinationInput.setTag(place);
        navigationDestinationInput.requestFocus();
    }

    private void showDestinationPresetRegistration(String kind) {
        String title = "home".equals(kind) ? "自宅に登録" : "勤務先に登録";
        String label = navigationDestinationInput.getText().toString().trim();
        String coordinate = GoogleNavigationClient.selectedDestinationCoordinates(label);
        DestinationPresets.Place selected = null;
        if (!coordinate.isEmpty()) {
            String[] parts = coordinate.split(",", 2);
            selected = new DestinationPresets.Place(label, Double.parseDouble(parts[0]),
                    Double.parseDouble(parts[1]), GoogleNavigationClient.selectedDestinationPlaceId(label));
        }
        DestinationPresets.Place here = null;
        try {
            Location location = getBestAvailableLocation();
            if (location != null && System.currentTimeMillis() - location.getTime() <= 180000)
                here = new DestinationPresets.Place("home".equals(kind) ? "自宅（登録地点）" : "勤務先（登録地点）",
                        location.getLatitude(), location.getLongitude(), "");
        } catch (Exception ignored) { }
        final DestinationPresets.Place selectedPlace = selected, currentPlace = here;
        java.util.List<String> names = new java.util.ArrayList<>();
        java.util.List<DestinationPresets.Place> options = new java.util.ArrayList<>();
        if (selectedPlace != null) { names.add("選択済みの検索結果：" + selectedPlace.label); options.add(selectedPlace); }
        if (currentPlace != null) { names.add("現在地を登録"); options.add(currentPlace); }
        names.add("住所を入力して登録");
        new AlertDialog.Builder(this).setTitle(title)
                .setItems(names.toArray(new String[0]), (dialog, which) -> {
                    if (which == options.size()) { registerDestinationAddress(kind); return; }
                    DestinationPresets.Place place = options.get(which);
                    if (DestinationPresets.save(this, kind, place)) {
                        GoogleNavigationClient.rememberDestination(place.label, place.address());
                        navigationDestinationInput.setText(place.label);
                        updateStatus(title, "保存しました。目的地を確認してMAPナビ開始を押してください");
                    } else updateStatus(title, "保存できませんでした");
                }).setNegativeButton("キャンセル", null).show();
    }

    private void registerDestinationAddress(final String kind) {
        final EditText input = new EditText(this);
        input.setHint("住所（都道府県・市区町村・番地）");
        input.setText(navigationDestinationInput.getText());
        final AlertDialog dialog = new AlertDialog.Builder(this).setTitle("住所から地点登録")
                .setView(input).setPositiveButton("検索", null).setNegativeButton("キャンセル", null).create();
        dialog.setOnShowListener(shown -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            final String query = input.getText().toString().trim();
            if (query.isEmpty() || query.length() > 200) { input.setError("住所を200文字以内で入力してください"); return; }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
            new Thread(() -> {
                try {
                    final List<Address> results = GoogleNavigationClient.enabled(this)
                            ? GoogleNavigationClient.searchPlaces(this, query)
                            : Geocoder.isPresent() ? new Geocoder(this, Locale.JAPAN).getFromLocationName(query, 10)
                            : java.util.Collections.emptyList();
                    runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed() || !dialog.isShowing()) return;
                        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                        if (results == null || results.isEmpty()) { input.setError("住所が見つかりません。地域名を確認してください"); return; }
                        String[] labels = new String[results.size()];
                        for (int i = 0; i < labels.length; i++) labels[i] = results.get(i).getAddressLine(0) == null
                                ? query : results.get(i).getAddressLine(0).replace('\n', ' ');
                        new AlertDialog.Builder(this).setTitle("登録する住所を選択")
                                .setItems(labels, (choice, index) -> {
                                    Address address = results.get(index);
                                    if (!address.hasLatitude() || !address.hasLongitude()) { input.setError("座標を解決できません"); return; }
                                    DestinationPresets.Place place = new DestinationPresets.Place(labels[index],
                                            address.getLatitude(), address.getLongitude(), "");
                                    if (!DestinationPresets.save(this, kind, place)) { input.setError("地点を保存できません"); return; }
                                    GoogleNavigationClient.rememberDestination(place.label, place.address());
                                    navigationDestinationInput.setText(place.label);
                                    dialog.dismiss();
                                    updateStatus("地点登録", "保存しました。目的地を確認してMAPナビ開始を押してください");
                                }).setNegativeButton("キャンセル", null).show();
                    });
                } catch (Exception error) {
                    runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed() || !dialog.isShowing()) return;
                        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                        input.setError("住所検索に失敗しました。通信・地図設定を確認してください");
                    });
                }
            }, "DestinationAddressLookup").start();
        }));
        dialog.show();
    }

    private void showCalendarNavigation(){final String before=navigationDestinationInput.getText().toString();CalendarNavigationDialog.show(this,event->{if(!before.equals(navigationDestinationInput.getText().toString())){updateStatus("入力中の目的地を保持しました","目的地が変わりました。予定を選び直してください");return;}NavigationEntranceDialog.showDestination(this,event.optString("location"),(label,address)->{if(!before.equals(navigationDestinationInput.getText().toString())){updateStatus("目的地を保持しました","候補確認中に目的地が変わりました。予定を選び直してください");return;}rememberCalendarNavigation(event);GoogleNavigationClient.rememberDestination(label,address);stagedNavigationRoute=null;stagedNavigationDestination="";navigationDestinationInput.setTag(null);navigationDestinationInput.setText(label);updateStatus("予定の施設候補をセットしました","移動手段と経路を確認して開始してください。まだ案内は開始していません");});});}
    private void launchGoogleMapsNavigation() {
        Log.d("LokiGoogleNav", "map_start_clicked mode=" + navigationMode());
        updateStatus("MAPナビ開始", "目的地を確認しています");
        final String query = normalizeNavigationDestination(navigationDestinationInput == null ? ""
                : navigationDestinationInput.getText().toString());
        if (query.matches("[-+0-9.\\s]+,[-+0-9.\\s]+")) {
            if (!FavoriteDestinations.valid("座標", query)) { navigationDestinationInput.setError("座標の範囲を確認してください"); return; }
            String[] xy=query.split(",");
            Address coordinate=new Address(Locale.JAPAN);
            coordinate.setLatitude(Double.parseDouble(xy[0].trim())); coordinate.setLongitude(Double.parseDouble(xy[1].trim()));
            GoogleNavigationClient.rememberDestination(query,coordinate);
        }
        if (query.isEmpty() || !GoogleNavigationClient.enabled(this)
                || !GoogleNavigationClient.selectedDestinationCoordinates(query).isEmpty()) {
            launchSelectedGoogleMapsNavigation();
            return;
        }
        updateStatus("目的地検索", "候補の住所・座標を確認しています");
        new Thread(() -> {
            try {
                final List<Address> choices = GoogleNavigationClient.searchPlaces(this, query);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (choices.isEmpty()) {
                        new AlertDialog.Builder(this).setTitle("目的地検索")
                                .setMessage("候補がありません。地域名を追加して再検索してください。")
                                .setPositiveButton("OK", null).show();
                        return;
                    }
                    String[] labels = new String[choices.size()];
                    for (int i = 0; i < labels.length; i++) labels[i] = choices.get(i).getAddressLine(0).replace('\n', ' ');
                    new android.app.AlertDialog.Builder(this).setTitle("目的地を選択")
                            .setItems(labels, (dialog, which) -> {
                                GoogleNavigationClient.rememberDestination(labels[which], choices.get(which));
                                navigationDestinationInput.setText(labels[which]);
                                launchSelectedGoogleMapsNavigation();
                            }).setNegativeButton("キャンセル", null).show();
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    String reason = "google_places_local_limit".equals(error.getMessage())
                            ? "施設検索のアプリ内上限に達しました。時間をおいて再試行してください。"
                            : "候補取得に失敗しました。通信・API設定を確認して再試行してください。";
                    new AlertDialog.Builder(this).setTitle("目的地検索を開始できません")
                            .setMessage(reason).setPositiveButton("OK", null).show();
                });
            }
        }, "MapDestinationLookup").start();
    }

    private void launchSelectedGoogleMapsNavigation() {
        if("transit".equals(navigationMode()) && (stagedNavigationRoute==null || !stagedNavigationDestination.equals(normalizeNavigationDestination(navigationDestinationInput.getText().toString()))) && GoogleNavigationClient.enabled(this)) {
            stagedNavigationRoute=null;stagedNavigationDestination="";
            showSharedNavigationRouteChoices();return;
        }
        startSelectedGoogleMapsNavigation();
    }

    private final NavigationRouteChoices navigationRouteChoices=new NavigationRouteChoices();
    private volatile JSONObject stagedNavigationRoute, selectedNavigationRoute;
    private volatile String stagedNavigationDestination="",selectedNavigationDestination="";
    private volatile Location sharedChoicesOrigin;private final NavigationSearchEpoch navigationSharedChoicesEpoch=new NavigationSearchEpoch(),navigationGenericPlacesEpoch=new NavigationSearchEpoch();
    private boolean sharedChoicesAvoidHighways;
    private JSONObject sharedNavigationRouteChoices(String destination,String mode)throws Exception {return sharedNavigationRouteChoices(destination,mode,false);}
    private JSONObject sharedNavigationRouteChoices(String destination,String mode,boolean nowOnly)throws Exception {return sharedNavigationRouteChoices(destination,mode,nowOnly,false);}
    private JSONObject sharedNavigationRouteChoices(String destination,String mode,boolean nowOnly,boolean alternative)throws Exception {
        return sharedNavigationRouteChoices(destination,mode,nowOnly,alternative,false);
    }
    private JSONObject sharedNavigationRouteChoices(String destination,String mode,boolean nowOnly,boolean alternative,boolean avoidHighways)throws Exception {
        long request=navigationSharedChoicesEpoch.begin();String context=savedNavigationContext();boolean stairs=getSharedPreferences("loki_navigation_controls",0).getBoolean("avoidStairs",false);String point=GoogleNavigationClient.selectedDestinationCoordinates(destination);if(point.isEmpty()){GoogleNavigationClient.destinationCoordinates(this,destination);point=GoogleNavigationClient.selectedDestinationCoordinates(destination);}Location origin=getBestAvailableLocation();if(origin==null||System.currentTimeMillis()-origin.getTime()>180000)throw new Exception("google_current_location_unavailable");
        synchronized(navigationRouteChoices){navigationSharedChoicesEpoch.require(request);if(stairs!=sharedChoicesStairs||avoidHighways!=sharedChoicesAvoidHighways||nowOnly){navigationRouteChoices.clear();sharedChoicesOrigin=null;}sharedChoicesStairs=stairs;sharedChoicesAvoidHighways=avoidHighways;JSONObject cached=navigationRouteChoices.cached(destination,mode,point,System.currentTimeMillis());Location cachedOrigin=sharedChoicesOrigin;if(cached!=null&&cachedOrigin!=null&&origin.distanceTo(cachedOrigin)<=200)return decorateCalendarChoices(cached,destination).put("originLatitude",cachedOrigin.getLatitude()).put("originLongitude",cachedOrigin.getLongitude()).put("stairsNotice",(NavigationTripReview.stairs(stairs,"transit".equals(mode)&&NavitimeNavigationClient.enabled(this))+("transit".equals(mode)&&NavitimeNavigationClient.enabled(this)?"\nこの検索サービスは路線バスを取得できません。バスは「バス中心で探す」を選んでください。":"")));}
        JSONArray choices;long started=System.nanoTime();try{choices="transit".equals(mode)&&NavitimeNavigationClient.enabled(this)?NavitimeNavigationClient.choices(this,origin.getLatitude(),origin.getLongitude(),destination,nowOnly):GoogleNavigationClient.routes(this,origin.getLatitude(),origin.getLongitude(),destination,mode,true,false,0,avoidHighways);}finally{navigationSmoothMetrics.mark("searchProvider",started);}if(alternative)choices=NavigationAlternativePolicy.requireDistinct(choices,selectedNavigationRoute);
        if (avoidHighways) {
            JSONObject current = navigationLastPacket;
            double remaining = current == null ? -1 : current.optDouble("remainingSeconds", -1);
            for (int i = 0; i < choices.length(); i++) {
                JSONObject candidate = choices.getJSONObject(i);
                candidate.put("lokiAvoidHighways", true);
                double seconds = TransitJourney.duration(candidate.optString("duration"));
                if (remaining > 0 && seconds > 0) {
                    long delta = Math.round((seconds - remaining) / 60);
                    candidate.put("lokiBufferWarning", delta == 0 ? "今の経路と所要時間はほぼ同じ"
                            : "今の経路より約" + Math.abs(delta) + "分" + (delta > 0 ? "長い" : "短い"));
                }
            }
        }
        synchronized(navigationRouteChoices){navigationSharedChoicesEpoch.require(request);if(!context.equals(savedNavigationContext()))throw new Exception("検索中に案内状態が変わりました。選び直してください");JSONObject published=navigationRouteChoices.publish(destination,mode,point,choices,System.currentTimeMillis());sharedChoicesOrigin=new Location(origin);return decorateCalendarChoices(published,destination).put("originLatitude",origin.getLatitude()).put("originLongitude",origin.getLongitude()).put("stairsNotice",(NavigationTripReview.stairs(stairs,"transit".equals(mode)&&NavitimeNavigationClient.enabled(this))+("transit".equals(mode)&&NavitimeNavigationClient.enabled(this)?"\nこの検索サービスは路線バスを取得できません。バスは「バス中心で探す」を選んでください。":"")));}
    }
    private JSONObject sharedNavigationBusChoices(String destination)throws Exception {
        Location origin=getBestAvailableLocation();if(origin==null||System.currentTimeMillis()-origin.getTime()>180000)throw new Exception("google_current_location_unavailable");
        String point=GoogleNavigationClient.selectedDestinationCoordinates(destination);if(point.isEmpty()){GoogleNavigationClient.destinationCoordinates(this,destination);point=GoogleNavigationClient.selectedDestinationCoordinates(destination);}
        JSONArray routes=GoogleNavigationClient.routes(this,origin.getLatitude(),origin.getLongitude(),destination,"transit",true,true);
        synchronized(navigationRouteChoices){sharedChoicesOrigin=new Location(origin);return navigationRouteChoices.publish(destination,"transit",point,routes,System.currentTimeMillis()).put("stairsNotice","バス中心のGoogle経路です。路線・乗降場所を確認してください。バスのない候補へ自動変更しません。");}
    }
    private NavigationNativeEnvironment navigationNativeEnvironment;
    private android.app.Activity navigationNativeOwner(){return navigationNativeEnvironment==null?this:navigationNativeEnvironment.dialogs;}
    private void startReviewedNativeNavigation(){if(navigationNativeEnvironment==null)startSelectedGoogleMapsNavigation();else navigationNativeEnvironment.started.run();}
    private void disposeNativeNavigationReview(){cancelSavedNavigationPreview();navigationSavedPreviewJob.close();}
    private void showSharedNavigationRouteChoices() {showSharedNavigationRouteChoices(false);}
    private void showSharedNavigationRouteChoices(boolean nowOnly) {showSharedNavigationRouteChoices(nowOnly,false);}
    private void showSharedNavigationRouteChoices(boolean nowOnly,boolean busOnly) {
        if(navigationNativeCommitting)return;final String destination=normalizeNavigationDestination(navigationDestinationInput.getText().toString());Object tag=navigationDestinationInput.getTag();final String label=tag instanceof JSONObject?((JSONObject)tag).optString("name",destination):destination,mode=navigationMode();String key="shared|"+label+"|"+mode+"|"+nowOnly+"|"+busOnly;if(key.equals(navigationNativeSearchKey)&&navigationLoadingDialog!=null&&navigationLoadingDialog.isShowing())return;cancelSavedNavigationPreview();navigationNativeSearchKey=key;final long started=System.nanoTime();android.app.ProgressDialog loading=new android.app.ProgressDialog(navigationNativeOwner());loading.setMessage("ロキ共通の経路を確認中…");loading.setCancelable(true);loading.setOnCancelListener(d->cancelSavedNavigationPreview());loading.show();navigationLoadingDialog=loading;watchNativeNavigationPreview(loading,navigationNativeSearchKey);android.view.Choreographer.getInstance().postFrameCallback(frame->navigationSmoothMetrics.mark("actionFrame",started));
        navigationSavedPreviewJob.submit(()->{if(navigationNativeEnvironment!=null)return navigationNativeEnvironment.request.run("shared",label);if(!label.equals(destination)&&GoogleNavigationClient.selectedDestinationCoordinates(label).isEmpty()){double[] xy=geocodeNavigationDestination(destination);if(xy==null)throw new Exception("navigation_destination_unavailable");Address address=new Address(Locale.JAPAN);address.setLatitude(xy[0]);address.setLongitude(xy[1]);GoogleNavigationClient.rememberDestination(label,address);}return busOnly?sharedNavigationBusChoices(label):sharedNavigationRouteChoices(label,mode,nowOnly);},(ticket,value,error)->runOnUiThread(()->{
          if(!navigationSavedPreviewJob.current(ticket)||isFinishing()||isDestroyed())return;loading.dismiss();if(navigationLoadingDialog==loading)navigationLoadingDialog=null;navigationSmoothMetrics.mark("searchTotal",started);if(error!=null){updateStatus("経路候補を取得できません",error.getMessage());return;}if(!mode.equals(navigationMode())||!destination.equals(normalizeNavigationDestination(navigationDestinationInput.getText().toString()))){cancelSavedNavigationPreview();updateStatus("検索条件が変わりました","新しい条件で候補を取り直してください。案内は開始していません");return;}
          try{JSONObject response=(JSONObject)value;JSONArray choices=response.getJSONArray("choices");if(choices.length()==0)throw new Exception("経路候補がありません。条件を確認して選び直してください");updateStatus("経路を選んでください","確認するまで新しい案内は開始しません");boolean stairs=getSharedPreferences("loki_navigation_controls",0).getBoolean("avoidStairs",false);String[] labels=new String[choices.length()];for(int i=0;i<labels.length;i++)labels[i]=choices.getJSONObject(i).getString("label");navigationChoicesDialog=new AlertDialog.Builder(navigationNativeOwner()).setTitle("ロキ共通の経路を選択").setItems(labels,(d,which)->{try{if(!navigationSavedPreviewJob.current(ticket))return;String candidateId=choices.getJSONObject(which).getString("id");JSONObject preview=navigationRouteChoices.select(candidateId,label,mode,GoogleNavigationClient.selectedDestinationCoordinates(label),System.currentTimeMillis());java.util.concurrent.atomic.AtomicBoolean once=new java.util.concurrent.atomic.AtomicBoolean();navigationConfirmDialog=new AlertDialog.Builder(navigationNativeOwner()).setTitle("出発前に経路を確認").setMessage(NavigationTripReview.text(preview)+"\n"+calendarArrivalNotice(label,TransitJourney.duration(preview.optString("duration")))+"\n"+(NavigationTripReview.stairs(stairs,"transit".equals(mode)&&NavitimeNavigationClient.enabled(this))+("transit".equals(mode)&&NavitimeNavigationClient.enabled(this)?"\nこの検索サービスは路線バスを取得できません。バスは「バス中心で探す」を選んでください。":""))).setPositiveButton("この経路で開始",(a,w)->{try{if(!navigationSavedPreviewJob.current(ticket)||!once.compareAndSet(false,true)||stairs!=getSharedPreferences("loki_navigation_controls",0).getBoolean("avoidStairs",false)||!mode.equals(navigationMode())||!destination.equals(normalizeNavigationDestination(navigationDestinationInput.getText().toString())))throw new Exception("changed");stagedNavigationRoute=navigationRouteChoices.select(candidateId,label,mode,GoogleNavigationClient.selectedDestinationCoordinates(label),System.currentTimeMillis());stagedNavigationDestination=label;navigationDestinationInput.setText(label);startReviewedNativeNavigation();}catch(Exception changed){updateStatus("経路を選び直してください","条件が変わったか、候補の期限が切れました。重複して送信しません。");}}).setNegativeButton("キャンセル",(cancelDialog,cancelButton)->cancelSavedNavigationPreview()).setOnCancelListener(cancelledDialog->cancelSavedNavigationPreview()).show();}catch(Exception expired){updateStatus("経路選択の期限切れ","再検索してください");}}).setNegativeButton("キャンセル",(cancelDialog,cancelButton)->cancelSavedNavigationPreview()).setOnCancelListener(cancelledDialog->cancelSavedNavigationPreview()).show();}catch(Exception invalid){updateStatus("候補を確認できません",invalid.getMessage());}
        }));
    }

    private void startSelectedGoogleMapsNavigation() {
        if(!savedNavigationStarting)ConversationWorkspace.file(this,"saved-navigation-active").delete();
        NavigationRestState.clear(this);navigationResumingAt=0;navigationArrivalPendingAt=0;navigationArrivalPendingDestination="";navigationArrivalDismissUntil=0;
        JSONObject chosen=stagedNavigationRoute;
        String chosenDestination=stagedNavigationDestination;
        stagedNavigationRoute=null;stagedNavigationDestination="";
        navigationCompletedUntil = 0;
        navigationCompletedDestination = "";
        arrivalCandidateSince = 0;
        clearStoredNavigationRoute();
        selectedNavigationRoute=chosen;selectedNavigationDestination=chosenDestination;
        noRouteTarget = ""; noRouteMode = "";
        navigationRouteRetryAfterMs = 0;
        try {
            Class.forName("com.example.rokidgeminisecretary.SdkPhoneBridge").getMethod("stopAndRelease").invoke(null);
        } catch (ClassNotFoundException manualBuild) { }
        catch (Exception failure) { failNavigationStart("SDKナビを停止できませんでした"); updateStatus("ナビ切替", "SDKナビを停止できませんでした"); return; }
        String destination = navigationDestinationInput == null ? ""
                : navigationDestinationInput.getText().toString().trim();
        destination = normalizeNavigationDestination(destination);
        if (destination.length() == 0) {
            confirmedSharedDestination = "";
            confirmedSharedUntil = 0L;
            confirmedSharedNavigationSeen = false;
            clearStoredNavigationRoute();
            // Let Google Maps own destination and mode selection. Its
            // navigation notification still feeds the glasses HUD, while an
            // old value from this optional field can no longer be reused.
            setNavigationHudSuppressed(false);
            Intent maps = getPackageManager().getLaunchIntentForPackage(
                    "com.google.android.apps.maps");
            if (maps == null) {
                maps = new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://www.google.com/maps"));
            }
            maps.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(maps);
            updateStatus("Googleマップ起動", "Googleマップで目的地と移動手段を選んでください");
            return;
        }
        if (navigationDestinationInput != null) navigationDestinationInput.setText(destination);
        // Explicit MAP input is as authoritative as a confirmed share. Maps
        // notifications frequently omit the destination, including bicycle trips.
        confirmedSharedDestination = destination;
        confirmedSharedUntil = System.currentTimeMillis()
                + ("transit".equals(navigationMode()) ? MAP_ROUTE_CACHE_MS : 2L * 60L * 60L * 1000L);
        confirmedSharedNavigationSeen = false;
        setNavigationHudSuppressed(false);
        final String mode = navigationMode();
        prepareNavigationRouteAsync(destination, mode);
        // Preparing a different destination clears the old cache and its shared identity.
        // Restore this explicit UI selection AFTER that reset, not before it.
        confirmedSharedDestination = destination;
        confirmedSharedUntil = System.currentTimeMillis()
                + ("transit".equals(navigationMode()) ? MAP_ROUTE_CACHE_MS : 2L * 60L * 60L * 1000L);
        confirmedSharedNavigationSeen = false;
        Log.d("LokiGoogleNav", "map_start mode=" + mode);
        if("transit".equals(mode) && chosen!=null && destination.equals(chosenDestination)) {
            try {
                String summary=chosen.optString("lokiSelectionLabel",NavigationRouteChoices.label(chosen,0));
                Intent own=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT|Intent.FLAG_ACTIVITY_NEW_TASK);startActivity(own);
                NavigationStartAck launched=navigationStartAck;if(launched!=null)launched.screen();
                updateStatus("ロキの選択経路（グラスと共通）",destination+"\n"+summary);
                final String mapsTarget=destination;
                new AlertDialog.Builder(this).setTitle("ロキの選択経路").setMessage(destination+"\n"+summary+"\nグラスもこの経路を表示します。Googleマップは別計算のため、選択経路の一致は保証されません。")
                    .setPositiveButton("閉じる",null).setNeutralButton("Googleマップで別途確認",(d,w)->startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.google.com/maps/dir/?api=1&destination="+Uri.encode(GoogleNavigationClient.selectedDestinationCoordinates(mapsTarget))+"&travelmode=transit")))).show();
                return;
            }catch(Exception failure){failNavigationStart("選択経路の表示に失敗しました");return;}
        }
        Intent intent;
        if (destination.length() == 0) {
            intent = getPackageManager().getLaunchIntentForPackage(
                    "com.google.android.apps.maps");
            if (intent == null) {
                intent = new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://www.google.com/maps"));
            }
        } else {
            Uri directions = Uri.parse("https://www.google.com/maps/dir/?api=1&dir_action=navigate"
                    + "&destination=" + Uri.encode(GoogleNavigationClient.selectedDestinationCoordinates(destination).isEmpty()
                            ? destination : GoogleNavigationClient.selectedDestinationCoordinates(destination))
                    + (GoogleNavigationClient.selectedDestinationPlaceId(destination).isEmpty() ? ""
                            : "&destination_place_id=" + Uri.encode(GoogleNavigationClient.selectedDestinationPlaceId(destination)))
                    + "&travelmode=" + Uri.encode(mode)
                    );
            if(!"transit".equals(mode)) {
                String coordinate=GoogleNavigationClient.selectedDestinationCoordinates(destination);
                String nativeMode="walking".equals(mode)?"w":"bicycling".equals(mode)?"b":"d";
                directions=Uri.parse("google.navigation:q="+Uri.encode(coordinate.isEmpty()?destination:coordinate)+"&mode="+nativeMode+(chosen!=null&&chosen.optBoolean("lokiAvoidHighways")?"&avoid=h":""));
            }
            intent = new Intent(Intent.ACTION_VIEW, directions);
            intent.setPackage("com.google.android.apps.maps");
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(intent);
            NavigationStartAck launched=navigationStartAck;if(launched!=null)launched.screen();
            String permissionHint = hasNotificationListenerAccess()
                    ? "案内開始後、進路通知をグラスへ表示します"
                    : "通知アクセスが未許可です。操作内のMAILから許可してください";
            updateStatus(destination.length() == 0 ? "Googleマップ起動" : "MAPナビ起動",
                    permissionHint);
        } catch (Exception firstError) {
            try {
                Intent browser = new Intent(Intent.ACTION_VIEW,
                        destination.length() == 0
                                ? Uri.parse("https://www.google.com/maps")
                                : Uri.parse("https://www.google.com/maps/dir/?api=1&dir_action=navigate"
                                        + "&destination=" + Uri.encode(destination)
                                        ));
                startActivity(browser);
                NavigationStartAck launched=navigationStartAck;if(launched!=null)launched.screen();
                updateStatus("Googleマップをブラウザで起動",
                        "Googleマップアプリが見つかりませんでした");
            } catch (Exception secondError) {
                failNavigationStart("画面起動失敗: "+secondError.getMessage()); updateStatus("MAP起動失敗", secondError.getMessage());
            }
        }
    }

    private String normalizeNavigationDestination(String value) {
        String destination = value == null ? "" : value.trim();
        destination = destination.replaceFirst("^(徒歩|歩き|車|自転車|電車)で", "");
        destination = destination.replaceFirst("(まで|へ|に行く|にいく)$", "");
        return destination.trim();
    }

    private String navigationMode() {
        String mode = getPreferences().getString(KEY_MAP_ROUTE_MODE, "walking");
        if (!"walking".equals(mode) && !"driving".equals(mode) && !"transit".equals(mode)
                && !"bicycling".equals(mode)) return "walking";
        return mode;
    }

    private String navigationModeLabel(String mode) {
        if ("transit".equals(mode)) return "公共交通";
        if ("driving".equals(mode)) return "車";
        if ("bicycling".equals(mode)) return "自転車";
        return "徒歩";
    }


    private synchronized void clearStoredNavigationRoute() {
        navigationReferenceCache=null;
        selectedNavigationRoute=null;selectedNavigationDestination="";
        googleRouteGeneration++;
        multimodalJourney = null;
        arrivalCandidateSince = 0;
        transitAccess = null;
        confirmedSharedDestination = "";
        confirmedSharedUntil = 0L;
        confirmedSharedNavigationSeen = false;
        googleRouteCache = null;
        transitJourneyTarget = "";
        getPreferences().edit()
                .remove(KEY_MAP_ROUTE_POINTS)
                .remove(KEY_MAP_ROUTE_MANEUVERS)
                .remove(KEY_MAP_ROUTE_DESTINATION)
                .remove(KEY_MAP_ROUTE_TIME)
                .remove(KEY_MAP_ROUTE_ERROR)
                .remove(KEY_MAP_ROUTE_DISTANCE)
                .remove(KEY_MAP_ROUTE_DURATION)
                .remove(KEY_MAP_ROUTE_DATA_VERSION)
                .apply();
    }

    private boolean isNavigationHudSuppressed() {
        return getPreferences().getBoolean(KEY_NAVIGATION_HUD_SUPPRESSED, false);
    }

    private void setNavigationHudSuppressed(boolean suppressed) {
        if (suppressed && transitAccess != null) clearStoredNavigationRoute();
        getPreferences().edit().putBoolean(KEY_NAVIGATION_HUD_SUPPRESSED, suppressed).apply();
        if (Looper.myLooper() == Looper.getMainLooper()) {
            updateNavigationHudButton();
        } else {
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    updateNavigationHudButton();
                }
            });
        }
    }

    private String destinationUndoBefore,destinationUndoAfter;private boolean destinationRestoring;private long destinationEditAt;
    String undoDestinationDraft(){if(navigationDestinationInput==null||destinationUndoAfter==null)return "戻せる入力はありません";if(!destinationUndoAfter.equals(navigationDestinationInput.getText().toString()))return "目的地が変わっています。上書きしません";destinationRestoring=true;try{navigationDestinationInput.setText(destinationUndoBefore);destinationUndoAfter=null;stagedNavigationRoute=null;stagedNavigationDestination="";return "入力だけを戻しました。案内中の経路は変更しません";}finally{destinationRestoring=false;}}
    JSONObject cachedRouteForHandoff()throws Exception{SharedPreferences p=getPreferences();return new JSONObject().put("destination",p.getString(KEY_MAP_ROUTE_DESTINATION,"")).put("mode",p.getString(KEY_MAP_ROUTE_MODE,"")).put("at",p.getLong(KEY_MAP_ROUTE_TIME,0)).put("distance",p.getFloat(KEY_MAP_ROUTE_DISTANCE,-1)).put("duration",p.getFloat(KEY_MAP_ROUTE_DURATION,-1)).put("points",p.getString(KEY_MAP_ROUTE_POINTS,""));}
    JSONObject navigationHealth()throws Exception{
        SharedPreferences p=getPreferences();Location location=getBestAvailableLocation();long now=System.currentTimeMillis(),routeAt=p.getLong(KEY_MAP_ROUTE_TIME,0L);String selected=p.getString(KEY_MAP_ROUTE_DESTINATION,""),requested=confirmedSharedDestination;
        JSONObject health=NavigationHealthPolicy.snapshot(now,routeAt,location==null?0:location.getTime(),navigationRouteTimedOut()?"google_route_timeout":p.getString(KEY_MAP_ROUTE_ERROR,""),navigationRouteFetchInFlight&&!navigationRouteTimedOut(),selected,requested,p.getString(KEY_MAP_ROUTE_POINTS,""));
        boolean fresh=location!=null&&location.hasAccuracy()&&("transit".equals(navigationMode())?NavigationDeviation.validFix(now,location.getTime(),location.getAccuracy()):NavigationTurnFix.fresh(now,location.getTime(),location.getAccuracy()));
        String recovery=navigationRouteTimedOut()?"経路検索が時間切れです。前の検索を終了中です。":navigationRouteFetchInFlight?"経路を再探索中です。更新前の曲がり角は読み上げません。":navigationDeviation.status();
        health.put("guidancePositionConfirmed",fresh).put("recoveryMessage",recovery);health.put("message",health.getString("message")+(recovery.isEmpty()?"":"\n"+recovery)+(fresh?"":"\n位置未確認：曲がり角・降車の音声案内は保留します"));return health;
    }
    private long navigationCalendarStart;private String navigationCalendarPlace="";private final NavigationWalkProgress navigationCycleProgress=new NavigationWalkProgress(20);
    private void rememberCalendarNavigation(JSONObject event){if(event==null)return;navigationCalendarStart=event.optBoolean("allDay")?0:event.optLong("begin",0);navigationCalendarPlace=event.optString("location");}
    private String calendarArrivalNotice(String destination,double seconds){return CalendarArrivalNotice.matches(navigationCalendarPlace,destination)?CalendarArrivalNotice.text(navigationCalendarStart,seconds,System.currentTimeMillis()):"";}
    private JSONObject decorateCalendarChoices(JSONObject out,String destination)throws Exception{JSONArray rows=out.optJSONArray("choices");if(rows!=null)for(int i=0;i<rows.length();i++){JSONObject row=rows.getJSONObject(i);String note=calendarArrivalNotice(destination,row.optDouble("durationSeconds",-1));if(!note.isEmpty())row.put("review",row.optString("review")+"\n"+note);}return out;}
    private boolean manualNavigationArrival(){if(!selectedEntryName.isEmpty()&&selectedEntryDestination.equals(getPreferences().getString(KEY_MAP_ROUTE_DESTINATION,"")))return true;return getSharedPreferences("loki_navigation_controls",0).getBoolean("manualArrival",true);}
    private void noteNavigationArrival(String destination){if(System.currentTimeMillis()<navigationArrivalDismissUntil||destination==null||destination.isEmpty())return;navigationArrivalPendingDestination=destination;navigationArrivalPendingAt=System.currentTimeMillis();}
    private JSONObject navigationControl(String action)throws Exception{
        String destination=getPreferences().getString(KEY_MAP_ROUTE_DESTINATION,"");String mode=navigationMode();
        if(action.equals("pause_guidance")){if(navigationLastPacket==null||!navigationLastPacket.optBoolean("navigationActive"))throw new Exception("案内中の経路がありません。目的地と経路を確認してください");NavigationRestState.pause(this,destination,mode,GoogleNavigationClient.selectedDestinationCoordinates(destination));navigationResumingAt=0;return new JSONObject().put("ok",true).put("message","ロキのナビを一時停止しました。Googleマップ側の音声設定は別です。");}
        if(action.equals("resume_guidance")){JSONObject rest=NavigationRestState.read(this);if(!NavigationRestState.matches(rest,destination,mode))throw new Exception("一時停止した目的地と現在の目的地を確認してください");if(navigationDestinationInput==null||!NavigationTripReview.inputBound(destination,normalizeNavigationDestination(navigationDestinationInput.getText().toString())))throw new Exception("入力中の目的地が変わっています。一時停止した目的地を確認してください");if(rest.optBoolean("needsReview"))throw new Exception("一時停止の記録が古いため、目的地を選び直して開始してください");setNavigationHudSuppressed(false);if("transit".equals(mode)){runOnUiThread(()->showSharedNavigationRouteChoices(true));return new JSONObject().put("ok",true).put("message","スマホで現在時刻の経路候補を確認してください。選択するまで一時停止を保持します。");}String point=rest.optString("point");if(!point.isEmpty()){JSONObject xy=NavigationStopover.point(destination,point);Address address=new Address(Locale.JAPAN);address.setLatitude(xy.getDouble("latitude"));address.setLongitude(xy.getDouble("longitude"));GoogleNavigationClient.rememberDestination(destination,address);}navigationResumingAt=System.currentTimeMillis();NavigationRestState.clear(this);navigationRouteRetryAfterMs=0;prepareNavigationRouteAsync(destination,mode,false);return new JSONObject().put("ok",true).put("message","現在地から経路を再取得しています。完了まで案内を保留します。");}
        if(action.equals("reject_arrival")){navigationArrivalPendingAt=0;navigationArrivalDismissUntil=System.currentTimeMillis()+120000;return new JSONObject().put("ok",true).put("message","到着確認を見送りました。案内を継続します。");}
        if(action.equals("confirm_arrival")){if(navigationArrivalPendingAt<=0||System.currentTimeMillis()-navigationArrivalPendingAt>120000||!destination.equals(navigationArrivalPendingDestination))throw new Exception("目的地付近の確認がありません。現在地と目的地を確認してください");JSONObject result=stopNavigationFromGlass();return result.put("message","到着を確認しました。"+result.getString("message"));}
        if(action.equals("undo_board")){MultimodalJourney plan=multimodalJourney;if(isNavigationHudSuppressed()||plan==null||!plan.undoBoard(System.currentTimeMillis()))throw new Exception("直前5分以内の手動の乗車確認だけ取り消せます。現在の区間を確認してください");navigationReferenceCache=googleRouteCache;googleRouteGeneration++;googleRouteCache=null;navigationRouteRetryAfterMs=0;noRouteUntil=0;prepareGoogleNavigationRoute(plan.destination,"transit",false);return new JSONObject().put("ok",true).put("message","乗車確認を取り消し、乗車前の区間を準備しています");}
        if(action.equals("mark_late")){NavigationDiagnosticNotes.mark(this,"late",navigationLastPacket);return new JSONObject().put("ok",true).put("message","案内が遅いと感じた状態を端末内に記録しました。");}
        throw new Exception("操作を確認してください");
    }
    private JSONObject navigationReviewRoute()throws Exception{
        GoogleRouteCache cache=googleRouteCache;if(cache!=null&&cache.destination.equals(getPreferences().getString(KEY_MAP_ROUTE_DESTINATION,""))&&cache.journey!=null){JSONArray steps=new JSONArray();for(TransitJourney.Leg leg:cache.journey.legs){JSONObject step=new JSONObject().put("travelMode",leg.travelMode).put("navigationInstruction",new JSONObject().put("instructions",leg.instruction));if("TRANSIT".equals(leg.travelMode))step.put("transitDetails",new JSONObject(leg.transitDetailsJson));steps.put(step);}return new JSONObject().put("legs",new JSONArray().put(new JSONObject().put("steps",steps)));}return selectedNavigationRoute!=null&&selectedNavigationDestination.equals(getPreferences().getString(KEY_MAP_ROUTE_DESTINATION,""))?selectedNavigationRoute:null;
    }
    private void requireConnectionReview()throws Exception{MultimodalJourney plan=multimodalJourney;if(plan==null||!NavigationTripReview.missedAllowed(navigationMode(),plan.phase.name())||!NavigationScheduleNotice.reviewAllowed(navigationLastPacket))throw new Exception("公共交通の乗車前に利用してください。乗車中は経路を切り替えません。");}
    private void showNextConnectionReview(){try{requireConnectionReview();if(savedNavigationActive()!=null){showMissedSavedNavigation();return;}if(!NavigationTripReview.inputBound(getPreferences().getString(KEY_MAP_ROUTE_DESTINATION,""),normalizeNavigationDestination(navigationDestinationInput.getText().toString())))throw new Exception("入力中の目的地と案内先が異なります。目的地を確認してください");new AlertDialog.Builder(this).setTitle("次の便を確認").setMessage("案内を一時停止し、現在地・現在時刻から候補を取り直します。候補の選択と開始確認まで、別の便へ切り替えません。").setPositiveButton("候補を取り直す",(d,w)->{try{requireConnectionReview();navigationControl("pause_guidance");showSharedNavigationRouteChoices(true);}catch(Exception e){updateStatus("候補を確認できません",e.getMessage());}}).setNegativeButton("戻る",null).show();}catch(Exception e){updateStatus("乗車状態を確認してください",e.getMessage());}}
    private void showNavigationControls(){String[] items={"ナビを一時停止","現在地から再開","乗れなかった・次の候補を探す","経路を順番に確認","階段回避の希望","到着を確認して終了","まだ到着していない","到着確認の方法","診断の保存範囲","案内の不具合を記録","診断を表示・共有","診断記録を削除"};new AlertDialog.Builder(this).setTitle("ナビの休憩・到着確認・診断").setItems(items,(d,i)->{try{
        if(i==0||i==1||i==5||i==6){String action=i==0?"pause_guidance":i==1?"resume_guidance":i==5?"confirm_arrival":"reject_arrival";new AlertDialog.Builder(this).setTitle(items[i]).setMessage(i==1?"現在地と目的地を経路APIへ送り直します。公共交通は候補を選び直します。":i==5?"選択した目的地に到着したことを確認して、ロキの案内を終了しますか？":"この操作を実行しますか？").setPositiveButton("実行",(a,b)->{try{JSONObject result=navigationControl(action);updateStatus(items[i],result.optString("message"));}catch(Exception e){updateStatus("操作を確認してください",e.getMessage());}}).setNegativeButton("戻る",null).show();}
        else if(i==2){if(!NavigationTripReview.inputBound(getPreferences().getString(KEY_MAP_ROUTE_DESTINATION,""),normalizeNavigationDestination(navigationDestinationInput.getText().toString())))throw new Exception("入力中の目的地と現在の案内先が異なります。目的地を確認してください");MultimodalJourney plan=multimodalJourney;if(!NavigationTripReview.missedAllowed(navigationMode(),plan==null?"":plan.phase.name()))throw new Exception("公共交通の乗車待ちで利用してください。乗車中は降車後に操作してください");new AlertDialog.Builder(this).setMessage("ロキの案内を一時停止し、現在地・現在時刻から候補を取り直します。選択と経路確認が済むまで別の便へ切り替えません。").setPositiveButton("候補を取り直す",(a,b)->{try{navigationControl("pause_guidance");showSharedNavigationRouteChoices(true);}catch(Exception e){updateStatus("候補を取得できません",e.getMessage());}}).setNegativeButton("戻る",null).show();}
        else if(i==3)new AlertDialog.Builder(this).setTitle("経路を順番に確認").setMessage(NavigationTripReview.text(navigationReviewRoute())).setPositiveButton("閉じる",null).show();
        else if(i==4){boolean before=getSharedPreferences("loki_navigation_controls",0).getBoolean("avoidStairs",false);new AlertDialog.Builder(this).setTitle("階段回避の希望").setMessage(NavigationTripReview.stairs(before,"transit".equals(navigationMode())&&NavitimeNavigationClient.enabled(this))+"\n設定は次回の候補検索から適用します。設備の休止や、実際に階段がないことまでは保証できません。").setPositiveButton(before?"希望を解除":"階段回避を希望",(a,b)->{getSharedPreferences("loki_navigation_controls",0).edit().putBoolean("avoidStairs",!before).commit();navigationRouteChoices.clear();sharedChoicesOrigin=null;}).setNegativeButton("閉じる",null).show();}
        else if(i==7){boolean before=manualNavigationArrival();new AlertDialog.Builder(this).setTitle("到着確認の方法").setMessage(before?"目的地付近の判定後、利用者が確認して終了します。":"現在は従来の自動終了です。").setPositiveButton(before?"従来の自動終了にする":"確認して終了にする",(a,b)->getSharedPreferences("loki_navigation_controls",0).edit().putBoolean("manualArrival",!before).commit()).setNegativeButton("閉じる",null).show();}
        else if(i==8){TextView scopeInfo=new TextView(this);scopeInfo.setPadding(24,16,24,16);scopeInfo.setText("現在の設定："+NavigationDiagnosticNotes.scope(this)+"\n既定は保存しません。会話・目的地名・APIキーは記録しません。位置を含める場合だけ座標を保存します。範囲変更時は既存の診断記録を削除します。保持24時間・100件です。");new AlertDialog.Builder(this).setTitle("診断の保存範囲").setView(scopeInfo).setItems(new String[]{"保存しない","位置なしで記録","位置を含めて記録"},(a,b)->{try{NavigationDiagnosticNotes.clear(this);NavigationDiagnosticNotes.configure(this,new String[]{"off","metrics","location"}[b]);}catch(Exception e){updateStatus("設定できません",e.getMessage());}}).setNegativeButton("閉じる",null).show();
        }
        else if(i==9)new AlertDialog.Builder(this).setTitle("不具合の種類").setItems(new String[]{"案内が遅い","方向が違う","経路が違う","その他"},(a,b)->{try{NavigationDiagnosticNotes.mark(this,new String[]{"late","direction","route","other"}[b],navigationLastPacket);updateStatus("診断を保存しました","選んだ範囲で現在の状態だけ記録しました");}catch(Exception e){updateStatus("診断を保存していません",e.getMessage());}}).setNegativeButton("閉じる",null).show();
        else if(i==10){String report=NavigationDiagnosticNotes.read(this).toString(2);TextView text=new TextView(this);text.setText(report);text.setTextIsSelectable(true);ScrollView scroll=new ScrollView(this);scroll.addView(text);new AlertDialog.Builder(this).setTitle("ナビの診断記録").setView(scroll).setPositiveButton("テキストを共有",(a,b)->startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,report),"診断の共有先"))).setNegativeButton("閉じる",null).show();}
        else if(i==11)new AlertDialog.Builder(this).setMessage("端末内のナビ診断記録を削除しますか？").setPositiveButton("削除",(a,b)->NavigationDiagnosticNotes.clear(this)).setNegativeButton("戻る",null).show();
    }catch(Exception e){updateStatus("ナビ操作を確認してください",e.getMessage());}}).setNegativeButton("閉じる",null).show();}

    private void showNavigationStopover(){showNavigationStopover("");}
    private void showNavigationStopover(String initialQuery){try{
        JSONObject current=NavigationStopover.read(this);String status=current==null?"立ち寄りは未設定です。最終目的地を候補から選んでから追加してください。":("FINAL".equals(current.optString("phase"))?"最終目的地へ案内する設定です。":"立ち寄り中です。到着後に「立ち寄り完了」で最終目的地へ進みます。")+"\n最終："+current.getJSONObject("final").getString("name")+"\n立寄："+current.getJSONObject("stop").getString("name");
        Button clear=new Button(this);clear.setText("立ち寄り設定を解除");clear.setOnClickListener(v->new AlertDialog.Builder(this).setMessage("保存した立ち寄り先と最終目的地を削除します。現在のナビの目的地は変更しません。").setPositiveButton("設定を解除",(a,b)->{NavigationStopover.clear(this);updateStatus("立ち寄り設定を解除しました","現在のナビは変更していません");}).setNegativeButton("戻る",null).show());
        new AlertDialog.Builder(this).setTitle("立ち寄り・最終目的地").setView(clear).setMessage(status+"\n保持は24時間以内・1か所です。完了操作は現在の案内先が立ち寄り先と一致する場合だけ行えます。").setPositiveButton("立ち寄りを追加",(d,w)->{
            final String destination=navigationDestinationInput.getText().toString().trim(),mode=navigationMode(),coordinates=GoogleNavigationClient.selectedDestinationCoordinates(destination);if(coordinates.isEmpty()){updateStatus("最終目的地を確認してください","目的地の候補を選び、座標が確認できてから立ち寄りを追加してください");return;}
            Runnable choose=()->NavigationStopoverDialog.show(this,initialQuery,(label,address)->{if(!destination.equals(navigationDestinationInput.getText().toString().trim())||!mode.equals(navigationMode())){updateStatus("目的地を保持しました","検索中に目的地・移動手段が変わりました");return;}
                new AlertDialog.Builder(this).setTitle("立ち寄り経路を開始").setMessage("立寄："+label+"\n最終："+destination+"\nこの2地点を端末内に暗号化して保持し、まず立ち寄り先への経路を確認します。").setPositiveButton("立ち寄りを設定して開始",(confirm,b)->{try{if(!destination.equals(navigationDestinationInput.getText().toString().trim())||!mode.equals(navigationMode()))throw new Exception();NavigationStopover.prepare(this,destination,coordinates,label,address.getLatitude()+","+address.getLongitude(),mode);GoogleNavigationClient.rememberDestination(label,address);stagedNavigationRoute=null;stagedNavigationDestination="";navigationDestinationInput.setTag(null);navigationDestinationInput.setText(label);if(initialQuery.isEmpty())launchSelectedGoogleMapsNavigation();else showSharedNavigationRouteChoices(false);}catch(Exception changed){updateStatus("立ち寄りを開始できません","目的地・移動手段と通信を確認してください");}}).setNegativeButton("戻る",null).show();});
            if(current!=null)new AlertDialog.Builder(this).setMessage("保存済みの立ち寄りを置き換えますか？ 現在の入力先を新しい最終目的地として使います。").setPositiveButton("場所を選ぶ",(a,b)->choose.run()).setNegativeButton("戻る",null).show();else choose.run();
        }).setNeutralButton("立ち寄り完了",(d,w)->{if(current==null){updateStatus("立ち寄りは未設定です","");return;}new AlertDialog.Builder(this).setMessage("最終目的地へ経路を切り替えますか？\n"+current.optJSONObject("final").optString("name")).setPositiveButton("最終目的地へ",(a,b)->{try{JSONObject point=NavigationStopover.finish(this,current.getString("id"),navigationDestinationInput.getText().toString().trim(),navigationMode());Address address=new Address(Locale.JAPAN);address.setLatitude(point.getDouble("latitude"));address.setLongitude(point.getDouble("longitude"));String label=point.getString("name");GoogleNavigationClient.rememberDestination(label,address);navigationDestinationInput.setTag(null);navigationDestinationInput.setText(label);stagedNavigationRoute=null;stagedNavigationDestination="";launchSelectedGoogleMapsNavigation();}catch(Exception changed){updateStatus("最終目的地を確認してください","立ち寄り中の案内先が変わったか、保存期限が切れています");}}).setNegativeButton("戻る",null).show();}).setNegativeButton("閉じる",null).show();
    }catch(Exception invalid){updateStatus("立ち寄り記録を開けません","目的地を選び直してください");}}

    private void showNavigationRecovery(){try{JSONObject health=navigationHealth();new AlertDialog.Builder(this).setTitle("ナビの状態").setMessage(health.getString("message")+"\n選択経路はロキとグラスで共有します。Googleマップの内部選択と完全一致する保証はありません。").setPositiveButton("経路を再取得",(d,w)->new AlertDialog.Builder(this).setMessage("現在地と設定済みの目的地を経路APIへ送り、経路を再取得します。目的地は維持します。再取得で経路候補が変わる場合があります。").setPositiveButton("再取得",(a,b)->retryNavigationForUser()).setNegativeButton("戻る",null).show()).setNegativeButton("閉じる",null).show();}catch(Exception e){updateStatus("ナビ状態を取得できません","位置情報の権限と接続を確認してください");}}
    void retryNavigationForUser(){String destination=getPreferences().getString(KEY_MAP_ROUTE_DESTINATION,"");if(destination.isEmpty()&&navigationDestinationInput!=null)destination=navigationDestinationInput.getText().toString().trim();if(destination.isEmpty()){updateStatus("目的地がありません","ナビの目的地を選んでください");return;}prepareNavigationRouteAsync(destination,navigationMode());}
    private void updateNavigationHudButton() {
        if (navigationHudButton != null) {
            navigationHudButton.setText(isNavigationHudSuppressed() ? "メガネに案内を表示" : "メガネの案内表示を隠す");
        }
    }

    private void prepareNavigationRouteAsync(final String destination, final String mode) {
        noRouteUntil = 0; navigationRouteRetryAfterMs = 0; // Explicit user request may retry immediately.
        prepareNavigationRouteAsync(destination, mode, true);
    }

    private void prepareNavigationRouteAsync(final String destination, final String mode,
                                             boolean clearExisting) {
        if (GoogleNavigationClient.enabled(this)) {
            prepareGoogleNavigationRoute(destination, mode, clearExisting);
            return;
        }
        navigationRouteChange.begin(destination,mode,navigationChangeReason,navigationRemainingSeconds,navigationRemainingMetres,navigationRemainingAt,System.currentTimeMillis(),clearExisting||!destination.equals(navigationRemainingDestination)||!mode.equals(navigationRemainingMode));
        if ("transit".equals(mode)) {
            getPreferences().edit().putString(KEY_MAP_ROUTE_ERROR, "google_maps_not_verified").apply();
            runOnUiThread(() -> updateStatus("公共交通ナビ", "独立した駅までの経路には地図APIの接続確認が必要です"));
            return;
        }
        if (navigationRouteFetchInFlight) {
            if (clearExisting && !destination.equals(getPreferences().getString(KEY_MAP_ROUTE_DESTINATION, ""))) {
                clearStoredNavigationRoute();
                getPreferences().edit().putString(KEY_MAP_ROUTE_DESTINATION, destination).apply();
            }
            return;
        }
        if (!clearExisting && System.currentTimeMillis() < navigationRouteRetryAfterMs) return;
        final NavigationRouteDeadline deadline=new NavigationRouteDeadline();navigationRouteDeadline=deadline;navigationRouteFetchInFlight = true;
        if (clearExisting) {
            String existingDestination = getPreferences().getString(
                    KEY_MAP_ROUTE_DESTINATION, "").trim();
            if (!destination.equals(existingDestination)) {
                clearStoredNavigationRoute();
                // Keep the requested destination even while route acquisition is
                // pending. Otherwise one transient OSRM/geocoder failure removes
                // the retry key and the HUD can remain without a route forever.
                getPreferences().edit()
                        .putString(KEY_MAP_ROUTE_DESTINATION, destination)
                        .apply();
            }
        }
        new Thread(new Runnable() {
            @Override public void run() {
                NavigationRouteDeadline.enter(deadline);
                try {
                    final Location origin = getBestAvailableLocation();
                    if (origin == null) {
                        throw new IllegalStateException("current_location_unavailable");
                    }
                    double[] target = geocodeNavigationDestination(destination);
                    if (target == null) {
                        throw new IllegalStateException("destination_not_found");
                    }
                    NavigationRouteData routeData = NavigationRouteData.EMPTY;
                    Exception lastRouteError = null;
                    for (int attempt = 0; attempt < 3; attempt++) {
                        try {
                            routeData = fetchNavigationRoute(origin.getLatitude(),
                                    origin.getLongitude(), target[0], target[1], mode);
                            if (routeData.route.length() >= 2) break;
                            lastRouteError = new IllegalStateException("route_not_found");
                        } catch (Exception routeError) {
                            lastRouteError = routeError;
                            Log.w(TAG, "navigation route attempt " + (attempt + 1)
                                    + " failed", routeError);
                        }
                        if (attempt < 2) Thread.sleep(1200L * (attempt + 1));
                    }
                    JSONArray route = routeData.route;
                    if (route.length() < 2) {
                        if (lastRouteError != null) throw lastRouteError;
                        throw new IllegalStateException("route_not_found");
                    }
                    NavigationRouteDeadline.check();
                    if (!destination.equals(getPreferences().getString(KEY_MAP_ROUTE_DESTINATION, ""))) return;
                    if (!mode.equals(navigationMode())) return;
                    getPreferences().edit()
                            .putString(KEY_MAP_ROUTE_POINTS, route.toString())
                            .putString("map_cached_mode", mode)
                            .putString(KEY_MAP_ROUTE_MANEUVERS,
                                    routeData.maneuvers.toString())
                            .putString(KEY_MAP_ROUTE_DESTINATION, destination)
                            .putLong(KEY_MAP_ROUTE_TIME, System.currentTimeMillis())
                            .putFloat(KEY_MAP_ROUTE_DISTANCE,
                                    (float) routeData.distanceMeters)
                            .putFloat(KEY_MAP_ROUTE_DURATION,
                                    (float) routeData.durationSeconds)
                            .putInt(KEY_MAP_ROUTE_DATA_VERSION, 3)
                            .remove(KEY_MAP_ROUTE_ERROR)
                            .apply();
                    navigationRouteFailureCount = 0;
                    navigationRouteRetryAfterMs = 0L;
                    navigationRouteChange.finish(destination,mode,routeData.durationSeconds,routeData.distanceMeters,System.currentTimeMillis());
                    Log.i(TAG, "navigation route cached points=" + route.length());
                } catch (Exception error) {
                    navigationRouteFailureCount = Math.min(5,
                            navigationRouteFailureCount + 1);
                    navigationRouteRetryAfterMs = System.currentTimeMillis()
                            + Math.min(120000L,
                            10000L * (1L << Math.max(0, navigationRouteFailureCount - 1)));
                    getPreferences().edit()
                            .putString(KEY_MAP_ROUTE_ERROR,
                                    error.getMessage() == null
                                            ? error.getClass().getSimpleName()
                                            : error.getMessage())
                            .apply();
                    Log.w(TAG, "navigation route preparation failed", error);
                } finally {
                    NavigationRouteDeadline.leave();navigationRouteFetchInFlight = false;
                }
            }
        }, "NavigationRouteFetch").start();
    }

    private volatile String noRouteTarget = "", noRouteMode = "";
    private volatile long noRouteUntil;
    private volatile String desiredGoogleRouteMode = "";


    private synchronized void prepareGoogleNavigationRoute(final String destination, final String mode, boolean clear) {
        navigationRouteChange.begin(destination,mode,navigationChangeReason,navigationRemainingSeconds,navigationRemainingMetres,navigationRemainingAt,System.currentTimeMillis(),clear||!destination.equals(navigationRemainingDestination)||!mode.equals(navigationRemainingMode));
        final JSONObject chosenRoute=destination.equals(selectedNavigationDestination)?selectedNavigationRoute:null;
        desiredGoogleRouteMode = mode;
        if (clear) multimodalJourney = null;
        if (destination.trim().length() == 0) return;
        if (destination.equals(noRouteTarget) && mode.equals(noRouteMode)
                && System.currentTimeMillis() < noRouteUntil) return;
        if (clear && !destination.equals(getPreferences().getString(KEY_MAP_ROUTE_DESTINATION, ""))) {
            clearStoredNavigationRoute();
            if(chosenRoute!=null){selectedNavigationRoute=chosenRoute;selectedNavigationDestination=destination;}
            getPreferences().edit().putString(KEY_MAP_ROUTE_DESTINATION, destination).apply();
        }
        if ("transit".equals(mode)) {
            transitJourneyTarget = destination;
            transitJourneyTargetUntil = System.currentTimeMillis() + MAP_ROUTE_CACHE_MS;
        }
        else if (clear) transitJourneyTarget = "";
        // The requested destination owns the whole journey, including access,
        // rides, transfers and egress. A nearby station is not the final target.
        transitAccess = null;
        final long generation = googleRouteGeneration;
        if (navigationRouteFetchInFlight) {
            queueNavigationRefresh(destination,mode,generation);
            return;
        }
        if (System.currentTimeMillis() < navigationRouteRetryAfterMs) return;
        // A recalculation starts a new route identity. The old geometry and its
        // maneuvers may not be combined with the replacement response.
        if (!clear && googleRouteCache != null) {
            googleRouteGeneration++;
            navigationReferenceCache=googleRouteCache;
            googleRouteCache = null;
        }
        if (clear && !"transit".equals(mode)) multimodalJourney = null;
        final long requestGeneration = googleRouteGeneration;
        NavigationStartAck waiting=navigationStartAck;if(waiting!=null && waiting.done.getCount()!=0 && destination.equals(waiting.destination))waiting.generation=requestGeneration;
        final NavigationRouteDeadline deadline=new NavigationRouteDeadline();navigationRouteDeadline=deadline;navigationRouteFetchInFlight = true;
        new Thread(new Runnable() {
            @Override public void run() {
                NavigationRouteDeadline.enter(deadline);
                try {
                    Location origin = getBestAvailableLocation();
                    MultimodalJourney activePlan = multimodalJourney;
                    if ("transit".equals(mode) && activePlan != null && destination.equals(activePlan.destination)
                            && activePlan.phase != MultimodalJourney.Phase.FIRST_MILE) {
                        double[] station = activePlan.phase == MultimodalJourney.Phase.LAST_MILE ? activePlan.alighting : activePlan.boarding;
                        origin = new Location("multimodal-station");
                        origin.setLatitude(station[0]); origin.setLongitude(station[1]); origin.setTime(System.currentTimeMillis());
                    }
                    if (origin == null || System.currentTimeMillis() - origin.getTime() > 180000)
                        throw new Exception("google_current_location_unavailable");
                    final Location requestOrigin = origin;
                    if (requestGeneration != googleRouteGeneration) return;
                    final String routeTarget = destination;
                    WalkingFallback.Result<JSONObject> fetched = multimodalJourney != null && "transit".equals(mode) && destination.equals(multimodalJourney.destination)
                            ? new WalkingFallback.Result<JSONObject>(new JSONObject(), multimodalJourney.mode()) : WalkingFallback.fetch(mode,
                            new WalkingFallback.Request<JSONObject>() {
                                @Override public JSONObject fetch(String requestedMode) throws Exception {
                                    if(chosenRoute!=null && "transit".equals(requestedMode))return new JSONObject(chosenRoute.toString());
                                    if(chosenRoute!=null&&chosenRoute.optBoolean("lokiSavedLeg")&&requestedMode.equals(chosenRoute.optString("lokiSavedMode"))&&!chosenRoute.optBoolean("lokiSavedChoiceUsed")){chosenRoute.put("lokiSavedChoiceUsed",true);return new JSONObject(chosenRoute.toString());}
                                    JSONObject constrained=savedTransitRoute(requestOrigin,routeTarget,requestedMode);if(constrained!=null)return constrained;
                                    Log.d("LokiGoogleNav", "route_request mode=" + requestedMode);
                                    if ("transit".equals(requestedMode) && NavitimeNavigationClient.enabled(MainActivity.this)) return NavitimeNavigationClient.route(MainActivity.this,requestOrigin.getLatitude(),requestOrigin.getLongitude(),routeTarget);
                                    return GoogleNavigationClient.route(MainActivity.this,
                                            requestOrigin.getLatitude(), requestOrigin.getLongitude(), routeTarget, requestedMode);
                                }
                            });
                    MultimodalJourney plan = multimodalJourney;
                    if ("transit".equals(mode)) {
                        if (plan == null || !destination.equals(plan.destination)) {
                            plan = new MultimodalJourney(destination, GoogleNavigationClient.destinationCoordinates(MainActivity.this,destination),
                                    (chosenRoute!=null&&chosenRoute.optBoolean("lokiSavedLeg"))?"walking":(chosenRoute!=null?chosenRoute.optString("lokiAccessMode",getPreferences().getString("transit_access_mode","walking")):getPreferences().getString("transit_access_mode","walking")),
                                    (chosenRoute!=null&&chosenRoute.optBoolean("lokiSavedLeg"))?"walking":(chosenRoute!=null?chosenRoute.optString("lokiEgressMode",getPreferences().getString("transit_egress_mode","walking")):getPreferences().getString("transit_egress_mode","walking")));
                            plan.stations(fetched.value);
                            plan.startAtBoardingStop(origin.getLatitude(),origin.getLongitude(),origin.hasAccuracy()?origin.getAccuracy():-1,origin.getTime(),System.currentTimeMillis());
                            synchronized (MainActivity.this) {
                                if (requestGeneration != googleRouteGeneration) return;
                                multimodalJourney = plan;
                            }
                        }
                        JSONObject segment=plan.fetchPhase(origin.getLatitude(),origin.getLongitude(),
                                (a,b,x,y,m) -> GoogleNavigationClient.routeToPoint(MainActivity.this,a,b,x,y,m));
                        synchronized(MainActivity.this) {
                            if(requestGeneration!=googleRouteGeneration)return;
                            if(plan.phase==MultimodalJourney.Phase.TRANSIT_LEG) {
                                double[] previous=plan.alighting.clone(); plan.stations(segment);
                                if(!java.util.Arrays.equals(previous,plan.alighting))plan.egressPreview=null;
                            }
                        }
                        if (plan.phase != MultimodalJourney.Phase.LAST_MILE && plan.egressPreview == null) {
                            try { plan.egressPreview=GoogleNavigationClient.routeToPoint(MainActivity.this,
                                    plan.alighting[0],plan.alighting[1],plan.finalPoint[0],plan.finalPoint[1],plan.egressMode); }
                            catch(Exception previewUnavailable) { Log.i("LokiGoogleNav","egress preview unavailable; full totals withheld until refreshed"); }
                        }
                        fetched=new WalkingFallback.Result<JSONObject>(segment,plan.mode());
                    }
                    JSONObject route = fetched.value;
                    NavigationTransitValidity.require(route,System.currentTimeMillis());
                    TransitJourney journey = null;
                    if (!"driving".equals(mode)) {
                        try { journey = TransitJourney.parse(destination, route, System.currentTimeMillis()); }
                        catch (Exception stepError) {
                            Log.w("LokiGoogleNav", "journey_steps_unavailable_use_whole_route");
                        }
                    }
                    double[][] points = GooglePolyline.decode(route.getJSONObject("polyline").getString("encodedPolyline"));
                    if (points.length < 2) throw new Exception("google_route_parse_error");
                    JSONArray retained = new JSONArray();
                    for (int index : RouteGeometry.indices(points, MAP_ROUTE_MAX_POINTS))
                        retained.put(new JSONArray().put(points[index][0]).put(points[index][1]));
                    JSONArray maneuvers = new JSONArray();
                    JSONArray legs = route.optJSONArray("legs");
                    if (legs != null) for (int i = 0; i < legs.length(); i++) {
                        JSONObject routeLeg = legs.optJSONObject(i);
                        JSONArray steps = routeLeg == null ? null : routeLeg.optJSONArray("steps");
                        if (steps == null) continue;
                        for (int j = 0; j < steps.length(); j++) {
                            JSONObject step = steps.optJSONObject(j);
                            JSONObject start = step == null ? null : step.optJSONObject("startLocation");
                            JSONObject point = start == null ? null : start.optJSONObject("latLng");
                            if (point == null) continue;
                            double lat = point.optDouble("latitude", Double.NaN), lng = point.optDouble("longitude", Double.NaN);
                            if (!Double.isFinite(lat) || !Double.isFinite(lng)) continue;
                            int nearest = 0; double best = Double.MAX_VALUE;
                            for (int k = 0; k < retained.length(); k++) {
                                JSONArray p = retained.getJSONArray(k);
                                double distance = coordinateDistance(lat, lng, p.getDouble(0), p.getDouble(1));
                                if (distance < best) { best = distance; nearest = k; }
                            }
                            JSONObject instruction = step.optJSONObject("navigationInstruction");
                            maneuvers.put(new JSONObject().put("latitude", lat).put("longitude", lng)
                                    .put("progress", nearest / (double)(retained.length() - 1))
                                    .put("type", "google").put("modifier", "")
                                    .put("name", "").put("instruction", instruction == null ? "" : instruction.optString("instructions", ""))
                                    .put("distance", step.optDouble("distanceMeters", 0))
                                    .put("duration", googleDuration(step.optString("staticDuration", "0s"))));
                        }
                    }
                    NavigationRouteDeadline.check();
                    if (requestGeneration != googleRouteGeneration || !destination.equals(getPreferences().getString(KEY_MAP_ROUTE_DESTINATION, "")) || !mode.equals(desiredGoogleRouteMode)) return;
                    GoogleRouteCache readyCache = new GoogleRouteCache(new NavigationRouteData(retained, maneuvers,
                            route.optDouble("distanceMeters", -1), googleDuration(route.optString("duration", ""))), destination, mode, fetched.mode, journey, requestGeneration);
                    readyCache.scheduledDeparture = route.optString("lokiScheduledDeparture", "");
                    readyCache.referencePhase=plan==null?"":plan.phase.name();
                    JSONObject selection=plan!=null?plan.initialTransit:chosenRoute;
                    if(selection!=null) {
                        readyCache.selectionId=selection.optString("lokiSelectionId");
                        readyCache.selectionLabel=selection.optString("lokiSelectionLabel",NavigationRouteChoices.label(selection,0));
                    }
                    synchronized (MainActivity.this) {
                        if (requestGeneration != googleRouteGeneration) return;
                        if (plan != null && plan == multimodalJourney) {
                            readyCache.phaseOverview=plan.overview(route,readyCache.time);
                        }
                        NavigationRouteDeadline.check();
                        navigationRouteChange.finish(destination,mode,readyCache.data.durationSeconds,readyCache.data.distanceMeters,System.currentTimeMillis());
                        googleRouteCache = readyCache;
                        if (plan != null && plan == multimodalJourney) plan.ready = true;
                    }
                    NavigationStartAck completed=navigationStartAck;if(completed!=null)completed.route(requestGeneration);
                    noRouteUntil = 0;
                    getPreferences().edit().remove(KEY_MAP_ROUTE_ERROR).apply();
                    navigationRouteRetryAfterMs = 0;
                    Log.i("LokiGoogleNav", "route ready points=" + retained.length() + " mode=" + mode + " effective=" + fetched.mode);
                } catch (Exception error) {
                    if (requestGeneration != googleRouteGeneration || !destination.equals(getPreferences().getString(KEY_MAP_ROUTE_DESTINATION, ""))
                            || !mode.equals(desiredGoogleRouteMode)) return;
                    navigationRouteRetryAfterMs = System.currentTimeMillis() + 60000;
                    NavigationStartAck failed=navigationStartAck;if(failed!=null && failed.generation==requestGeneration)failed.fail("ルート取得失敗: "+error.getMessage());
                    Log.w("LokiGoogleNav","route_start_failed",error);
                    String reason = error.getMessage();
                    if (reason == null || !reason.matches("google_[a-z_0-9]+")) reason = "google_route_parse_error";
                    if ("google_route_not_found".equals(reason)) {
                        noRouteTarget = destination; noRouteMode = mode;
                        noRouteUntil = System.currentTimeMillis() + 5L * 60L * 1000L;
                    }
                    getPreferences().edit().putString(KEY_MAP_ROUTE_ERROR, reason).apply();
                    final String displayReason = reason;
                    runOnUiThread(() -> {
                        if (requestGeneration == googleRouteGeneration)
                            updateStatus("経路を取得できません", "通信・現在地・地図設定を確認してください（" + displayReason + "）");
                    });
                    Log.w("LokiGoogleNav", reason);
                } finally { NavigationRouteDeadline.leave();navigationRouteFetchInFlight = false; }
            }
        }, "GoogleNavigationRoute").start();
    }

    private static double googleDuration(String value) {
        try { return Double.parseDouble(value.replace("s", "")); }
        catch (Exception ignored) { return -1; }
    }

    private double[] geocodeNavigationDestination(String destination) throws Exception {
        String pinned=GoogleNavigationClient.selectedDestinationCoordinates(destination);if(!pinned.isEmpty()){JSONObject point=NavigationStopover.point(destination,pinned);return new double[]{point.getDouble("latitude"),point.getDouble("longitude")};}
        try {
            if (Geocoder.isPresent()) {
                List<Address> results = new Geocoder(this, Locale.JAPAN)
                        .getFromLocationName(destination, 1);
                if (results != null && !results.isEmpty()) {
                    Address address = results.get(0);
                    return new double[]{address.getLatitude(), address.getLongitude()};
                }
            }
        } catch (Exception error) {
            Log.w(TAG, "Android geocoder failed; using Nominatim", error);
        }
        String url = "https://nominatim.openstreetmap.org/search?format=jsonv2&limit=1"
                + "&countrycodes=jp&q=" + URLEncoder.encode(destination, "UTF-8");
        JSONArray results = new JSONArray(fetchNavigationText(url));
        if (results.length() == 0) return null;
        JSONObject first = results.optJSONObject(0);
        if (first == null) return null;
        double latitude = Double.parseDouble(first.optString("lat", ""));
        double longitude = Double.parseDouble(first.optString("lon", ""));
        return new double[]{latitude, longitude};
    }

    private NavigationRouteData fetchNavigationRoute(double originLatitude,
                                                      double originLongitude,
                                                      double targetLatitude,
                                                      double targetLongitude,
                                                      String mode)
            throws Exception {
        String coordinates = String.format(Locale.US, "%.6f,%.6f;%.6f,%.6f",
                originLongitude, originLatitude, targetLongitude, targetLatitude);
        String backend = "walking".equals(mode) ? "routed-foot"
                : "bicycling".equals(mode) ? "routed-bike" : "routed-car";
        String url = "https://routing.openstreetmap.de/" + backend
                + "/route/v1/driving/" + coordinates
                + "?overview=full&geometries=geojson&steps=true";
        JSONObject response = new JSONObject(fetchNavigationText(url));
        JSONArray routes = response.optJSONArray("routes");
        if (routes == null || routes.length() == 0) return NavigationRouteData.EMPTY;
        JSONObject firstRoute = routes.optJSONObject(0);
        JSONObject geometry = firstRoute == null ? null : firstRoute.optJSONObject("geometry");
        JSONArray coordinatesJson = geometry == null ? null : geometry.optJSONArray("coordinates");
        if (coordinatesJson == null || coordinatesJson.length() < 2) {
            return NavigationRouteData.EMPTY;
        }
        JSONArray result = new JSONArray();
        int count = coordinatesJson.length();
        double[][] geometryPoints = new double[count][2];
        for (int i = 0; i < count; i++) {
            geometryPoints[i][0] = coordinatesJson.getJSONArray(i).getDouble(1);
            geometryPoints[i][1] = coordinatesJson.getJSONArray(i).getDouble(0);
        }
        for (int index : RouteGeometry.indices(geometryPoints, MAP_ROUTE_MAX_POINTS)) {
            JSONArray coordinate = coordinatesJson.optJSONArray(index);
            if (coordinate == null || coordinate.length() < 2) continue;
            JSONArray point = new JSONArray();
            point.put(coordinate.optDouble(1));
            point.put(coordinate.optDouble(0));
            result.put(point);
        }
        JSONArray maneuvers = new JSONArray();
        JSONArray legs = firstRoute == null ? null : firstRoute.optJSONArray("legs");
        if (legs != null) {
            for (int legIndex = 0; legIndex < legs.length(); legIndex++) {
                JSONObject leg = legs.optJSONObject(legIndex);
                JSONArray steps = leg == null ? null : leg.optJSONArray("steps");
                if (steps == null) continue;
                for (int stepIndex = 0; stepIndex < steps.length(); stepIndex++) {
                    JSONObject step = steps.optJSONObject(stepIndex);
                    JSONObject maneuver = step == null ? null : step.optJSONObject("maneuver");
                    JSONArray point = maneuver == null ? null : maneuver.optJSONArray("location");
                    String type = maneuver == null ? "" : maneuver.optString("type", "");
                    if (point == null || point.length() < 2) continue;
                    double longitude = point.optDouble(0, Double.NaN);
                    double latitude = point.optDouble(1, Double.NaN);
                    if (Double.isNaN(latitude) || Double.isNaN(longitude)) continue;
                    int routeIndex = 0;
                    double nearest = Double.MAX_VALUE;
                    for (int pointIndex = 0; pointIndex < result.length(); pointIndex++) {
                        JSONArray retained = result.getJSONArray(pointIndex);
                        double d = coordinateDistance(latitude, longitude,
                                retained.getDouble(0), retained.getDouble(1));
                        if (d < nearest) { nearest = d; routeIndex = pointIndex; }
                    }
                    JSONObject item = new JSONObject();
                    item.put("latitude", latitude);
                    item.put("longitude", longitude);
                    item.put("progress", result.length() <= 1 ? 1.0
                            : routeIndex / (double) (result.length() - 1));
                    item.put("type", type);
                    item.put("modifier", maneuver.optString("modifier", ""));
                    item.put("name", step.optString("name", ""));
                    item.put("distance", step.optDouble("distance", -1.0));
                    item.put("duration", step.optDouble("duration", -1.0));
                    maneuvers.put(item);
                }
            }
        }
        return new NavigationRouteData(result, maneuvers,
                firstRoute.optDouble("distance", -1.0),
                firstRoute.optDouble("duration", -1.0));
    }

    private int nearestCoordinateIndex(JSONArray coordinates, double latitude,
                                       double longitude) {
        int bestIndex = 0;
        double bestScore = Double.MAX_VALUE;
        for (int index = 0; index < coordinates.length(); index++) {
            JSONArray point = coordinates.optJSONArray(index);
            if (point == null || point.length() < 2) continue;
            double deltaLatitude = point.optDouble(1) - latitude;
            double deltaLongitude = (point.optDouble(0) - longitude)
                    * Math.cos(Math.toRadians(latitude));
            double score = deltaLatitude * deltaLatitude + deltaLongitude * deltaLongitude;
            if (score < bestScore) {
                bestScore = score;
                bestIndex = index;
            }
        }
        return bestIndex;
    }

    private String fetchNavigationText(String urlText) throws Exception {
        NavigationRouteDeadline.check();
        HttpURLConnection connection = (HttpURLConnection) new URL(urlText).openConnection();
        try {
            connection.setConnectTimeout(7000);
            connection.setReadTimeout(10000);
            connection.setRequestProperty("User-Agent", "DennoHishoLoki/0.9 (+https://github.com/tenru-do/dennou-hisho-loki)");
            int code = connection.getResponseCode();
            InputStream stream = code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream();
            if (stream == null) throw new IllegalStateException("route_http_" + code);
            StringBuilder builder = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                char[] buffer = new char[4096]; int read;
                while ((read = reader.read(buffer)) >= 0 && builder.length() < 1048576) {
                    NavigationRouteDeadline.check();builder.append(buffer, 0, read);
                }
            }
            NavigationRouteDeadline.check();
            if (code < 200 || code >= 300) throw new IllegalStateException("route_http_" + code);
            return builder.toString();
        } finally { connection.disconnect(); }
    }

    private void launchAfterMapsNavigationExit(NavigationStartAck ack) {
        if(!MailNotificationService.hasMapsNavigationExitAction()){launchSelectedGoogleMapsNavigation();return;}
        updateStatus("目的地変更", "現在のGoogleマップ案内を終了しています");
        new Thread(()-> {
            try {
                if(!MailNotificationService.stopMapsNavigation())throw new IllegalStateException("現在のGoogleマップ案内を終了できませんでした");
                long deadline=android.os.SystemClock.elapsedRealtime()+8000;
                while(MailNotificationService.hasMapsNavigationExitAction() && android.os.SystemClock.elapsedRealtime()<deadline)
                    Thread.sleep(100);
                if(MailNotificationService.hasMapsNavigationExitAction())throw new IllegalStateException("Googleマップの案内終了を確認できませんでした");
                Log.i("LokiGoogleNav","maps_previous_navigation_exit_confirmed");
                runOnUiThread(()-> {
                    if(ack.done.getCount()==0)return;
                    try {launchSelectedGoogleMapsNavigation();}
                    catch(Exception failure){ack.fail("新しい目的地の起動失敗: "+failure.getMessage());Log.w("LokiGoogleNav","maps_switch_launch_failed",failure);}
                });
            }catch(Exception failure){
                ack.fail("目的地切替失敗: "+failure.getMessage());Log.w("LokiGoogleNav","maps_switch_exit_failed",failure);
                runOnUiThread(()->updateStatus("目的地切替失敗",failure.getMessage()));
            }
        },"MapsNavigationSwitch").start();
    }

    private void requestNavigationBackgroundPermission() {
        if(Settings.canDrawOverlays(this))return;
        new AlertDialog.Builder(this).setTitle("グラスからのナビ切替")
                .setMessage("Googleマップが前面でもグラスから目的地を変更するには、「他のアプリの上に表示」を許可してください。")
                .setPositiveButton("設定を開く",(dialog,which)-> {
                    try { startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:"+getPackageName()))); }
                    catch(Exception unavailable){android.widget.Toast.makeText(this,"端末設定の「他のアプリの上に表示」でLokiを許可してください",android.widget.Toast.LENGTH_LONG).show();}
                }).setNegativeButton("後で",null).show();
    }

    private boolean hasNotificationListenerAccess() {
        try {
            String enabled = Settings.Secure.getString(getContentResolver(),
                    "enabled_notification_listeners");
            return enabled != null && enabled.contains(getPackageName());
        } catch (Exception error) {
            return false;
        }
    }

    private void updateMorningCollectionButton() {
        if (morningCollectionButton == null) return;
        boolean enabled = MorningBriefingManager.isCollectionEnabled(this);
        morningCollectionButton.setText(enabled
                ? "TOPIC: ON" : "TOPIC: OFF");
    }

    private void showImportedMemoryMenu() {
        new AlertDialog.Builder(this).setTitle("Geminiの参考記憶（自動同期ではありません）")
                .setItems(new String[]{"会話を貼り付けて取り込む", "保存した記憶を確認・削除"},
                        new DialogInterface.OnClickListener() { public void onClick(DialogInterface dialog, int which) {
                            if (which == 0) showImportedMemoryInput();
                            else showImportedMemoryList();
                        }}).setNegativeButton("閉じる", null).show();
    }

    private void showImportedMemoryInput() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(20, 8, 20, 8);
        TextView help = new TextView(this);
        help.setText("1往復ずつ貼り付けてください。原文は保存・外部送信せず、短い抜粋を確認して保存します。AIによる自動要約ではありません。同じ会話の再登録は防ぎます。");
        layout.addView(help);
        final EditText user = new EditText(this), assistant = new EditText(this);
        user.setHint("あなたの発言（必須）");
        assistant.setHint("Geminiの回答（任意）");
        for (EditText input : new EditText[]{user, assistant}) {
            input.setMinLines(3); input.setMaxLines(5); input.setGravity(Gravity.TOP);
            input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(12000)});
            layout.addView(input);
        }
        ScrollView scroll = new ScrollView(this); scroll.addView(layout);
        final AlertDialog dialog = new AlertDialog.Builder(this).setTitle("会話を取り込む")
                .setView(scroll).setPositiveButton("抜粋を確認", null).setNegativeButton("キャンセル", null).create();
        dialog.setOnShowListener(new DialogInterface.OnShowListener() { public void onShow(DialogInterface d) {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            String u = user.getText().toString().trim(), a = assistant.getText().toString().trim();
            if (u.isEmpty()) { user.setError("本人の発言を入力してください"); return; }
            try {
                String id = ImportedMemory.identity(u, a);
                if (ImportedMemory.contains(MainActivity.this, id)) {
                    android.widget.Toast.makeText(MainActivity.this, "この会話は取り込み済みです", 1).show(); return;
                }
                showImportedMemoryPreview(id, ImportedMemory.excerpt(u, a));
                dialog.dismiss();
            } catch (Exception error) { updateStatus("取り込み失敗", "保存データを確認できませんでした"); }
        }}); }});
        dialog.show();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }

    private void showImportedMemoryPreview(final String id, String excerpt) {
        showImportedMemoryPreview(id, excerpt, false, false);
    }

    private void showImportedMemoryPreview(final String id, final String excerpt, boolean wasImportant, final boolean editing) {
        LinearLayout layout = new LinearLayout(this); layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(20, 8, 20, 8);
        TextView help = new TextView(this);
        help.setText("残したい事実・前提だけに編集してください（600文字以内）。提案や選択肢を決定事項にしないでください。回答に使う際はGemini APIへ送信されます。");
        layout.addView(help);
        final EditText summary = new EditText(this);
        summary.setMinLines(5); summary.setMaxLines(10); summary.setGravity(Gravity.TOP);
        summary.setFilters(new InputFilter[]{new InputFilter.LengthFilter(600)}); summary.setText(excerpt);
        layout.addView(summary);
        final android.widget.CheckBox important = new android.widget.CheckBox(this);
        important.setChecked(wasImportant);
        important.setText("重要な会話（関連する質問で優先。常時送信はしません）"); layout.addView(important);
        ScrollView scroll = new ScrollView(this); scroll.addView(layout);
        final AlertDialog dialog = new AlertDialog.Builder(this).setTitle("保存する記憶を確認")
                .setView(scroll).setPositiveButton("確認して保存", null).setNegativeButton("キャンセル", null).create();
        dialog.setOnShowListener(new DialogInterface.OnShowListener() { public void onShow(DialogInterface d) {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            try {
                boolean saved;
                if (editing) {
                    ImportedMemory.update(MainActivity.this, id, excerpt, summary.getText().toString(), important.isChecked());
                    saved = true;
                } else {
                    saved = ImportedMemory.save(MainActivity.this, id, summary.getText().toString(), important.isChecked());
                }
                updateStatus(saved ? "参考記憶を保存しました" : "取り込み済みです", "カスタム指示とは分けて保存しています。");
                android.widget.Toast.makeText(MainActivity.this, saved ? "参考記憶を保存しました" : "取り込み済みです", 1).show();
                dialog.dismiss();
            } catch (Exception error) { summary.setError(error.getMessage()); }
        }}); }});
        dialog.show();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }

    private void showImportedMemoryList() {
        try {
            final JSONArray all = ImportedMemory.read(this);
            String[] labels = new String[all.length()];
            for (int i = 0; i < all.length(); i++) labels[i] =
                    (all.getJSONObject(i).optBoolean("important") ? "★ " : "")
                    + shortText(all.getJSONObject(i).optString("summary"), 60);
            if (labels.length == 0) { android.widget.Toast.makeText(this, "保存した参考記憶はありません", 1).show(); return; }
            new AlertDialog.Builder(this).setTitle("保存した参考記憶")
                    .setItems(labels, new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int which) {
                        final JSONObject entry = all.optJSONObject(which);
                        new AlertDialog.Builder(MainActivity.this).setTitle("参考記憶")
                                .setMessage(entry.optString("summary"))
                                .setPositiveButton("閉じる", null)
                                .setNeutralButton("編集・重要指定", new DialogInterface.OnClickListener() { public void onClick(DialogInterface dd, int w) {
                                    showImportedMemoryPreview(entry.optString("id"), entry.optString("summary"), entry.optBoolean("important"), true);
                                }})
                                .setNegativeButton("削除", new DialogInterface.OnClickListener() { public void onClick(DialogInterface dd, int w) {
                                    try { ImportedMemory.remove(MainActivity.this, entry.optString("id")); showImportedMemoryList(); }
                                    catch (Exception e) { updateStatus("削除失敗", "記憶を削除できませんでした"); }
                                }}).show();
                    }}).setNegativeButton("閉じる", null).show();
        } catch (Exception error) { updateStatus("読み込み失敗", "参考記憶を読み込めませんでした"); }
    }

    private void showCustomEditorDialog() {
        if (customEditorDialog != null && customEditorDialog.isShowing()) {
            return;
        }
        if (customPanel != null) {
            customPanel.setVisibility(View.GONE);
        }
        customEditorDirty = false;
        customStateWaiting = true;
        customEditorGlassLoaded = false;
        customEditorGlassBase = "";
        customEditorRequestId = UUID.randomUUID().toString();

        LinearLayout editorLayout = new LinearLayout(this);
        editorLayout.setOrientation(LinearLayout.VERTICAL);
        editorLayout.setPadding(24, 8, 24, 8);

        customInfo = new TextView(this);
        customInfo.setTextSize(13);
        customInfo.setTextColor(Color.DKGRAY);
        customInfo.setText("グラスから現在の指示を読み込み中…");
        customInfo.setPadding(0, 0, 0, 6);
        editorLayout.addView(customInfo);

        customInput = new EditText(this);
        customInput.setSingleLine(false);
        customInput.setFilters(new InputFilter[]{new InputFilter.LengthFilter(MAX_CUSTOM_CHARS)});
        customInput.setMinLines(8);
        customInput.setMaxLines(12);
        customInput.setGravity(Gravity.TOP);
        customInput.setTextSize(16);
        customInput.setFocusable(true);
        customInput.setFocusableInTouchMode(true);
        customInput.setCursorVisible(true);
        customInput.setLongClickable(true);
        customInput.setVerticalScrollBarEnabled(true);
        customInput.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View view, MotionEvent event) {
                view.getParent().requestDisallowInterceptTouchEvent(true);
                if (event.getAction() == MotionEvent.ACTION_UP) {
                    view.requestFocus();
                    InputMethodManager keyboard = (InputMethodManager)
                            getSystemService(Context.INPUT_METHOD_SERVICE);
                    if (keyboard != null) keyboard.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT);
                }
                return false;
            }
        });
        customInput.setHint("グラスとスマホの情報を統合した全文を編集できます");
        customEditorApplyingRemote = true;
        String cached = getPreferences().getString(KEY_CUSTOM, "");
        customEditorBase = cached == null ? "" : cached;
        customInput.setText(cached == null ? "" : cached);
        customInput.setSelection(customInput.getText().length());
        customEditorApplyingRemote = false;
        customInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!customEditorApplyingRemote) {
                    customEditorDirty = true;
                }
            }
            @Override public void afterTextChanged(Editable editable) {}
        });

        editorLayout.addView(customInput, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        customEditorDialog = new AlertDialog.Builder(this)
                .setTitle("カスタム情報（ロキの前提コンテキスト）")
                .setView(editorLayout)
                .setPositiveButton("保存して同期", null)
                .setNegativeButton("キャンセル", null)
                .setNeutralButton("再ペアリング", null)
                .create();
        customEditorDialog.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface dialogInterface) {
                customEditorDialog.getButton(AlertDialog.BUTTON_POSITIVE)
                        .setOnClickListener(new View.OnClickListener() {
                             @Override
                             public void onClick(View view) {
                                if (!customEditorGlassLoaded || customStateWaiting
                                        || getPreferences().getBoolean(KEY_CUSTOM_DIRTY, false)) {
                                    customInfo.setText("グラスの最新全文を取得し、前回の同期が完了してから保存できます。");
                                    return;
                                }
                                if (!customEditorBase.equals(getPreferences().getString(KEY_CUSTOM, ""))) {
                                    customInfo.setText("編集中に指示が同期されました。入力をコピーしてから開き直し、統合してください。未保存の入力は残しています。");
                                    return;
                                }
                                saveCustomInstructionsFromPhone(customInput.getText().toString());
                                refreshCustomInfo();
                            }
                        });
                customEditorDialog.getButton(AlertDialog.BUTTON_NEUTRAL)
                        .setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View view) {
                                beginGlassPairing();
                            }
                        });
            }
        });
        customEditorDialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface dialogInterface) {
                customEditorDialog = null;
                customStateWaiting = false;
                customEditorDirty = false;
                customEditorGlassLoaded = false;
                synchronized (MainActivity.class) {
                    pendingCustomStateRequest = false;
                    pendingCustomStateRequestId = "";
                }
                if (toggleCustomButton != null) {
                    toggleCustomButton.setText("カスタム情報");
                }
            }
        });
        customEditorDialog.show();
        Window dialogWindow = customEditorDialog.getWindow();
        if (dialogWindow != null) {
            dialogWindow.setSoftInputMode(
                    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                            | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
            dialogWindow.setGravity(Gravity.TOP);
            dialogWindow.setLayout(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.WRAP_CONTENT);
        }
        synchronized (MainActivity.class) {
            pendingCustomStateRequest = true;
            pendingCustomStateRequestId = customEditorRequestId;
        }
        toggleCustomButton.setText("編集中");
        updateStatus("指示を取得中", "グラスの現在値を待っています。");
    }

    private String tlsFingerprintNotice(){try{return "\n証明書SHA256: "+BridgeTlsServer.fingerprint();}catch(Exception e){throw new IllegalStateException("TLS証明書を準備できません",e);}}
    private void beginGlassPairing() {
        String token = getPreferences().getString(KEY_BRIDGE_TOKEN, "").trim();
        if (token.length() < 16) {
            token = createBridgeToken();
            getPreferences().edit().putString(KEY_BRIDGE_TOKEN, token).apply();
            if (bridgeTokenInput != null) {
                bridgeTokenInput.setText(token);
            }
        }
        glassPairingWindow.open(android.os.SystemClock.elapsedRealtime());
        updateStatus("ペアリング待機中", "60秒以内にグラスのSETを押し、接続コードを確認してください。"+tlsFingerprintNotice());
    }

    private void beginAudioSourcePairing() {
        String token = getPreferences().getString(KEY_BRIDGE_TOKEN, "").trim();
        if (token.length() < 16) {
            token = createBridgeToken();
            getPreferences().edit().putString(KEY_BRIDGE_TOKEN, token).apply();
        }
        glassPairingWindow.open(android.os.SystemClock.elapsedRealtime());
        updateStatus("音声端末を待機中",
                "60秒以内にAudio Relayで接続し、コードを確認してください。"+tlsFingerprintNotice());
    }

    private void saveCustomInstructionsFromPhone(String value) {
        String text = value == null ? "" : value;
        if (text.trim().length() == 0) {
            if (customInput != null) customInput.setError("空欄では保存できません");
            return;
        }
        String token = getPreferences().getString(KEY_BRIDGE_TOKEN, "").trim();
        if (token.length() < 16) {
            token = createBridgeToken();
        }
        getPreferences().edit()
                .putString(KEY_CUSTOM, text)
                .putBoolean(KEY_CUSTOM_DIRTY, true)
                .putString(KEY_CUSTOM_REPLACE_BASE, customEditorGlassBase)
                .putString(KEY_BRIDGE_TOKEN, token)
                .apply();
        synchronized (MainActivity.class) {
            pendingCustomInstructions = text;
            pendingCustomUpdate = true;
        }
        customEditorDirty = false;
        addAiLog("カスタム指示を更新 (" + text.length() + "文字)");
        updateStatus("指示を保存・同期待ち", "スマホには保存済みです。グラスからの受領確認を待っています。");
    }

    private void refreshCustomInfo() {
        if (customEditorDialog == null || !customEditorDialog.isShowing()
                || customInfo == null || customInput == null) {
            return;
        }
        customInfo.setText(!customEditorGlassLoaded
                ? "グラスの最新全文を取得中です。入力はできますが、保存は取得後に行えます。"
                : getPreferences().getBoolean(KEY_CUSTOM_DIRTY, false)
                ? "スマホに保存済み・グラスへの同期待ち…（閉じても同期は続きます）"
                : "グラスとスマホを統合した全文です。編集・保存するとグラスのマスターを更新します。");
        if (!customEditorDirty) {
            String saved = getPreferences().getString(KEY_CUSTOM, "");
            customEditorBase = saved == null ? "" : saved;
            customEditorApplyingRemote = true;
            customInput.setText(saved == null ? "" : saved);
            customInput.setSelection(customInput.getText().length());
            customEditorApplyingRemote = false;
        }
    }

    private void ensureCalendarPermission() {
        ArrayList<String> missingExtra = new ArrayList<String>();
        if (checkSelfPermission(Manifest.permission.WRITE_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
            missingExtra.add(Manifest.permission.WRITE_CALENDAR);
        }
        if (checkSelfPermission(Manifest.permission.READ_CALENDAR)
                != PackageManager.PERMISSION_GRANTED) {
            missingExtra.add(Manifest.permission.READ_CALENDAR);
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            missingExtra.add(Manifest.permission.RECORD_AUDIO);
        }
        if (!missingExtra.isEmpty()) {
            requestPermissions(missingExtra.toArray(new String[missingExtra.size()]), 10);
            updateStatus("権限待ち", "カレンダーと音声認識の権限を許可してください。");
            return;
        }
        if (checkSelfPermission(Manifest.permission.READ_CALENDAR)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] { Manifest.permission.READ_CALENDAR }, 10);
            updateStatus("権限待ち", "表示された画面でカレンダーの読み取りを許可してください。");
            return;
        }
        if (checkSelfPermission(GmailUnreadReader.PERMISSION)
                != PackageManager.PERMISSION_GRANTED
                && !getPreferences().getBoolean(KEY_GMAIL_LABEL_PERMISSION_REQUESTED, false)) {
            getPreferences().edit().putBoolean(
                    KEY_GMAIL_LABEL_PERMISSION_REQUESTED, true).apply();
            requestPermissions(new String[]{GmailUnreadReader.PERMISSION}, 206);
            updateStatus("権限待ち", "Gmailの未読件数の読み取りを許可してください。本文は読みません。");
            return;
        }
        startServer();
    }

    private void saveNativeGenerationRecovery(String text)throws Exception{ConversationRecoveryStore.save(this,RecorderPhotoStore.hash(("native-generation:"+nativeConversationRequestId).getBytes(java.nio.charset.StandardCharsets.UTF_8)),"send",new JSONObject().put("requestId",nativeConversationRequestId).put("message",text));}
    void openConversationRecovery(){showConversationRecovery();}
    private AlertDialog showConversationRecovery(){try{JSONArray rows=ConversationRecoveryStore.list(this);String[] titles=new String[rows.length()];for(int i=0;i<rows.length();i++){JSONObject row=rows.getJSONObject(i);titles[i]=row.optString("message")+(row.optInt("imageCount")>0?"（添付あり）":"");}return new AlertDialog.Builder(this).setTitle("送信控え（24時間・最新10件）").setItems(titles,(d,index)->{try{JSONObject item=ConversationRecoveryStore.read(this,rows.getJSONObject(index).getString("id")),payload=item.getJSONObject("payload");new AlertDialog.Builder(this).setTitle("送信した内容を確認").setMessage(payload.optString("message")+"\n\n添付は送信時の画像・動画の抜粋です。送信控えは結果の確定ではありません。入力へ戻すだけでは送信しません。").setPositiveButton("入力へ戻す",(dialog,w)->{confirmConversationRecovery(payload);}).setNegativeButton("閉じる",null).show();}catch(Exception error){updateStatus("送信控えを開けません","期限切れまたは読み取りエラーです");}}).setPositiveButton("閉じる",null).show();}catch(Exception error){updateStatus("送信控えを取得できません","保存状態を確認してください");return null;}}
    private boolean completeSubmittedImageDraft(String submittedDraft,long submittedRevision){boolean same=ComposerDraftPolicy.unchanged(submittedDraft,commandInput.getText().toString(),submittedRevision,conversationDraftRevision,0,0,false);if(same)commandInput.setText("");updateStatus("画像付き質問を送信待ち",same?"返信は下の会話ログに表示します":"送信中に編集した本文は残しました。返信は下の会話ログに表示します");return same;}
    private void confirmConversationRecovery(JSONObject payload){
        if(imageComposer.busy()){updateStatus("添付を処理中です","完了してから送信控えを選び直してください。入力は変更していません");return;}
        final String expected=commandInput.getText().toString();final long textRevision=conversationDraftRevision,attachmentRevision=imageComposer.revision();
        Runnable apply=()->restoreConversationPayload(payload,expected,textRevision,attachmentRevision);
        if(!expected.isEmpty()||imageComposer.attached())new AlertDialog.Builder(this).setMessage("入力中の文章・添付を送信控えで置き換えますか？").setPositiveButton("置き換える",(d,w)->apply.run()).setNegativeButton("戻る",null).show();else apply.run();
    }
    private void preparePhotoFollowUp(String id){
        if(imageComposer.busy()){updateStatus("添付の準備中です","完了してから写真を選んでください");return;}
        final String before=commandInput.getText().toString();final long textRevision=conversationDraftRevision,attachmentRevision=imageComposer.revision();
        Runnable load=()->{if(!ComposerDraftPolicy.unchanged(before,commandInput.getText().toString(),textRevision,conversationDraftRevision,attachmentRevision,imageComposer.revision(),imageComposer.busy())){updateStatus("入力を保持しました","選択中に本文・添付が変わりました。写真を選び直してください");return;}
            new Thread(()->{try{JSONObject payload=PhotoFollowUp.read(this,id,before);runOnUiThread(()->{if(isFinishing()||isDestroyed())return;if(!ComposerDraftPolicy.unchanged(before,commandInput.getText().toString(),textRevision,conversationDraftRevision,attachmentRevision,imageComposer.revision(),imageComposer.busy())){updateStatus("入力を保持しました","準備中に本文・添付が変わりました。写真を選び直してください");return;}try{imageComposer.restorePayload(payload);imageReferenceDraftKey="";imageReferenceDraftPrefix="";nativeConversationRequestId="";recoveryNeedsConfirm=false;utilityOpen=true;updateConversationUtilities();commandInput.requestFocus();updateStatus("写真への追加質問","写真を確認して「右上は？」「この文字を訳して」などを入力してください。送信ごとに同じ写真もAIへ再送します。まだ送信していません。");}catch(Exception invalid){updateStatus("写真を準備できません","現在の入力は残しています。写真を選び直してください");}});}catch(Exception unavailable){runOnUiThread(()->{if(!isDestroyed())updateStatus("写真の控えを使えません","期限切れ・削除・写真以外の可能性があります。写真を選び直してください");});}},"LokiPhotoFollowUpPrepare").start();
        };
        if(imageComposer.attached())new AlertDialog.Builder(this).setMessage("入力中の添付を、選んだ送信済み写真に置き換えますか？ 本文は残します。まだ送信しません。").setPositiveButton("写真を置き換える",(d,w)->load.run()).setNegativeButton("戻る",null).show();else load.run();
    }
    private void restoreConversationPayload(JSONObject payload,String expected,long textRevision,long attachmentRevision){try{if(!ComposerDraftPolicy.unchanged(expected,commandInput.getText().toString(),textRevision,conversationDraftRevision,attachmentRevision,imageComposer.revision(),imageComposer.busy())){updateStatus("復元を止めました","確認中に本文・添付が変わりました。現在の入力は残しています。送信控えを選び直してください");return;}if(!payload.optString("parent").isEmpty()){updateStatus("元画像の編集依頼です","PC・タブレットの送信控えから元画像ごと復元してください。現在の入力は変更していません");return;}String recovered=payload.optString("message");if(recovered.length()>MAX_COMMAND_CHARS)throw new IllegalArgumentException("本文が長すぎます");imageComposer.restorePayload(payload);commandInput.setText(recovered);imageReferenceDraftKey=payload.optString("referenceKey");imageReferenceDraftPrefix=imageReferenceDraftKey.isEmpty()?"":payload.optString("message");imageReferenceDraftRequestId=java.util.UUID.randomUUID().toString();nativeConversationRequestId="";recoveryNeedsConfirm=true;commandInput.requestFocus();updateStatus("送信控えを復元","まだ送信していません。送信状況を確認してください");}catch(Exception error){updateStatus("添付を復元できません","本文・添付を確認してください");}}
    private void sendControl(String control, String label) {
        synchronized (MainActivity.class) {
            pendingControl = control;
        }
        updateStatus("操作待ち", label + " をグラスへ送ります");
        addAiLog("操作: " + label);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if(requestCode==218){if(checkSelfPermission(Manifest.permission.READ_CALENDAR)==0)showCalendarNavigation();else updateStatus("予定の読み取りは未許可です","NAVIの予定から目的地で再確認できます");return;}
        if (requestCode == 205) {
            startBridgeForegroundService();
            refreshWeatherAsync();
            return;
        }
        if (requestCode == 206) {
            startServer();
            MorningBriefingManager.ensureFreshAsync(this, true);
            return;
        }
        ensureCalendarPermission();
    }

    private void startServer() {
        if (running) return;
        running = true;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    serverSocket = BridgeTlsServer.listen();
                    startTlsDiscovery();
                    final String ip = getWifiIp();
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            updateStatus("起動中",
                                    ip.isEmpty()?"共有先のWi-Fiアドレスがありません。Wi-Fi接続を確認してください。":"グラスからTLS接続できます。\nhttps://" + ip + ":8766/today");
                        }
                    });
                    while (running) {
                        final Socket client = serverSocket.accept();
                        try{bridgeWorkers.execute(()->{MainActivity current=activeActivity;(current==null?MainActivity.this:current).handleClient(client);});}catch(java.util.concurrent.RejectedExecutionException busy){client.close();}
                    }
                } catch (final Exception error) {
                    running=false;try{if(serverSocket!=null)serverSocket.close();}catch(Exception ignored){}try{if(tlsDiscovery!=null)tlsDiscovery.close();}catch(Exception ignored){}
                    if (!isDestroyed()) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                updateStatus("停止しました", error.getMessage());
                            }
                        });
                    }
                }
            }
        }, "CalendarServer").start();
    }

    private static final java.util.concurrent.ThreadPoolExecutor bridgeWorkers=new java.util.concurrent.ThreadPoolExecutor(4,4,30,java.util.concurrent.TimeUnit.SECONDS,new java.util.concurrent.ArrayBlockingQueue<>(8));
    private static class BoundedReader extends BufferedReader {
        BoundedReader(java.io.Reader reader){super(reader);}
        @Override public String readLine()throws java.io.IOException{StringBuilder line=new StringBuilder();long deadline=System.nanoTime()+5000000000L;int ch;while((ch=read())!=-1){if(System.nanoTime()>deadline)throw new java.io.IOException("bridge line deadline");if(ch=='\n')break;if(ch!='\r')line.append((char)ch);if(line.length()>8192)throw new java.io.IOException("bridge line too large");}return ch==-1&&line.length()==0?null:line.toString();}
    }
    private volatile ServerSocket tlsDiscovery;
    private void startTlsDiscovery() throws Exception {
        tlsDiscovery=new ServerSocket(PORT,8,InetAddress.getByName("0.0.0.0"));
        new Thread(()->{while(running){try(Socket client=tlsDiscovery.accept()){client.setSoTimeout(1500);BufferedReader in=new BoundedReader(new InputStreamReader(client.getInputStream(),StandardCharsets.US_ASCII));String request=in.readLine();
            if("GET /tls-auth HTTP/1.1".equals(request)||"GET /tls-auth HTTP/1.0".equals(request)){
                String fp=BridgeTlsServer.fingerprint();JSONObject proof=new JSONObject().put("fingerprint",fp).put("proof",BridgeCertificatePolicy.proof(getPreferences().getString(KEY_BRIDGE_TOKEN,""),fp));writeJsonResponse(client,200,proof.toString());
            }else writeJsonResponse(client,426,"{\"error\":\"TLS required; update client\"}");
        }catch(Exception e){if(!running)break;}}},"LokiTlsDiscovery").start();
    }

    boolean confirmPairing(Socket socket,String code) throws Exception {
        if(!code.matches("[0-9]{6}"))return false;
        MainActivity owner=activeActivity;if(owner==null||owner.isFinishing()||owner.isDestroyed())return false;
        java.util.concurrent.CountDownLatch done=new java.util.concurrent.CountDownLatch(1);java.util.concurrent.atomic.AtomicBoolean allowed=new java.util.concurrent.atomic.AtomicBoolean(false);java.util.concurrent.atomic.AtomicBoolean live=new java.util.concurrent.atomic.AtomicBoolean(true);
        final android.app.AlertDialog[] dialog=new android.app.AlertDialog[1];
        owner.runOnUiThread(()->{if(!live.get())return;dialog[0]=new android.app.AlertDialog.Builder(owner).setTitle("ロキへの接続を許可？").setMessage("相手側に表示された接続コードが "+code+" と一致することを確認してください。\n接続元: "+socket.getInetAddress().getHostAddress()).setPositiveButton("一致・許可",(d,w)->{if(live.get())allowed.set(true);done.countDown();}).setNegativeButton("拒否",(d,w)->done.countDown()).setOnCancelListener(d->done.countDown()).show();});
        boolean completed=done.await(30,java.util.concurrent.TimeUnit.SECONDS);live.set(false);owner.runOnUiThread(()->{if(dialog[0]!=null)dialog[0].dismiss();});return completed&&allowed.get();
    }

    int confirmWebConnection(Socket socket,String name,boolean remember) throws Exception {
        MainActivity owner=activeActivity;if(owner==null||owner.isFinishing()||owner.isDestroyed())return 0;
        java.util.concurrent.CountDownLatch done=new java.util.concurrent.CountDownLatch(1);java.util.concurrent.atomic.AtomicInteger allowed=new java.util.concurrent.atomic.AtomicInteger(0);java.util.concurrent.atomic.AtomicBoolean live=new java.util.concurrent.atomic.AtomicBoolean(true);
        final android.app.AlertDialog[] dialog=new android.app.AlertDialog[1];
        owner.runOnUiThread(()->{if(!live.get())return;android.widget.CheckBox registration=new android.widget.CheckBox(owner);registration.setText("この端末を登録する（30日間）");registration.setChecked(remember);dialog[0]=new android.app.AlertDialog.Builder(owner).setTitle("このWeb端末を許可しますか？").setMessage("端末: "+name+"\n接続元: "+socket.getInetAddress().getHostAddress()+"\n写真・会話履歴の閲覧とコメント送信を許可します。操作しているPC・タブレットからの接続なら許可してください。").setView(registration).setPositiveButton("接続を許可",(d,w)->{if(live.get())allowed.set(registration.isChecked()?2:1);done.countDown();}).setNegativeButton("拒否",(d,w)->done.countDown()).setOnCancelListener(d->done.countDown()).show();});
        boolean completed=done.await(30,java.util.concurrent.TimeUnit.SECONDS);live.set(false);owner.runOnUiThread(()->{if(dialog[0]!=null)dialog[0].dismiss();});return completed?allowed.get():0;
    }

    private void handleClient(Socket socket) {
        StabilityMetrics.networkAttempt();
        try {
            socket.setSoTimeout(5000);
            BufferedReader reader = new BoundedReader(
                    new InputStreamReader(socket.getInputStream(), StandardCharsets.ISO_8859_1));
            String request = reader.readLine();
            boolean today = request != null && request.startsWith("GET /today");
            boolean schedule = request != null && request.startsWith("GET /schedule");
            boolean mail = request != null && request.startsWith("GET /mail");
            boolean news = request != null && request.startsWith("GET /news");
            boolean morning = request != null && request.startsWith("GET /morning");
            boolean command = request != null && request.startsWith("GET /command");
            boolean postCommand = request != null && request.startsWith("POST /command");
            boolean ackCommand = request != null && request.startsWith("GET /ack_command");
            boolean deferCommand = request != null && request.startsWith("GET /defer_command ");
            boolean control = request != null && request.startsWith("GET /control");
            boolean memory = request != null && request.startsWith("GET /memory");
            boolean log = request != null && request.startsWith("GET /log");
            boolean postLog = request != null && request.startsWith("POST /log");
            boolean custom = request != null && request.startsWith("GET /custom");
            boolean postCustomState = request != null && request.startsWith("POST /custom_state");
            boolean postGlassState = request != null && request.startsWith("POST /state");
            boolean health = request != null && request.startsWith("GET /health");
            boolean postHealth = request != null && request.startsWith("POST /health");
            boolean weather = request != null && request.startsWith("GET /weather");
            boolean radioState = request != null && request.startsWith("GET /radio_state");
            boolean transit = request != null && request.startsWith("GET /transit");
            boolean navigationHudControl = request != null
                    && request.startsWith("GET /navigation_hud");
            boolean stt = request != null && request.startsWith("POST /stt");
            boolean ambientPlayback = request != null && request.startsWith("GET /ambient_playback");
            boolean ackAmbientPlayback = request != null && request.startsWith("GET /ack_ambient_playback");
            boolean ambientSourceState = request != null && request.startsWith("POST /ambient_source_state");
            boolean pcPair = request != null && request.startsWith("GET /pc_pair ");
            boolean pair = pcPair || (request != null && request.startsWith("GET /pair "));
            RequestPayload payload = readRequestPayload(reader, stt ? MAX_STT_BODY_CHARS : request != null && request.startsWith("POST /radio_observation ") ? 3 * 1024 * 1024 : MAX_REQUEST_BODY_CHARS,request,socket);
            if(payload==null)return;
            String bodyText = payload.body;
            if (LokiWebConsole.handle(this, socket, request, bodyText, payload.webToken, payload.origin, payload.host)) return;
            if (pair) {
                if(!(pcPair?pcPairingWindow:glassPairingWindow).claim(android.os.SystemClock.elapsedRealtime(),payload.pairCode)){writeJsonResponse(socket,403,"{\"error\":\"pairing_closed_or_invalid_code\"}");return;}
                if(!confirmPairing(socket,payload.pairCode)){writeJsonResponse(socket,403,"{\"error\":\"pairing_rejected\"}");return;}
                JSONObject paired = new JSONObject();
                paired.put("ok", true);
                paired.put("token", getPreferences().getString(KEY_BRIDGE_TOKEN, ""));
                writeJsonResponse(socket, 200, paired.toString());
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        updateStatus(pcPair ? "PC接続できました" : "ペアリング完了",
                                pcPair ? "PCの認証が完了しました。指示の同期完了とは別の状態です。"
                                        : "確認したグラスへTLSで認証情報を転送しました。");
                        android.widget.Toast.makeText(MainActivity.this,
                                pcPair ? "PC接続できました" : "グラスとペアリングしました",
                                android.widget.Toast.LENGTH_LONG).show();
                    }
                });
                return;
            }
            if (!constantTimeEquals(getPreferences().getString(KEY_BRIDGE_TOKEN, ""), payload.token)) {
                writeJsonResponse(socket, 401, "{\"ok\":false,\"error\":\"unauthorized\"}");
                return;
            }

            if(request.startsWith("GET /stt_prepare ")){speechWarmup.prepare(this);writeJsonResponse(socket,200,"{\"ok\":true}");return;}
            if(request.startsWith("GET /health_gemini ")){writeJsonResponse(socket,200,HealthGeminiSettings.read(this).toString());return;}
            if(request.startsWith("POST /health_gemini ")){try{writeJsonResponse(socket,200,HealthGeminiSettings.save(this,new JSONObject(bodyText)).toString());}catch(Exception invalid){writeJsonResponse(socket,400,"{\"error\":\"invalid_health_gemini_config\"}");}return;}
            if(request.startsWith("POST /conversation_receipt ")) {
                JSONObject data=new JSONObject(formValue(bodyText,"request"));
                try{writeJsonResponse(socket,200,LokiWebConsole.trackedReceipt(this,data).toString());}
                catch(Exception invalid){writeJsonResponse(socket,409,"{\"ok\":false,\"error\":\"receipt_not_accepted\"}");}return;
            }
            if(request.startsWith("POST /video_generate ")) {
                try{String source=formValue(bodyText,"image");if(source.length()>800000)throw new java.io.IOException("元画像が大きすぎます");byte[] image=source.isEmpty()?null:ImageQuestions.normalize(android.util.Base64.decode(source,android.util.Base64.NO_WRAP));JSONObject result=VideoGeneration.enqueue(this,formValue(bodyText,"requestId"),formValue(bodyText,"prompt"),image,formValue(bodyText,"parent"));writeJsonResponse(socket,200,result.toString());}catch(Exception e){writeJsonResponse(socket,400,new JSONObject().put("error",e.getMessage()).toString());}return;
            }
            if(request.startsWith("GET /video_generation?")) {
                try{String id=formValue(request.split(" ")[1].split("\\?",2)[1],"id");if(id.equals("latest"))id=VideoGeneration.latest(this);writeJsonResponse(socket,200,VideoGeneration.status(this,id).toString());}catch(Exception e){writeJsonResponse(socket,400,new JSONObject().put("error","動画を取得できません").toString());}return;
            }
            if(request.startsWith("POST /image_generate ")) {
                try{String source=formValue(bodyText,"image");if(source.length()>800000)throw new java.io.IOException("添付画像が大きすぎます");byte[] sourceImage=source.isEmpty()?null:ImageQuestions.normalize(android.util.Base64.decode(source,android.util.Base64.NO_WRAP));JSONObject result=ImageGeneration.enqueue(this,formValue(bodyText,"requestId"),formValue(bodyText,"prompt"),sourceImage,formValue(bodyText,"parent"));writeJsonResponse(socket,200,result.toString());}
                catch(Exception e){writeJsonResponse(socket,409,new JSONObject().put("error",e.getMessage()==null?"画像生成を受け付けられません":e.getMessage()).toString());}return;
            }
            if(request.startsWith("GET /image_generation?")) {
                try{String id=formValue(request.split(" ")[1].split("\\?",2)[1],"id");if(id.equals("latest"))id=ImageGeneration.latest(this);writeJsonResponse(socket,200,ImageGeneration.status(this,id).toString());}
                catch(Exception e){writeJsonResponse(socket,404,new JSONObject().put("error","generated_image_missing").toString());}return;
            }
            if(request.startsWith("GET /image_question?")) {
                try{String id=formValue(request.split(" ")[1].split("\\?",2)[1],"id");writeJsonResponse(socket,200,ImageQuestions.read(this,id).toString());}
                catch(Exception e){writeJsonResponse(socket,404,"{\"error\":\"image_missing_or_expired\"}");}return;
            }
            if(request.startsWith("GET /operation_status ")){writeJsonResponse(socket,200,OperationOverview.read(this).toString());return;}
            if(request.startsWith("POST /answer_import ")){JSONObject receipt=ImportedAnswers.accept(this,new JSONObject(formValue(bodyText,"record")));writeJsonResponse(socket,200,receipt.toString());if(!receipt.optBoolean("duplicate")){JSONObject imported=new JSONObject(formValue(bodyText,"record"));runOnUiThread(()->{addAiLog(imported.optString("kind")+": "+imported.optString("message"));refreshComposerReceipts();});}return;}
            if(request.startsWith("GET /read_answer_settings ")){writeJsonResponse(socket,200,ReadAnswerSettings.state(this).toString());return;}
            if(request.startsWith("GET /transfer_policy ")){writeJsonResponse(socket,200,TransferNetwork.state(this).toString());return;}
            if(request.startsWith("POST /conversation_workspace ")){ConversationWorkspace.accept(this,new JSONObject(formValue(bodyText,"state")));ReconnectReview.contact(this,android.os.SystemClock.elapsedRealtime(),queuedWebOrder(this));writeJsonResponse(socket,200,"{\"ok\":true}");return;}
            if(request.startsWith("GET /workspace_command?")){String id=formValue(request.split(" ")[1].split("\\?",2)[1],"id");writeJsonResponse(socket,200,ConversationWorkspace.command(this,id).toString());return;}
            if(request.startsWith("POST /conversation_image_reference ")) {
                try{ImageReferenceStore.accept(this,new JSONObject(formValue(bodyText,"reference")));writeJsonResponse(socket,200,"{\"ok\":true}");runOnUiThread(()->{if(imageReferencePanel!=null)imageReferencePanel.refresh();});}
                catch(Exception invalid){writeJsonResponse(socket,409,"{\"ok\":false}");}return;
            }
            if(request.startsWith("POST /image_question_done ")) {ImageQuestions.complete(this,formValue(bodyText,"id"));writeJsonResponse(socket,200,"{\"ok\":true}");return;}
            if(request.startsWith("GET /secretary_intent_context ")) {
                JSONArray raw=SecretaryInbox.list(this).getJSONArray("items"),items=new JSONArray();
                for(int i=0;i<raw.length();i++){JSONObject j=raw.getJSONObject(i);if(!"pending".equals(j.optString("state")))continue;JSONObject small=new JSONObject();
                    for(String k:new String[]{"id","title","date_text","conditions"}){String v=j.optString(k);small.put(k,v.length()>120?v.substring(0,120):v);}
                    small.put("revision",j.getInt("revision")).put("state","pending");items.put(small);
                }
                writeJsonResponse(socket,200,new JSONObject().put("reference",secretaryReference()).put("items",items).toString());return;
            }
            if(request.startsWith("GET /memo_reference ")){JSONArray users=new JSONArray();ArrayList<JSONObject> history=readConversationMemory();long now=System.currentTimeMillis();for(int i=history.size()-1;i>=0&&users.length()<30;i--){JSONObject row=history.get(i);long time=row.optLong("time");if(!row.optString("kind").startsWith("ユーザー")||time<=0||now<time||now-time>7200000)continue;String message=row.optString("message");if(message.length()<=3000)users.put(new JSONObject().put("message",message).put("time",time));}writeJsonResponse(socket,200,new JSONObject().put("users",users).toString());return;}
            if(request.startsWith("POST /secretary_inbox_action ")) {
                JSONObject result;try{result=SecretaryInbox.action(this,new JSONObject(formValue(bodyText,"request")));}catch(Exception e){result=new JSONObject().put("ok",false).put("message","案件の変更を確認できません。受信箱を更新して状態を確認してください。");}
                writeJsonResponse(socket,200,result.toString());return;
            }
            if(request.startsWith("GET /secretary_inbox ")) {try{writeJsonResponse(socket,200,SecretaryInbox.list(this).toString());}catch(Exception e){writeJsonResponse(socket,500,"{\"error\":\"受信箱を読み込めません。元データは保持しています。\"}");}return;}
            if(request.startsWith("GET /secretary_inbox?")) {String id=formValue(request.split(" ")[1].split("\\?",2)[1],"id");writeJsonResponse(socket,200,SecretaryInbox.get(this,id).toString());return;}
            if(request.startsWith("POST /secretary_inbox ")||request.startsWith("POST /secretary_inbox_review ")||request.startsWith("POST /secretary_inbox_confirm ")) {
                JSONObject result;try{JSONObject data=new JSONObject(formValue(bodyText,"request"));
                    result=request.startsWith("POST /secretary_inbox_review ")?SecretaryInbox.review(this,data):request.startsWith("POST /secretary_inbox_confirm ")?SecretaryInbox.confirm(this,data):SecretaryInbox.save(this,data.getString("request"),data.has("reference")?data.getString("reference"):secretaryReference(),data.getString("requestId"),data.optJSONObject("metadata"));
                }catch(Exception e){result=new JSONObject().put("ok",false).put("message",e instanceof java.io.IOException?e.getMessage():"受信箱を更新できませんでした。元の案件は保持しています。");}
                writeJsonResponse(socket,200,result.toString());return;
            }
            if(request.startsWith("POST /calendar_preview ")){JSONObject result;try{result=CalendarWriter.preview(this,new JSONObject(formValue(bodyText,"request")));}catch(Exception error){result=new JSONObject().put("ok",false).put("message","候補・日時・カレンダーの読み取りを確認できません。登録はしていません。");}writeJsonResponse(socket,200,result.toString());return;}
            if(request.startsWith("GET /calendar_write_state ")) {
                writeJsonResponse(socket,200,new JSONObject().put("ok",true)
                        .put("permission",CalendarWriter.permitted(this)).put("calendars",CalendarWriter.calendars(this)).toString());return;
            }
            if(MeetingFeatureRetired.blocksPath(request.split(" ",3)[1])){writeJsonResponse(socket,410,new JSONObject().put("ok",false).put("error",MeetingFeatureRetired.MESSAGE).toString());return;}
            if(request.startsWith("POST /meeting_state ")) {writeJsonResponse(socket,200,MeetingControl.update(this,new JSONObject(formValue(bodyText,"state"))).toString());return;}
            if(request.startsWith("GET /adopted_state ")){writeJsonResponse(socket,200,AdoptedControls.state(this).toString());return;}
            if(request.startsWith("POST /handoff_resume ")){JSONObject value=new JSONObject(formValue(bodyText,"request"));if(!"resume".equals(value.optString("action")))throw new java.io.IOException("引き継ぎ操作を確認してください");writeJsonResponse(socket,200,AdoptedControls.action(this,value).toString());return;}
            if(request.startsWith("GET /media_sessions ")){writeJsonResponse(socket,200,LocalMediaControl.list(this).toString());return;}
            if(request.startsWith("POST /media_seek ")){writeJsonResponse(socket,200,LocalMediaControl.execute(this,new JSONObject(formValue(bodyText,"request"))).toString());return;}
            if(request.startsWith("GET /photo_import ")){writeJsonResponse(socket,200,PhotoImportRequests.peek(this,System.currentTimeMillis()).toString());return;}
            if(request.startsWith("GET /photo_import_accept?")){writeJsonResponse(socket,200,PhotoImportRequests.accept(this,queryParam(request,"id"),System.currentTimeMillis()).toString());return;}
            if(request.startsWith("GET /photo_deletions ")){writeJsonResponse(socket,200,PhotoDeletionSync.pending(this).toString());return;}
            if(request.startsWith("POST /photo_deletions_ack ")){writeJsonResponse(socket,200,PhotoDeletionSync.acknowledge(this,new JSONObject(formValue(bodyText,"request")).getJSONArray("ids")).toString());return;}
            if(request.startsWith("POST /photo_storage_check ")){writeJsonResponse(socket,200,VerifiedStorage.checkPhoto(this,new JSONObject(formValue(bodyText,"request"))).toString());return;}
            if(request.startsWith("POST /meeting_audio ")) {
                JSONObject result;try{result=MeetingAudioStore.accept(this,new JSONObject(formValue(bodyText,"request")));}
                catch(Exception error){result=new JSONObject().put("ok",false).put("error",error instanceof java.io.IOException?error.getMessage():"会議録音の転送内容を検証できません");}
                writeJsonResponse(socket,200,result.toString());return;
            }
            if(request.startsWith("POST /calendar_events ")) {
                JSONObject result;
                try {result=CalendarWriter.save(this,new JSONObject(formValue(bodyText,"request")));}
                catch(Exception error){result=new JSONObject().put("ok",false).put("message","登録を確認できませんでした。スマホのカレンダーで日時・登録先を確認してください。");}
                writeJsonResponse(socket,200,result.toString());return;
            }
            if(request.matches("(?:GET /codex_(?:target|pending)|POST /codex_(?:register|submit|ack)) HTTP/1\\.[01]")){
                String endpoint=request.split(" ")[1].substring("/codex_".length());
                try{writeJsonResponse(socket,200,LokiCodexInstructions.handle(this,endpoint,bodyText).toString());}
                catch(Exception invalid){writeJsonResponse(socket,409,"{\"ok\":false,\"error\":\"codex_request_rejected\"}");}
                return;
            }
            if (request.startsWith("GET /recorder_location ")) {
                writeJsonResponse(socket,200,RecorderLocation.current(this).toString());return;
            }
            if (request.startsWith("POST /recorder_photo ")) {
                try {JSONObject input=new JSONObject(bodyText),result=RecorderPhotoStore.accept(this,input);
                    if(input.optBoolean("autoGallery")&&result.optBoolean("complete")&&!result.optBoolean("deleted")){
                        try{ReadGalleryWriter.save(this,new File(RecorderPhotoStore.root(this),input.getString("id")+".gcm"));result.put("gallerySaved",true);}
                        catch(ReadGalleryWriter.GalleryDeletedException deleted){result.put("gallerySaved",false).put("galleryDeleted",true);}
                        catch(Exception unavailable){result.put("gallerySaved",false).put("galleryError","スマホのギャラリー保存を完了できません。空き容量・権限を確認してください。");}
                    }
                    writeJsonResponse(socket,200,result.toString());}
                catch(Exception invalid){writeJsonResponse(socket,400,"{\"ok\":false,\"error\":\"photo_transfer_failed\"}");}
                return;
            }
            if (request.startsWith("GET /navigation_voice_info?")) {
                try {
                    writeJsonResponse(socket, 200, spokenNavigationInfo(request).toString());
                } catch (Exception unavailable) {
                    writeJsonResponse(socket, 200, "{\"ok\":false}");
                }
                return;
            }
            if (request.startsWith("GET /navigation_voice_places?")) {
                String query = queryParam(request, "query").trim();
                if (query.isEmpty() || query.length() > 100) {
                    writeJsonResponse(socket, 400, "{\"ok\":false}");
                } else {
                    try {
                        writeJsonResponse(socket, 200, CalendarPlaceChoices.search(this, query, false).toString());
                    } catch (Exception unavailable) {
                        writeJsonResponse(socket, 200, "{\"ok\":false}");
                    }
                }
                return;
            }
            if (request.startsWith("GET /navigation_places ")) {
                writeJsonResponse(socket,200,new JSONObject().put("ok",true).put("places",FavoriteDestinations.all(this)).toString());
                return;
            }
            if(request.startsWith("GET /navigation_feedback?")){JSONObject out=NavigationTripFeedback.session(this,System.currentTimeMillis()).put("ok",true);if(queryParam(request,"stage").equals("save")){NavigationTripFeedback.save(this,queryParam(request,"session"),queryParam(request,"request"),queryParam(request,"reason"),System.currentTimeMillis());out.put("message","移動の振り返りをこの端末に記録しました");}writeJsonResponse(socket,200,out.toString());return;}
            if(request.startsWith("GET /navigation_calendar?")){int day=parseIntQuery(request,"day",0);JSONObject result=queryParam(request,"stage").equals("places")?CalendarPlaceChoices.response(this,queryParam(request,"token")):queryParam(request,"stage").equals("select")?CalendarNavigation.resolve(this,queryParam(request,"token")):CalendarNavigation.response(this,Math.max(0,Math.min(1,day)));if(result.optString("status").equals("selected"))rememberCalendarNavigation(result.optJSONObject("item"));writeJsonResponse(socket,200,result.toString());return;}
            if(request.startsWith("GET /navigation_saved?")){
                try{writeJsonResponse(socket,200,handleSavedNavigation(request).toString());}catch(Exception failed){writeJsonResponse(socket,200,new JSONObject().put("ok",false).put("error",queryParam(request,"stage").equals("commit")?"開始状態を確認できません。現在の案内を確認してください。自動で再送しません。":failed.getMessage()==null?"登録ルートを確認できません。スマホで設定を確認してください。":failed.getMessage()).toString());}return;
            }
            if(request.startsWith("GET /navigation_review?")){
                try{writeJsonResponse(socket,200,handleGlassNavigationReview(request).toString());}catch(Exception failed){writeJsonResponse(socket,200,new JSONObject().put("ok",false).put("error","navigation_alternative_unavailable".equals(failed.getMessage())?"別の経路候補がありません。この操作では経路を切り替えていません。スマホでも経路を確認してください。":queryParam(request,"stage").equals("commit")?"開始状態を確認できません。スマホの現在の案内を確認してください。自動で再送しません。":"確認を完了できません。現在地・接続・候補の期限を確認して、選び直してください。元の経路を自動変更しません。").toString());}return;
            }
            if (request.startsWith("GET /navigation_routes?")) {
                String query=queryParam(request,"destination").trim(),name=queryParam(request,"name").trim(),mode=queryParam(request,"mode");
                MainActivity target=activeActivity;
                try {
                    if(target==null||target.isFinishing()||query.isEmpty()||query.length()>200||name.length()>200||!"transit".equals(mode))throw new Exception("navigation_invalid_request");
                    String label=name.isEmpty()?query:name;
                    if(!name.isEmpty()) {
                        double[] xy;
                        if(query.matches("[-+0-9.\\s]+,[-+0-9.\\s]+")) {
                            if(!FavoriteDestinations.valid(label,query))throw new Exception("navigation_invalid_coordinates");
                            String[] coordinateParts=query.split(",");xy=new double[]{Double.parseDouble(coordinateParts[0].trim()),Double.parseDouble(coordinateParts[1].trim())};
                        }else xy=target.geocodeNavigationDestination(query);
                        if(xy==null)throw new Exception("navigation_destination_unavailable");
                        Address address=new Address(Locale.JAPAN);address.setLatitude(xy[0]);address.setLongitude(xy[1]);GoogleNavigationClient.rememberDestination(label,address);
                    }
                    writeJsonResponse(socket,200,("1".equals(queryParam(request,"bus"))?target.sharedNavigationBusChoices(label):target.sharedNavigationRouteChoices(label,mode)).toString());
                }catch(Exception unavailable){writeJsonResponse(socket,200,new JSONObject().put("ok",false).put("error","経路候補を取得できません。現在地・通信・地図API設定を確認してください。").toString());}
                return;
            }
            if (request.startsWith("GET /navigation_start?")) {
                final String destination=queryParam(request,"destination").trim();
                final String destinationName=queryParam(request,"name").trim();
                final String mode=queryParam(request,"mode");
                final String requestId=queryParam(request,"id");
                final String routeChoiceId=queryParam(request,"routeChoice");
                if(destination.isEmpty() || destination.length()>200 || destinationName.length()>200 || requestId.isEmpty()
                    || !java.util.Arrays.asList("walking","driving","bicycling","transit").contains(mode)) {
                    writeJsonResponse(socket,400,"{\"ok\":false}"); return;
                }
                final Address selectedCoordinate;
                if (!destinationName.isEmpty() && destination.matches("[-+0-9.\\s]+,[-+0-9.\\s]+")) {
                    if (!FavoriteDestinations.valid(destinationName, destination)) {
                        writeJsonResponse(socket,400,"{\"ok\":false,\"error\":\"invalid_destination_coordinates\"}"); return;
                    }
                    String[] xy=destination.split(",");
                    selectedCoordinate=new Address(Locale.JAPAN);
                    selectedCoordinate.setLatitude(Double.parseDouble(xy[0].trim()));
                    selectedCoordinate.setLongitude(Double.parseDouble(xy[1].trim()));
                } else selectedCoordinate=null;
                final MainActivity target = activeActivity;
                if (target == null || target.isFinishing() || target.isDestroyed() || target.navigationDestinationInput == null) {
                    Log.w("LokiGoogleNav", "glass_start rejected: phone activity unavailable id=" + requestId);
                    writeJsonResponse(socket, 503, "{\"ok\":false,\"error\":\"phone_activity_unavailable\"}");
                    return;
                }
                final NavigationStartAck ack;
                synchronized(MainActivity.class) {
                    if(requestId.equals(lastGlassNavigationRequest) && target.navigationStartAck!=null) ack=target.navigationStartAck;
                    else {
                        if(target.navigationStartAck!=null && target.navigationStartAck.done.getCount()!=0) {
                            writeJsonResponse(socket,200,new JSONObject().put("ok",false).put("error","別のナビ開始処理が実行中です").toString());return;
                        }
                        lastGlassNavigationRequest=requestId;ack=new NavigationStartAck(requestId);target.navigationStartAck=ack;
                        target.runOnUiThread(()-> {
                            Runnable dispatch=()-> {try {
                                if(ack.done.getCount()==0)return;
                                if(target.isFinishing()||target.isDestroyed())throw new IllegalStateException("母艦画面が終了しています");
                                if(!Settings.canDrawOverlays(target) && !target.hasWindowFocus()) {
                                    ack.fail("スマホでLokiの「他のアプリの上に表示」を許可してください");
                                    return;
                                }
                                ack.destination=target.normalizeNavigationDestination(target.navigationDestinationInput.getText().toString());
                                if(!routeChoiceId.isEmpty()) {
                                    target.stagedNavigationRoute=target.navigationRouteChoices.select(routeChoiceId,ack.destination,mode,GoogleNavigationClient.selectedDestinationCoordinates(ack.destination),System.currentTimeMillis());
                                    target.stagedNavigationRoute.put("lokiAccessMode","bicycling".equals(queryParam(request,"access"))?"bicycling":"walking")
                                        .put("lokiEgressMode","bicycling".equals(queryParam(request,"egress"))?"bicycling":"walking");
                                    target.stagedNavigationDestination=ack.destination;
                                }else if("transit".equals(mode))throw new IllegalStateException("グラスでルート候補を再検索して選択してください");
                                target.getPreferences().edit().putString(KEY_MAP_ROUTE_MODE,mode).apply();
                                target.launchAfterMapsNavigationExit(ack);
                            }catch(Exception failure){ack.fail("画面起動失敗: "+failure.getMessage());Log.w("LokiGoogleNav","glass_start_dispatch_failed",failure);}};
                            if(!routeChoiceId.isEmpty()) {
                                target.navigationDestinationInput.setText(destinationName.isEmpty()?destination:destinationName);dispatch.run();
                            }else if(selectedCoordinate!=null || destinationName.isEmpty()) {
                                if(selectedCoordinate!=null)GoogleNavigationClient.rememberDestination(destinationName,selectedCoordinate);
                                target.navigationDestinationInput.setText(selectedCoordinate==null?destination:destinationName);dispatch.run();
                            }else {
                                target.navigationDestinationInput.setText(destinationName);
                                new Thread(()-> {try {
                                    double[] xy=target.geocodeNavigationDestination(destination);
                                    if(xy==null)throw new IllegalArgumentException("登録地点の住所を確認できません");
                                    Address coordinate=new Address(Locale.JAPAN);coordinate.setLatitude(xy[0]);coordinate.setLongitude(xy[1]);
                                    target.runOnUiThread(()-> {if(ack.done.getCount()==0)return;GoogleNavigationClient.rememberDestination(destinationName,coordinate);dispatch.run();});
                                }catch(Exception failure){ack.fail("目的地取得失敗: "+failure.getMessage());Log.w("LokiGoogleNav","glass_destination_failed",failure);}},"SavedDestinationBinding").start();
                            }
                        });
                    }
                }
                try {if(!ack.done.await(65,java.util.concurrent.TimeUnit.SECONDS))ack.fail("ルート取得・画面起動の完了待機がタイムアウトしました");}
                catch(InterruptedException interrupted){Thread.currentThread().interrupt();ack.fail("ナビ開始処理が中断されました");}
                writeJsonResponse(socket,200,ack.response().toString());return;
            }            if (request.startsWith("POST /radio_control ")) {
                String mode = formValue(bodyText, "mode");
                if (!TopicMode.valid(mode)) { writeJsonResponse(socket, 400, "{\"ok\":false}"); return; }
                int minutes = RadioModeManager.minutes(Integer.parseInt(formValue(bodyText, "minutes")));
                getPreferences().edit().putString(RadioModeManager.MODE, mode)
                        .putBoolean(RadioModeManager.ENABLED, "true".equals(formValue(bodyText, "enabled")))
                        .putInt(RadioModeManager.MINUTES, minutes)
                        .putLong(RadioModeManager.REVISION, Math.max(System.currentTimeMillis(), getPreferences().getLong(RadioModeManager.REVISION, 0) + 1)).apply();
                runOnUiThread(() -> startBridgeForegroundService());
                writeJsonResponse(socket, 200, RadioModeManager.state(this).toString());
                return;
            }
            if (request.startsWith("GET /radio_observation_status?")) {
                writeJsonResponse(socket,200,RadioObservationStore.analysisStatus(queryParam(request,"id")).toString());return;
            }
            if (request.startsWith("POST /radio_observation ")) {
                JSONObject observation = new JSONObject(formValue(bodyText, "observation"));
                boolean accepted = RadioObservationStore.accept(observation,
                        getPreferences().getLong(RadioModeManager.REVISION, 0), getPreferences().getBoolean(RadioModeManager.ENABLED, false));
                writeJsonResponse(socket, 200, new JSONObject().put("ok", accepted).toString());
                return;
            }
            if (request.startsWith("POST /radio_pipeline ")) {
                JSONObject event = new JSONObject(formValue(bodyText, "event"));
                writeJsonResponse(socket, 200, RadioModeManager.pipelineEvent(this, event).toString());
                return;
            }
            if (request.startsWith("GET /radio_next?")) {
                writeJsonResponse(socket, 200, RadioModeManager.nextTopic(this, queryParam(request, "chain"),
                        Long.parseLong(queryParam(request, "revision"))).toString());
                return;
            }
            if (request.startsWith("GET /google_tile?")) {
                try {
                    JSONObject tile = GoogleNavigationClient.tile(this,
                            Integer.parseInt(queryParam(request, "z")), Integer.parseInt(queryParam(request, "x")),
                            Integer.parseInt(queryParam(request, "y")));
                    writeJsonResponse(socket, 200, tile.toString());
                } catch (Exception error) {
                    // Application error, not a dead LAN endpoint: prevent retries through every host alias.
                    writeJsonResponse(socket, 200, "{\"ok\":false,\"error\":\"google_tile_unavailable\"}");
                    String reason = error.getMessage();
                    Log.w("LokiGoogleNav", reason != null && reason.matches("google_[a-z_0-9]+") ? reason : "google_tile_unavailable");
                }
                return;
            }
            if (request.startsWith("GET /dynamic_memories ")) {
                writeJsonResponse(socket, 200, new DynamicMemorySync(this).poll().toString());
                return;
            }
            if (request.startsWith("POST /dynamic_memories_state ")) {
                JSONObject response = new JSONObject(formValue(bodyText, "state"));
                writeJsonResponse(socket, 200, new DynamicMemorySync(this).accept(response).toString());
                return;
            }
            if (request.startsWith("GET /custom_snapshot")) {
                JSONObject snapshot = new JSONObject();
                snapshot.put("custom", getPreferences().getString(KEY_CUSTOM, ""));
                snapshot.put("pending", getPreferences().getBoolean(KEY_CUSTOM_DIRTY, false));
                snapshot.put("glassAudit", new JSONObject(getPreferences().getString("custom_glass_audit", "{}")));
                synchronized (MainActivity.class) { pendingCustomStateRequest = true; }
                writeJsonResponse(socket, 200, snapshot.toString());
                return;
            }
            if (request.startsWith("GET /knowledge_state ")) {
                writeJsonResponse(socket,200,HirokidLogMonitor.state(this).toString());return;
            }
            if (request.startsWith("GET /imported_memory?")) {
                writeJsonResponse(socket, 200, ImportedMemory.search(this,
                        shortText(parseStringQuery(request, "q", ""), 300)).toString());
                return;
            }
            if (request.startsWith("GET /navigation_action")) {
                writeJsonResponse(socket, 200, performNavigationAction(request).toString());
                return;
            }
            if (request.startsWith("GET /desktop_state")) {
                ArrayList<JSONObject> history = readConversationMemory();
                JSONArray recent = new JSONArray();
                for (int index = Math.max(0, history.size() - 20); index < history.size(); index++) {
                    recent.put(history.get(index));
                }
                JSONObject desktop = new JSONObject().put("ok", true).put("entries", recent)
                        .put("state", glassRuntimeState).put("message", glassRuntimeMessage)
                        .put("waitMs", Math.max(0L, glassWaitUntilMs - System.currentTimeMillis()));
                writeJsonResponse(socket, 200, desktop.toString());
                return;
            }
            if (request.startsWith("POST /custom_edit")) {
                JSONObject edit = new JSONObject(bodyText);
                String replacement = edit.getString("custom");
                synchronized (MainActivity.class) {
                    if (!edit.optString("base", "").equals(getPreferences().getString(KEY_CUSTOM, ""))) {
                        writeJsonResponse(socket, 409, "{\"error\":\"指示が更新されています。再読込してください\"}");
                        return;
                    }
                    if (replacement.length() > MAX_CUSTOM_CHARS) {
                        writeJsonResponse(socket, 400, "{\"error\":\"指示は12000文字までです\"}");
                        return;
                    }
                    getPreferences().edit().putString(KEY_CUSTOM, replacement)
                            .putBoolean(KEY_CUSTOM_DIRTY, true).apply();
                    pendingCustomInstructions = replacement;
                    pendingCustomUpdate = true;
                }
                writeJsonResponse(socket, 200, "{\"ok\":true,\"pending\":true}");
                return;
            }
            if(request.startsWith("GET /command_notice ")){
                long seen=CommandNotice.revision();boolean queued;
                synchronized(MainActivity.class){queued=!readPendingCommandsLocked(getPreferences()).isEmpty();}
                if(!queued)CommandNotice.await(seen);
                synchronized(MainActivity.class){queued=!readPendingCommandsLocked(getPreferences()).isEmpty();}
                writeJsonResponse(socket,200,new JSONObject().put("queued",queued).toString());return;
            }
            String body = today ? buildTodayJson().toString()
                    : schedule ? buildScheduleJson(parseIntQuery(request, "offset", 0),
                            parseIntQuery(request, "days", 1),
                            parseStringQuery(request, "q", "")).toString()
                    : mail ? buildMailJson().toString()
                    : news ? buildNewsJson(parseStringQuery(request, "q", "")).toString()
                    : morning ? MorningBriefingManager.readStoredForPlayback(this).toString()
                    : postCommand ? buildPostCommandResult(bodyText).toString()
                    : command ? buildCommandJson("1".equals(parseStringQuery(request,"notice_ack",""))).toString()
                    : deferCommand ? buildDeferCommandJson().toString()
                    : ackCommand ? buildAckCommandJson(parseStringQuery(request,"notice_id","")).toString()
                    : control ? buildControlJson().toString()
                    : postHealth ? buildPostHealthResult(bodyText).toString()
                    : health ? buildHealthJson().toString()
                    : radioState ? RadioModeManager.state(this).put("mediaContext",MediaGenerationContext.state(this)).toString()
                    : weather ? buildRequestedWeatherJson(parseIntQuery(request, "offset", 0),
                            parseStringQuery(request, "q", "")).toString()
                    : navigationHudControl ? buildNavigationHudControlJson(
                            parseStringQuery(request, "action", "toggle")).toString()
                    : transit ? timedTransitText(request)
                    : ambientPlayback ? buildAmbientPlaybackJson(
                            "1".equals(parseStringQuery(request, "active", ""))).toString()
                    : ackAmbientPlayback ? buildAckAmbientPlaybackJson(
                            parseLongQuery(request, "id", 0L)).toString()
                    : ambientSourceState ? buildAmbientSourceStateJson(bodyText).toString()
                    : memory ? buildConversationMemoryJson(request).toString()
                    : postLog ? buildPostLogResult(bodyText).toString()
                    : log ? buildLogResult(request).toString()
                    : postCustomState ? buildPostCustomStateResult(bodyText).toString()
                    : postGlassState ? buildPostGlassStateResult(bodyText).toString()
                    : custom ? buildCustomJson().toString()
                    : stt ? buildSpeechTextJson(bodyText).toString()
                    : "{\"ok\":true}";
            writeJsonResponse(socket, 200, body);
        } catch (Exception error) {
            Log.w(TAG, "handleClient failed", error);
        } finally {
            try {
                socket.close();
            } catch (Exception ignored) {
            }
        }
    }

    private JSONObject buildSpeechTextJson(String bodyText) throws Exception {
        JSONObject root = new JSONObject();
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            root.put("ok", false);
            root.put("error", "record_audio_permission_missing");
            return root;
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            root.put("ok", false);
            root.put("error", "speech_recognizer_not_available");
            return root;
        }
        JSONObject request = new JSONObject(bodyText == null || bodyText.trim().length() == 0 ? "{}" : bodyText);
        boolean ambientRelay = request.optBoolean("ambientRelay", false);
        String relaySource = shortText(request.optString("source", "Bluetooth"), 30);
        if (ambientRelay) {
            updateAmbientSourceState(true);
            if (!isAmbientConsumerActive()) {
                root.put("ok", true);
                root.put("transcript", "");
                root.put("inactive", true);
                return root;
            }
        }
        String encoded = request.optString("pcm", "");
        int sampleRate = request.optInt("sampleRate", 16000);
        if (encoded.length() == 0) {
            root.put("ok", false);
            root.put("error", "empty_audio");
            return root;
        }
        if(sampleRate<8000||sampleRate>48000||encoded.length()>MAX_STT_BODY_CHARS){root.put("ok",false).put("error","invalid_audio_format");return root;}
        byte[] pcm = Base64.decode(encoded, Base64.NO_WRAP);
        if(pcm.length%2!=0||pcm.length>(long)sampleRate*2*60){root.put("ok",false).put("error","audio_duration_limit_60s");return root;}
        if (pcm == null || pcm.length < 8000) {
            root.put("ok", false);
            root.put("error", "audio_too_short");
            return root;
        }
        String transcript;
        try {
            // Relay audio is already a complete PCM clip. Online recognition handles
            // streamed audio reliably on the Galaxy, while its on-device recognizer
            // currently waits until timeout for this file-descriptor input.
            byte[] recognitionPcm = ambientRelay
                    ? normalizeRelayPcmForRecognition(pcm) : pcm;
            transcript = transcribePcmWithSpeechRecognizer(recognitionPcm, sampleRate, false);
        } catch (Exception e) {
            root.put("ok", false);
            root.put("error", e.getMessage() == null ? "speech_failed" : e.getMessage());
            return root;
        }
        root.put("ok", transcript.length() > 0);
        root.put("transcript", transcript);
        if (transcript.length() == 0) {
            root.put("error", "no_match");
        }
        if (ambientRelay) {
            if (transcript.length() > 0) {
                publishAmbientPlaybackTranscript(transcript, relaySource);
            }
        } else {
            updateSpeechTranscript(transcript,true);
            addAiLog("音声入力: 認識確定 " + transcript.length()+"文字");
        }
        return root;
    }

    private JSONObject buildAmbientPlaybackJson(boolean activeHeartbeat) throws Exception {
        SharedPreferences preferences = getPreferences();
        long now = System.currentTimeMillis();
        if (activeHeartbeat) {
            preferences.edit().putLong(KEY_AMBIENT_CONSUMER_SEEN_AT, now).apply();
        }
        long seenAt = preferences.getLong(KEY_AMBIENT_SOURCE_SEEN_AT, 0L);
        boolean active = preferences.getBoolean(KEY_AMBIENT_SOURCE_ACTIVE, false)
                && now - seenAt < 35000L;
        JSONObject root = new JSONObject();
        root.put("ok", true);
        root.put("active", active);
        synchronized (AMBIENT_RELAY_LOCK) {
            String storedQueue = preferences.getString(KEY_AMBIENT_RELAY_QUEUE, "");
            int storedCount = 0;
            if (storedQueue != null && storedQueue.trim().length() > 0) {
                try {
                    storedCount = new JSONArray(storedQueue).length();
                } catch (Exception ignored) {
                    storedCount = -1;
                }
            }
            ArrayList<JSONObject> queue = loadAmbientRelayQueue(preferences, now);
            if (storedCount != queue.size()) {
                // This is also the expiry cleanup. Recognized speech remains a
                // short-lived delivery queue, not a permanent transcript log.
                saveAmbientRelayQueue(preferences, queue);
            }
            long id = 0L;
            long at = 0L;
            String source = "Bluetooth";
            for (int i = 0; i < queue.size(); i++) {
                JSONObject entry = queue.get(i);
                id = Math.max(id, entry.optLong("id", 0L));
                if (entry.optLong("at", 0L) >= at) {
                    at = entry.optLong("at", 0L);
                    source = entry.optString("source", "Bluetooth");
                }
            }
            String transcript = mergeAmbientRelayTranscripts(queue);
            root.put("id", id);
            root.put("at", at);
            root.put("source", source.length() == 0 ? "Bluetooth" : source);
            root.put("transcript", transcript);
            root.put("count", queue.size());
        }
        return root;
    }

    private JSONObject buildAckAmbientPlaybackJson(long id) throws Exception {
        SharedPreferences preferences = getPreferences();
        boolean acked = false;
        synchronized (AMBIENT_RELAY_LOCK) {
            ArrayList<JSONObject> queue = loadAmbientRelayQueue(
                    preferences, System.currentTimeMillis());
            ArrayList<JSONObject> remaining = new ArrayList<JSONObject>();
            for (int i = 0; i < queue.size(); i++) {
                JSONObject entry = queue.get(i);
                long entryId = entry.optLong("id", 0L);
                if (id > 0L && entryId > 0L && entryId <= id) {
                    acked = true;
                } else {
                    remaining.add(entry);
                }
            }
            saveAmbientRelayQueue(preferences, remaining);
            long currentId = preferences.getLong(KEY_AMBIENT_RELAY_ID, 0L);
            if (id > 0L && currentId > 0L && currentId <= id) {
                preferences.edit()
                        .remove(KEY_AMBIENT_RELAY_TRANSCRIPT)
                        .remove(KEY_AMBIENT_RELAY_SOURCE)
                        .remove(KEY_AMBIENT_RELAY_ID)
                        .remove(KEY_AMBIENT_RELAY_AT)
                        .apply();
                acked = true;
            }
        }
        JSONObject root = new JSONObject();
        root.put("ok", true);
        root.put("acked", acked);
        return root;
    }

    private JSONObject buildAmbientSourceStateJson(String bodyText) throws Exception {
        JSONObject request = new JSONObject(bodyText == null || bodyText.trim().length() == 0
                ? "{}" : bodyText);
        boolean active = request.optBoolean("active", false);
        updateAmbientSourceState(active);
        JSONObject root = new JSONObject();
        root.put("ok", true);
        root.put("active", active);
        root.put("consumerActive", isAmbientConsumerActive());
        return root;
    }

    private boolean isAmbientConsumerActive() {
        long seenAt = getPreferences().getLong(KEY_AMBIENT_CONSUMER_SEEN_AT, 0L);
        return System.currentTimeMillis() - seenAt < AMBIENT_CONSUMER_TIMEOUT_MS;
    }

    private void updateAmbientSourceState(boolean active) {
        getPreferences().edit()
                .putBoolean(KEY_AMBIENT_SOURCE_ACTIVE, active)
                .putLong(KEY_AMBIENT_SOURCE_SEEN_AT, System.currentTimeMillis())
                .apply();
    }

    private void publishAmbientPlaybackTranscript(String value, String source) {
        String transcript = shortText(value, 500);
        if (transcript.length() == 0) {
            return;
        }
        long now = System.currentTimeMillis();
        String relaySource = source == null || source.trim().length() == 0
                ? "Bluetooth" : source.trim();
        int pendingCount;
        synchronized (AMBIENT_RELAY_LOCK) {
            SharedPreferences preferences = getPreferences();
            ArrayList<JSONObject> queue = loadAmbientRelayQueue(preferences, now);
            long latestId = preferences.getLong(KEY_AMBIENT_RELAY_ID, 0L);
            for (int i = 0; i < queue.size(); i++) {
                latestId = Math.max(latestId, queue.get(i).optLong("id", 0L));
            }
            long id = Math.max(now, latestId + 1L);
            JSONObject entry = new JSONObject();
            try {
                entry.put("id", id);
                entry.put("at", now);
                entry.put("source", relaySource);
                entry.put("transcript", transcript);
            } catch (Exception error) {
                Log.w(TAG, "cannot queue ambient relay transcript", error);
                return;
            }
            queue.add(entry);
            while (queue.size() > AMBIENT_RELAY_QUEUE_LIMIT) {
                queue.remove(0);
            }
            saveAmbientRelayQueue(preferences, queue);
            // Keep the legacy single-item fields for compatibility with an
            // older glasses build. The queue is authoritative for this build.
            preferences.edit()
                    .putString(KEY_AMBIENT_RELAY_TRANSCRIPT, transcript)
                    .putString(KEY_AMBIENT_RELAY_SOURCE, relaySource)
                    .putLong(KEY_AMBIENT_RELAY_ID, id)
                    .putLong(KEY_AMBIENT_RELAY_AT, now)
                    .putBoolean(KEY_AMBIENT_SOURCE_ACTIVE, true)
                    .putLong(KEY_AMBIENT_SOURCE_SEEN_AT, now)
                    .apply();
            pendingCount = queue.size();
        }
        Log.i(TAG, "ambient relay transcript queued chars=" + transcript.length()
                + " pending=" + pendingCount);
    }

    private ArrayList<JSONObject> loadAmbientRelayQueue(
            SharedPreferences preferences, long now) {
        ArrayList<JSONObject> result = new ArrayList<JSONObject>();
        String stored = preferences.getString(KEY_AMBIENT_RELAY_QUEUE, "");
        if (stored != null && stored.trim().length() > 0) {
            try {
                JSONArray array = new JSONArray(stored);
                for (int i = 0; i < array.length(); i++) {
                    JSONObject entry = array.optJSONObject(i);
                    if (entry == null) continue;
                    long id = entry.optLong("id", 0L);
                    long at = entry.optLong("at", 0L);
                    String transcript = entry.optString("transcript", "").trim();
                    if (id > 0L && transcript.length() > 0
                            && now - at <= AMBIENT_RELAY_RETENTION_MS) {
                        result.add(entry);
                    }
                }
            } catch (Exception error) {
                Log.w(TAG, "ambient relay queue was invalid; rebuilding", error);
            }
        }
        long legacyId = preferences.getLong(KEY_AMBIENT_RELAY_ID, 0L);
        long legacyAt = preferences.getLong(KEY_AMBIENT_RELAY_AT, 0L);
        String legacyTranscript = preferences.getString(
                KEY_AMBIENT_RELAY_TRANSCRIPT, "");
        boolean alreadyQueued = false;
        for (int i = 0; i < result.size(); i++) {
            if (result.get(i).optLong("id", 0L) == legacyId) {
                alreadyQueued = true;
                break;
            }
        }
        if (!alreadyQueued && legacyId > 0L && legacyTranscript != null
                && legacyTranscript.trim().length() > 0
                && now - legacyAt <= AMBIENT_RELAY_RETENTION_MS) {
            JSONObject legacy = new JSONObject();
            try {
                legacy.put("id", legacyId);
                legacy.put("at", legacyAt);
                legacy.put("source", preferences.getString(
                        KEY_AMBIENT_RELAY_SOURCE, "Bluetooth"));
                legacy.put("transcript", legacyTranscript.trim());
                result.add(legacy);
            } catch (Exception error) {
                Log.w(TAG, "cannot migrate legacy ambient relay item", error);
            }
        } else if (legacyId > 0L
                && now - legacyAt > AMBIENT_RELAY_RETENTION_MS) {
            preferences.edit()
                    .remove(KEY_AMBIENT_RELAY_TRANSCRIPT)
                    .remove(KEY_AMBIENT_RELAY_SOURCE)
                    .remove(KEY_AMBIENT_RELAY_ID)
                    .remove(KEY_AMBIENT_RELAY_AT)
                    .apply();
        }
        while (result.size() > AMBIENT_RELAY_QUEUE_LIMIT) {
            result.remove(0);
        }
        return result;
    }

    private void saveAmbientRelayQueue(SharedPreferences preferences,
            ArrayList<JSONObject> queue) {
        JSONArray array = new JSONArray();
        if (queue != null) {
            for (int i = 0; i < queue.size(); i++) {
                array.put(queue.get(i));
            }
        }
        if (array.length() == 0) {
            preferences.edit().remove(KEY_AMBIENT_RELAY_QUEUE).apply();
        } else {
            preferences.edit().putString(
                    KEY_AMBIENT_RELAY_QUEUE, array.toString()).apply();
        }
    }

    private String mergeAmbientRelayTranscripts(ArrayList<JSONObject> queue) {
        ArrayList<String> segments = new ArrayList<String>();
        if (queue != null) {
            for (int i = 0; i < queue.size(); i++) {
                String candidate = queue.get(i).optString(
                        "transcript", "").trim();
                if (candidate.length() == 0) continue;
                if (segments.isEmpty()) {
                    segments.add(candidate);
                    continue;
                }
                int lastIndex = segments.size() - 1;
                String previous = segments.get(lastIndex);
                String previousKey = normalizeAmbientRelayMergeKey(previous);
                String candidateKey = normalizeAmbientRelayMergeKey(candidate);
                if (candidateKey.length() == 0 || candidateKey.equals(previousKey)
                        || previousKey.contains(candidateKey)) {
                    continue;
                }
                if (candidateKey.contains(previousKey)) {
                    segments.set(lastIndex, candidate);
                } else {
                    segments.add(candidate);
                }
            }
        }
        while (segments.size() > 1
                && ambientRelaySegmentChars(segments) > AMBIENT_RELAY_BATCH_CHARS) {
            segments.remove(0);
        }
        StringBuilder merged = new StringBuilder();
        for (int i = 0; i < segments.size(); i++) {
            String segment = segments.get(i);
            if (merged.length() > 0 && !endsWithRelaySentenceMark(merged)) {
                merged.append('。');
            }
            merged.append(segment);
        }
        if (merged.length() > AMBIENT_RELAY_BATCH_CHARS) {
            return merged.substring(merged.length() - AMBIENT_RELAY_BATCH_CHARS);
        }
        return merged.toString();
    }

    private int ambientRelaySegmentChars(ArrayList<String> segments) {
        int chars = 0;
        for (int i = 0; i < segments.size(); i++) {
            chars += segments.get(i).length() + 1;
        }
        return chars;
    }

    private String normalizeAmbientRelayMergeKey(String value) {
        return value == null ? "" : value.toLowerCase(Locale.JAPAN)
                .replaceAll("[\\s　、。,.!！?？…〜～]+", "");
    }

    private boolean endsWithRelaySentenceMark(CharSequence value) {
        if (value == null || value.length() == 0) return true;
        char last = value.charAt(value.length() - 1);
        return last == '。' || last == '！' || last == '？'
                || last == '!' || last == '?' || last == '、' || last == ',';
    }

    private final SpeechRecognizerWarmup speechWarmup=new SpeechRecognizerWarmup();

    private String transcribePcmWithSpeechRecognizer(final byte[] pcm, final int sampleRate,
            boolean preferOnDeviceFirst) throws Exception {
        if (preferOnDeviceFirst) {
            try {
                return transcribePcmWithSpeechRecognizerAttempt(pcm, sampleRate, true);
            } catch (Exception firstFailure) {
                if (!shouldRetrySpeechRecognition(firstFailure)) {
                    throw firstFailure;
                }
                Log.w(TAG, "phone ambient stt on-device attempt failed; retrying online: "
                        + firstFailure.getMessage());
                Thread.sleep(150L);
                return transcribePcmWithSpeechRecognizerAttempt(pcm, sampleRate, false);
            }
        }
        try {
            return transcribePcmWithSpeechRecognizerAttempt(pcm, sampleRate, false);
        } catch (Exception firstFailure) {
            if (!shouldRetrySpeechRecognition(firstFailure)) {
                throw firstFailure;
            }
            Log.w(TAG, "phone stt network failed; retrying with on-device recognition");
            Thread.sleep(250L);
            return transcribePcmWithSpeechRecognizerAttempt(pcm, sampleRate, true);
        }
    }

    private boolean shouldRetrySpeechRecognition(Exception failure) {
        if (failure == null) {
            return false;
        }
        if ("speech_timeout".equals(failure.getMessage())) {
            return true;
        }
        if (!(failure instanceof SpeechRecognitionFailure)) {
            return false;
        }
        int code = ((SpeechRecognitionFailure) failure).code;
        return code == SpeechRecognizer.ERROR_NETWORK
                || code == SpeechRecognizer.ERROR_NETWORK_TIMEOUT
                || code == SpeechRecognizer.ERROR_SERVER
                || code == SpeechRecognizer.ERROR_RECOGNIZER_BUSY;
    }

    private String transcribePcmWithSpeechRecognizerAttempt(final byte[] pcm,
            final int sampleRate, final boolean preferOffline) throws Exception {
        synchronized(phoneSpeechRecognitionLock){return transcribePcmWithSpeechRecognizerLocked(pcm,sampleRate,preferOffline);}
    }
    private String transcribePcmWithSpeechRecognizerLocked(final byte[] pcm,
            final int sampleRate, final boolean preferOffline) throws Exception {
        Log.i(TAG,"phone stt start pcmBytes="+pcm.length+" sampleRate="+sampleRate+" offline="+preferOffline);
        final long recognitionStarted=android.os.SystemClock.elapsedRealtime();
        final CountDownLatch latch=new CountDownLatch(1),readyLatch=new CountDownLatch(1);
        final SpeechTranscriptAccumulator transcript=new SpeechTranscriptAccumulator();
        final String[] error={""};final int[] errorCode={0};
        final SpeechRecognizer[] holder={null};final ParcelFileDescriptor[] pipeHolder={null,null};
        final java.util.concurrent.atomic.AtomicBoolean audioDelivered=new java.util.concurrent.atomic.AtomicBoolean();
        final java.util.concurrent.atomic.AtomicBoolean cancelled=new java.util.concurrent.atomic.AtomicBoolean();
        runOnUiThread(()->{try{
            SpeechRecognizer selected=null;
            if(preferOffline&&Build.VERSION.SDK_INT>=31&&SpeechRecognizer.isOnDeviceRecognitionAvailable(this))
                selected=SpeechRecognizer.createOnDeviceSpeechRecognizer(this);
            if(selected==null&&!preferOffline)selected=speechWarmup.take();
            if(selected==null)selected=SpeechRecognizer.createSpeechRecognizer(this);
            final SpeechRecognizer recognizer=selected;holder[0]=recognizer;
            ParcelFileDescriptor[] pipe=ParcelFileDescriptor.createPipe();pipeHolder[0]=pipe[0];pipeHolder[1]=pipe[1];
            recognizer.setRecognitionListener(new RecognitionListener(){
                public void onReadyForSpeech(Bundle b){Log.i(TAG,"phone stt ready ms="+(android.os.SystemClock.elapsedRealtime()-recognitionStarted));readyLatch.countDown();updateStatus("音声認識中","グラスの録音全体を文字にしています。");}
                public void onBeginningOfSpeech(){}
                public void onRmsChanged(float v){}
                public void onBufferReceived(byte[] b){}
                public void onEndOfSpeech(){}
                public void onError(int code){errorCode[0]=code;error[0]=speechErrorText(code);latch.countDown();}
                public void onResults(Bundle b){transcript.full(bestRecognitionText(b));latch.countDown();}
                public void onPartialResults(Bundle b){transcript.partial(bestRecognitionText(b));updateSpeechTranscript(transcript.preview(),false);}
                public void onEvent(int type,Bundle b){}
                public void onSegmentResults(Bundle b){transcript.segment(bestRecognitionText(b));updateSpeechTranscript(transcript.preview(),false);Log.i(TAG,"phone stt segment count="+transcript.count()+" chars="+transcript.confirmed().length());}
                public void onEndOfSegmentedSession(){latch.countDown();}
            });
            Intent intent=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"ja-JP");intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,"ja-JP");
            intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,3);intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true);
            intent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,preferOffline);
            intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE,pipe[0]);
            intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING,AudioFormat.ENCODING_PCM_16BIT);
            intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT,1);intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE,sampleRate);
            intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,2200L);
            intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,1600L);
            if(Build.VERSION.SDK_INT>=33)intent.putExtra(RecognizerIntent.EXTRA_SEGMENTED_SESSION,RecognizerIntent.EXTRA_AUDIO_SOURCE);
            recognizer.startListening(intent);
            new Thread(()->{try(OutputStream out=new ParcelFileDescriptor.AutoCloseOutputStream(pipe[1])){
                readyLatch.await(2000L,TimeUnit.MILLISECONDS);if(cancelled.get())return;
                writePcmAtRealtimeSpeed(out,new byte[sampleRate/2],sampleRate);
                if(cancelled.get())return;writePcmAtRealtimeSpeed(out,pcm,sampleRate);audioDelivered.set(true);
                writePcmAtRealtimeSpeed(out,new byte[sampleRate],sampleRate);out.flush();
            }catch(Exception e){if(!cancelled.get()&&!audioDelivered.get()){error[0]="audio_pipe_incomplete";latch.countDown();}}
            },"PhoneSttAudioWriter").start();
        }catch(Exception e){error[0]="speech_start_failed: "+e.getClass().getSimpleName();latch.countDown();}});
        try{
            boolean completed=latch.await(SpeechTranscriptAccumulator.timeoutMs(pcm.length,sampleRate),TimeUnit.MILLISECONDS);
            if(!completed||!audioDelivered.get()||!error[0].isEmpty()){
                updateSpeechTranscript(transcript.preview(),false);
                String reason=!completed?"speech_timeout_incomplete":!audioDelivered.get()?"speech_audio_incomplete":error[0];
                throw new SpeechRecognitionFailure(errorCode[0],reason);
            }
            String result=transcript.confirmed();
            if(result.isEmpty())throw new SpeechRecognitionFailure(SpeechRecognizer.ERROR_NO_MATCH,"no_match");
            updateSpeechTranscript(result,true);
            Log.i(TAG,"phone stt totalMs="+(android.os.SystemClock.elapsedRealtime()-recognitionStarted));
            Log.i(TAG,"phone stt complete segments="+transcript.count()+" chars="+result.length()+" audioComplete=true");
            return result;
        }finally{
            cancelled.set(true);for(ParcelFileDescriptor fd:pipeHolder)if(fd!=null)try{fd.close();}catch(Exception ignored){}
            runOnUiThread(()->{if(holder[0]!=null){try{holder[0].cancel();holder[0].destroy();}catch(Exception ignored){}}});
        }
    }

    private void updateSpeechTranscript(final String text,final boolean complete){
        runOnUiThread(()->{lastSpeechTranscript=text==null?"":text;
            if(speechTranscriptView!=null&&!lastSpeechTranscript.isEmpty()){
                speechTranscriptView.setText((complete?"認識した内容（全文・タップで確認）\n":"認識途中（未送信）\n")+lastSpeechTranscript);
                speechTranscriptView.setVisibility(View.VISIBLE);
            }});
    }

    private void writePcmAtRealtimeSpeed(OutputStream out, byte[] audio,
            int sampleRate) throws Exception {
        if (out == null || audio == null || audio.length == 0) {
            return;
        }
        int bytesPerSecond = Math.max(8000, sampleRate * 2);
        int chunkBytes = Math.max(640, bytesPerSecond / 20);
        long startedAt = System.nanoTime();
        int written = 0;
        while (written < audio.length) {
            int count = Math.min(chunkBytes, audio.length - written);
            out.write(audio, written, count);
            written += count;
            long targetElapsedNs = (long) written * 1000000000L / bytesPerSecond;
            long remainingNs = targetElapsedNs - (System.nanoTime() - startedAt);
            if (remainingNs > 0L && written < audio.length) {
                long sleepMs = remainingNs / 1000000L;
                int sleepNs = (int) (remainingNs % 1000000L);
                Thread.sleep(sleepMs, sleepNs);
            }
        }
    }

    private byte[] normalizeRelayPcmForRecognition(byte[] pcm) {
        if (pcm == null || pcm.length < 2) {
            return pcm;
        }
        int sampleCount = pcm.length / 2;
        int peak = 0;
        long squareSum = 0L;
        for (int i = 0; i + 1 < pcm.length; i += 2) {
            int sample = (short) ((pcm[i] & 255) | (pcm[i + 1] << 8));
            int absolute = Math.abs(sample);
            if (absolute > peak) {
                peak = absolute;
            }
            squareSum += (long) sample * (long) sample;
        }
        double rms = Math.sqrt((double) squareSum / Math.max(1, sampleCount));
        if (peak < 100 || rms < 35.0) {
            Log.i(TAG, "phone relay pcm too quiet for gain peak=" + peak
                    + " rms=" + Math.round(rms));
            return pcm;
        }
        double rmsGain = 3000.0 / rms;
        double headroomGain = 28000.0 / Math.max(1, peak);
        double gain = Math.min(4.0, Math.min(rmsGain, headroomGain));
        if (gain <= 1.10) {
            Log.i(TAG, "phone relay pcm level ok peak=" + peak
                    + " rms=" + Math.round(rms));
            return pcm;
        }
        byte[] normalized = new byte[pcm.length];
        for (int i = 0; i + 1 < pcm.length; i += 2) {
            int sample = (short) ((pcm[i] & 255) | (pcm[i + 1] << 8));
            int amplified = (int) Math.round(sample * gain);
            amplified = Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, amplified));
            normalized[i] = (byte) (amplified & 255);
            normalized[i + 1] = (byte) ((amplified >> 8) & 255);
        }
        Log.i(TAG, "phone relay pcm normalized gain="
                + String.format(Locale.US, "%.2f", gain)
                + " peak=" + peak + " rms=" + Math.round(rms));
        return normalized;
    }

    private static final class SpeechRecognitionFailure extends IllegalStateException {
        final int code;

        SpeechRecognitionFailure(int code, String message) {
            super(message);
            this.code = code;
        }
    }

    private String bestRecognitionText(Bundle bundle) {
        if (bundle == null) {
            return "";
        }
        ArrayList<String> list = bundle.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        if (list == null || list.isEmpty() || list.get(0) == null) {
            return "";
        }
        return list.get(0).trim();
    }

    private String speechErrorText(int code) {
        if (code == SpeechRecognizer.ERROR_AUDIO) {
            return "スマホ側の音声入力エラーです。";
        }
        if (code == SpeechRecognizer.ERROR_CLIENT) {
            return "スマホ側の音声認識サービスを開始できませんでした。";
        }
        if (code == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
            return "スマホ側のマイク権限がありません。";
        }
        if (code == SpeechRecognizer.ERROR_NETWORK || code == SpeechRecognizer.ERROR_NETWORK_TIMEOUT) {
            return "スマホ側の音声認識サービスがネットワークに接続できません。";
        }
        if (code == SpeechRecognizer.ERROR_NO_MATCH) {
            return "スマホ側で聞き取れる音声が見つかりませんでした。少し長めにはっきり話してください。";
        }
        if (code == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) {
            return "スマホ側の音声認識サービスが使用中です。少し待ってください。";
        }
        if (code == SpeechRecognizer.ERROR_SERVER) {
            return "スマホ側の音声認識サービスでエラーが起きました。";
        }
        if (code == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
            return "スマホ側で話し始めを検出できませんでした。";
        }
        return "スマホ側音声認識エラー: " + code;
    }

    private JSONObject buildTodayJson() throws Exception {
        return buildScheduleJson(0, 1);
    }

    private JSONObject buildScheduleJson(int offsetDays, int days) throws Exception {
        return buildScheduleJson(offsetDays, days, "");
    }

    private JSONObject buildScheduleJson(int offsetDays, int days, String query) throws Exception {
        int safeDays = Math.max(1, Math.min(days, 730));
        String safeQuery = safe(query).trim();
        long start = startOfDayOffsetMillis(offsetDays);
        long endExclusive = startOfDayOffsetMillis(offsetDays + safeDays);
        long end = endExclusive - 1L;
        Uri.Builder builder = CalendarContract.Instances.CONTENT_URI.buildUpon();
        android.content.ContentUris.appendId(builder, start);
        android.content.ContentUris.appendId(builder, end);
        String[] projection = new String[] {
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END,
                CalendarContract.Instances.ALL_DAY,
                CalendarContract.Instances.EVENT_LOCATION,
                CalendarContract.Instances.CALENDAR_DISPLAY_NAME
        };
        Cursor cursor = getContentResolver().query(builder.build(), projection,
                CalendarContract.Instances.VISIBLE + "!=0",
                null,
                CalendarContract.Instances.BEGIN + " ASC");

        JSONArray events = new JSONArray();
        if (cursor != null) {
            try {
                while (cursor.moveToNext()) {
                    long eventBegin = cursor.getLong(1);
                    long eventEnd = cursor.getLong(2);
                    boolean allDay = cursor.getInt(3) != 0;
                    if (!isScheduleEventInRange(eventBegin, eventEnd, allDay, start, endExclusive)) {
                        continue;
                    }
                    JSONObject event = new JSONObject();
                    event.put("title", shortText(cursor.getString(0), 60));
                    event.put("begin", eventBegin);
                    event.put("end", eventEnd);
                    event.put("allDay", allDay);
                    event.put("location", shortText(cursor.getString(4), 40));
                    event.put("calendar", safe(cursor.getString(5)));
                    if (matchesScheduleQuery(event, safeQuery)) {
                        events.put(event);
                    }
                }
            } finally {
                cursor.close();
            }
        }

        JSONObject root = new JSONObject();
        root.put("ok", true);
        root.put("timezone", TimeZone.getDefault().getID());
        root.put("date", DateFormat.format("yyyy-MM-dd", start).toString());
        root.put("startDate", DateFormat.format("yyyy-MM-dd", start).toString());
        root.put("endDate", DateFormat.format("yyyy-MM-dd", end).toString());
        root.put("offsetDays", offsetDays);
        root.put("days", safeDays);
        root.put("query", safeQuery);
        root.put("events", events);
        return root;
    }

    private boolean isScheduleEventInRange(long eventBegin, long eventEnd, boolean allDay,
                                            long rangeStart, long rangeEndExclusive) {
        if (!allDay) {
            return eventBegin < rangeEndExclusive && eventEnd > rangeStart;
        }
        SimpleDateFormat utcDate = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        utcDate.setTimeZone(TimeZone.getTimeZone("UTC"));
        SimpleDateFormat localDate = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        localDate.setTimeZone(TimeZone.getDefault());
        String eventStartDate = utcDate.format(new Date(eventBegin));
        String eventEndDateExclusive = utcDate.format(new Date(Math.max(eventEnd, eventBegin + 86400000L)));
        String rangeStartDate = localDate.format(new Date(rangeStart));
        String rangeEndDateExclusive = localDate.format(new Date(rangeEndExclusive));
        return eventStartDate.compareTo(rangeEndDateExclusive) < 0
                && eventEndDateExclusive.compareTo(rangeStartDate) > 0;
    }

    private boolean matchesScheduleQuery(JSONObject event, String query) {
        if (query == null || query.trim().length() == 0) {
            return true;
        }
        String haystack = (event.optString("title", "") + " "
                + event.optString("location", "") + " "
                + event.optString("calendar", "")).toLowerCase(Locale.JAPAN);
        String normalized = query.toLowerCase(Locale.JAPAN).trim();
        boolean hospitalIntent = normalized.contains("病院");
        boolean motherIntent = containsScheduleWord(normalized,
                "おふくろ", "お袋", "母親", "母さん", "お母さん", "母", "ママ");
        boolean fatherIntent = containsScheduleWord(normalized,
                "親父", "おやじ", "父親", "父さん", "お父さん", "父", "パパ");
        boolean accompanyIntent = containsScheduleWord(normalized,
                "同行", "付き添", "付添", "つきそ", "一緒");
        boolean hospitalMatch = containsScheduleWord(haystack,
                "病院", "医療", "医療センター", "クリニック", "診察", "治療",
                "検査", "mri", "ct", "カンファレンス", "通院", "外来", "健診");
        boolean motherMatch = containsScheduleWord(haystack,
                "おふくろ", "お袋", "母親", "母さん", "お母さん", "母", "ママ");
        boolean fatherMatch = containsScheduleWord(haystack,
                "親父", "おやじ", "父親", "父さん", "お父さん", "父", "パパ");
        boolean accompanyMatch = containsScheduleWord(haystack,
                "同行", "付き添", "付添", "つきそ", "一緒");
        if (hospitalIntent) {
            if (!hospitalMatch) {
                return false;
            }
            if (motherIntent && !motherMatch && !accompanyMatch) {
                return false;
            }
            if (fatherIntent && !fatherMatch && !accompanyMatch) {
                return false;
            }
            if (accompanyIntent && !accompanyMatch && !motherMatch && !fatherMatch) {
                return false;
            }
            return true;
        }
        String[] words = normalized.split("[\\s　,、]+");
        for (String word : words) {
            if (word.length() > 0 && haystack.contains(word)) {
                return true;
            }
        }
        return false;
    }

    private boolean containsScheduleWord(String value, String... words) {
        if (value == null || words == null) {
            return false;
        }
        for (String word : words) {
            if (word != null && word.length() > 0
                    && value.contains(word.toLowerCase(Locale.JAPAN))) {
                return true;
            }
        }
        return false;
    }

    private JSONObject buildControlJson() throws Exception {
        JSONObject root = new JSONObject();
        String control;
        synchronized (MainActivity.class) {
            control = pendingControl;
            pendingControl = "";
        }
        root.put("ok", true);
        root.put("control", control == null ? "" : control);
        return root;
    }

    private static final class RequestPayload {
        final String body;
        final String token;
        String pairCode="", webToken="", origin="", host="";
        RequestPayload(String body, String token) {
            this.body = body;
            this.token = token;
        }
    }

    private RequestPayload readRequestPayload(BufferedReader reader) throws Exception { return readRequestPayload(reader,MAX_REQUEST_BODY_CHARS); }

    private RequestPayload readRequestPayload(BufferedReader reader,int maximumBodyChars) throws Exception {return readRequestPayload(reader,maximumBodyChars,null,null);}

    private RequestPayload readRequestPayload(BufferedReader reader,int maximumBodyChars,String request,Socket socket) throws Exception {
        int contentLength = 0;
        boolean lengthSeen=false;
        String token = "";
        String pairCode="", webToken="", origin="", host="";
        int headerChars=0;
        String line;
        while ((line = reader.readLine()) != null && line.length() > 0) {
            headerChars+=line.length();if(headerChars>16384)throw new java.io.IOException("headers too large");
            String lower = line.toLowerCase(Locale.US);
            if (lower.startsWith("content-length:")) {
                String value=line.substring(line.indexOf(':')+1).trim();
                if(lengthSeen||!value.matches("[0-9]+"))throw new java.io.IOException("ambiguous content length");
                lengthSeen=true;
                try{contentLength=Integer.parseInt(value);}catch(NumberFormatException invalid){throw new java.io.IOException("invalid content length");}
            } else if(lower.startsWith("transfer-encoding:")){
                throw new java.io.IOException("transfer encoding unsupported");
            } else if (lower.startsWith("x-loki-web-token:")) {
                webToken=line.substring(line.indexOf(':')+1).trim();
            } else if (lower.startsWith("origin:")) {
                origin=line.substring(line.indexOf(':')+1).trim();
            } else if (lower.startsWith("host:")) {
                host=line.substring(line.indexOf(':')+1).trim();
            } else if (lower.startsWith("x-roki-pair-code:")) {
                pairCode=line.substring(line.indexOf(':')+1).trim();
            } else if (lower.startsWith("x-roki-token:")) {
                token = line.substring(line.indexOf(':') + 1).trim();
            }
        }
        if(contentLength>maximumBodyChars)throw new IllegalArgumentException("request body too large");
        if(request!=null&&socket!=null){
            String[] parts=request.split(" ");String target=parts.length>1?parts[1]:"";
            boolean web=target.equals("/web")||target.startsWith("/web/");
            boolean enrollment=request.startsWith("POST /web/api/connect ")||request.startsWith("POST /web/api/pair ");
            boolean pair=request.startsWith("GET /pair ")||request.startsWith("GET /pc_pair ");
            boolean publicAsset=web&&request.startsWith("GET ")&&!target.startsWith("/web/api/");
            boolean authorized=web?LokiWebConsole.credentialValid(this,webToken):constantTimeEquals(getPreferences().getString(KEY_BRIDGE_TOKEN,""),token);
            if(web&&!origin.isEmpty()&&!origin.equals("https://"+host)){writeJsonResponse(socket,403,"{\"ok\":false,\"error\":\"cross_origin\"}");return null;}
            if(!authorized&&!enrollment&&!pair&&!publicAsset){writeJsonResponse(socket,401,"{\"ok\":false,\"error\":\"unauthorized\"}");return null;}
            if(!authorized&&contentLength>(enrollment||pair?8192:0))throw new java.io.IOException("unauthenticated body too large");
            socket.setSoTimeout(authorized?20000:5000);
        }
        if (contentLength <= 0) {
            RequestPayload result=new RequestPayload("", token);result.pairCode=pairCode;result.webToken=webToken;result.origin=origin;result.host=host;return result;
        }
        if (contentLength > maximumBodyChars) {
            throw new IllegalArgumentException("request body too large");
        }
        char[] chars = new char[contentLength];
        int offset = 0;
        while (offset < contentLength) {
            int read = reader.read(chars, offset, contentLength - offset);
            if (read < 0) break;
            offset += read;
        }
        if (offset != contentLength) throw new IllegalArgumentException("incomplete request body");
        RequestPayload result=new RequestPayload(new String(new String(chars, 0, offset)
                .getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8), token);result.pairCode=pairCode;result.webToken=webToken;result.origin=origin;result.host=host;return result;
    }

    private void writeJsonResponse(Socket socket, int statusCode, String body) throws Exception {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        String statusText = statusCode == 200 ? "OK" : "Unauthorized";
        OutputStream out = socket.getOutputStream();
        out.write(("HTTP/1.1 " + statusCode + " " + statusText + "\r\n"
                + "Content-Type: application/json; charset=utf-8\r\n"
                + "Cache-Control: no-store\r\n"
                + "Connection: close\r\n"
                + "Content-Length: " + bytes.length + "\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(bytes);
        out.flush();
    }

    private void ensureBridgeToken() {
        if (getPreferences().getString(KEY_BRIDGE_TOKEN, "").trim().length() < 16) {
            getPreferences().edit().putString(KEY_BRIDGE_TOKEN, createBridgeToken()).apply();
        }
    }

    private String createBridgeToken() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private boolean constantTimeEquals(String expected, String actual) {
        byte[] left = (expected == null ? "" : expected).getBytes(StandardCharsets.UTF_8);
        byte[] right = (actual == null ? "" : actual).getBytes(StandardCharsets.UTF_8);
        int diff = left.length ^ right.length;
        int length = Math.max(left.length, right.length);
        for (int i = 0; i < length; i++) {
            byte a = i < left.length ? left[i] : 0;
            byte b = i < right.length ? right[i] : 0;
            diff |= a ^ b;
        }
        return diff == 0 && left.length >= 16;
    }

    private JSONObject buildCommandJson() throws Exception {return buildCommandJson(false);}
    private JSONObject buildCommandJson(boolean noticeAck) throws Exception {
        synchronized(MainActivity.class){long now=android.os.SystemClock.elapsedRealtime();ReconnectReview.contact(this,now,queuedWebOrder(this));glassContactElapsed=now;}
        JSONObject root = new JSONObject();
        String command;
        synchronized (MainActivity.class) {
            ArrayList<String> queue = readPendingCommandsLocked(getPreferences());
            int dispatch=ReconnectReview.dispatchIndex(this,queue,noticeAck);
            command = dispatch<0 ? "" : queue.get(dispatch);
            // Also migrates the former one-slot preference into the FIFO format.
            persistPendingCommandsLocked(getPreferences(), queue);
        }
        root.put("ok", true);
        root.put("command", command == null ? "" : command);
        return root;
    }

    private static ArrayList<String> readPendingCommandsLocked(SharedPreferences preferences) {
        ArrayList<String> queue = new ArrayList<String>();
        String encoded = preferences.getString(KEY_PENDING_COMMAND_QUEUE, "");
        if (encoded != null && encoded.trim().length() > 0) {
            try {
                JSONArray array = new JSONArray(encoded);
                for (int index = 0;
                        index < array.length() && queue.size() < MAX_PENDING_COMMANDS;
                        index++) {
                    String item = shortText(array.optString(index, "").trim(), MAX_COMMAND_CHARS);
                    if (item.length() > 0) queue.add(item);
                }
            } catch (Exception error) {
                Log.w(TAG, "pending command queue could not be decoded", error);
            }
        }
        if (queue.isEmpty()) {
            String legacy = pendingCommand == null ? "" : pendingCommand.trim();
            if (legacy.length() == 0) {
                legacy = preferences.getString(KEY_PENDING_COMMAND, "").trim();
            }
            legacy = shortText(legacy, MAX_COMMAND_CHARS);
            if (legacy.length() > 0) queue.add(legacy);
        }
        return queue;
    }

    private static void persistPendingCommandsLocked(SharedPreferences preferences,
                                                       ArrayList<String> queue) {
        JSONArray encoded = new JSONArray();
        if (queue != null) {
            for (String item : queue) {
                if (encoded.length() >= MAX_PENDING_COMMANDS) break;
                String command = shortText(item == null ? "" : item.trim(), MAX_COMMAND_CHARS);
                if (command.length() > 0) encoded.put(command);
            }
        }
        pendingCommand = encoded.length() == 0 ? "" : encoded.optString(0, "");
        SharedPreferences.Editor editor = preferences.edit();
        if (encoded.length() == 0) {
            editor.remove(KEY_PENDING_COMMAND_QUEUE).remove(KEY_PENDING_COMMAND);
        } else {
            editor.putString(KEY_PENDING_COMMAND_QUEUE, encoded.toString())
                    .putString(KEY_PENDING_COMMAND, pendingCommand);
        }
        editor.apply();
    }

    static ArrayList<String> pendingReviewCommands(Context c){return readPendingCommandsLocked(c.getSharedPreferences(PREFS,0));}
    static boolean persistReviewCommands(Context c,ArrayList<String> queue){return commitTrackedQueue(c.getSharedPreferences(PREFS,0),queue);}
    static boolean queueImageCommand(Context context,String command) {
        synchronized(MainActivity.class){
            SharedPreferences preferences=context.getSharedPreferences(PREFS,MODE_PRIVATE);
            if(readPendingCommandsLocked(preferences).contains(command))return true;
            if(!queueBridgeCommand(context,command,true))return false;
            return preferences.edit().putBoolean("image_queue_flush",true).commit();
        }
    }
    static boolean queueTrackedWebCommand(Context context,String id,String text){
        return queueTrackedWebCommand(context,id,text,"");
    }
    static boolean queueTrackedWebCommand(Context context,String id,String text,String referenceKey){
        String wire=TrackedWebRequest.wire(id,text,referenceKey);
        synchronized(MainActivity.class){SharedPreferences p=context.getSharedPreferences(PREFS,MODE_PRIVATE);ArrayList<String> queue=readPendingCommandsLocked(p);
            if(queue.contains(wire))return true;if(queue.size()>=MAX_PENDING_COMMANDS)return false;queue.add(wire);return commitTrackedQueue(p,queue);}
    }
    static boolean mergeQueuedWebCommands(Context c,java.util.Set<String> ids,String replacement){synchronized(MainActivity.class){SharedPreferences p=c.getSharedPreferences(PREFS,MODE_PRIVATE);ArrayList<String> queue=readPendingCommandsLocked(p),next=new ArrayList<>();int found=0;boolean inserted=false;for(String wire:queue){String id="";if(wire.startsWith(TrackedWebRequest.PREFIX))try{id=TrackedWebRequest.parse(wire).getString("id");}catch(Exception invalid){return false;}if(ids.contains(id)){found++;if(!inserted){next.add(replacement);inserted=true;}}else next.add(wire);}return found==ids.size()&&commitTrackedQueue(p,next);}}
    static JSONArray queuedWebOrder(Context c)throws Exception{synchronized(MainActivity.class){JSONArray out=new JSONArray();ArrayList<String> queue=readPendingCommandsLocked(c.getSharedPreferences(PREFS,MODE_PRIVATE));for(int i=0;i<queue.size();i++){String wire=queue.get(i);if(wire.startsWith(TrackedWebRequest.PREFIX)){JSONObject v=TrackedWebRequest.parse(wire);out.put(new JSONObject().put("id",v.getString("id")).put("position",i+1));}}return out;}}
    static boolean hasQueuedWebCommand(Context c,String id){synchronized(MainActivity.class){for(String wire:readPendingCommandsLocked(c.getSharedPreferences(PREFS,MODE_PRIVATE)))if(wire.startsWith(TrackedWebRequest.PREFIX+id+":"))return true;return false;}}
    static boolean replaceQueuedWebCommand(Context c,String id,String replacement){synchronized(MainActivity.class){SharedPreferences p=c.getSharedPreferences(PREFS,MODE_PRIVATE);ArrayList<String> queue=readPendingCommandsLocked(p);for(int i=0;i<queue.size();i++)if(queue.get(i).startsWith(TrackedWebRequest.PREFIX+id+":")){if(replacement==null)queue.remove(i);else queue.set(i,replacement);return commitTrackedQueue(p,queue);}return false;}}
    static boolean ackTrackedWebCommand(Context context,String id){
        if(!TrackedWebRequest.validId(id))return false;
        synchronized(MainActivity.class){SharedPreferences p=context.getSharedPreferences(PREFS,MODE_PRIVATE);ArrayList<String> queue=readPendingCommandsLocked(p);
            int index;try{index=ReconnectReview.dispatchIndex(context,queue);}catch(Exception unavailable){return false;}
            if(index<0||!queue.get(index).startsWith(TrackedWebRequest.PREFIX+id+":"))return false;
            queue.remove(index);return commitTrackedQueue(p,queue);}
    }
    private static boolean commitTrackedQueue(SharedPreferences p,ArrayList<String> queue){
        JSONArray a=new JSONArray();for(String text:queue)a.put(text);String head=queue.isEmpty()?"":queue.get(0);
        if(!p.edit().putString(KEY_PENDING_COMMAND_QUEUE,a.toString()).putString(KEY_PENDING_COMMAND,head).commit())return false;
        pendingCommand=head;CommandNotice.changed();return true;
    }

    static boolean resumeQueuedPhotoCopy(Context context,long now)throws Exception{
        synchronized(MainActivity.class){if(PhotoImportRequests.current(context).has("id"))return false;
            long requested=context.getSharedPreferences("recorder_import_ui",0).getLong("requestedAt",0);if(requested<=0||now<requested||now-requested>86400000)return false;
            String last="";for(String wire:readPendingCommandsLocked(context.getSharedPreferences(PREFS,MODE_PRIVATE)))if(wire.equals("__LOKI_PHOTO_SYNC__")||wire.equals("__LOKI_PHOTO_COPY__"))last=wire;
            if(!last.equals("__LOKI_PHOTO_COPY__"))return false;queuePhotoImport(context,false);return true;
        }
    }
    static JSONObject queuePhotoImport(Context context,boolean move)throws Exception{
        synchronized(MainActivity.class){SharedPreferences prefs=context.getSharedPreferences(PREFS,MODE_PRIVATE);ArrayList<String> queue=readPendingCommandsLocked(prefs),next=new ArrayList<>();int superseded=0;
            for(String wire:queue){if(wire.equals("__LOKI_PHOTO_SYNC__")||wire.equals("__LOKI_PHOTO_COPY__"))superseded++;else next.add(wire);}
            long now=System.currentTimeMillis();JSONObject request=new JSONObject().put("id",java.util.UUID.randomUUID().toString()).put("mode",move?"move":"copy").put("createdAt",now).put("expiresAt",now+PhotoImportRequests.TTL).put("superseded",superseded);
            JSONObject previousPhoto=PhotoImportProgress.latestPhoto(ConversationWorkspace.snapshot(context));if(previousPhoto!=null)request.put("previousBatchId",previousPhoto.optString("batchId"));
            JSONArray encoded=new JSONArray();for(String wire:next)encoded.put(wire);String head=next.isEmpty()?"":next.get(0);
            if(!prefs.edit().putString(PhotoImportRequests.KEY,request.toString()).putString(KEY_PENDING_COMMAND_QUEUE,encoded.toString()).putString(KEY_PENDING_COMMAND,head).commit())throw new java.io.IOException("写真取り込みの要求を保存できません");
            pendingCommand=head;CommandNotice.changed();return request;
        }
    }
    static boolean queueBridgeCommand(Context context, String rawCommand, boolean replacePending) {
        if (context == null) return false;
        String command = shortText(rawCommand == null ? "" : rawCommand.trim(), MAX_COMMAND_CHARS);
        if(MediaGenerationContext.video(context,command)){try{VideoGeneration.enqueue(context,java.util.UUID.randomUUID().toString(),command,null,"");return true;}catch(Exception e){addAiLog("動画生成: "+e.getMessage());return false;}}
        if(ImageGeneration.handles(context,command)) {try{ImageGeneration.enqueue(context,java.util.UUID.randomUUID().toString(),command,null,"");return true;}catch(Exception e){addAiLog("画像生成: "+e.getMessage());return false;}}
        if(command.startsWith("__LOKI_RADIO_CAPTURE__:"))try{command="__LOKI_RADIO_CAPTURE__:"+new JSONObject(command.substring("__LOKI_RADIO_CAPTURE__:".length())).put("maxAudioMs",12000);}catch(Exception malformed){return false;}
        if (command.length() == 0) return false;
        SharedPreferences preferences = context.getSharedPreferences(PREFS, MODE_PRIVATE);
        synchronized (MainActivity.class) {
            ArrayList<String> queue = readPendingCommandsLocked(preferences);
            if (!replacePending && !queue.isEmpty()) return false;
            // User input and Codex notifications are independent events. Appending
            // prevents a second sender from overwriting a command before the glasses
            // complete their next three-second poll.
            if (queue.size() >= MAX_PENDING_COMMANDS) return false;
            queue.add(command);
            persistPendingCommandsLocked(preferences, queue);
        }
        CommandNotice.changed();
        Log.i(TAG, "bridge command appended chars=" + command.length());
        return true;
    }

    private JSONObject buildPostCommandResult(String bodyText) throws Exception {
        String command = "";
        if (bodyText != null && bodyText.trim().length() > 0) {
            if (bodyText.trim().startsWith("{")) {
                command = new JSONObject(bodyText).optString("command", "").trim();
            } else {
                command = formValue(bodyText, "command").trim();
            }
        }
        command = shortText(command, MAX_COMMAND_CHARS);
        boolean duplicateCodexNotification = false;
        if (command.startsWith("__CODEX_NOTIFY__:")) {
            SharedPreferences preferences = getPreferences();
            long now = System.currentTimeMillis();
            duplicateCodexNotification = command.equals(
                    preferences.getString(KEY_LAST_CODEX_NOTIFICATION, ""))
                    && now - preferences.getLong(KEY_LAST_CODEX_NOTIFICATION_AT, 0L) < 60000L;
            if (!duplicateCodexNotification) {
                preferences.edit()
                        .putString(KEY_LAST_CODEX_NOTIFICATION, command)
                        .putLong(KEY_LAST_CODEX_NOTIFICATION_AT, now)
                        .apply();
            } else {
                Log.i(TAG, "duplicate Codex notification suppressed");
            }
        }
        boolean queued = false;
        if (command.length() > 0 && !duplicateCodexNotification) {
            queued = queueBridgeCommand(this, command, true);
            Log.i(TAG, "remote command appended chars=" + command.length());
        }
        JSONObject root = new JSONObject();
        root.put("ok", true);
        root.put("queued", queued);
        root.put("duplicate", duplicateCodexNotification);
        return root;
    }

    private JSONObject buildDeferCommandJson() throws Exception {
        boolean deferred = false;
        synchronized (MainActivity.class) {
            ArrayList<String> queue = readPendingCommandsLocked(getPreferences());
            if (queue.size() > 1 && queue.get(0).startsWith("__LOKI_ALERT__:")) {
                queue.add(queue.remove(0));
                persistPendingCommandsLocked(getPreferences(), queue);
                deferred = true;
            }
        }
        return new JSONObject().put("ok", true).put("deferred", deferred);
    }
    private JSONObject buildAckCommandJson() throws Exception {return buildAckCommandJson("");}
    private JSONObject buildAckCommandJson(String noticeId) throws Exception {
        if(!noticeId.isEmpty()){
            synchronized(MainActivity.class){
                ArrayList<String> queue=readPendingCommandsLocked(getPreferences());
                boolean removed=CodexNoticeQueue.removeMatching(queue,noticeId);
                if(removed)persistPendingCommandsLocked(getPreferences(),queue);
                return new JSONObject().put("ok",true).put("ack",removed).put("remaining",queue.size());
            }
        }
        JSONObject root = new JSONObject();
        synchronized (MainActivity.class) {
            ArrayList<String> queue = readPendingCommandsLocked(getPreferences());
            if (!queue.isEmpty()) queue.remove(0);
            persistPendingCommandsLocked(getPreferences(), queue);
            root.put("remaining", queue.size());
        }
        if (activeActivity != null) {
            activeActivity.runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    activeActivity.updateStatus("受信済み", "グラスがスマホ入力を受け取りました");
                }
            });
        }
        root.put("ok", true);
        root.put("ack", true);
        return root;
    }

    private JSONObject buildPostGlassStateResult(String bodyText) throws Exception {
        JSONObject body = new JSONObject(
                bodyText == null || bodyText.trim().length() == 0 ? "{}" : bodyText);
        String state = body.optString("state", "UNKNOWN").trim().toUpperCase(Locale.US);
        if (!"READY".equals(state) && !"WAIT".equals(state)
                && !"THINKING".equals(state) && !"ERROR".equals(state)) {
            state = "UNKNOWN";
        }
        String message = shortText(body.optString("message", "").trim(), 80);
        long waitMs = Math.max(0L, Math.min(600000L, body.optLong("waitMs", 0L)));
        long sentAt = body.optLong("sentAt", System.currentTimeMillis());
        long waitUntil = System.currentTimeMillis() + waitMs;
        boolean accepted = false;
        synchronized (MainActivity.class) {
            if (sentAt >= glassStateSentAtMs) {
                glassStateSentAtMs = sentAt;
                glassContactElapsed=glassStateReceivedElapsed=android.os.SystemClock.elapsedRealtime();
                glassRuntimeState = state;
                glassRuntimeMessage = message;
                glassWaitUntilMs = waitUntil;
                accepted = true;
            }
        }
        if (accepted) {
            getPreferences().edit()
                    .putString(KEY_GLASS_RUNTIME_STATE, state)
                    .putString(KEY_GLASS_RUNTIME_MESSAGE, message)
                    .putLong(KEY_GLASS_WAIT_UNTIL, waitUntil)
                    .putLong(KEY_GLASS_STATE_SENT_AT, sentAt)
                    .apply();
            Log.i(TAG, "glass state received=" + state + " waitMs=" + waitMs);
        }
        if (activeActivity != null) {
            activeActivity.runOnUiThread(new Runnable() {
                @Override public void run() {
                    activeActivity.refreshGlassStateView();
                }
            });
        }
        JSONObject root = new JSONObject();
        root.put("ok", true);
        return root;
    }

    JSONObject webConversationRuntime() throws Exception {
        synchronized(MainActivity.class){
            return ConversationRuntimeSnapshot.build(glassRuntimeState,glassRuntimeMessage,
                    android.os.SystemClock.elapsedRealtime(),glassContactElapsed,glassStateReceivedElapsed,
                    glassWaitUntilMs-System.currentTimeMillis(),readPendingCommandsLocked(getPreferences()).size()).put("reconnect",ReconnectReview.status(this));
        }
    }

    private void restoreGlassRuntimeState() {
        SharedPreferences preferences = getPreferences();
        synchronized (MainActivity.class) {
            glassRuntimeState = preferences.getString(
                    KEY_GLASS_RUNTIME_STATE, glassRuntimeState);
            glassRuntimeMessage = preferences.getString(
                    KEY_GLASS_RUNTIME_MESSAGE, glassRuntimeMessage);
            glassWaitUntilMs = preferences.getLong(
                    KEY_GLASS_WAIT_UNTIL, glassWaitUntilMs);
            glassStateSentAtMs = preferences.getLong(
                    KEY_GLASS_STATE_SENT_AT, glassStateSentAtMs);
        }
    }

    private JSONObject buildPostLogResult(String bodyText) throws Exception {
        if (bodyText != null && bodyText.length() > 0) {
            String kind;
            String message;String requestId="";
            if (bodyText.trim().startsWith("{")) {
                JSONObject body = new JSONObject(bodyText);
                kind = body.optString("kind", "");
                message = body.optString("message", "");requestId=body.optString("requestId");
            } else {
                kind = formValue(bodyText, "kind");
                message = formValue(bodyText, "message");requestId=formValue(bodyText,"requestId");
            }
            if (message.length() > 0 && isAiLogKind(kind)) {
                addAiLog((kind.length() > 0 ? kind + ": " : "") + message);
                if (isConversationMemoryKind(kind) && !isFailedAnswer(message)) {
                    try{appendConversationMemory(kind,message,TrackedWebRequest.validId(requestId)?requestId:"");}catch(Exception error){Log.w(TAG,"Conversation log save failed");}
                }
            }
        }
        JSONObject root = new JSONObject();
        root.put("ok", true);
        return root;
    }

    private boolean isConversationMemoryKind(String kind) {
        return "ユーザー".equals(kind)
                || "ユーザー音声".equals(kind)
                || "Gemini".equals(kind)
                || "直接回答".equals(kind);
    }

    private boolean isFailedAnswer(String message) {
        String value = safe(message).trim();
        return value.startsWith("Geminiエラー")
                || value.startsWith("通信エラー")
                || value.startsWith("スマホの実データを取得できませんでした")
                || value.startsWith("ニュースを取得できませんでした")
                || value.startsWith("天気を取得できませんでした");
    }

    private File conversationMemoryFile() {
        return new File(getFilesDir(), MEMORY_FILE_NAME);
    }

    private File conversationMemoryArchiveFile() {
        return new File(getFilesDir(), MEMORY_ARCHIVE_FILE_NAME);
    }

    private void appendConversationMemorySafely(String kind, String message) {
        try {
            appendConversationMemory(kind, message);
        } catch (Exception error) {
            Log.w(TAG, "conversation memory append failed", error);
        }
    }

    private void ensureConversationMemoryArchive() {
        if (getPreferences().getInt(KEY_MEMORY_ARCHIVE_VERSION, 0) >= 1) {
            return;
        }
        synchronized (MEMORY_LOCK) {
            compactConversationMemoryLocked();
        }
        getPreferences().edit().putInt(KEY_MEMORY_ARCHIVE_VERSION, 1)
                .putLong(KEY_MEMORY_COMPACTED_AT, System.currentTimeMillis()).apply();
    }

    private void appendConversationMemory(String kind,String message)throws Exception{appendConversationMemory(kind,message,"");}
    private void appendConversationMemory(String kind, String message,String requestId) throws Exception {
        JSONObject entry = new JSONObject();
        long now = System.currentTimeMillis();
        entry.put("time", now);
        entry.put("date", new SimpleDateFormat("yyyy-MM-dd", Locale.JAPAN).format(new Date(now)));
        entry.put("kind", shortText(kind, 20));
        entry.put("message", shortText(message, MAX_MEMORY_ENTRY_CHARS));if(TrackedWebRequest.validId(requestId))entry.put("requestId",requestId);
        synchronized (MEMORY_LOCK) {
            File file = conversationMemoryFile();
            BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(
                    new FileOutputStream(file, true), StandardCharsets.UTF_8));
            try {
                writer.write(entry.toString());
                writer.newLine();
            } finally {
                writer.close();
            }
            long lastCompactedAt = getPreferences().getLong(KEY_MEMORY_COMPACTED_AT, 0L);
            if (file.length() > MAX_MEMORY_FILE_BYTES
                    || now - lastCompactedAt >= 24L * 60L * 60L * 1000L) {
                compactConversationMemoryLocked();
                getPreferences().edit().putLong(KEY_MEMORY_COMPACTED_AT, now).apply();
            }
        }
    }

    static void rememberMorningBriefing(android.content.Context context, String summary) {
        String value = summary == null ? "" : summary.trim();
        if (value.length() == 0) return;
        MainActivity active = activeActivity;
        if (active != null) {
            active.appendConversationMemorySafely("トピック要約", value);
            return;
        }
        synchronized (MEMORY_LOCK) {
            try {
                long now = System.currentTimeMillis();
                JSONObject entry = new JSONObject();
                entry.put("time", now);
                entry.put("date", new SimpleDateFormat("yyyy-MM-dd", Locale.JAPAN)
                        .format(new Date(now)));
                entry.put("kind", "トピック要約");
                entry.put("message", shortStaticText(value, MAX_MEMORY_ENTRY_CHARS));
                File file = new File(context.getFilesDir(), MEMORY_FILE_NAME);
                BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(
                        new FileOutputStream(file, true), StandardCharsets.UTF_8));
                try {
                    writer.write(entry.toString());
                    writer.newLine();
                } finally {
                    writer.close();
                }
            } catch (Exception error) {
                Log.w(TAG, "morning memory append failed", error);
            }
        }
    }

    private static String shortStaticText(String value, int max) {
        String text = value == null ? "" : value.replace('\n', ' ')
                .replace('\r', ' ').replaceAll("\\s+", " ").trim();
        return text.length() <= max ? text : text.substring(0, max) + "…";
    }

    JSONArray localRecordConversations(){java.util.ArrayList<JSONObject> all=readConversationMemory();all.addAll(readConversationArchive());return new JSONArray(all);}
    private long cachedLocationAt(){long at=0;try{android.location.LocationManager manager=(android.location.LocationManager)getSystemService(LOCATION_SERVICE);if(manager!=null)for(String provider:manager.getProviders(true)){try{android.location.Location location=manager.getLastKnownLocation(provider);if(location!=null)at=Math.max(at,location.getTime());}catch(Exception ignored){}}}catch(Exception ignored){}return at;}
    JSONObject localDeparture()throws Exception{GoogleRouteCache cached=googleRouteCache;boolean route=cached!=null&&cached.generation==googleRouteGeneration&&System.currentTimeMillis()>=cached.time&&System.currentTimeMillis()-cached.time<=MAP_ROUTE_CACHE_MS;JSONObject nav=MailNotificationService.recentTransitJson();return DeviceReadiness.snapshot(this,nav.optBoolean("navigationActive"),route,cachedLocationAt());}

    JSONArray webHistoryPage()throws Exception{return ConversationReliability.page(webHistory(),20,"","").getJSONArray("items");}
    long webConversationBytes()throws Exception{return ConversationReliability.size(conversationMemoryFile(),0)+ConversationReliability.size(conversationMemoryArchiveFile(),0);}
    JSONObject pruneWebConversation(JSONObject input)throws Exception{synchronized(LokiWebConsole.class){synchronized(MEMORY_LOCK){
        JSONArray choices=input.getJSONArray("items");if(choices.length()<1||choices.length()>20)throw new java.io.IOException("1〜20件を選んでください");
        JSONArray groups=ConversationCollections.group(webHistory()),ledger=ConversationContinuation.ledger(this);java.util.HashSet<String> ids=new java.util.HashSet<>();java.util.HashSet<String> rawRows=new java.util.HashSet<>();
        for(int i=0;i<choices.length();i++){JSONObject choice=choices.getJSONObject(i),source=null;String key=choice.getString("key");if(!ids.add(key))throw new java.io.IOException("重複した選択です");for(int j=0;j<groups.length();j++)if(key.equals(groups.getJSONObject(j).getString("key")))source=groups.getJSONObject(j);if(source==null||!source.getString("revision").equals(choice.getString("revision")))throw new java.io.IOException("履歴が更新されました");for(int j=0;j<ledger.length();j++){JSONObject row=ledger.getJSONObject(j);if(key.equals(row.optString("key"))&&!TrackedWebRequest.terminal(row.optString("requestState")))throw new java.io.IOException("処理中の会話は整理できません");}JSONArray rows=source.getJSONArray("rows");for(int j=0;j<rows.length();j++){JSONObject row=rows.getJSONObject(j);rawRows.add(row.optLong("time")+":"+row.optString("kind")+":"+row.optString("message"));}}
        // Read original lines without parsing/reformatting unrelated rows; fail closed on malformed data.
        File file=conversationMemoryFile();java.util.ArrayList<String> keep=new java.util.ArrayList<>();int removed=0;if(file.exists())try(java.io.BufferedReader reader=new java.io.BufferedReader(new java.io.InputStreamReader(new java.io.FileInputStream(file),java.nio.charset.StandardCharsets.UTF_8))){String line;while((line=reader.readLine())!=null){JSONObject row=new JSONObject(line);if(ids.contains(row.optString("requestId"))||(!TrackedWebRequest.validId(row.optString("requestId"))&&rawRows.contains(row.optLong("time")+":"+row.optString("kind")+":"+row.optString("message"))))removed++;else keep.add(line);}}
        removed+=ImportedAnswers.hide(this,ids,rawRows);
        android.util.AtomicFile atomic=new android.util.AtomicFile(file);java.io.FileOutputStream out=atomic.startWrite();try{for(String line:keep)out.write((line+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));atomic.finishWrite(out);}catch(Exception error){atomic.failWrite(out);throw error;}return new JSONObject().put("removedRows",removed).put("scope","スマホの現在の共有履歴だけを削除しました。送信記録・アーカイブ・お気に入り・メガネの履歴は別に残ります。");
    }}}

    JSONArray webHistory() {
        ArrayList<JSONObject> all=readConversationMemory();JSONArray out=new JSONArray();
        for(int i=Math.max(0,all.size()-200);i<all.size();i++)out.put(all.get(i));return out;
    }

    private ArrayList<JSONObject> readConversationMemory() {
        synchronized (MEMORY_LOCK) {
            try{return ImportedAnswers.merge(this,readConversationMemoryLocked());}catch(Exception unavailable){return readConversationMemoryLocked();}
        }
    }

    private ArrayList<JSONObject> readConversationMemoryLocked() {
        ArrayList<JSONObject> entries = new ArrayList<JSONObject>();
        ArrayList<JSONObject> all = readAllConversationMemoryLocked();
        long cutoff = System.currentTimeMillis() - MEMORY_RETENTION_MS;
        for (JSONObject entry : all) {
            if (entry.optLong("time", 0L) >= cutoff) {
                entries.add(entry);
                if (entries.size() > MAX_MEMORY_ENTRIES) {
                    entries.remove(0);
                }
            }
        }
        return entries;
    }

    private ArrayList<JSONObject> readAllConversationMemoryLocked() {
        ArrayList<JSONObject> entries = new ArrayList<JSONObject>();
        File file = conversationMemoryFile();
        if (!file.isFile()) {
            return entries;
        }
        try {
            BufferedReader reader = new BufferedReader(new InputStreamReader(
                    new FileInputStream(file), StandardCharsets.UTF_8));
            try {
                String line;
                while ((line = reader.readLine()) != null) {
                    try {
                        JSONObject entry = new JSONObject(line);
                        if (entry.optLong("time", 0L) > 0L
                                && isConversationMemoryKind(entry.optString("kind", ""))) {
                            entries.add(entry);
                        }
                    } catch (Exception ignored) {
                    }
                }
            } finally {
                reader.close();
            }
        } catch (Exception error) {
            Log.w(TAG, "conversation memory read failed", error);
        }
        return entries;
    }

    private void compactConversationMemoryLocked() {
        ArrayList<JSONObject> all = readAllConversationMemoryLocked();
        ArrayList<JSONObject> recent = new ArrayList<JSONObject>();
        ArrayList<JSONObject> archiveCandidates = new ArrayList<JSONObject>();
        long cutoff = System.currentTimeMillis() - MEMORY_RETENTION_MS;
        for (JSONObject entry : all) {
            if (entry.optLong("time", 0L) < cutoff) {
                archiveCandidates.add(entry);
            } else {
                recent.add(entry);
            }
        }
        while (recent.size() > MAX_MEMORY_ENTRIES) {
            archiveCandidates.add(recent.remove(0));
        }
        if (!archiveConversationMemoryLocked(archiveCandidates)) {
            // Never discard raw history if the archive could not be written.
            recent = all;
        }
        File file = conversationMemoryFile();
        try {
            BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(
                    new FileOutputStream(file, false), StandardCharsets.UTF_8));
            try {
                for (JSONObject entry : recent) {
                    writer.write(entry.toString());
                    writer.newLine();
                }
            } finally {
                writer.close();
            }
        } catch (Exception error) {
            Log.w(TAG, "conversation memory compact failed", error);
        }
    }

    private boolean archiveConversationMemoryLocked(ArrayList<JSONObject> rawEntries) {
        if (rawEntries == null || rawEntries.isEmpty()) {
            return true;
        }
        try {
            ArrayList<JSONObject> archive = readConversationArchiveLocked();
            java.util.HashSet<String> ids = new java.util.HashSet<String>();
            for (JSONObject entry : archive) {
                ids.add(entry.optString("id", ""));
            }
            ArrayList<JSONObject> compressed = buildCompressedArchiveEntries(rawEntries);
            for (JSONObject entry : compressed) {
                if (ids.add(entry.optString("id", ""))) {
                    archive.add(entry);
                }
            }
            Collections.sort(archive, new java.util.Comparator<JSONObject>() {
                @Override public int compare(JSONObject left, JSONObject right) {
                    return Long.compare(left.optLong("time", 0L), right.optLong("time", 0L));
                }
            });
            BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(
                    new FileOutputStream(conversationMemoryArchiveFile(), false), StandardCharsets.UTF_8));
            try {
                for (JSONObject entry : archive) {
                    writer.write(entry.toString());
                    writer.newLine();
                }
            } finally {
                writer.close();
            }
            return true;
        } catch (Exception error) {
            Log.w(TAG, "conversation memory archive failed", error);
            return false;
        }
    }

    private ArrayList<JSONObject> readConversationArchive() {
        synchronized (MEMORY_LOCK) {
            return readConversationArchiveLocked();
        }
    }

    private ArrayList<JSONObject> readConversationArchiveLocked() {
        ArrayList<JSONObject> entries = new ArrayList<JSONObject>();
        File file = conversationMemoryArchiveFile();
        if (!file.isFile()) {
            return entries;
        }
        try {
            BufferedReader reader = new BufferedReader(new InputStreamReader(
                    new FileInputStream(file), StandardCharsets.UTF_8));
            try {
                String line;
                while ((line = reader.readLine()) != null) {
                    try {
                        JSONObject entry = new JSONObject(line);
                        if (entry.optLong("time", 0L) > 0L
                                && entry.optString("message", "").length() > 0) {
                            entries.add(entry);
                        }
                    } catch (Exception ignored) {
                    }
                }
            } finally {
                reader.close();
            }
        } catch (Exception error) {
            Log.w(TAG, "conversation memory archive read failed", error);
        }
        return entries;
    }

    private ArrayList<JSONObject> buildCompressedArchiveEntries(ArrayList<JSONObject> rawEntries)
            throws Exception {
        ArrayList<JSONObject> result = new ArrayList<JSONObject>();
        JSONObject pendingUser = null;
        for (JSONObject entry : rawEntries) {
            String kind = entry.optString("kind", "");
            if (kind.startsWith("ユーザー")) {
                if (pendingUser != null) {
                    result.add(buildCompressedArchiveEntry(pendingUser, null));
                }
                pendingUser = entry;
            } else if (pendingUser != null) {
                result.add(buildCompressedArchiveEntry(pendingUser, entry));
                pendingUser = null;
            } else {
                result.add(buildCompressedArchiveEntry(null, entry));
            }
        }
        if (pendingUser != null) {
            result.add(buildCompressedArchiveEntry(pendingUser, null));
        }
        return result;
    }

    private JSONObject buildCompressedArchiveEntry(JSONObject user, JSONObject answer)
            throws Exception {
        long time = user != null ? user.optLong("time", 0L) : answer.optLong("time", 0L);
        String question = user == null ? ""
                : compressMemoryExcerpt(user.optString("message", ""), MAX_ARCHIVE_QUESTION_CHARS);
        String response = answer == null ? ""
                : compressMemoryExcerpt(answer.optString("message", ""), MAX_ARCHIVE_ANSWER_CHARS);
        StringBuilder summary = new StringBuilder();
        if (question.length() > 0) {
            summary.append("質問: ").append(question);
        }
        if (response.length() > 0) {
            if (summary.length() > 0) summary.append('\n');
            summary.append("回答: ").append(response);
        }
        String month = new SimpleDateFormat("yyyy-MM", Locale.JAPAN).format(new Date(time));
        String idSource = time + "|" + summary.toString();
        JSONObject compact = new JSONObject();
        compact.put("id", month + "-" + time + "-" + Integer.toHexString(idSource.hashCode()));
        compact.put("time", time);
        compact.put("month", month);
        compact.put("kind", "長期記憶");
        compact.put("message", summary.toString());
        compact.put("sourceCount", user != null && answer != null ? 2 : 1);
        return compact;
    }

    private String compressMemoryExcerpt(String message, int maxChars) {
        String value = safe(message).replace('\r', ' ').replace('\n', ' ')
                .replaceAll("\\s+", " ").trim();
        if (value.length() <= maxChars) {
            return value;
        }
        String[] sentences = value.split("(?<=[。！？!?])\\s*");
        java.util.HashSet<String> seen = new java.util.HashSet<String>();
        StringBuilder summary = new StringBuilder();
        for (String sentence : sentences) {
            String part = sentence.trim();
            String normalized = normalizeMemoryText(part);
            if (part.length() == 0 || normalized.length() == 0 || !seen.add(normalized)) {
                continue;
            }
            if (summary.length() > 0 && summary.length() + part.length() + 1 > maxChars) {
                continue;
            }
            if (summary.length() > 0) summary.append(' ');
            summary.append(part);
            if (summary.length() >= maxChars * 3 / 4) {
                break;
            }
        }
        if (summary.length() == 0) {
            return shortText(value, maxChars);
        }
        return shortText(summary.toString(), maxChars);
    }

    private JSONObject buildConversationMemoryJson(String request) throws Exception {
        int offset = Math.max(-36500, Math.min(1, parseIntQuery(request, "offset", 0)));
        int days = Math.max(1, Math.min(36501, parseIntQuery(request, "days", 1)));
        String query = shortText(parseStringQuery(request, "q", ""), 100).trim();
        Calendar start = Calendar.getInstance();
        start.set(Calendar.HOUR_OF_DAY, 0);
        start.set(Calendar.MINUTE, 0);
        start.set(Calendar.SECOND, 0);
        start.set(Calendar.MILLISECOND, 0);
        start.add(Calendar.DAY_OF_MONTH, offset);
        Calendar end = (Calendar) start.clone();
        end.add(Calendar.DAY_OF_MONTH, days);

        ArrayList<JSONObject> all = readConversationMemory();
        all.addAll(readConversationArchive());
        Collections.sort(all, new java.util.Comparator<JSONObject>() {
            @Override public int compare(JSONObject left, JSONObject right) {
                return Long.compare(left.optLong("time", 0L), right.optLong("time", 0L));
            }
        });
        ArrayList<JSONObject> inRange = new ArrayList<JSONObject>();
        for (JSONObject entry : all) {
            long time = entry.optLong("time", 0L);
            if (time >= start.getTimeInMillis() && time < end.getTimeInMillis()) {
                inRange.add(entry);
            }
        }

        boolean[] selected = new boolean[inRange.size()];
        if (query.length() == 0) {
            boolean includesArchivePeriod = start.getTimeInMillis()
                    < System.currentTimeMillis() - MEMORY_RETENTION_MS;
            if (includesArchivePeriod) {
                int recentCount = 0;
                int archiveCount = 0;
                for (int i = inRange.size() - 1; i >= 0; i--) {
                    boolean archived = "長期記憶".equals(inRange.get(i).optString("kind", ""));
                    if (archived && archiveCount < 6) {
                        selected[i] = true;
                        archiveCount++;
                    } else if (!archived && recentCount < 6) {
                        selected[i] = true;
                        recentCount++;
                    }
                }
            } else {
                int from = Math.max(0, inRange.size() - 12);
                for (int i = from; i < inRange.size(); i++) {
                    selected[i] = true;
                }
            }
        } else {
            for (int i = 0; i < inRange.size(); i++) {
                JSONObject entry = inRange.get(i);
                if (memoryMatches(entry.optString("message", ""), query)) {
                    selected[i] = true;
                    if (!"長期記憶".equals(entry.optString("kind", ""))) {
                        if (i > 0 && isNearbyMemoryTurn(entry, inRange.get(i - 1))) {
                            selected[i - 1] = true;
                        }
                        if (i + 1 < inRange.size()
                                && isNearbyMemoryTurn(entry, inRange.get(i + 1))) {
                            selected[i + 1] = true;
                        }
                    }
                }
            }
        }

        ArrayList<JSONObject> chosenNewestFirst = new ArrayList<JSONObject>();
        int usedChars = 0;
        for (int i = inRange.size() - 1; i >= 0 && chosenNewestFirst.size() < 12; i--) {
            if (!selected[i]) continue;
            JSONObject source = inRange.get(i);
            String message = shortText(source.optString("message", ""), 900);
            if (message.length() == 0) continue;
            if (!chosenNewestFirst.isEmpty()
                    && usedChars + message.length() > MAX_MEMORY_RESPONSE_CHARS) {
                continue;
            }
            JSONObject compact = new JSONObject();
            compact.put("time", source.optLong("time", 0L));
            compact.put("kind", source.optString("kind", ""));if(TrackedWebRequest.validId(source.optString("requestId")))compact.put("requestId",source.optString("requestId"));
            compact.put("message", message);
            chosenNewestFirst.add(compact);
            usedChars += message.length();
        }

        JSONArray entries = new JSONArray();
        for (int i = chosenNewestFirst.size() - 1; i >= 0; i--) {
            entries.put(chosenNewestFirst.get(i));
        }
        JSONObject root = new JSONObject();
        root.put("ok", true);
        root.put("from", new SimpleDateFormat("yyyy-MM-dd", Locale.JAPAN).format(start.getTime()));
        root.put("to", new SimpleDateFormat("yyyy-MM-dd", Locale.JAPAN).format(
                new Date(end.getTimeInMillis() - 1L)));
        root.put("query", query);
        root.put("count", entries.length());
        root.put("entries", entries);
        return root;
    }


    private String secretaryReference() throws Exception {
        ArrayList<JSONObject> rows=readConversationMemory();JSONArray picked=new JSONArray();int chars=0,count=0;long now=System.currentTimeMillis();
        for(int i=rows.size()-1;i>=0&&count<6;i--){JSONObject row=rows.get(i);long age=now-row.optLong("time");
            if(age<0||age>2*60*60*1000L)continue;String kind=row.optString("kind");
            if(!kind.startsWith("ユーザー")&&!"Gemini".equals(kind)&&!"直接回答".equals(kind))continue;
            String message=row.optString("message");if(message.length()>12000||chars+message.length()>26000)break;
            picked.put(new JSONObject().put("time",row.optLong("time")).put("kind",kind).put("message",message));chars+=message.length();count++;
        }
        return new JSONObject().put("order","newest_first").put("capturedAt",now).put("conversation",picked).toString();
    }

    private boolean memoryMatches(String message, String query) {
        String haystack = normalizeMemoryText(message);
        String needle = normalizeMemoryText(query);
        if (needle.length() == 0 || haystack.contains(needle)) {
            return true;
        }
        String[] tokens = query.toLowerCase(Locale.JAPAN).split("[\\s、。・,./]+");
        for (String token : tokens) {
            String normalized = normalizeMemoryText(token);
            if (normalized.length() >= 2 && haystack.contains(normalized)) {
                return true;
            }
        }
        return false;
    }

    private boolean isNearbyMemoryTurn(JSONObject left, JSONObject right) {
        long leftTime = left == null ? 0L : left.optLong("time", 0L);
        long rightTime = right == null ? 0L : right.optLong("time", 0L);
        return leftTime > 0L && rightTime > 0L
                && Math.abs(leftTime - rightTime) <= 3L * 60L * 1000L;
    }

    private String normalizeMemoryText(String value) {
        return safe(value).toLowerCase(Locale.JAPAN)
                .replaceAll("[\\s\\p{Punct}、。！？・「」『』（）()]+", "");
    }

    private String formValue(String bodyText, String key) {
        try {
            String[] parts = bodyText.split("&");
            for (String part : parts) {
                int eq = part.indexOf('=');
                String name = eq < 0 ? part : part.substring(0, eq);
                if (key.equals(name)) {
                    String value = eq < 0 ? "" : part.substring(eq + 1);
                    return URLDecoder.decode(value, "UTF-8");
                }
            }
        } catch (Exception ignored) {
        }
        return "";
    }

    private void showGeminiKeySettings() {
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        input.setHint("APIキーを貼り付け（保存済みの値は表示しません）");
        input.setSaveEnabled(false);
        final android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(this)
                .setTitle("Gemini APIキー設定")
                .setMessage("スマホに保存し、接続中のグラスへ自動同期します。空欄では変更しません。")
                .setView(input).setNegativeButton("閉じる", null)
                .setPositiveButton("保存して同期", null).create();
        dialog.setOnShowListener(new android.content.DialogInterface.OnShowListener() {
          public void onShow(android.content.DialogInterface ignored) {
           dialog.getButton(-1).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
            String key = MapsKeyInput.normalize(input.getText().toString());
            if (!MapsKeyInput.canSend(key)) {
                input.setError("キーのみを貼り付けてください（空欄・途中の空白は不可）");
                return;
            }
            try {
                GeminiCredentialStore.save(MainActivity.this, key);
                input.setText("");
                updateStatus("Geminiキー保存済み", "グラスへの同期は接続後に自動実行されます");
                dialog.dismiss();
            } catch (Exception error) {
                input.setError("保存できませんでした。もう一度お試しください。");
            }
            }
           });
          }
        });
        dialog.show();
    }

    private JSONObject buildCustomJson() throws Exception {
        JSONObject root = new JSONObject();
        String custom;
        boolean hasUpdate;
        boolean requestState;
        String requestId;
        synchronized (MainActivity.class) {
            custom = pendingCustomInstructions;
            hasUpdate = pendingCustomUpdate;
            requestState = pendingCustomStateRequest;
            requestId = pendingCustomStateRequestId;
            pendingCustomInstructions = "";
            pendingCustomUpdate = false;
        }
        if (!hasUpdate && getPreferences().getBoolean(KEY_CUSTOM_DIRTY, false)) {
            custom = getPreferences().getString(KEY_CUSTOM, "");
            hasUpdate = true;
        }
        // Delivery is acknowledged by POST /custom_state with matching content,
        // not by serving a GET which may never arrive at the glasses.
        root.put("ok", true);
        root.put("custom", custom == null ? "" : custom);
        root.put("hasUpdate", hasUpdate);
        root.put("requestState", requestState);
        root.put("stateRequestId", requestId);
        root.put("replace", hasUpdate && getPreferences().contains(KEY_CUSTOM_REPLACE_BASE));
        root.put("replaceBase", getPreferences().getString(KEY_CUSTOM_REPLACE_BASE, ""));
        root.put("current", getPreferences().getString(KEY_CUSTOM, ""));
        // This response is behind the existing paired bridge-token check.
        try {
            String key = GeminiCredentialStore.read(this);
            if (!key.isEmpty()) root.put("geminiApiKey", key);
        } catch (Exception unavailable) {
            // A keystore failure must not disable the rest of the bridge.
        }
        return root;
    }

    private JSONObject buildPostCustomStateResult(String bodyText) throws Exception {
        String auditText = formValue(bodyText == null ? "" : bodyText, "audit");
        if (auditText != null && auditText.length() > 0 && auditText.length() < 4096) {
            JSONObject audit = new JSONObject(auditText);
            // Diagnostics contain only counts, never instruction text or credentials.
            JSONObject safe = new JSONObject();
            safe.put("receivedAt", System.currentTimeMillis());
            safe.put("currentChars", audit.optInt("currentChars", -1));
            for (String source : new String[]{"glass", "phone"}) {
                safe.put(source + "BackupPresent", audit.optBoolean(source + "BackupPresent"));
                safe.put(source + "OriginalLines", audit.optInt(source + "OriginalLines", -1));
                safe.put(source + "MissingExactLines", audit.optInt(source + "MissingExactLines", -1));
            }
            getPreferences().edit().putString("custom_glass_audit", safe.toString()).apply();
        }
        String custom = "";
        if (bodyText != null && bodyText.trim().length() > 0) {
            if (bodyText.trim().startsWith("{")) {
                custom = new JSONObject(bodyText).optString("custom", "");
            } else {
                custom = formValue(bodyText, "custom");
            }
        }
        final String syncedCustom = custom == null ? "" : custom;
        if ("true".equals(formValue(bodyText == null ? "" : bodyText, "migration"))
                && !getPreferences().getBoolean("custom_merge_v2", false)
                && !getPreferences().contains(KEY_CUSTOM_REPLACE_BASE)) {
            getPreferences().edit()
                    .putString("custom_backup_phone_v2", getPreferences().getString(KEY_CUSTOM, ""))
                    .putBoolean("custom_merge_v2", true).remove(KEY_CUSTOM_DIRTY).apply();
            synchronized (MainActivity.class) {
                pendingCustomUpdate = false;
                pendingCustomInstructions = "";
            }
        }
        boolean localEditPending = getPreferences().getBoolean(KEY_CUSTOM_DIRTY, false);
        String previousCustom = getPreferences().getString(KEY_CUSTOM, "");
        String responseRequestId = formValue(bodyText == null ? "" : bodyText, "requestId");
        final boolean editorPull = responseRequestId != null && responseRequestId.length() > 0
                && responseRequestId.equals(customEditorRequestId)
                && customEditorDialog != null && customEditorDialog.isShowing();
        final String displayCustom = editorPull
                ? CustomInformationMerge.merge(syncedCustom, previousCustom, MAX_CUSTOM_CHARS)
                : syncedCustom;
        final boolean replacementPending = getPreferences().contains(KEY_CUSTOM_REPLACE_BASE);
        final boolean acknowledgedEdit = localEditPending
                && (replacementPending ? previousCustom.equals(syncedCustom)
                        : containsAllCustomLines(syncedCustom, previousCustom));
        if (acknowledgedEdit) {
            getPreferences().edit().remove(KEY_CUSTOM_DIRTY)
                    .remove(KEY_CUSTOM_REPLACE_BASE).apply();
            localEditPending = false;
        }
        boolean customChanged = !previousCustom.equals(syncedCustom);
        if (!localEditPending) {
            getPreferences().edit().putString(KEY_CUSTOM,
                    editorPull && displayCustom != null ? displayCustom : syncedCustom).apply();
            synchronized (MainActivity.class) {
                if (editorPull || customEditorDialog == null || !customEditorDialog.isShowing()) {
                    pendingCustomStateRequest = false;
                    pendingCustomStateRequestId = "";
                }
            }
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    if (editorPull && displayCustom != null) {
                        String shown = displayCustom;
                        if (customEditorDirty) {
                            shown = CustomInformationMerge.merge(syncedCustom,
                                    customInput.getText().toString(), MAX_CUSTOM_CHARS);
                        }
                        if (shown == null) {
                            customInfo.setText("統合結果が12000文字を超えました。入力を保持しています。内容を短くしてください。");
                            return;
                        }
                        getPreferences().edit().putString(KEY_CUSTOM, shown).apply();
                        customEditorBase = shown;
                        customEditorApplyingRemote = true;
                        customInput.setText(shown);
                        customInput.setSelection(customInput.getText().length());
                        customEditorApplyingRemote = false;
                        customEditorDirty = false;
                        customEditorGlassBase = syncedCustom;
                        customEditorGlassLoaded = true;
                        customStateWaiting = false;
                        customInput.setEnabled(true);
                        customInput.setFocusable(true);
                        customInput.setFocusableInTouchMode(true);
                        customInput.setCursorVisible(true);
                    } else if (editorPull) {
                        customInfo.setText("統合結果が12000文字を超えました。保存せず内容を確認してください。");
                        return;
                    }
                    refreshCustomInfo();
                    if (acknowledgedEdit) {
                        updateStatus("指示の同期完了", "グラスとスマホの指示が一致しました。");
                        android.widget.Toast.makeText(MainActivity.this,
                                "指示をグラスへ反映しました", android.widget.Toast.LENGTH_LONG).show();
                    }
                }
            });
            Log.i(TAG, "custom state synchronized chars=" + syncedCustom.length()
                    + " changed=" + customChanged);
            if (customChanged) {
                MorningBriefingManager.ensureFreshAsync(this, true);
            }
        }
        JSONObject root = new JSONObject();
        root.put("ok", true);
        root.put("saved", !localEditPending);
        root.put("localEditPending", localEditPending);
        return root;
    }

    private static boolean containsAllCustomLines(String merged, String submitted) {
        java.util.HashSet<String> present = new java.util.HashSet<String>();
        for (String line : (merged == null ? "" : merged).split("\\r?\\n")) {
            if (!line.trim().isEmpty()) present.add(line.trim());
        }
        for (String line : (submitted == null ? "" : submitted).split("\\r?\\n")) {
            if (!line.trim().isEmpty() && !present.contains(line.trim())) return false;
        }
        return true;
    }

    private void ensureLocationPermission() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION, "android.permission.ACTIVITY_RECOGNITION"}, 205);
        } else if (Build.VERSION.SDK_INT >= 29 && checkSelfPermission("android.permission.ACTIVITY_RECOGNITION")
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.ACTIVITY_RECOGNITION"}, 207);
        }
    }

    private boolean hasLocationPermission() {
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private final NavigationEtaChange navigationEtaChange=new NavigationEtaChange();
    private final java.util.concurrent.atomic.AtomicLong navigationPacketSequence=new java.util.concurrent.atomic.AtomicLong();
    private JSONObject buildTransitJson() throws Exception {
        long started=System.nanoTime();JSONObject packet=buildTransitJsonCore();long duration=System.nanoTime()-started;navigationSmoothMetrics.sample("packetBuild",duration);long now=System.currentTimeMillis(),fix=packet.optLong("locationTime");JSONObject timing=new JSONObject().put("version",1).put("sequence",navigationPacketSequence.incrementAndGet()).put("phoneBuildNanos",duration);if(fix>0&&now>=fix&&now-fix<=600000)timing.put("locationAgeMs",now-fix);packet.put("navigationTiming",timing);return packet;
    }
    private final StabilityNavigationIdentity stabilityNavigationIdentity=new StabilityNavigationIdentity();
    JSONObject stabilityNavigationSnapshot()throws Exception{return stabilityNavigationIdentity.snapshot();}
    private final NavigationGeometryDelta.Encoder navigationDeltaEncoder=new NavigationGeometryDelta.Encoder();
    private String timedTransitText(String request)throws Exception{long packetStarted=System.nanoTime();JSONObject packet=buildTransitJson();packet.put("stabilityNavigation",stabilityNavigationIdentity.observe(getPreferences().getString(KEY_MAP_ROUTE_DESTINATION,"")+"|"+navigationMode()+"|"+getPreferences().getLong(KEY_MAP_ROUTE_TIME,0)+"|"+packet.optString("phase"),packet.optBoolean("navigationActive")));if(queryParam(request,"delta").equals("1")){long geometryStarted=System.nanoTime();packet=navigationDeltaEncoder.encode(packet,queryParam(request,"geometry"));navigationSmoothMetrics.mark("geometryEncode",geometryStarted);}JSONObject timing=packet.optJSONObject("navigationTiming");if(timing!=null)timing.put("phoneBuildNanos",System.nanoTime()-packetStarted);long started=System.nanoTime();String text=packet.toString();navigationSmoothMetrics.mark("packetSerialize",started);JSONObject delta=packet.optJSONObject("navigationDelta");if(delta!=null)navigationDeltaEncoder.notePacketBytes(text.getBytes(java.nio.charset.StandardCharsets.UTF_8).length,delta.has("parts"));return text;}
    private JSONObject buildTransitJsonCore() throws Exception {
        String destination=getPreferences().getString(KEY_MAP_ROUTE_DESTINATION,"");String mode=navigationMode();JSONObject rest=NavigationRestState.read(this);
        if(NavigationRestState.matches(rest,destination,mode)){JSONObject held=NavigationControlPacket.hold(navigationLastPacket,"ナビを一時停止中。再開は操作で選んでください",true);held.put("ok",true).put("navigationActive",!isNavigationHudSuppressed()).put("routeDestination",destination).put("guidancePaused",true).put("routeRefreshing",true).put("recoveryMessage","ナビを一時停止中。再開は操作で選んでください").put("instruction","ナビ一時停止中").put("nextDistance","");TransitLocationTracker.setNavigationRelaxed(false);runOnUiThread(()->{if(navigationConnectionButton!=null)navigationConnectionButton.setVisibility(View.GONE);if(navigationRideHeadingLine!=null)navigationRideHeadingLine.setText("ナビ一時停止中"+(held.optString("rideHeading").isEmpty()?"":"\n"+held.optString("rideHeading")));});navigationLastPacket=new JSONObject(held.toString());return held;}
        JSONObject packet=buildTransitJsonRaw();
        if(navigationResumingAt>0){if(packet.optBoolean("routeReady")&&!navigationRouteFetchInFlight&&packet.optLong("routeTime")>=navigationResumingAt)navigationResumingAt=0;else packet.put("guidancePaused",true).put("routeRefreshing",true).put("recoveryMessage","再開の経路を確認中。取得できない場合はナビの状態をご確認ください");}
        NavigationRouteDeadline.present(packet,navigationRouteFetchInFlight,navigationRouteTimedOut());
        if(manualNavigationArrival()&&(packet.optBoolean("navigationComplete")||NavigationArrivalPolicy.destinationArrivalMessage(packet.optString("instruction"))))noteNavigationArrival(packet.optString("routeDestination",destination));
        if(manualNavigationArrival()&&navigationArrivalPendingAt>0&&System.currentTimeMillis()-navigationArrivalPendingAt<=120000&&navigationArrivalPendingDestination.equals(destination))packet.put("navigationComplete",false).put("navigationActive",!isNavigationHudSuppressed()).put("arrivalPending",true).put("routeRefreshing",true).put("recoveryMessage","目的地付近です。到着確認の操作で終了してください");
        packet.put("stairsNotice",NavigationTripReview.stairs(getSharedPreferences("loki_navigation_controls",0).getBoolean("avoidStairs",false),"transit".equals(mode)&&NavitimeNavigationClient.enabled(this)));
        double etaSeconds=packet.optDouble("remainingSeconds",Double.NaN);if(!Double.isFinite(etaSeconds)&&packet.optJSONObject("journey")!=null)etaSeconds=packet.optJSONObject("journey").optDouble("totalRemainingSeconds",Double.NaN);
        try{decorateSavedNavigation(packet);}catch(Exception savedRecordFailed){packet.put("savedRouteSummary","登録区間の記録を確認してください。現在の案内は継続します。");}
        packet.put("navigationTrouble",NavigationAlternativePolicy.trouble(packet.optBoolean("guidancePositionConfirmed"),!packet.optBoolean("routeReady")&&!getPreferences().getString(KEY_MAP_ROUTE_ERROR,"").isEmpty(),packet.optBoolean("routeRefreshing"),packet.optBoolean("routeReady")));
        packet.put("etaChange",navigationEtaChange.update(packet.optString("routeDestination")+"|"+packet.optString("routeMode"),packet.optLong("routeGeneration",packet.optLong("routeTime")),etaSeconds,System.currentTimeMillis(),packet.optBoolean("navigationActive")&&packet.optBoolean("guidancePositionConfirmed")&&!packet.optBoolean("routeRefreshing")&&!packet.optBoolean("guidancePaused"),packet.optString("routeChange")));
        packet.put("calendarArrivalNotice",calendarArrivalNotice(packet.optString("routeDestination"),etaSeconds));
        String connectionNotice=NavigationScheduleNotice.text(packet,System.currentTimeMillis());packet.put("connectionNotice",connectionNotice);
        packet.put("quickAt",System.currentTimeMillis()).put("cueSettings",NavigationExperienceSettings.read(this));String rideSummary=NavigationTransitHeading.text(packet.optJSONObject("journey"),packet.optString("phase"));String rideHeading=rideSummary+(connectionNotice.isEmpty()?"":"\n"+connectionNotice)+(packet.optString("calendarArrivalNotice").isEmpty()?"":"\n"+packet.optString("calendarArrivalNotice"));packet.put("rideHeading",rideSummary);runOnUiThread(()->{if(navigationConnectionButton!=null)navigationConnectionButton.setVisibility(connectionNotice.isEmpty()?View.GONE:View.VISIBLE);if(navigationRideHeadingLine!=null){if(!navigationRideHeadingLine.getText().toString().equals(rideHeading))navigationRideHeadingLine.setText(rideHeading);else navigationSmoothMetrics.count("drawSkipped");int visibility=rideHeading.isEmpty()?View.GONE:View.VISIBLE;if(navigationRideHeadingLine.getVisibility()!=visibility)navigationRideHeadingLine.setVisibility(visibility);}});try{navigationPocketRoute.capture(this,packet,System.currentTimeMillis());}catch(Exception unavailable){}navigationLastPacket=new JSONObject(packet.toString());return packet;
    }
    private JSONObject buildTransitJsonRaw() throws Exception {
        if(!"walking".equals(navigationMode()))TransitLocationTracker.setNavigationRelaxed(false);
        try {
            JSONObject sdk = (JSONObject) Class.forName("com.example.rokidgeminisecretary.SdkPhoneBridge")
                    .getMethod("snapshot").invoke(null);
            if (sdk != null) {
                JSONObject top = TransitLocationTracker.recentTransitJson(this);
                sdk.put("topCompact", top.optString("compact", ""));
                sdk.put("topTime", top.optLong("time", 0L));
                boolean suppressed = isNavigationHudSuppressed();
                sdk.put("suppressed", suppressed);
                boolean active = sdk.optBoolean("navigationActive", false) && !suppressed;
                sdk.put("navigationActive", active);
                if (!active) sdk.put("sdkLaneText", "");
                TransitLocationTracker.setNavigationActive(active);
                Location location = getBestAvailableLocation();
                if (location != null) {
                    sdk.put("latitude", location.getLatitude()).put("longitude", location.getLongitude())
                            .put("locationTime", location.getTime()).put("accuracy", location.hasAccuracy() ? location.getAccuracy() : -1)
                            .put("bearing", location.hasBearing() ? location.getBearing() : -1)
                            .put("speed", location.hasSpeed() ? location.getSpeed() : -1);
                    if (active) sdk.put("trafficSignals", SignalLocations.snapshot(location.getLatitude(), location.getLongitude()));
                }
                sdk.put("mapShare", new JSONObject().put("active", false));
                Log.d("LokiLaneTx", "bridge seq=" + sdk.optLong("sdkLaneSequence", 0)
                        + " active=" + active + " suppressed=" + suppressed
                        + " chars=" + sdk.optString("sdkLaneText").length()
                        + " ttl=" + sdk.optLong("sdkLaneTtlMs", 0));
                return sdk;
            }
        } catch (ClassNotFoundException manualBuild) { }
        catch (Exception failure) {
            return new JSONObject().put("ok", true).put("source", "navigation_sdk")
                    .put("navigationActive", false).put("time", System.currentTimeMillis());
        }
        JSONObject maps = MailNotificationService.recentTransitJson();
        JSONObject estimatedTransit = TransitLocationTracker.recentTransitJson(this);
        JSONObject result;
        if (maps.optBoolean("ok", false)) {
            maps.put("estimated", false);
            result = maps;
        } else {
            result = estimatedTransit;
            if (!result.optBoolean("ok", false) && !hasLocationPermission()) {
                result.put("error", "location_permission_missing");
            }
        }
        boolean navigationActive = result.optBoolean("navigationActive", false);
        boolean continuingTransit = "transit".equals(navigationMode())
                && !confirmedSharedDestination.isEmpty() && System.currentTimeMillis() < confirmedSharedUntil
                && !isNavigationHudSuppressed();
        String reportedDestination = result.optString("destination", "").trim();
        if (navigationCompletedUntil > 0
                && (reportedDestination.isEmpty() || navigationCompletedDestination.equals(reportedDestination))) {
            TransitLocationTracker.setNavigationActive(false);
            result.put("navigationActive", false).put("routeReady", false).put("route", new JSONArray());
            if (System.currentTimeMillis() < navigationCompletedUntil)
                result.put("navigationComplete", true).put("completionId", "maps-" + googleRouteGeneration);
            return result;
        }
        if (navigationActive && !continuingTransit && !manualNavigationArrival() && NavigationArrivalPolicy.destinationArrivalMessage(result.optString("instruction", ""))) {
            clearStoredNavigationRoute();
            navigationCompletedDestination = reportedDestination;
            navigationCompletedUntil = System.currentTimeMillis() + 8000;
            TransitLocationTracker.setNavigationActive(false);
            result.put("navigationActive", false).put("navigationComplete", true)
                    .put("completionId", "maps-" + googleRouteGeneration)
                    .put("routeReady", false).put("route", new JSONArray());
            return result;
        }
        // An explicit in-app start must not wait for Maps to publish its first notification.
        boolean localStart = !navigationActive && (!confirmedSharedNavigationSeen || continuingTransit)
                && confirmedSharedDestination.length() > 0 && System.currentTimeMillis() < confirmedSharedUntil
                && !isNavigationHudSuppressed();
        if (localStart) {
            navigationActive = true;
            result.put("navigationActive", true).put("ok", true).put("time", System.currentTimeMillis());
            result.put("destination", confirmedSharedDestination).put("instruction", "経路を確認中");
        }
        // Ordinary rail estimation can stay in a low-power GPS mode. An active
        // Maps navigation session needs fresh samples so the remaining distance
        // and duration do not stay frozen at the route's initial values.
        TransitLocationTracker.setNavigationActive(navigationActive);
        result.put("topCompact", estimatedTransit.optString("compact", ""));
        result.put("topTime", estimatedTransit.optLong("time", 0L));
        Location location = getBestAvailableLocation();
        if (location != null) {
            result.put("latitude", location.getLatitude());
            result.put("longitude", location.getLongitude());
            result.put("locationTime", location.getTime());
            result.put("accuracy", location.hasAccuracy() ? location.getAccuracy() : -1.0f);
            result.put("bearing", location.hasBearing() ? location.getBearing() : -1.0f);
            result.put("speed", location.hasSpeed() ? location.getSpeed() : -1.0f);
        }
        if (navigationActive && location != null) {
            result.put("trafficSignals", SignalLocations.snapshot(location.getLatitude(), location.getLongitude()));
            String currentRoad = cachedCurrentRoad(location);
            if (currentRoad.length() > 0) {
                result.put("currentRoad", currentRoad);
            }
            refreshCurrentRoadAsync(location);
        }
        SharedPreferences preferences = getPreferences();
        boolean googleMap = GoogleNavigationClient.enabled(this);
        GoogleRouteCache googleCached = googleRouteCache;
        if (googleCached != null && googleCached.generation != googleRouteGeneration) googleCached = null;
        MultimodalJourney plan = multimodalJourney;
        if (plan != null && !isNavigationHudSuppressed() && location != null) {
            int inferred=plan.inferRide(location.getLatitude(),location.getLongitude(),location.hasAccuracy()?location.getAccuracy():-1,location.hasSpeed()?location.getSpeed():Double.NaN,location.getTime(),System.currentTimeMillis());
            if(inferred>=0&&confirmBoarding(inferred,plan.sessionId)){plan.boardingEstimated=true;googleCached=null;}
            String action=plan.geofence(location.getLatitude(),location.getLongitude(),location.hasAccuracy()?location.getAccuracy():-1,location.getTime(),System.currentTimeMillis());
            if (!action.isEmpty() && advanceMultimodal(action)) googleCached=null;
        }
        TransitAccess access = transitAccess;
        if (access != null && !isNavigationHudSuppressed()) {
            boolean ready = googleCached != null && googleCached.destination.equals(access.destination)
                    && "transit".equals(googleCached.mode);
            access.apply(result, ready ? googleCached.data.route : null,
                    ready ? googleCached.effectiveMode : access.mode, ready ? googleCached.data.durationSeconds : -1);
            TransitLocationTracker.setNavigationActive(true);
            result.put("suppressed", false);
            return result;
        }
        long routeTime = preferences.getLong(KEY_MAP_ROUTE_TIME, 0L);
        String routeText = preferences.getString(KEY_MAP_ROUTE_POINTS, "");
        String maneuverText = preferences.getString(KEY_MAP_ROUTE_MANEUVERS, "");
        String routeDestination = cleanNavigationLabel(
                preferences.getString(KEY_MAP_ROUTE_DESTINATION, ""));
        String mapsDestination = result.optString("destination", "").trim();
        // The explicitly selected final destination owns the Transit journey.
        // Access-leg notifications may name a station or report cycling; neither
        // may replace the full TRANSIT request (whose access/egress is walking).
        boolean explicitTransit = "transit".equals(navigationMode())
                && !confirmedSharedDestination.isEmpty() && System.currentTimeMillis() < confirmedSharedUntil;
        if (explicitTransit && navigationActive) {
            mapsDestination = confirmedSharedDestination;
            result.put("destination", mapsDestination).put("accessMode", "walking");
        }
        if (System.currentTimeMillis() > confirmedSharedUntil
                || (!navigationActive && confirmedSharedNavigationSeen)
                || (mapsDestination.length() > 0 && !mapsDestination.equals(confirmedSharedDestination))) {
            confirmedSharedDestination = "";
            confirmedSharedUntil = 0L;
            confirmedSharedNavigationSeen = false;
        }
        if (navigationActive && confirmedSharedDestination.length() > 0) {
            if (!localStart) confirmedSharedNavigationSeen = true;
            if (mapsDestination.length() == 0) {
                mapsDestination = confirmedSharedDestination;
                result.put("destination", mapsDestination);
                result.put("destinationSource", "user_confirmed_share");
            }
        }
        // Resolve explicit/shared identity before considering cached data. A current walking
        // notification must not turn the overall Transit plan into a walk to the first station.
        if (googleMap && mapsDestination.length() > 0
                && ("transit".equals(navigationMode()) || "transit".equals(result.optString("travelMode", "")))) {
            if (!mapsDestination.equals(transitJourneyTarget)) {
                transitJourneyTarget = mapsDestination;
                transitJourneyTargetUntil = System.currentTimeMillis() + MAP_ROUTE_CACHE_MS;
            }
        }
        boolean keepTransitJourney = transitJourneyTarget.length() > 0
                && System.currentTimeMillis() < transitJourneyTargetUntil
                && (mapsDestination.length() == 0 || mapsDestination.equals(transitJourneyTarget));
        if (keepTransitJourney) mapsDestination = transitJourneyTarget;
        else if (mapsDestination.length() == 0 && navigationActive && googleCached != null
                && System.currentTimeMillis() - googleCached.time <= MAP_ROUTE_CACHE_MS) {
            mapsDestination = googleCached.destination;
        }
        result.put("routeTargetKind", "destination");
        String reportedMode = result.optString("travelMode", "");
        final String routeMode = keepTransitJourney ? "transit"
                : mapsDestination.equals(confirmedSharedDestination) && System.currentTimeMillis() < confirmedSharedUntil
                    && ("walking".equals(navigationMode()) || "bicycling".equals(navigationMode()) || "transit".equals(navigationMode())) ? navigationMode()
                : reportedMode.length() > 0 ? reportedMode
                : googleCached != null && mapsDestination.equals(googleCached.destination) ? googleCached.mode : navigationMode();
        desiredGoogleRouteMode = routeMode;
        if (reportedMode.length() > 0 && !reportedMode.equals(navigationMode())) {
            routeText = "";
            routeTime = 0L;
        }
        if (googleMap) {
            routeTime = googleCached == null ? 0 : googleCached.time;
            routeText = googleCached == null ? "" : googleCached.data.route.toString();
            maneuverText = googleCached == null ? "" : googleCached.data.maneuvers.toString();
            if (googleCached != null) routeDestination = googleCached.destination;
        }
        if (navigationActive && mapsDestination.length() > 0
                && !mapsDestination.equals(routeDestination)) {
            routeDestination = mapsDestination;
            routeText = "";
            maneuverText = "";
            routeTime = 0L;
            prepareNavigationRouteAsync(mapsDestination, routeMode, true);
        }
        result.put("routeMode", routeMode);
        result.put("mapProvider", googleMap ? "google" : "osm");
        result.put("routeSource", googleMap ? "Google API計算経路（マップアプリの選択経路と異なる場合あり）" : "OSM推定経路（Googleマップと異なる場合あり）");
        float routeDistanceMeters = preferences.getFloat(KEY_MAP_ROUTE_DISTANCE, -1.0f);
        float routeDurationSeconds = preferences.getFloat(KEY_MAP_ROUTE_DURATION, -1.0f);
        int routeDataVersion = preferences.getInt(KEY_MAP_ROUTE_DATA_VERSION, 0);
        if (googleMap) {
            routeDistanceMeters = googleCached == null ? -1 : (float)googleCached.data.distanceMeters;
            routeDurationSeconds = googleCached == null ? -1 : (float)googleCached.data.durationSeconds;
            routeDataVersion = 3;
        }
        boolean routeFresh = mapsDestination.length() > 0 && mapsDestination.equals(routeDestination)
                && (googleMap || !"transit".equals(routeMode))
                && (!googleMap || (googleCached != null && googleCached.generation == googleRouteGeneration))
                && routeMode.equals(googleMap ? (googleCached == null ? "" : googleCached.mode) : preferences.getString("map_cached_mode", "")) && routeTime > 0L
                && System.currentTimeMillis() - routeTime <= MAP_ROUTE_CACHE_MS
                && routeText.length() > 2;
        if (navigationActive && routeFresh && googleMap
                && (plan == null || plan.phase == MultimodalJourney.Phase.LAST_MILE)
                && googleCached != null && location != null) {
            String finalPoint = GoogleNavigationClient.selectedDestinationCoordinates(mapsDestination);
            // Typed place names do not contain coordinates. Use the validated
            // destination route's endpoint; transit station access is excluded above.
            if (finalPoint.isEmpty()) {
                JSONArray points = googleCached.data.route;
                JSONArray endpoint = points.optJSONArray(points.length() - 1);
                if (endpoint != null && endpoint.length() >= 2)
                    finalPoint = endpoint.optDouble(0, Double.NaN) + "," + endpoint.optDouble(1, Double.NaN);
            }
            boolean near = false;
            if (!finalPoint.isEmpty()) {
                try {
                    String[] pair = finalPoint.split(",", 2);
                    Location target = new Location("route-final");
                    target.setLatitude(Double.parseDouble(pair[0]));
                    target.setLongitude(Double.parseDouble(pair[1]));
                    near = NavigationArrivalPolicy.nearFinalPoint(System.currentTimeMillis(), location.getTime(),
                            location.hasAccuracy() ? location.getAccuracy() : -1,
                            location.hasSpeed() ? location.getSpeed() : -1,
                            googleCached.time, location.distanceTo(target));
                } catch (Exception ignored) { }
            }
            if (!near) arrivalCandidateSince = 0;
            else if (arrivalCandidateSince == 0) arrivalCandidateSince = System.currentTimeMillis();
            if(near&&System.currentTimeMillis()-arrivalCandidateSince>=6000&&manualNavigationArrival())noteNavigationArrival(mapsDestination);
            if (near && System.currentTimeMillis() - arrivalCandidateSince >= 6000 && !manualNavigationArrival()) {
                NavigationTripFeedback.finish(this,routeMode,System.currentTimeMillis());
                clearStoredNavigationRoute();
                navigationCompletedDestination = mapsDestination;
                navigationCompletedUntil = System.currentTimeMillis() + 8000;
                TransitLocationTracker.setNavigationActive(false);
                result.put("navigationActive", false).put("navigationComplete", true)
                        .put("completionId", "maps-" + googleRouteGeneration)
                        .put("routeReady", false).put("route", new JSONArray());
                Log.i("LokiGoogleNav", "destination_arrived");
                return result;
            }
        } else arrivalCandidateSince = 0;
        result.put("routeReady", routeFresh);
        if(routeFresh && googleCached!=null && !googleCached.selectionId.isEmpty())
            result.put("selectedRouteId",googleCached.selectionId).put("selectedRouteLabel",googleCached.selectionLabel)
                .put("routeSource","ロキ共通の選択経路（Googleマップとは別計算）");
        result.put("routeGeneration", routeFresh && googleCached != null ? googleCached.generation : 0L);
        if (routeFresh && googleCached != null && !googleCached.scheduledDeparture.isEmpty()) {
            String when = java.time.Instant.parse(googleCached.scheduledDeparture).atZone(java.time.ZoneId.of("Asia/Tokyo"))
                    .format(java.time.format.DateTimeFormatter.ofPattern("MM/dd HH:mm"));
            result.put("route", new JSONArray(routeText)).put("routeStatus", "ready").put("routeMode", "transit")
                    .put("instruction", when + "出発の参考経路（現在の案内ではありません）")
                    .put("detail", "現在時刻の経路は取得できませんでした。Googleマップ側の出発日時も確認してください。")
                    .put("routeDestination", googleCached.destination);
            for (String key : new String[]{"nextDistance", "arrival", "routeArrival", "totalRemainingDuration", "totalRemainingDistance", "afterNextInstruction"}) result.put(key, "");
            return result;
        }
        if (routeFresh && googleCached != null && googleCached.progress != null) {
            if(plan!=null&&plan.phase==MultimodalJourney.Phase.TRANSIT_LEG&&plan.manualTransitIndex>=0)googleCached.progress.confirmRide(plan.manualTransitIndex);
            JSONObject journeyPayload = googleCached.progress.snapshot(
                    location == null ? Double.NaN : location.getLatitude(),
                    location == null ? Double.NaN : location.getLongitude(),
                    location == null || !location.hasAccuracy() ? -1 : location.getAccuracy(),
                    location == null ? 0 : location.getTime(), System.currentTimeMillis(), googleCached.data.route);
            journeyPayload.put("requestedMode", googleCached.mode).put("effectiveMode", googleCached.effectiveMode)
                    .put("walkingFallback", !googleCached.mode.equals(googleCached.effectiveMode));
            journeyPayload.put("overviewSummary", NavigationOverviewPayload.create(googleCached.journey,
                    googleCached.data.durationSeconds, googleCached.data.distanceMeters,
                    googleCached.time, googleCached.data.maneuvers, journeyPayload));
            if (googleCached.phaseOverview != null) journeyPayload.put("overviewSummary",googleCached.phaseOverview);
            result.put("journey", journeyPayload);
        }
        result.put("routeTime", routeFresh ? routeTime : 0L);
        // Cached route identity is not evidence of Google Maps' current target.
        // Never present a previous trip's name when the notification omits it.
        result.put("routeDestination", cleanNavigationLabel(mapsDestination));
        result.put("route", routeFresh ? new JSONArray(routeText) : new JSONArray());
        result.put("routeError", preferences.getString(KEY_MAP_ROUTE_ERROR, ""));
        result.put("routeStatus", routeFresh ? "ready"
                : mapsDestination.length() == 0 ? "destination_missing"
                : navigationRouteFetchInFlight ? "fetching"
                : "google_routes_local_limit".equals(preferences.getString(KEY_MAP_ROUTE_ERROR, "")) ? "local_limit"
                : "google_route_not_found".equals(preferences.getString(KEY_MAP_ROUTE_ERROR, "")) ? "no_route"
                : preferences.getString(KEY_MAP_ROUTE_ERROR, "").length() > 0 ? "request_failed" : "pending");
        if (mapsDestination.length() > 0) maybeRefreshNavigationRoute(navigationActive, location, routeText,
                routeDestination, routeTime, result, routeMode);
        result.put("routeRefreshing", navigationRouteFetchInFlight);
        String recovery=navigationRouteFetchInFlight?(routeFresh?"経路を再探索中です。新しい経路が届くまで以前の線を表示します。":"経路を取得中です。取得完了まで曲がる案内を保留します。"):!preferences.getString(KEY_MAP_ROUTE_ERROR,"").isEmpty()?"再探索できません。通信とナビの状態を確認してください。":navigationDeviation.status();
        result.put("recoveryMessage",recovery);
        if (plan != null) {
            result.put("phase",plan.phase.name()).put("accessMode",plan.accessMode).put("egressMode",plan.egressMode)
                    .put("routeMode",plan.mode()).put("routeTargetKind",plan.phase.name())
                    .put("routeDestination",plan.destination)
                    .put("segmentDestination",plan.phase==MultimodalJourney.Phase.FIRST_MILE||plan.phase==MultimodalJourney.Phase.BOARDING?plan.boardingName:
                            plan.phase==MultimodalJourney.Phase.TRANSIT_LEG?plan.alightingName:plan.destination);
            JSONObject phaseJourney=result.optJSONObject("journey");
            if(phaseJourney!=null) {
                phaseJourney.put("boardingStop",plan.boardingName).put("nextBoardingIndex",plan.manualTransitIndex).put("boardingEstimated",plan.boardingEstimated).put("phase",plan.phase.name()).put("requestedMode",plan.mode())
                        .put("waitingToBoard",plan.phase==MultimodalJourney.Phase.BOARDING)
                        .put("walkingFallback",!plan.mode().equals(phaseJourney.optString("effectiveMode",plan.mode())));
                if(!phaseJourney.optBoolean("positionConfirmed")) {
                    result.put("instruction",plan.phase==MultimodalJourney.Phase.FIRST_MILE ? "乗車地点まで"+("bicycling".equals(plan.mode())?"自転車":"徒歩")+"："+plan.boardingName
                            : plan.phase==MultimodalJourney.Phase.BOARDING ? "乗車地点付近・乗車待ち："+plan.boardingName
                            : plan.phase==MultimodalJourney.Phase.TRANSIT_LEG ? "公共交通："+plan.boardingName+" → "+plan.alightingName
                            : "最終目的地まで"+("bicycling".equals(plan.mode())?"自転車":"徒歩")+"："+plan.destination);
                    result.put("detail",plan.phase==MultimodalJourney.Phase.FIRST_MILE ? "選択した公共交通経路へ接続します" : "位置未確認・選択した区間を表示中");
                }
            }
        }
        JSONObject assistanceMetrics=null;
        if (navigationActive && routeFresh && !"transit".equals(routeMode)
                && location != null && maneuverText.length() > 2) {
            JSONObject routeMetrics = buildRouteHudMetrics(location, routeText, maneuverText,
                    routeDistanceMeters, routeDurationSeconds, routeDestination+"|"+routeMode+"|"+routeTime+"|"+result.optLong("routeGeneration"));
            assistanceMetrics=routeMetrics;
            JSONObject metricsJourney=result.optJSONObject("journey");
            if(googleMap&&googleCached!=null&&metricsJourney!=null&&!routeMetrics.optString("nextDistance").isEmpty())
                result.put("roadMetricsJourneyId",metricsJourney.optString("id"));
            if(routeMetrics.has("remainingSeconds"))result.put("remainingSeconds",routeMetrics.getDouble("remainingSeconds"));
            if (googleMap && googleCached != null) {
                // API geometry, step guidance and duration come from one response.
                result.put("instruction", routeMetrics.optString("instruction", "API計算経路を確認中"));
                result.put("detail", "Google API計算経路（マップアプリの案内と異なる場合あり）");
                for (String key : new String[]{"nextDistance", "afterNextInstruction", "afterNextDistance",
                        "afterNextDuration", "totalRemainingDistance", "totalRemainingDuration", "routeArrival", "arrival", "currentRoad"})
                    result.put(key, "");
            }
            if (result.optString("nextDistance", "").length() == 0) {
                String routeDistance = routeMetrics.optString("nextDistance", "");
                if (routeDistance.length() > 0) result.put("nextDistance", routeDistance);
            }
            String[] metricNames = {"maneuverKey", "afterNextInstruction", "afterNextDistance",
                    "afterNextDuration", "totalRemainingDistance",
                    "totalRemainingDuration", "routeArrival", "currentRoad"};
            for (String metricName : metricNames) {
                String metricValue = routeMetrics.optString(metricName, "");
                if (metricValue.length() > 0 && result.optString(metricName, "").length() == 0) {
                    result.put(metricName, metricValue);
                }
            }
            if (result.optString("arrival", "").length() == 0) {
                String routeArrival = routeMetrics.optString("routeArrival", "");
                if (routeArrival.length() > 0) result.put("arrival", routeArrival);
            }
        }
        // Google Maps' advertised arrival clock is more authoritative than the
        // static OSRM duration. Recalculate it on every HUD poll so the initial
        // value counts down even while route geometry or GPS briefly stalls.
        if (navigationActive) {
            String liveDuration = remainingDurationFromNavigationArrival(
                    result.optString("arrival", ""), System.currentTimeMillis());
            if (liveDuration.length() > 0) {
                result.put("totalRemainingDuration", liveDuration);
            }
        }
        if (navigationActive && mapsDestination.length() > 0
                && (!routeFresh || (!googleMap && maneuverText.length() <= 2) || routeDataVersion < 3
                || routeDistanceMeters <= 0.0f || routeDurationSeconds <= 0.0f)
                && routeDestination.length() > 0
                && !navigationRouteFetchInFlight
                && System.currentTimeMillis() >= navigationRouteRetryAfterMs) {
            prepareNavigationRouteAsync(routeDestination, routeMode, false);
        }
        boolean suppressed = isNavigationHudSuppressed();
        result.put("suppressed", suppressed);
        if (suppressed) {
            result.put("navigationActive", false);
            result.put("instruction", "");
            result.put("detail", "");
            result.put("nextDistance", "");
            result.put("arrival", "");
            result.put("afterNextInstruction", "");
            result.put("afterNextDistance", "");
            result.put("afterNextDuration", "");
            result.put("totalRemainingDistance", "");
            result.put("totalRemainingDuration", "");
            result.put("routeArrival", "");
            result.put("currentRoad", "");
        }
        // Compatibility with older glasses: explicitly retire image sharing.
        if (googleMap && ((googleCached != null && googleCached.generation != googleRouteGeneration)
                || (navigationRouteFetchInFlight && !routeFresh))) {
            result.put("routeReady", false).put("route", new JSONArray())
                    .put("routeStatus", "fetching").put("routeGeneration", 0L)
                    .put("instruction", "経路更新中");
            result.put("detail", "");
            result.remove("journey");
            for (String key : new String[]{"nextDistance", "afterNextInstruction", "afterNextDistance",
                    "afterNextDuration", "totalRemainingDistance", "totalRemainingDuration", "routeArrival", "arrival"})
                result.put(key, "");
        }
        GoogleRouteCache reference=navigationReferenceCache;
        if(navigationActive&&googleMap&&!result.optBoolean("routeReady")&&navigationRouteFetchInFlight&&reference!=null&&reference.destination.equals(mapsDestination)&&reference.mode.equals(routeMode)&&reference.referencePhase.equals(plan==null?"":plan.phase.name())&&reference.scheduledDeparture.isEmpty()&&System.currentTimeMillis()>=reference.time&&System.currentTimeMillis()-reference.time<=MAP_ROUTE_CACHE_MS){
            result.put("referenceRoute",reference.data.route).put("referenceRouteAt",reference.time).put("recoveryMessage","経路更新中。直前の経路を参考表示しています。曲がり案内は保留中");
        }
        if(navigationActive&&result.optString("routeMode").matches("walking|bicycling")&&assistanceMetrics!=null&&location!=null){
            NavigationWalkProgress activeProgress="bicycling".equals(result.optString("routeMode"))?navigationCycleProgress:navigationWalkProgress;
            JSONObject progress=activeProgress.update(result.optString("routeDestination")+"|"+result.optLong("routeTime")+"|"+result.optLong("routeGeneration"),assistanceMetrics.optString("maneuverKey"),System.currentTimeMillis(),location.getTime(),location.getLatitude(),location.getLongitude(),location.hasAccuracy()?location.getAccuracy():-1,location.hasBearing()?location.getBearing():Double.NaN,location.hasSpeed()?location.getSpeed():Double.NaN,assistanceMetrics.optDouble("routeBearing",Double.NaN),assistanceMetrics.optDouble("offRouteMetres",Double.NaN),assistanceMetrics.optDouble("targetDistanceMetres",Double.NaN));
            result.put("walkProgress",progress);
            if(progress.optBoolean("missed")){result.put("instruction","曲がり角を通過した可能性。経路を確認中").put("detail","").put("nextDistance","").put("afterNextInstruction","").put("afterNextDistance","");result.put("recoveryMessage",progress.getString("status")).put("routeRefreshing",true);if(location.hasAccuracy()&&NavigationTurnFix.fresh(System.currentTimeMillis(),location.getTime(),location.getAccuracy())&&!navigationRouteFetchInFlight&&System.currentTimeMillis()>=navigationRouteRetryAfterMs&&activeProgress.takeReroute()){navigationChangeReason="曲がり角を通過した可能性";prepareNavigationRouteAsync(result.optString("routeDestination"),result.optString("routeMode"),false);}}
        }
        JSONObject walking=result.optJSONObject("walkProgress");
        double nextMetres=navigationDistanceForPolicy(result.optString("nextDistance"));
        double off=assistanceMetrics==null?Double.NaN:assistanceMetrics.optDouble("offRouteMetres",Double.NaN);
        boolean powerFresh=location!=null&&location.hasAccuracy()&&NavigationTurnFix.fresh(System.currentTimeMillis(),location.getTime(),location.getAccuracy());
        boolean relaxed=NavigationPowerPolicy.relaxed(navigationActive,result.optString("routeMode"),nextMetres,powerFresh,walking!=null&&walking.optBoolean("headingConfirmed"),off,result.optBoolean("routeRefreshing")||!result.optString("recoveryMessage").isEmpty());
        TransitLocationTracker.setNavigationRelaxed(relaxed);
        result.put("positionUpdateMode",TransitLocationTracker.navigationPowerLabel(this));
        result.put("routeChange",navigationRouteChange.message(System.currentTimeMillis()));
        String remaining=result.optString("totalRemainingDuration");int minutes=-1;java.util.regex.Matcher minMatch=java.util.regex.Pattern.compile("^([0-9]+)分$").matcher(remaining.replace(" ",""));if(minMatch.matches())minutes=Integer.parseInt(minMatch.group(1));
        double exactRemaining=result.optDouble("remainingSeconds",Double.NaN);if(!Double.isFinite(exactRemaining)&&result.optJSONObject("journey")!=null)exactRemaining=result.getJSONObject("journey").optDouble("totalRemainingSeconds",Double.NaN);if(!Double.isFinite(exactRemaining)&&minutes>=0)exactRemaining=minutes*60.0;
        if(navigationActive&&Double.isFinite(exactRemaining)&&exactRemaining>=0&&!result.optBoolean("routeRefreshing")){navigationRemainingSeconds=exactRemaining;navigationRemainingDestination=result.optString("routeDestination");navigationRemainingMode=result.optString("routeMode");navigationRemainingMetres=navigationDistanceForPolicy(result.optString("totalRemainingDistance"));navigationRemainingAt=System.currentTimeMillis();}
        else if(!navigationActive){navigationRemainingSeconds=navigationRemainingMetres=-1;navigationRemainingAt=0;}
        try{result.put("stopover",NavigationStopover.summary(NavigationStopover.read(this),result.optString("routeDestination"),result.optString("routeMode")));}catch(Exception unavailable){result.put("stopover","");}
        Location assistanceFix=location;
        boolean assistanceFresh=assistanceFix!=null&&assistanceFix.hasAccuracy()&&("transit".equals(result.optString("routeMode"))?NavigationDeviation.validFix(System.currentTimeMillis(),assistanceFix.getTime(),assistanceFix.getAccuracy()):NavigationTurnFix.fresh(System.currentTimeMillis(),assistanceFix.getTime(),assistanceFix.getAccuracy()));
        result.put("guidancePositionConfirmed",assistanceFresh);
        result.put("guidanceStatus",assistanceFresh?"":"位置未確認：古い位置から曲がり角・降車を案内しません");
        result.put("mapShare", new JSONObject().put("active", false));
        return result;
    }

    private static double navigationDistanceForPolicy(String value){try{java.util.regex.Matcher m=java.util.regex.Pattern.compile("^([0-9]+(?:\\.[0-9]+)?)\\s*(km|m)$").matcher(value.trim().replace(",",""));if(!m.matches())return Double.NaN;return Double.parseDouble(m.group(1))*(m.group(2).equals("km")?1000:1);}catch(Exception invalid){return Double.NaN;}}

    /** Prevent malformed or control-character destination text from reaching the HUD. */
    private String cleanNavigationLabel(String value) {
        String text = value == null ? "" : value.replace('\r', ' ').replace('\n', ' ')
                .replaceAll("[\\p{Cntrl}]", "").replaceAll("\\s+", " ").trim();
        if (text.indexOf('\uFFFD') >= 0 || text.contains("??")) return "";
        return shortText(text, 80);
    }

    private void maybeRefreshNavigationRoute(boolean navigationActive, Location current,
                                             String routeText, String destination,
                                             long routeTime, JSONObject navigation, String routeMode) {
        if (!navigationActive || current == null || destination == null
                || destination.trim().length() == 0) {
            navigationRouteDeviationSinceMs = 0L;
            navigationDeviation.reset();
            return;
        }
        long now = System.currentTimeMillis();
        String combined = safe(navigation.optString("instruction", "")) + " "
                + safe(navigation.optString("detail", "")) + " "
                + safe(navigation.optString("compact", ""));
        if(!current.hasAccuracy()||!NavigationDeviation.validFix(now,current.getTime(),current.getAccuracy())){navigationDeviation.reset();return;}
        boolean explicitReroute = containsRouteRecalculationSignal(combined);
        float nearestRouteDistance = nearestDistanceToNavigationRoute(current, routeText);
        boolean fastTravel = current.hasSpeed() && current.getSpeed() >= 12.0f;
        boolean confirmedDeviation = navigationDeviation.observe(destination+"|"+routeTime,routeMode,now,current.getTime(),current.hasAccuracy()?current.getAccuracy():-1,current.hasSpeed()?current.getSpeed():0,nearestRouteDistance==Float.MAX_VALUE?Double.NaN:nearestRouteDistance);
        boolean periodicRefresh = routeTime <= 0L
                || (!GoogleNavigationClient.enabled(this)
                && now - routeTime >= MAP_ROUTE_PERIODIC_REFRESH_MS);
        if (!explicitReroute && !confirmedDeviation && !periodicRefresh) return;
        if (navigationRouteFetchInFlight || now < navigationRouteRetryAfterMs) return;
        long cooldown = fastTravel ? MAP_ROUTE_FAST_REROUTE_COOLDOWN_MS
                : MAP_ROUTE_REROUTE_COOLDOWN_MS;
        if (navigationRouteLastRerouteAtMs > 0L
                && now - navigationRouteLastRerouteAtMs < cooldown) return;
        navigationChangeReason=explicitReroute?"案内元の経路変更":confirmedDeviation?"道からの離れを確認":"経路情報を更新";
        navigationRouteLastRerouteAtMs = now;
        navigationRouteDeviationSinceMs = 0L;
        Log.i(TAG, "navigation reroute requested reason="
                + (explicitReroute ? "maps" : confirmedDeviation ? "deviation" : "periodic")
                + " deviation="
                + (nearestRouteDistance == Float.MAX_VALUE
                        ? "unknown" : Math.round(nearestRouteDistance)));
        // Do not clear the stored geometry here. The glasses keep drawing the
        // last complete route while the replacement is fetched, and the new
        // route is swapped in only after a successful response.
        prepareNavigationRouteAsync(destination.trim(), routeMode, false);
    }

    private boolean containsRouteRecalculationSignal(String value) {
        String text = safe(value).toLowerCase(Locale.US)
                .replaceAll("[\\s　]", "");
        return text.contains("再検索") || text.contains("再探索")
                || text.contains("経路を検索") || text.contains("ルートを検索")
                || text.contains("rerouting") || text.contains("recalculating");
    }

    private float nearestDistanceToNavigationRoute(Location current, String routeText) {
        if (current == null || routeText == null || routeText.length() <= 2) {
            return Float.MAX_VALUE;
        }
        try {
            JSONArray route = new JSONArray(routeText);
            float nearest = Float.MAX_VALUE;
            double[] previous = null;
            for (int index = 0; index < route.length(); index++) {
                JSONArray point = route.optJSONArray(index);
                if (point == null || point.length() < 2) continue;
                double latitude = point.optDouble(0, Double.NaN);
                double longitude = point.optDouble(1, Double.NaN);
                if (Double.isNaN(latitude) || Double.isNaN(longitude)) continue;
                nearest = Math.min(nearest, coordinateDistance(
                        current.getLatitude(), current.getLongitude(), latitude, longitude));
                if (previous != null) {
                    nearest = Math.min(nearest, distanceToRouteSegmentMeters(
                            current.getLatitude(), current.getLongitude(),
                            previous[0], previous[1], latitude, longitude));
                }
                previous = new double[]{latitude, longitude};
            }
            return nearest;
        } catch (Exception error) {
            Log.w(TAG, "route deviation check failed", error);
            return Float.MAX_VALUE;
        }
    }

    private float distanceToRouteSegmentMeters(double latitude, double longitude,
                                               double fromLatitude, double fromLongitude,
                                               double toLatitude, double toLongitude) {
        double longitudeScale = 111320.0d * Math.cos(Math.toRadians(latitude));
        double fromX = (fromLongitude - longitude) * longitudeScale;
        double fromY = (fromLatitude - latitude) * 110540.0d;
        double toX = (toLongitude - longitude) * longitudeScale;
        double toY = (toLatitude - latitude) * 110540.0d;
        double deltaX = toX - fromX;
        double deltaY = toY - fromY;
        double lengthSquared = deltaX * deltaX + deltaY * deltaY;
        if (lengthSquared <= 0.001d) {
            return (float) Math.sqrt(fromX * fromX + fromY * fromY);
        }
        double progress = -(fromX * deltaX + fromY * deltaY) / lengthSquared;
        progress = Math.max(0.0d, Math.min(1.0d, progress));
        double nearestX = fromX + progress * deltaX;
        double nearestY = fromY + progress * deltaY;
        return (float) Math.sqrt(nearestX * nearestX + nearestY * nearestY);
    }

    private String remainingDurationFromNavigationArrival(String value, long now) {
        long remaining = NavigationTime.remainingMillis(value, now, TimeZone.getDefault());
        return remaining <= 0L ? "" : formatRouteDuration(Math.ceil(remaining / 60000.0) * 60.0);
    }

    private String cachedCurrentRoad(Location current) {
        SharedPreferences preferences = getPreferences();
        String road = preferences.getString(KEY_MAP_CURRENT_ROAD, "").trim();
        long time = preferences.getLong(KEY_MAP_CURRENT_ROAD_TIME, 0L);
        if (!isUsefulRoadName(road) || time <= 0L
                || System.currentTimeMillis() - time > MAP_ROAD_CACHE_MS) {
            return "";
        }
        if (!preferences.contains(KEY_MAP_CURRENT_ROAD_LATITUDE)
                || !preferences.contains(KEY_MAP_CURRENT_ROAD_LONGITUDE)) {
            return "";
        }
        Location cached = new Location("road-cache");
        cached.setLatitude(Double.longBitsToDouble(preferences.getLong(
                KEY_MAP_CURRENT_ROAD_LATITUDE, Double.doubleToRawLongBits(Double.NaN))));
        cached.setLongitude(Double.longBitsToDouble(preferences.getLong(
                KEY_MAP_CURRENT_ROAD_LONGITUDE, Double.doubleToRawLongBits(Double.NaN))));
        if (Double.isNaN(cached.getLatitude()) || Double.isNaN(cached.getLongitude())
                || current.distanceTo(cached) > MAP_ROAD_CACHE_RADIUS_METERS) {
            return "";
        }
        return road;
    }

    private void refreshCurrentRoadAsync(Location current) {
        if (navigationRoadLookupInFlight || current == null) return;
        SharedPreferences preferences = getPreferences();
        long cachedAt = preferences.getLong(KEY_MAP_CURRENT_ROAD_TIME, 0L);
        if (cachedAt > 0L && System.currentTimeMillis() - cachedAt < MAP_ROAD_REFRESH_MS
                && cachedCurrentRoad(current).length() > 0) {
            return;
        }
        navigationRoadLookupInFlight = true;
        final Location snapshot = new Location(current);
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    String road = reverseGeocodeRoadName(snapshot);
                    if (road.length() > 0) {
                        getPreferences().edit()
                                .putString(KEY_MAP_CURRENT_ROAD, shortInline(road, 36))
                                .putLong(KEY_MAP_CURRENT_ROAD_TIME, System.currentTimeMillis())
                                .putLong(KEY_MAP_CURRENT_ROAD_LATITUDE,
                                        Double.doubleToRawLongBits(snapshot.getLatitude()))
                                .putLong(KEY_MAP_CURRENT_ROAD_LONGITUDE,
                                        Double.doubleToRawLongBits(snapshot.getLongitude()))
                                .apply();
                    }
                } catch (Exception error) {
                    Log.d(TAG, "current road lookup unavailable: " + error.getMessage());
                } finally {
                    navigationRoadLookupInFlight = false;
                }
            }
        }, "NavigationRoadLookup").start();
    }

    private String reverseGeocodeRoadName(Location location) throws Exception {
        if (Geocoder.isPresent()) {
            try {
                List<Address> addresses = new Geocoder(this, Locale.JAPAN)
                        .getFromLocation(location.getLatitude(), location.getLongitude(), 1);
                if (addresses != null && !addresses.isEmpty()) {
                    String road = safe(addresses.get(0).getThoroughfare()).trim();
                    if (isUsefulRoadName(road)) return road;
                }
            } catch (Exception error) {
                Log.d(TAG, "Android road geocoder unavailable: " + error.getMessage());
            }
        }
        String url = "https://nominatim.openstreetmap.org/reverse?format=jsonv2"
                + "&zoom=18&addressdetails=1&lat="
                + String.format(Locale.US, "%.6f", location.getLatitude())
                + "&lon=" + String.format(Locale.US, "%.6f", location.getLongitude());
        JSONObject response = new JSONObject(fetchNavigationText(url));
        JSONObject address = response.optJSONObject("address");
        if (address == null) return "";
        String[] keys = {"road", "pedestrian", "footway", "path", "residential",
                "living_street", "cycleway"};
        for (String key : keys) {
            String road = address.optString(key, "").trim();
            if (isUsefulRoadName(road)) return road;
        }
        return "";
    }

    private boolean isUsefulRoadName(String value) {
        String road = safe(value).trim();
        if (road.length() == 0) return false;
        String compact = road.replaceAll("[\\s縲]", "");
        if (compact.matches("[0-9０-９一二三四五六七八九十]+丁目(?:[0-9０-９一二三四五六七八九十-]*番地?)?")) {
            return false;
        }
        return !compact.matches("[0-9０-９一二三四五六七八九十-]+(番地?|号)?");
    }

    private JSONObject buildRouteHudMetrics(Location current, String routeText,
                                             String maneuverText,
                                             float routeTotalDistance,
                                             float routeTotalDuration, String progressIdentity) {
        JSONObject result = new JSONObject();
        try {
            NavigationGeometryCache geometry=navigationGeometryCache;
            if(geometry==null||!geometry.matches(routeText,maneuverText)){geometry=new NavigationGeometryCache(routeText,maneuverText);navigationGeometryCache=geometry;}
            JSONArray route=geometry.route,maneuvers=geometry.maneuvers;
            if (route.length() < 2 || maneuvers.length() == 0) return result;
            int nearestIndex = 0;
            float nearestDistance = Float.MAX_VALUE;
            for (int index = 0; index < route.length(); index++) {
                JSONArray point = route.optJSONArray(index);
                if (point == null || point.length() < 2) continue;
                float distance = coordinateDistance(current.getLatitude(),
                        current.getLongitude(), point.optDouble(0), point.optDouble(1));
                if (distance < nearestDistance) {
                    nearestDistance = distance;
                    nearestIndex = index;
                }
            }
            if (nearestDistance > 500.0f) return result;
            double candidateProgress = nearestIndex / (double) (route.length() - 1);
            double currentProgress = navigationProgressLatch.accept(progressIdentity,System.currentTimeMillis(),current.getTime(),current.hasAccuracy()?current.getAccuracy():-1,candidateProgress);
            if(!Double.isFinite(currentProgress))return result;
            nearestIndex=(int)Math.round(currentProgress*(route.length()-1));
            ArrayList<JSONObject> future = new ArrayList<JSONObject>();
            String currentRoad = "";
            for (int index = 0; index < maneuvers.length(); index++) {
                JSONObject maneuver = maneuvers.optJSONObject(index);
                if (maneuver == null) continue;
                double progress = maneuver.optDouble("progress", -1.0);
                String roadName = maneuver.optString("name", "").trim();
                if (progress <= currentProgress + 0.002 && roadName.length() > 0) {
                    currentRoad = roadName;
                }
                if (progress <= currentProgress + 0.0005) continue;
                int targetIndex = routeIndexForProgress(route, progress);
                float fromCurrent = nearestDistance
                        + geometry.distance(nearestIndex, targetIndex);
                if (fromCurrent < 8.0f) continue;
                future.add(maneuver);
                if (future.size() >= 2) break;
            }
            if (currentRoad.length() == 0 && maneuvers.length() > 0) {
                JSONObject firstManeuver = maneuvers.optJSONObject(0);
                if (firstManeuver != null) {
                    currentRoad = firstManeuver.optString("name", "").trim();
                }
            }
            if (currentRoad.length() > 0) result.put("currentRoad", currentRoad);
            if (!future.isEmpty()) {
                JSONObject next = future.get(0);
                result.put("maneuverKey",String.valueOf(next.optDouble("progress",-1)));
                String instruction = routeManeuverInstruction(next);
                if (!instruction.isEmpty()) result.put("instruction", instruction);
                int nextIndex = routeIndexForProgress(route,
                        next.optDouble("progress", currentProgress));
                float distance = nearestDistance
                        + geometry.distance(nearestIndex, nextIndex);
                if (distance >= 8.0f) result.put("nextDistance", formatRouteDistance(distance));
                JSONArray targetPoint=route.optJSONArray(nextIndex);if(targetPoint!=null&&targetPoint.length()>=2){result.put("targetLatitude",targetPoint.optDouble(0)).put("targetLongitude",targetPoint.optDouble(1)).put("targetDistanceMetres",coordinateDistance(current.getLatitude(),current.getLongitude(),targetPoint.optDouble(0),targetPoint.optDouble(1)));double segmentBearing=NavigationWalkProgress.routeBearing(route,nearestIndex);if(Double.isFinite(segmentBearing))result.put("routeBearing",segmentBearing);}
                result.put("offRouteMetres",nearestDistance);
            }
            if (future.size() >= 2) {
                JSONObject next = future.get(0);
                JSONObject afterNext = future.get(1);
                String instruction = routeManeuverInstruction(afterNext);
                if (instruction.length() > 0) result.put("afterNextInstruction", instruction);
                int nextIndex = routeIndexForProgress(route,
                        next.optDouble("progress", currentProgress));
                int afterIndex = routeIndexForProgress(route,
                        afterNext.optDouble("progress", currentProgress));
                float afterDistance = geometry.distance(nextIndex, afterIndex);
                if (afterDistance <= 0.0f) {
                    afterDistance = (float) next.optDouble("distance", -1.0);
                }
                if (afterDistance > 0.0f) {
                    result.put("afterNextDistance", formatRouteDistance(afterDistance));
                }
                double afterDuration = next.optDouble("duration", -1.0);
                if (afterDuration <= 0.0 && routeTotalDistance > 0.0f
                        && routeTotalDuration > 0.0f && afterDistance > 0.0f) {
                    afterDuration = routeTotalDuration
                            * (afterDistance / routeTotalDistance);
                }
                if (afterDuration > 0.0) {
                    result.put("afterNextDuration", formatRouteDuration(afterDuration));
                }
            }
            float remainingDistance = nearestDistance
                    + geometry.distance(nearestIndex, route.length() - 1);
            if (remainingDistance > 0.0f) {
                result.put("totalRemainingDistance", formatRouteDistance(remainingDistance));
            }
            double remainingDuration = -1.0;
            if (routeTotalDistance > 0.0f && routeTotalDuration > 0.0f
                    && remainingDistance > 0.0f) {
                remainingDuration = routeTotalDuration
                        * Math.min(1.0, remainingDistance / routeTotalDistance);
                result.put("totalRemainingDuration", formatRouteDuration(remainingDuration)).put("remainingSeconds",remainingDuration);
                long arrivalAt = System.currentTimeMillis()
                        + Math.max(60000L, Math.round(remainingDuration * 1000.0));
                result.put("routeArrival", new SimpleDateFormat("HH:mm'着'", Locale.JAPAN)
                        .format(new Date(arrivalAt)));
            }
        } catch (Exception error) {
            Log.w(TAG, "route HUD metrics failed", error);
        }
        return result;
    }

    private int routeIndexForProgress(JSONArray route, double progress) {
        if (route == null || route.length() <= 1) return 0;
        return Math.max(0, Math.min(route.length() - 1,
                (int) Math.ceil(Math.max(0.0, Math.min(1.0, progress))
                        * (route.length() - 1))));
    }

    private float routeDistanceBetween(JSONArray route, int fromIndex, int toIndex) {
        if (route == null || route.length() < 2) return 0.0f;
        int start = Math.max(0, Math.min(route.length() - 1, fromIndex));
        int end = Math.max(start, Math.min(route.length() - 1, toIndex));
        float distance = 0.0f;
        for (int index = start; index < end; index++) {
            JSONArray from = route.optJSONArray(index);
            JSONArray to = route.optJSONArray(index + 1);
            if (from == null || to == null) continue;
            distance += coordinateDistance(from.optDouble(0), from.optDouble(1),
                    to.optDouble(0), to.optDouble(1));
        }
        return distance;
    }

    private String routeManeuverInstruction(JSONObject maneuver) {
        if (maneuver == null) return "";
        String type = maneuver.optString("type", "").toLowerCase(Locale.US);
        String modifier = maneuver.optString("modifier", "").toLowerCase(Locale.US);
        String name = maneuver.optString("name", "").trim();
        if ("google".equals(type)) return maneuver.optString("instruction", "");
        if ("arrive".equals(type)) return "目的地に到着";
        String action;
        if (modifier.contains("uturn")) action = "Uターン";
        else if (modifier.contains("sharp right")) action = "大きく右へ";
        else if (modifier.contains("sharp left")) action = "大きく左へ";
        else if (modifier.contains("slight right")) action = "斜め右へ";
        else if (modifier.contains("slight left")) action = "斜め左へ";
        else if (modifier.contains("right")) action = "右折";
        else if (modifier.contains("left")) action = "左折";
        else if (modifier.contains("straight")) action = "直進";
        else if (type.contains("roundabout")) action = "ロータリーへ";
        else if (type.contains("merge")) action = "合流";
        else action = "進む";
        if (name.length() == 0) return action;
        if ("右折".equals(action) || "左折".equals(action) || "直進".equals(action)) {
            return name + "を" + action;
        }
        return action + " " + name;
    }

    private String formatRouteDuration(double seconds) {
        long minutes = Math.max(1L, Math.round(seconds / 60.0));
        if (minutes < 60L) return minutes + "分";
        long hours = minutes / 60L;
        long rest = minutes % 60L;
        return rest == 0L ? hours + "時間" : hours + "時間" + rest + "分";
    }

    private String routeNextActionDistance(Location current, String routeText,
                                           String maneuverText) {
        try {
            JSONArray route = new JSONArray(routeText);
            JSONArray maneuvers = new JSONArray(maneuverText);
            if (route.length() < 2 || maneuvers.length() == 0) return "";
            int nearestIndex = 0;
            float nearestDistance = Float.MAX_VALUE;
            for (int index = 0; index < route.length(); index++) {
                JSONArray point = route.optJSONArray(index);
                if (point == null || point.length() < 2) continue;
                float distance = coordinateDistance(current.getLatitude(),
                        current.getLongitude(), point.optDouble(0), point.optDouble(1));
                if (distance < nearestDistance) {
                    nearestDistance = distance;
                    nearestIndex = index;
                }
            }
            if (nearestDistance > 500.0f) return "";
            double currentProgress = nearestIndex / (double) (route.length() - 1);
            for (int index = 0; index < maneuvers.length(); index++) {
                JSONObject maneuver = maneuvers.optJSONObject(index);
                if (maneuver == null) continue;
                double progress = maneuver.optDouble("progress", -1.0);
                if (progress <= currentProgress + 0.0005) continue;
                int targetIndex = Math.max(nearestIndex + 1, Math.min(route.length() - 1,
                        (int) Math.ceil(progress * (route.length() - 1))));
                float distance = nearestDistance;
                for (int routeIndex = nearestIndex; routeIndex < targetIndex; routeIndex++) {
                    JSONArray from = route.optJSONArray(routeIndex);
                    JSONArray to = route.optJSONArray(routeIndex + 1);
                    if (from == null || to == null) continue;
                    distance += coordinateDistance(from.optDouble(0), from.optDouble(1),
                            to.optDouble(0), to.optDouble(1));
                }
                if (distance < 8.0f) continue;
                return formatRouteDistance(distance);
            }
        } catch (Exception error) {
            Log.w(TAG, "next route action distance failed", error);
        }
        return "";
    }

    private float coordinateDistance(double fromLatitude, double fromLongitude,
                                     double toLatitude, double toLongitude) {
        float[] result = new float[1];
        Location.distanceBetween(fromLatitude, fromLongitude,
                toLatitude, toLongitude, result);
        return result[0];
    }

    private String formatRouteDistance(float metres) {
        if (metres >= 1000.0f) {
            float kilometres = metres / 1000.0f;
            return String.format(Locale.JAPAN,
                    kilometres >= 10.0f ? "%.0f km" : "%.1f km", kilometres);
        }
        int rounded = metres >= 100.0f
                ? Math.max(10, Math.round(metres / 10.0f) * 10)
                : Math.max(1, Math.round(metres));
        return rounded + " m";
    }

    private static int boardingIndex(String value){try{return Integer.parseInt(value);}catch(Exception e){return -1;}}
    private JSONObject boardingChoices() throws Exception {MultimodalJourney plan=multimodalJourney;return new JSONObject().put("ok",plan!=null).put("trip",plan==null?"":plan.sessionId).put("choices",plan==null?new JSONArray():plan.boardingChoices());}
    private void showPhoneBoardingChoices(){try{JSONObject response=boardingChoices();final String trip=response.optString("trip");JSONArray choices=response.getJSONArray("choices");if(choices.length()==0){updateStatus("乗車できる区間がありません","現在の経路を確認してください");return;}String[] labels=new String[choices.length()];for(int i=0;i<labels.length;i++)labels[i]=choices.getJSONObject(i).getString("label");new AlertDialog.Builder(this).setTitle("いま乗った電車・バス").setItems(labels,(d,i)->{boolean ok=confirmBoarding(choices.optJSONObject(i).optInt("index",-1),trip);android.widget.Toast.makeText(this,ok?"選択した電車・バスの乗車を反映します":"状態が変わりました。選び直してください",android.widget.Toast.LENGTH_SHORT).show();}).setNegativeButton("戻る",null).show();}catch(Exception e){updateStatus("乗車区間を取得できません","経路を確認してください");}}
    private synchronized boolean confirmBoarding(int index,String trip){MultimodalJourney plan=multimodalJourney;if(isNavigationHudSuppressed()||plan==null||!plan.sessionId.equals(trip)||!plan.board(index))return false;navigationReferenceCache=googleRouteCache;googleRouteGeneration++;googleRouteCache=null;navigationRouteRetryAfterMs=0;noRouteUntil=0;prepareGoogleNavigationRoute(plan.destination,"transit",false);return true;}
    private synchronized boolean advanceMultimodal(String action) {
        MultimodalJourney plan=multimodalJourney;
        if (isNavigationHudSuppressed() || plan==null || !plan.advance(action)) return false;
        navigationReferenceCache=null;
        googleRouteGeneration++; googleRouteCache=null;
        navigationRouteRetryAfterMs=0; noRouteUntil=0;
        prepareGoogleNavigationRoute(plan.destination,"transit",false);
        return true;
    }

    private void decorateSavedNavigation(JSONObject packet)throws Exception{
      String target=packet.optString("routeDestination"),entry=target.equals(selectedEntryDestination)?selectedEntryName:"";JSONObject point=null;JSONObject active=savedNavigationActive();
      if(active!=null){try{JSONObject plan=SavedNavigationRoutes.get(this,active.getString("id"));int index=active.getInt("index");if(plan.getInt("revision")==active.getInt("revision")&&target.equals(active.optString("destination"))&&packet.optString("routeMode").equals(active.optString("mode"))){JSONArray legs=plan.getJSONArray("legs");JSONObject leg=legs.getJSONObject(index);entry=leg.optString("entry");point=leg.getJSONObject("to");String next=index+1<legs.length()?" ／ 次は"+SavedNavigationRoutes.label(legs.getJSONObject(index+1).optString("mode"))+"（完了後に操作）":" ／ 最後の区間";packet.put("savedRouteSummary",plan.getString("name")+" "+(index+1)+"/"+legs.length()+" "+SavedNavigationRoutes.label(leg.getString("mode"))+next);}}catch(Exception changed){packet.put("savedRouteSummary","登録ルートが変更されています。次区間は一覧から選び直してください");}}
      if(point==null){String coords=GoogleNavigationClient.selectedDestinationCoordinates(target);if(!coords.isEmpty())try{point=NavigationStopover.point(target,coords);}catch(Exception ignored){}}
      Location fix=getBestAvailableLocation();boolean near=false;if(point!=null&&fix!=null&&fix.hasAccuracy()&&NavigationTurnFix.fresh(System.currentTimeMillis(),fix.getTime(),fix.getAccuracy())){Location end=new Location(fix);end.setLatitude(point.getDouble("latitude"));end.setLongitude(point.getDouble("longitude"));near=fix.distanceTo(end)<=150;}
      if(active!=null){try{JSONObject plan=SavedNavigationRoutes.get(this,active.getString("id"));if(plan.optInt("revision")==active.optInt("revision")&&target.equals(active.optString("destination"))&&packet.optString("routeMode").equals(active.optString("mode"))){JSONObject leg=plan.getJSONArray("legs").getJSONObject(active.getInt("index"));long elapsed=System.currentTimeMillis()-active.optLong("at");boolean beginning=leg.optString("mode").equals("bicycling")&&elapsed>=0&&elapsed<=120000;JSONObject note=null;try{note=NavigationLandmarks.linked(this,leg.optString("landmarkId"));}catch(Exception unavailable){}packet.put("linkedMemo",NavigationTransitHeading.linked(leg,note,near,beginning));}}catch(Exception changed){packet.put("linkedMemo","");}}
      packet.put("entryNotice",!near?"":entry.isEmpty()?"入口・出口は未確認です":"指定した入口・出口："+entry);
    }
    private final Object savedRouteLock=new Object();private final SavedRouteTicket savedRouteTicket=new SavedRouteTicket();private final NavigationRouteChoices savedRouteChoices=new NavigationRouteChoices();private JSONObject savedRoutePending;private Location savedRouteOrigin;
    private String savedNavigationContext(){return getPreferences().getString(KEY_MAP_ROUTE_DESTINATION,"")+"|"+navigationMode()+"|"+getPreferences().getLong(KEY_MAP_ROUTE_TIME,0)+"|"+isNavigationHudSuppressed()+"|"+getSharedPreferences("loki_navigation_controls",0).getBoolean("avoidStairs",false)+"|"+(multimodalJourney==null?"":multimodalJourney.phase.name());}
    private JSONObject savedTransitRoute(Location origin,String destination,String mode)throws Exception{JSONObject active=savedNavigationActive();if(active==null||!destination.equals(active.optString("destination"))||!mode.equals(active.optString("mode")))return null;JSONObject plan=SavedNavigationRoutes.get(this,active.getString("id"));if(plan.getInt("revision")!=active.getInt("revision"))throw new Exception("登録ルートが更新されています。区間を選び直してください");JSONObject leg=plan.getJSONArray("legs").getJSONObject(active.getInt("index"));JSONArray rows;try{rows=mode.equals("transit")&&NavitimeNavigationClient.enabled(this)?NavitimeNavigationClient.choices(this,origin.getLatitude(),origin.getLongitude(),destination,true):GoogleNavigationClient.routes(this,origin.getLatitude(),origin.getLongitude(),destination,mode,true);}catch(Exception e){throw SavedNavigationRoutes.routeFailure(mode,e);}return SavedNavigationRoutes.filter(rows,leg).getJSONObject(0);}
    private JSONObject savedNavigationActive()throws Exception{android.util.AtomicFile file=ConversationWorkspace.file(this,"saved-navigation-active");if(!file.getBaseFile().exists()&&!new java.io.File(file.getBaseFile()+".bak").exists())return null;JSONObject active=ConversationWorkspace.read(this,"saved-navigation-active");long age=System.currentTimeMillis()-active.getLong("at");return age>=0&&age<=86400000?active:null;}
    private final NavigationRefreshSlot navigationRefreshSlot=new NavigationRefreshSlot();
    private void queueNavigationRefresh(String destination,String mode,long generation){if(!navigationRefreshSlot.offer(destination,mode,generation)){navigationSmoothMetrics.count("refreshCoalesced");return;}healthHandler.postDelayed(()->{NavigationRefreshSlot.Request next=navigationRefreshSlot.take();if(next!=null&&next.generation==googleRouteGeneration&&!isNavigationHudSuppressed())prepareGoogleNavigationRoute(next.destination,next.mode,false);},500);}
    private JSONObject prepareSavedNavigation(String id,int revision,int index)throws Exception{
      final long searchEpoch=navigationSavedSearchEpoch.begin();savedRouteTicket.invalidate();
      JSONObject plan=SavedNavigationRoutes.get(this,id);if(plan.getInt("revision")!=revision)throw new Exception("ルートが更新されています。開き直してください");JSONArray legs=plan.getJSONArray("legs");if(index<0||index>=legs.length())throw new Exception("区間を選び直してください");JSONObject leg=legs.getJSONObject(index);if(!SavedNavigationRoutes.ready(leg))throw new Exception("出発・到着地点を候補から選び、電車・バスの乗降地点を入力してください");
      Location origin=getBestAvailableLocation();if(origin==null||!origin.hasAccuracy()||!NavigationTurnFix.fresh(System.currentTimeMillis(),origin.getTime(),origin.getAccuracy()))throw new Exception("現在地を確認できません。位置情報を確認してください");JSONObject from=leg.getJSONObject("from"),to=leg.getJSONObject("to");Location expected=new Location(origin);expected.setLatitude(from.getDouble("latitude"));expected.setLongitude(from.getDouble("longitude"));if(origin.distanceTo(expected)>300)throw new Exception("指定した区間の出発地点から離れています。現在地に合う区間を選び直してください");
      String context=savedNavigationContext(),label=to.getString("name"),mode=SavedNavigationRoutes.mode(leg);Address destination=new Address(Locale.JAPAN);destination.setLatitude(to.getDouble("latitude"));destination.setLongitude(to.getDouble("longitude"));GoogleNavigationClient.rememberDestination(label,destination);
      JSONArray candidates;long providerStart=System.nanoTime();try{candidates=mode.equals("transit")&&NavitimeNavigationClient.enabled(this)?NavitimeNavigationClient.choices(this,origin.getLatitude(),origin.getLongitude(),label,true):GoogleNavigationClient.routes(this,origin.getLatitude(),origin.getLongitude(),label,mode,true);}finally{navigationSmoothMetrics.mark("searchProvider",providerStart);}
      synchronized(savedRouteLock){try{navigationSavedSearchEpoch.require(searchEpoch);}catch(Exception stale){navigationSmoothMetrics.count("searchDiscarded");throw stale;}JSONArray filtered=SavedNavigationRoutes.filter(candidates,leg);for(int i=0;i<filtered.length();i++)filtered.getJSONObject(i).put("lokiBufferWarning",NavigationCommutePolicy.warning(filtered.getJSONObject(i),leg,System.currentTimeMillis()));JSONObject latest=SavedNavigationRoutes.get(this,id);if(latest.getInt("revision")!=revision||!context.equals(savedNavigationContext()))throw new Exception("検索中にルート・案内状態が変わりました。検索し直してください");
      JSONObject response=savedRouteChoices.publish(label,mode,to.getDouble("latitude")+","+to.getDouble("longitude"),filtered,System.currentTimeMillis());String token=savedRouteTicket.begin(id,revision,index,context,System.currentTimeMillis());savedRoutePending=new JSONObject().put("id",id).put("revision",revision).put("index",index).put("name",plan.getString("name")).put("destination",label).put("mode",mode).put("entry",leg.optString("entry")).put("token",token);savedRouteOrigin=new Location(origin);
      String linkedPreview="";if(!leg.optString("landmarkId").isEmpty()){try{JSONObject note=NavigationLandmarks.linked(this,leg.optString("landmarkId"));linkedPreview=NavigationTransitHeading.linked(leg,note,false,true);}catch(Exception unavailable){linkedPreview="関連メモを確認できません。スマホで関連付けを確認してください。";}}response.put("linkedMemo",linkedPreview);return response.put("token",token).put("id",id).put("revision",revision).put("index",index).put("planName",plan.getString("name")).put("legSummary",(index+1)+". "+SavedNavigationRoutes.label(leg.getString("mode"))+" "+from.getString("name")+" → "+label+(leg.optString("entry").isEmpty()?"\n入口・出口は未指定":"\n指定入口・出口："+leg.optString("entry"))).put("notice",linkedPreview+"\n"+NavigationCommutePolicy.resumeNotice(index)+"\n現在時刻で取り直した候補です。乗降・駐輪・次区間への移行は手動で確認します。");
      }
    }
    private JSONObject commitSavedNavigation(String token,String choice)throws Exception{
      if(savedRoutePending==null||savedRouteOrigin==null)throw new Exception("候補を取り直してください");JSONObject pending=new JSONObject(savedRoutePending.toString()),plan=SavedNavigationRoutes.get(this,pending.getString("id"));savedRouteTicket.check(token,plan.getString("id"),plan.getInt("revision"),pending.getInt("index"),savedNavigationContext(),System.currentTimeMillis());Location fix=getBestAvailableLocation();if(fix==null||!fix.hasAccuracy()||!NavigationTurnFix.fresh(System.currentTimeMillis(),fix.getTime(),fix.getAccuracy())||fix.distanceTo(savedRouteOrigin)>200)throw new Exception("現在地が変わりました。候補を取り直してください");JSONObject to=plan.getJSONArray("legs").getJSONObject(pending.getInt("index")).getJSONObject("to");final JSONObject route=savedRouteChoices.select(choice,pending.getString("destination"),pending.getString("mode"),to.getDouble("latitude")+","+to.getDouble("longitude"),System.currentTimeMillis());JSONObject selectedLeg=plan.getJSONArray("legs").getJSONObject(pending.getInt("index"));String currentBuffer=NavigationCommutePolicy.warning(route,selectedLeg,System.currentTimeMillis());if(currentBuffer.contains("満たしません")&&!route.optString("lokiBufferWarning").contains("満たしません"))throw new Exception("時間が経ち、設定した乗り換え余裕を満たさなくなりました。候補を取り直してください");final String context=savedNavigationContext();savedRouteTicket.claim();CountDownLatch done=new CountDownLatch(1);boolean[] accepted={false};runOnUiThread(()->{try{JSONObject latest=SavedNavigationRoutes.get(this,pending.getString("id"));if(latest.getInt("revision")!=pending.getInt("revision")||!context.equals(savedNavigationContext())||isDestroyed()||isFinishing())return;String mode=pending.getString("mode");getPreferences().edit().putString(KEY_MAP_ROUTE_MODE,mode).commit();if(navigationModeButtons!=null)for(int i=0;i<navigationModeButtons.getChildCount();i++){View v=navigationModeButtons.getChildAt(i);if(mode.equals(v.getTag()))navigationModeButtons.check(v.getId());}
       route.put("lokiSavedLeg",true).put("lokiSavedMode",mode);stagedNavigationRoute=route;stagedNavigationDestination=pending.getString("destination");navigationDestinationInput.setTag(null);navigationDestinationInput.setText(pending.getString("destination"));savedNavigationStarting=true;try{startSelectedGoogleMapsNavigation();}finally{savedNavigationStarting=false;}pending.put("at",System.currentTimeMillis());ConversationWorkspace.write(this,"saved-navigation-active",pending);accepted[0]=true;
      }catch(Exception failed){updateStatus("区間の開始状態を確認してください","現在の案内を確認してください。自動で再送しません。");}finally{done.countDown();}});boolean returned=done.await(3,TimeUnit.SECONDS);return new JSONObject().put("ok",returned&&accepted[0]).put("message",returned&&accepted[0]?"指定区間で開始を要求しました。次の区間へは操作で進みます。":"現在の案内を確認してください。自動で再送しません。");
    }
    private JSONObject handleSavedNavigation(String request)throws Exception{String stage=queryParam(request,"stage");if(stage.equals("timing_probe")){long started=System.nanoTime();return new JSONObject().put("ok",true).put("probe",true).put("navigationTiming",new JSONObject().put("version",1).put("phoneBuildNanos",System.nanoTime()-started));}if(stage.equals("performance"))return new JSONObject().put("ok",true).put("metrics",navigationSmoothMetrics.snapshot()).put("geometryTransfer",navigationDeltaEncoder.stats());if(stage.equals("cues"))return new JSONObject().put("ok",true).put("settings",NavigationExperienceSettings.read(this));if(stage.equals("cue_set")){NavigationExperienceSettings.set(this,queryParam(request,"kind"),Integer.parseInt(queryParam(request,"value")));return new JSONObject().put("ok",true).put("settings",NavigationExperienceSettings.read(this)).put("message","ナビの通知・表示設定を保存しました");}if(stage.equals("question")){JSONObject packet=navigationLastPacket;if(!queryParam(request,"destination").equals(getPreferences().getString(KEY_MAP_ROUTE_DESTINATION,""))||!queryParam(request,"mode").equals(navigationMode())||packet!=null&&!queryParam(request,"destination").equals(packet.optString("routeDestination")))throw new Exception("案内先が変わりました。確認し直してください");return new JSONObject().put("ok",true).put("message",NavigationQuickAnswer.answer(packet,queryParam(request,"kind"),System.currentTimeMillis()));}if(stage.equals("landmarks"))return new JSONObject().put("ok",true).put("items",NavigationLandmarks.summaries(this));if(stage.equals("list")){JSONArray plans=SavedNavigationRoutes.list(this),items=new JSONArray();for(int i=0;i<plans.length();i++){JSONObject p=plans.getJSONObject(i);JSONArray legs=p.getJSONArray("legs"),labels=new JSONArray();for(int k=0;k<legs.length();k++){JSONObject l=legs.getJSONObject(k);labels.put(new JSONObject().put("index",k).put("ready",SavedNavigationRoutes.ready(l)).put("label",(k+1)+". "+SavedNavigationRoutes.label(l.optString("mode"))+"："+l.getJSONObject("from").optString("name")+" → "+l.getJSONObject("to").optString("name")));}items.put(new JSONObject().put("id",p.getString("id")).put("revision",p.getInt("revision")).put("name",p.getString("name")).put("shortcut",p.optString("shortcut","none")).put("legs",labels));}JSONObject active=savedNavigationActive();return new JSONObject().put("ok",true).put("items",items).put("active",active==null?JSONObject.NULL:active);}
      if(stage.equals("retry")){JSONObject active=savedNavigationActive();if(active==null)throw new Exception("開始した登録区間がありません");JSONObject plan=SavedNavigationRoutes.get(this,active.getString("id"));MultimodalJourney journey=multimodalJourney;int index=NavigationCommutePolicy.retryIndex(active,plan,getPreferences().getString(KEY_MAP_ROUTE_DESTINATION,""),navigationMode(),journey==null?"":journey.phase.name());if(!queryParam(request,"id").equals(plan.getString("id"))||!queryParam(request,"revision").equals(String.valueOf(plan.getInt("revision"))))throw new Exception("ルートが変わりました。確認し直してください");navigationControl("pause_guidance");return prepareSavedNavigation(plan.getString("id"),plan.getInt("revision"),index);}
      if(stage.equals("prepare"))return prepareSavedNavigation(queryParam(request,"id"),Integer.parseInt(queryParam(request,"revision")),Integer.parseInt(queryParam(request,"index")));if(stage.equals("commit")){synchronized(savedRouteLock){return commitSavedNavigation(queryParam(request,"token"),queryParam(request,"choice"));}}throw new Exception("操作を確認してください");}
    private void showSavedNavigationPreview(String id,int revision,int index){showSavedNavigationPreview(id,revision,index,false);}
    private void cancelSavedNavigationPreview(){boolean active=!navigationNativeSearchKey.isEmpty()||navigationLoadingDialog!=null&&navigationLoadingDialog.isShowing()||navigationChoicesDialog!=null&&navigationChoicesDialog.isShowing()||navigationConfirmDialog!=null&&navigationConfirmDialog.isShowing();navigationSavedPreviewJob.cancel();navigationSavedSearchEpoch.cancel();navigationSharedChoicesEpoch.cancel();savedRouteTicket.invalidate();navigationSmoothMetrics.count("searchCancelled");if(navigationLoadingDialog!=null)navigationLoadingDialog.dismiss();if(navigationChoicesDialog!=null)navigationChoicesDialog.dismiss();if(navigationConfirmDialog!=null)navigationConfirmDialog.dismiss();navigationLoadingDialog=null;navigationChoicesDialog=null;navigationConfirmDialog=null;navigationNativeSearchKey="";if(active&&!navigationNativeCommitting)updateStatus("候補確認を取り消しました","現在の案内は変更していません");}
    private void expireNativeNavigationPreview(AlertDialog loading,String key){if(navigationLoadingDialog==loading&&loading!=null&&loading.isShowing()&&key.equals(navigationNativeSearchKey)&&!navigationNativeCommitting){cancelSavedNavigationPreview();updateStatus("候補取得が時間切れになりました","接続・検索条件を確認して選び直してください。新しい案内は開始していません");}}
    private void watchNativeNavigationPreview(AlertDialog loading,String key){new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(()->expireNativeNavigationPreview(loading,key),75000L);}

    private void navigationFeedback(Runnable action){long start=System.nanoTime();action.run();android.view.Choreographer.getInstance().postFrameCallback(frame->navigationSmoothMetrics.mark("actionFrame",start));}
    private void showSavedNavigationPreview(String id,int revision,int index,boolean retry){
      if(navigationNativeCommitting){updateStatus("開始要求は送信済みです","現在の案内を確認してください。重複して開始しません。");return;}
      String queryKey=id+"|"+revision+"|"+index+"|"+retry+"|"+savedNavigationContext();if(queryKey.equals(navigationNativeSearchKey)&&navigationLoadingDialog!=null&&navigationLoadingDialog.isShowing()){navigationSmoothMetrics.count("searchDiscarded");return;}cancelSavedNavigationPreview();navigationNativeSearchKey=queryKey;final long started=System.nanoTime();android.app.ProgressDialog loading=new android.app.ProgressDialog(navigationNativeOwner());loading.setMessage("候補を確認中… 選び直すかキャンセルできます。");loading.setIndeterminate(true);loading.setCancelable(true);loading.setOnCancelListener(d->cancelSavedNavigationPreview());loading.show();navigationLoadingDialog=loading;watchNativeNavigationPreview(loading,navigationNativeSearchKey);android.view.Choreographer.getInstance().postFrameCallback(frame->navigationSmoothMetrics.mark("actionFrame",started));
      navigationSavedPreviewJob.submit(()->navigationNativeEnvironment!=null?navigationNativeEnvironment.request.run("saved",id):retry?handleSavedNavigation("GET /navigation_saved?stage=retry&id="+id+"&revision="+revision+" HTTP/1.1"):prepareSavedNavigation(id,revision,index),(ticket,value,error)->runOnUiThread(()->{
       if(!navigationSavedPreviewJob.current(ticket)||isFinishing()||isDestroyed())return;loading.dismiss();if(navigationLoadingDialog==loading)navigationLoadingDialog=null;navigationSmoothMetrics.mark("searchTotal",started);if(error!=null){updateStatus("候補を取得できません","接続・検索条件を確認して選び直してください");SavedNavigationRoutesDialog.error(navigationNativeOwner(),error);return;}
       try{JSONObject response=(JSONObject)value;JSONArray choices=response.getJSONArray("choices");if(choices.length()==0)throw new Exception("経路候補がありません。条件を確認して選び直してください");updateStatus("経路を選んでください","確認するまで新しい案内は開始しません");String[] labels=new String[choices.length()];for(int i=0;i<labels.length;i++)labels[i]=choices.getJSONObject(i).getString("label");navigationChoicesDialog=new AlertDialog.Builder(navigationNativeOwner()).setTitle("指定区間の候補を確認").setItems(labels,(d,k)->{
        if(!navigationSavedPreviewJob.current(ticket))return;java.util.concurrent.atomic.AtomicBoolean once=new java.util.concurrent.atomic.AtomicBoolean();navigationConfirmDialog=new AlertDialog.Builder(navigationNativeOwner()).setTitle("この区間を開始しますか？").setMessage(response.optString("legSummary")+"\n"+choices.optJSONObject(k).optString("review")+"\n"+response.optString("notice")).setPositiveButton("この区間で開始",(a,b)->{
         if(!navigationSavedPreviewJob.current(ticket)||navigationNativeCommitting||!once.compareAndSet(false,true))return;navigationNativeCommitting=true;updateStatus("区間の開始を要求中","重複して送信しません。現在の案内を確認してください。");new Thread(()->{try{JSONObject result;synchronized(savedRouteLock){result=navigationNativeEnvironment!=null?navigationNativeEnvironment.request.run("commit",choices.getJSONObject(k).getString("id")):commitSavedNavigation(response.getString("token"),choices.getJSONObject(k).getString("id"));}runOnUiThread(()->{navigationNativeCommitting=false;updateStatus("登録ルート",result.optString("message"));});}catch(Exception failed){runOnUiThread(()->{navigationNativeCommitting=false;updateStatus("開始結果を確認できません","現在の案内を確認してください。自動で再送しません。");if(!isDestroyed()&&!isFinishing())SavedNavigationRoutesDialog.error(navigationNativeOwner(),failed);});}},"SavedRouteCommit").start();
        }).setNegativeButton("キャンセル",(cancelDialog,cancelButton)->cancelSavedNavigationPreview()).setOnCancelListener(cancelledDialog->cancelSavedNavigationPreview()).show();}).setNegativeButton("キャンセル",(cancelDialog,cancelButton)->cancelSavedNavigationPreview()).setOnCancelListener(cancelledDialog->cancelSavedNavigationPreview()).show();
       }catch(Exception invalid){updateStatus("候補を確認できません","接続・検索条件を確認して選び直してください");SavedNavigationRoutesDialog.error(navigationNativeOwner(),invalid);}
      }));
    }
    private void showMissedSavedNavigation(){try{JSONObject active=savedNavigationActive();if(active==null)throw new Exception("開始した登録区間がありません");JSONObject plan=SavedNavigationRoutes.get(this,active.getString("id"));MultimodalJourney journey=multimodalJourney;int index=NavigationCommutePolicy.retryIndex(active,plan,getPreferences().getString(KEY_MAP_ROUTE_DESTINATION,""),navigationMode(),journey==null?"":journey.phase.name());new AlertDialog.Builder(this).setTitle("乗車前の候補を取り直す").setMessage("現在の案内を一時停止し、登録した交通手段・乗降地点で現在時刻の候補を検索します。選択と開始の確認まで便を切り替えません。残りの区間は、それぞれ利用時に検索します。").setPositiveButton("候補を取り直す",(d,w)->{try{showSavedNavigationPreview(plan.optString("id"),plan.optInt("revision"),index,true);}catch(Exception e){SavedNavigationRoutesDialog.error(this,e);}}).setNegativeButton("戻る",null).show();}catch(Exception e){SavedNavigationRoutesDialog.error(this,e);}}
    private void showNextSavedNavigation(){try{JSONObject active=savedNavigationActive();if(active==null)throw new Exception("開始した登録区間がありません。ルート一覧から選んでください");JSONObject plan=SavedNavigationRoutes.get(this,active.getString("id"));if(plan.getInt("revision")!=active.getInt("revision"))throw new Exception("ルートが更新されています。一覧から選び直してください");int next=active.getInt("index")+1;if(next>=plan.getJSONArray("legs").length())throw new Exception("登録ルートの最後の区間です");new AlertDialog.Builder(this).setTitle("区間の完了を確認").setMessage("降車・駐輪など、現在の区間を終えたことを確認してください。次の区間も現在地・現在時刻で取り直します。").setPositiveButton("完了して次の候補を確認",(d,w)->showSavedNavigationPreview(active.optString("id"),active.optInt("revision"),next)).setNegativeButton("まだ継続する",null).show();}catch(Exception e){SavedNavigationRoutesDialog.error(this,e);}}
    private final NavigationGlassReview glassNavigationReview=new NavigationGlassReview();
    private JSONObject handleGlassNavigationReview(String request)throws Exception{
        String stage=queryParam(request,"stage"),original=getPreferences().getString(KEY_MAP_ROUTE_DESTINATION,""),mode=navigationMode();long routeAt=getPreferences().getLong(KEY_MAP_ROUTE_TIME,0);
        if(isNavigationHudSuppressed()||original.isEmpty()||navigationLastPacket==null||!navigationLastPacket.optBoolean("navigationActive"))throw new Exception("inactive");
        if(stage.equals("places")){
          final long placesRequest=navigationGenericPlacesEpoch.begin();glassNavigationReview.invalidate();String query=queryParam(request,"query"),kind=queryParam(request,"kind");if(kind.equals("recheck"))requireConnectionReview();
          if(kind.equals("avoid_highways")&&!"driving".equals(mode))throw new Exception("driving mode required");
          if(query.isEmpty()||(query.length()>160&&!kind.equals("recheck"))||!queryParam(request,"expectedDestination").equals(original)||!queryParam(request,"mode").equals(mode))throw new Exception("changed");
          String originalPoint=GoogleNavigationClient.selectedDestinationCoordinates(original);if((kind.equals("stopover")||kind.equals("alternative")||kind.equals("recheck")||kind.equals("avoid_highways"))&&originalPoint.isEmpty())throw new Exception("final coordinates missing");
          List<Address> found;if(kind.equals("alternative")||kind.equals("recheck")||kind.equals("avoid_highways")){JSONObject xy=NavigationStopover.point(original,originalPoint);Address current=new Address(Locale.JAPAN);current.setLatitude(xy.getDouble("latitude"));current.setLongitude(xy.getDouble("longitude"));found=java.util.Collections.singletonList(current);}else found=GoogleNavigationClient.enabled(this)?GoogleNavigationClient.searchPlaces(this,query):new android.location.Geocoder(this,Locale.JAPAN).getFromLocationName(query,5);JSONArray rows=new JSONArray();
          if(found!=null)for(Address address:found){if(!address.hasLatitude()||!address.hasLongitude())continue;String name=(kind.equals("alternative")||kind.equals("recheck")||kind.equals("avoid_highways"))?original:query+" / "+(address.getAddressLine(0)==null?query:address.getAddressLine(0));if(name.length()>200)name=name.substring(0,200);rows.put(new JSONObject().put("name",name).put("latitude",address.getLatitude()).put("longitude",address.getLongitude()));}
          if(!original.equals(getPreferences().getString(KEY_MAP_ROUTE_DESTINATION,""))||!mode.equals(navigationMode())||routeAt!=getPreferences().getLong(KEY_MAP_ROUTE_TIME,0))throw new Exception("changed");
          synchronized(glassNavigationReview){navigationGenericPlacesEpoch.require(placesRequest);return glassNavigationReview.begin(kind,original,mode,originalPoint,routeAt,rows,System.currentTimeMillis());}
        }
        String id=queryParam(request,"session");glassNavigationReview.check(id,original,mode,routeAt,System.currentTimeMillis());
        if(stage.equals("routes")){
          JSONObject point;String reviewKind;synchronized(glassNavigationReview){glassNavigationReview.check(id,original,mode,routeAt,System.currentTimeMillis());point=glassNavigationReview.place(queryParam(request,"choice"));reviewKind=glassNavigationReview.kind;}Address address=new Address(Locale.JAPAN);address.setLatitude(point.getDouble("latitude"));address.setLongitude(point.getDouble("longitude"));String label=point.getString("name");if(reviewKind.equals("recheck"))requireConnectionReview();GoogleNavigationClient.rememberDestination(label,address);
          boolean avoidHighways=reviewKind.equals("avoid_highways");JSONObject choices=sharedNavigationRouteChoices(label,mode,reviewKind.equals("alternative")||reviewKind.equals("recheck")||avoidHighways,reviewKind.equals("alternative"),avoidHighways);if(avoidHighways)choices.put("reviewNotice","高速道路を避ける条件で検索しました。経路を確認してから開始してください。");if(reviewKind.equals("recheck"))choices.put("reviewNotice","現在地・現在時刻の便を選び直します。開始を確認するまで現在の経路は切り替えません。");if(reviewKind.equals("alternative"))choices.put("reviewNotice","別の経路の確認要求。目的地は維持します。候補が申告の道を避ける保証はありません。元と同じ経路が含まれる場合もあるため、経路を確認してください。");Location origin=new Location("route-choice-origin");origin.setLatitude(choices.getDouble("originLatitude"));origin.setLongitude(choices.getDouble("originLongitude"));synchronized(glassNavigationReview){glassNavigationReview.check(id,getPreferences().getString(KEY_MAP_ROUTE_DESTINATION,""),navigationMode(),getPreferences().getLong(KEY_MAP_ROUTE_TIME,0),System.currentTimeMillis());glassNavigationReview.latitude=origin.getLatitude();glassNavigationReview.longitude=origin.getLongitude();glassNavigationReview.selected=label;return choices.put("session",id);}
        }
        if(!stage.equals("commit"))throw new Exception("unknown stage");
        synchronized(glassNavigationReview){glassNavigationReview.check(id,original,mode,routeAt,System.currentTimeMillis());
        Location fix=getBestAvailableLocation();if(fix==null||!fix.hasAccuracy()||!NavigationTurnFix.fresh(System.currentTimeMillis(),fix.getTime(),fix.getAccuracy()))throw new Exception("position uncertain");Location baseline=new Location(fix);baseline.setLatitude(glassNavigationReview.latitude);baseline.setLongitude(glassNavigationReview.longitude);if(fix.distanceTo(baseline)>200)throw new Exception("origin moved");
        if(glassNavigationReview.kind.equals("recheck"))requireConnectionReview();
        final JSONObject route=navigationRouteChoices.select(queryParam(request,"choice"),glassNavigationReview.selected,mode,GoogleNavigationClient.selectedDestinationCoordinates(glassNavigationReview.selected),System.currentTimeMillis());
        final String selected=glassNavigationReview.selected,kind=glassNavigationReview.kind,originalPoint=glassNavigationReview.originalPoint;glassNavigationReview.claim();CountDownLatch done=new CountDownLatch(1);final boolean[] accepted={false};
        runOnUiThread(()->{try{
          if(isFinishing()||isDestroyed()||!original.equals(getPreferences().getString(KEY_MAP_ROUTE_DESTINATION,""))||!mode.equals(navigationMode())||routeAt!=getPreferences().getLong(KEY_MAP_ROUTE_TIME,0))return;
          if(kind.equals("stopover"))NavigationStopover.prepare(this,original,originalPoint,selected,GoogleNavigationClient.selectedDestinationCoordinates(selected),mode);
          stagedNavigationRoute=route;stagedNavigationDestination=selected;navigationDestinationInput.setTag(null);navigationDestinationInput.setText(selected);startSelectedGoogleMapsNavigation();accepted[0]=true;
        }catch(Exception failed){updateStatus("変更を開始できません","スマホで目的地と経路を確認してください");}finally{done.countDown();}});
        boolean returned=done.await(3,TimeUnit.SECONDS);return new JSONObject().put("ok",returned&&accepted[0]).put("message",returned&&accepted[0]?"選択経路で開始を要求しました。案内の更新を確認します。":"開始状態をスマホで確認してください。自動で再送しません。");
      }
    }
    private JSONObject performNavigationAction(String request) throws Exception {
        final String action = parseStringQuery(request, "action", "open");
        if(action.matches("review_destination|review_stopover|review_route")){
            final String query=cleanNavigationLabel(parseStringQuery(request,"destination",""));
            final String expectedDestination=parseStringQuery(request,"expectedDestination",""),expectedMode=parseStringQuery(request,"expectedMode","");
            if(expectedDestination.isEmpty()||!expectedDestination.equals(getPreferences().getString(KEY_MAP_ROUTE_DESTINATION,""))||!expectedMode.equals(navigationMode()))return new JSONObject().put("ok",false).put("message","経路が変わっています。最新の案内先を確認してもう一度依頼してください。");
            if(!action.equals("review_route")&&(query.isEmpty()||query.length()>160))return new JSONObject().put("ok",false).put("message","変更先の場所を具体的に教えてください。");
            runOnUiThread(()->{
                if(isFinishing()||isDestroyed())return;
                if(!expectedDestination.equals(getPreferences().getString(KEY_MAP_ROUTE_DESTINATION,""))||!expectedMode.equals(navigationMode())){updateStatus("変更を取り消しました","確認中に案内先が変わりました");return;}
                if(action.equals("review_route")){showNavigationRecovery();return;}
                if(action.equals("review_stopover")){showNavigationStopover(query);return;}
                final String before=navigationDestinationInput.getText().toString(),modeBefore=navigationMode();
                NavigationEntranceDialog.showDestination(this,query,(label,address)->{
                    if(!before.equals(navigationDestinationInput.getText().toString())||!modeBefore.equals(navigationMode())){updateStatus("変更を取り消しました","確認中に目的地または移動手段が変わりました");return;}
                    new AlertDialog.Builder(this).setTitle("目的地の変更を確認").setMessage("変更先："+label+"\nこのあと経路を確認し、開始操作で切り替えます。").setPositiveButton("経路を確認",(d,w)->{
                        if(!before.equals(navigationDestinationInput.getText().toString())||!modeBefore.equals(navigationMode())){updateStatus("変更を取り消しました","目的地または移動手段が変わりました");return;}
                        GoogleNavigationClient.rememberDestination(label,address);stagedNavigationRoute=null;stagedNavigationDestination="";navigationDestinationInput.setTag(null);navigationDestinationInput.setText(label);showSharedNavigationRouteChoices(false);
                    }).setNegativeButton("戻る",null).show();
                });
            });
            return new JSONObject().put("ok",true).put("message","スマホで候補・経路を確認してください。確認画面を開きました。まだ案内先は変更していません。");
        }
        if(action.matches("pause_guidance|resume_guidance|confirm_arrival|reject_arrival|mark_late|undo_board")){try{if(action.equals("undo_board")&&(multimodalJourney==null||!multimodalJourney.sessionId.equals(queryParam(request,"trip"))))throw new Exception("経路が変わりました。乗車確認を開き直してください");return navigationControl(action);}catch(Exception unavailable){return new JSONObject().put("ok",false).put("message",unavailable.getMessage()==null?"ナビの状態を確認してください":unavailable.getMessage());}}
        if ("boarding_choices".equals(action)) return boardingChoices();
        if ("board".equals(action) || "alight".equals(action)) {
            boolean advanced="board".equals(action)?confirmBoarding(boardingIndex(queryParam(request,"leg")),queryParam(request,"trip")):advanceMultimodal(action);
            return new JSONObject().put("ok",advanced).put("message",advanced ? "選択した経路の次の区間を準備中" : "現在の区間では進行できません。経路取得を確認してください。");
        }
        if ("stop".equals(action)) {
            return stopNavigationFromGlass();
        }
        if ("resume".equals(action)) {
            setNavigationHudSuppressed(false);
            return new JSONObject().put("ok", true).put("message", "グラスのナビ表示を再開しました。");
        }
        final String destination = cleanNavigationLabel(parseStringQuery(request, "destination",
                getPreferences().getString(KEY_MAP_ROUTE_DESTINATION, "")));
        final String mode = parseStringQuery(request, "mode", "");
        final boolean avoidTolls = "avoid_tolls".equals(action);
        final CountDownLatch done = new CountDownLatch(1);
        final String[] failure = {""};
        runOnUiThread(new Runnable() {
            @Override public void run() {
                try {
                    Intent intent;
                    if (destination.length() == 0) {
                        intent = getPackageManager().getLaunchIntentForPackage("com.google.android.apps.maps");
                        if (intent == null) throw new IllegalStateException("Googleマップがありません");
                    } else {
                        String uri = "https://www.google.com/maps/dir/?api=1&destination=" + Uri.encode(destination);
                        if (mode.matches("walking|driving|bicycling|transit")) uri += "&travelmode=" + mode;
                        if (avoidTolls) uri = "google.navigation:q=" + Uri.encode(destination) + "&mode=d&avoid=th";
                        intent = new Intent(Intent.ACTION_VIEW, Uri.parse(uri));
                        intent.setPackage("com.google.android.apps.maps");
                        if (mode.matches("walking|driving|bicycling|transit")) {
                            getPreferences().edit().putString(KEY_MAP_ROUTE_MODE, mode).apply();
                        }
                        clearStoredNavigationRoute();
                        getPreferences().edit().putString(KEY_MAP_ROUTE_DESTINATION, destination).apply();
                    }
                    setNavigationHudSuppressed(false);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(intent);
                } catch (Exception error) { failure[0] = error.getMessage(); }
                finally { done.countDown(); }
            }
        });
        if (!done.await(3, TimeUnit.SECONDS)) return new JSONObject().put("ok", false).put("message", "スマホの操作待ちです。");
        return new JSONObject().put("ok", failure[0].length() == 0).put("message", failure[0].length() > 0
                ? failure[0] : avoidTolls && destination.length() > 0
                ? "有料道路・高速道路を避ける条件をGoogleマップへ送りました。スマホで経路を確認してください。"
                : "Googleマップを開きました。スマホで目的地と移動手段を確認してください。");
    }

    private JSONObject spokenNavigationInfo(String request) throws Exception {
        String action = queryParam(request, "action");
        SharedPreferences parking = getSharedPreferences("navigation_temporary_parking", MODE_PRIVATE);
        if ("load_parking".equals(action)) {
            long age = System.currentTimeMillis() - parking.getLong("at", 0);
            boolean available = age >= 0 && age <= 86400000L;
            if (!available && parking.contains("at")) parking.edit().clear().apply();
            return new JSONObject().put("ok", true).put("destination", available ? parking.getString("point", "") : "");
        }
        Location fix = getBestAvailableLocation();
        if (fix == null || !fix.hasAccuracy() || !NavigationTurnFix.fresh(System.currentTimeMillis(), fix.getTime(), fix.getAccuracy()))
            return new JSONObject().put("ok", true).put("message", "スマホの現在地を確認できません。位置情報が更新されてからお試しください。");
        if ("save_parking".equals(action)) {
            boolean saved = parking.edit().putLong("at", System.currentTimeMillis())
                    .putString("point", fix.getLatitude() + "," + fix.getLongitude()).commit();
            return new JSONObject().put("ok", saved).put("message", "現在地を駐車・駐輪した場所として24時間保存しました。");
        }
        if (!"estimate".equals(action)) throw new IllegalArgumentException("unknown action");
        String mode = queryParam(request, "mode");
        String destination = queryParam(request, "destination");
        if (!mode.matches("walking|bicycling|driving|transit") || destination.isEmpty() || destination.length() > 200)
            throw new IllegalArgumentException("invalid route");
        if (destination.matches("[-+0-9.]+,[-+0-9.]+")) {
            if (!FavoriteDestinations.valid("目的地", destination)) throw new IllegalArgumentException("invalid point");
        }
        long arriveBy = parseLongQuery(request, "arriveBy", 0);
        long now = System.currentTimeMillis();
        if (arriveBy != 0 && (arriveBy <= now || arriveBy > now + 86400000L))
            return new JSONObject().put("ok", true).put("message", "到着時刻は今から24時間以内で指定してください。");
        boolean timedTransit = "transit".equals(mode) && arriveBy != 0;
        JSONObject route = GoogleNavigationClient.routes(this, fix.getLatitude(), fix.getLongitude(), destination,
                mode, false, false, timedTransit ? arriveBy : 0).getJSONObject(0);
        double duration = TransitJourney.duration(route.optString("duration"));
        if (duration <= 0 || !Double.isFinite(duration)) throw new IllegalStateException("duration unavailable");
        long durationMinutes = (long) Math.ceil(duration / 60);
        String message = "所要時間は約" + durationMinutes + "分です。";
        if (arriveBy > 0) {
            long departure = arriveBy - durationMinutes * 60000L;
            if (timedTransit) {
                JSONArray legs = route.optJSONArray("legs");
                if (legs != null && legs.length() > 0) {
                    JSONArray steps = legs.getJSONObject(0).optJSONArray("steps");
                    long beforeBoard = 0;
                    if (steps != null) for (int i = 0; i < steps.length(); i++) {
                        JSONObject step = steps.getJSONObject(i);
                        JSONObject details = step.optJSONObject("transitDetails");
                        JSONObject stop = details == null ? null : details.optJSONObject("stopDetails");
                        if (stop != null && stop.has("departureTime")) {
                            departure = java.time.Instant.parse(stop.getString("departureTime")).toEpochMilli() - beforeBoard;
                            break;
                        }
                        beforeBoard += (long) Math.max(0, TransitJourney.duration(step.optString("staticDuration"))) * 1000L;
                    }
                }
            }
            long margin = timedTransit ? 5 * 60000L : 0;
            java.text.SimpleDateFormat clock = new java.text.SimpleDateFormat("H時mm分", Locale.JAPAN);
            message += departure - margin <= now ? "指定の時刻に間に合う余裕がありません。"
                    : (timedTransit ? "乗車前の余裕を5分見て、" : "今の経路から計算すると、")
                      + clock.format(new java.util.Date(departure - margin)) + "までの出発が目安です。";
        }
        return new JSONObject().put("ok", true).put("estimated", true).put("message", message);
    }

    private JSONObject stopNavigationFromGlass() throws Exception {
        NavigationStartAck pending=navigationStartAck;if(pending!=null&&pending.done.getCount()!=0)pending.fail("ナビを停止しました。目的地を選び直してください。");
        glassNavigationReview.invalidate();navigationRouteChoices.clear();stagedNavigationRoute=null;stagedNavigationDestination="";
        NavigationRestState.clear(this);navigationResumingAt=0;
        if(!getPreferences().getString(KEY_MAP_ROUTE_DESTINATION,"").isEmpty())NavigationTripFeedback.finish(this,navigationMode(),System.currentTimeMillis());
        clearStoredNavigationRoute();navigationRouteRetryAfterMs=0;noRouteUntil=0;navigationArrivalPendingAt=0;navigationArrivalPendingDestination="";
        TransitLocationTracker.setNavigationActive(false);setNavigationHudSuppressed(true);
        navigationLastPacket = null;
        navigationCompletedUntil = 0;
        navigationCompletedDestination = "";
        ConversationWorkspace.file(this, "saved-navigation-active").delete();
        runOnUiThread(() -> {
            try {
                Class.forName("com.example.rokidgeminisecretary.SdkPhoneBridge").getMethod("stopAndRelease").invoke(null);
            } catch (ClassNotFoundException manualBuild) {
                // This build uses the Google Maps app for guidance.
            } catch (ReflectiveOperationException failure) {
                updateStatus("ナビリセット", "スマホのSDKナビを終了できませんでした");
            }
        });
        boolean active=MailNotificationService.recentTransitJson().optBoolean("navigationActive",false);
        boolean exitAvailable=MailNotificationService.hasMapsNavigationExitAction();
        boolean stopped=MailNotificationService.navigationListenerConnected() && !active && !exitAvailable;
        if(exitAvailable && MailNotificationService.stopMapsNavigation()) {
            long deadline=android.os.SystemClock.elapsedRealtime()+2000;
            while(MailNotificationService.hasMapsNavigationExitAction()
                    && android.os.SystemClock.elapsedRealtime()<deadline) Thread.sleep(50);
            stopped=!MailNotificationService.hasMapsNavigationExitAction();
        }
        return new JSONObject().put("ok",true).put("lokiNavigationStopped",true).put("suppressed",true)
                .put("navigationStopped",stopped).put("message",stopped
                ? "ナビを停止しました。Googleマップの音声案内も終了しています。"
                : "ロキの案内を停止し、経路を解除しました。Googleマップ側の案内終了は未確認です。続いている場合はスマホで終了してください。");
    }

    private JSONObject buildNavigationHudControlJson(String action) throws Exception {
        String command = action == null ? "toggle" : action.trim().toLowerCase(Locale.US);
        boolean suppressed = isNavigationHudSuppressed();
        if ("hide".equals(command) || "off".equals(command)) {
            suppressed = true;
        } else if ("show".equals(command) || "on".equals(command)) {
            suppressed = false;
        } else {
            suppressed = !suppressed;
        }
        if(suppressed) {
            JSONObject stopResult=stopNavigationFromGlass();
            final String message=stopResult.getString("message");
            runOnUiThread(()->updateStatus("ナビ停止",message));
            return stopResult;
        }
        final boolean resultSuppressed = suppressed;
        setNavigationHudSuppressed(resultSuppressed);
        runOnUiThread(new Runnable() {
            @Override public void run() {
                updateStatus(resultSuppressed ? "ナビHUD停止" : "ナビHUD再開",
                        resultSuppressed
                                ? "グラスからナビ表示を隠しました"
                                : "グラスからナビ表示を再開しました");
            }
        });
        JSONObject result = new JSONObject();
        result.put("ok", true);
        result.put("suppressed", resultSuppressed);
        return result;
    }

    private JSONObject buildRequestedWeatherJson(int dayOffset, String query) throws Exception {
        String place = WeatherPlaceQuery.extract(query);
        if (place.length() == 0) return buildWeatherJson(dayOffset);
        // Named destinations must never fall back to the current-location cache.
        double[] coordinates = geocodeNavigationDestination(place);
        if (coordinates == null) throw new IllegalStateException("指定された場所を確認できません: " + place);
        String url = "https://api.open-meteo.com/v1/forecast?latitude="
                + String.format(Locale.US, "%.5f", coordinates[0]) + "&longitude="
                + String.format(Locale.US, "%.5f", coordinates[1])
                + "&current=temperature_2m,apparent_temperature,weather_code"
                + "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max"
                + "&forecast_days=3&timezone=auto";
        JSONObject response = new JSONObject(fetchText(url));
        JSONObject current = response.getJSONObject("current");
        JSONObject daily = response.getJSONObject("daily");
        int index = Math.max(0, Math.min(2, dayOffset));
        JSONObject forecast = new JSONObject();
        forecast.put("date", daily.getJSONArray("time").getString(index));
        forecast.put("condition", weatherCondition(daily.getJSONArray("weather_code").getInt(index)));
        forecast.put("max", daily.getJSONArray("temperature_2m_max").getDouble(index));
        forecast.put("min", daily.getJSONArray("temperature_2m_min").getDouble(index));
        if (!daily.getJSONArray("precipitation_probability_max").isNull(index)) {
            forecast.put("rain", daily.getJSONArray("precipitation_probability_max").getInt(index));
        }
        JSONObject result = new JSONObject();
        result.put("ok", true);
        result.put("location", place);
        result.put("condition", weatherCondition(current.getInt("weather_code")));
        result.put("temperature", current.getDouble("temperature_2m"));
        result.put("forecast", forecast);
        result.put("dayOffset", index);
        result.put("time", System.currentTimeMillis());
        result.put("source", "Open-Meteo");
        return result;
    }

    private JSONObject buildWeatherJson(int dayOffset) throws Exception {
        SharedPreferences preferences = getPreferences();
        String location = preferences.getString(KEY_WEATHER_LOCATION, "").trim();
        String condition = preferences.getString(KEY_WEATHER_CONDITION, "").trim();
        String temperature = preferences.getString(KEY_WEATHER_TEMPERATURE, "").trim();
        String feelsLike = preferences.getString(KEY_WEATHER_FEELS_LIKE, "").trim();
        long updatedAt = preferences.getLong(KEY_WEATHER_TIME, 0L);
        if (updatedAt == 0L || System.currentTimeMillis() - updatedAt > 600000L) {
            refreshWeatherAsync();
        }
        JSONObject root = new JSONObject();
        root.put("ok", location.length() > 0 && condition.length() > 0 && temperature.length() > 0);
        root.put("location", location);
        root.put("condition", condition);
        root.put("temperature", temperature);
        root.put("feelsLike", feelsLike);
        root.put("time", updatedAt);
        root.put("source", "Open-Meteo");
        JSONArray forecast = new JSONArray(preferences.getString(KEY_WEATHER_FORECAST, "[]"));
        if (dayOffset >= 0 && dayOffset < forecast.length()) {
            JSONObject day = forecast.optJSONObject(dayOffset);
            if (day != null) {
                root.put("forecast", day);
            }
        }
        root.put("dayOffset", dayOffset);
        if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            root.put("error", "location_permission_missing");
        }
        return root;
    }

    private void refreshWeatherAsync() {
        if (weatherRefreshInFlight) {
            return;
        }
        if (!hasLocationPermission()) {
            DailyContextSync.LOG.failed("WEATHER/location", new SecurityException("Location permission missing"));
            return;
        }
        weatherRefreshInFlight = true;
        Log.i(TAG, "weather refresh started");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    refreshWeatherNow();
                } catch (Exception error) {
                    DailyContextSync.LOG.failed("WEATHER", error);
                } finally {
                    weatherRefreshInFlight = false;
                }
            }
        }, "WeatherRefresh").start();
    }

    private void refreshWeatherNow() throws Exception {
        Location location = getBestAvailableLocation();
        if (location == null) {
            throw new IllegalStateException("phone location unavailable");
        }
        String latitude = String.format(Locale.US, "%.5f", location.getLatitude());
        String longitude = String.format(Locale.US, "%.5f", location.getLongitude());
        String url = "https://api.open-meteo.com/v1/forecast?latitude=" + latitude
                + "&longitude=" + longitude
                + "&current=temperature_2m,apparent_temperature,weather_code"
                + "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max"
                + "&forecast_days=3&timezone=auto";
        JSONObject response = new JSONObject(fetchText(url));
        JSONObject current = response.optJSONObject("current");
        if (current == null) {
            throw new IllegalStateException("weather response has no current data");
        }
        double temperature = current.optDouble("temperature_2m", Double.NaN);
        double feelsLike = current.optDouble("apparent_temperature", Double.NaN);
        int weatherCode = current.optInt("weather_code", -1);
        if (Double.isNaN(temperature) || weatherCode < 0) {
            throw new IllegalStateException("weather response is incomplete");
        }
        String place = getPreferences().getString(KEY_WEATHER_LOCATION, "").trim();
        if (place.length() == 0) place = "取得済";
        SharedPreferences.Editor editor = getPreferences().edit()
                .putString(KEY_WEATHER_LOCATION, shortInline(place, 20))
                .putString(KEY_WEATHER_CONDITION, weatherCondition(weatherCode))
                .putString(KEY_WEATHER_TEMPERATURE,
                        String.format(Locale.JAPAN, "%.1f", temperature))
                .putLong(KEY_WEATHER_TIME, System.currentTimeMillis());
        JSONObject daily = response.optJSONObject("daily");
        JSONArray forecast = new JSONArray();
        if (daily != null) {
            JSONArray dates = daily.optJSONArray("time");
            JSONArray codes = daily.optJSONArray("weather_code");
            JSONArray maximums = daily.optJSONArray("temperature_2m_max");
            JSONArray minimums = daily.optJSONArray("temperature_2m_min");
            JSONArray rain = daily.optJSONArray("precipitation_probability_max");
            int count = dates == null ? 0 : Math.min(3, dates.length());
            for (int index = 0; index < count; index++) {
                JSONObject day = new JSONObject();
                int code = codes == null ? -1 : codes.optInt(index, -1);
                day.put("date", dates.optString(index, ""));
                day.put("condition", weatherCondition(code));
                if (maximums != null && !maximums.isNull(index)) {
                    day.put("max", String.format(Locale.JAPAN, "%.1f", maximums.optDouble(index)));
                }
                if (minimums != null && !minimums.isNull(index)) {
                    day.put("min", String.format(Locale.JAPAN, "%.1f", minimums.optDouble(index)));
                }
                if (rain != null && !rain.isNull(index)) {
                    day.put("rain", rain.optInt(index, -1));
                }
                forecast.put(day);
            }
        }
        editor.putString(KEY_WEATHER_FORECAST, forecast.toString());
        if (!Double.isNaN(feelsLike)) {
            editor.putString(KEY_WEATHER_FEELS_LIKE,
                    String.format(Locale.JAPAN, "%.1f", feelsLike));
        } else {
            editor.remove(KEY_WEATHER_FEELS_LIKE);
        }
        editor.apply();
        Log.i(TAG, "weather data cached: " + weatherCondition(weatherCode)
                + " " + String.format(Locale.JAPAN, "%.1f", temperature) + "C");
        String resolvedPlace = readMunicipality(location);
        if (resolvedPlace.length() > 0) {
            getPreferences().edit()
                    .putString(KEY_WEATHER_LOCATION, shortInline(resolvedPlace, 20))
                    .apply();
            Log.i(TAG, "weather municipality resolved");
        }
    }

    private Location getBestAvailableLocation() throws Exception {
        LocationManager manager = (LocationManager) getSystemService(LOCATION_SERVICE);
        if (manager == null) {
            return null;
        }
        Location best = null;
        Location bestWithSpeed = null;
        for (String provider : manager.getProviders(true)) {
            try {
                Location candidate = manager.getLastKnownLocation(provider);
                if (candidate != null && (best == null || candidate.getTime() > best.getTime())) {
                    best = candidate;
                }
                if (candidate != null && candidate.hasSpeed()
                        && (bestWithSpeed == null
                        || candidate.getTime() > bestWithSpeed.getTime())) {
                    bestWithSpeed = candidate;
                }
            } catch (Exception ignored) {
            }
        }
        long now = System.currentTimeMillis();
        if (bestWithSpeed != null && now - bestWithSpeed.getTime() <= 15000L
                && (best == null || best.getTime() - bestWithSpeed.getTime() <= 5000L)) {
            return bestWithSpeed;
        }
        if (best != null && now - best.getTime() <= 900000L) {
            return best;
        }
        if (Build.VERSION.SDK_INT >= 30) {
            String provider = null;
            if (manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                provider = LocationManager.NETWORK_PROVIDER;
            } else if (manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                provider = LocationManager.GPS_PROVIDER;
            }
            if (provider != null) {
                final Location[] result = new Location[1];
                final CountDownLatch latch = new CountDownLatch(1);
                final android.os.CancellationSignal cancellation = new android.os.CancellationSignal();
                manager.getCurrentLocation(provider, cancellation, getMainExecutor(),
                        new java.util.function.Consumer<Location>() {
                            @Override public void accept(Location value) {
                                result[0] = value;
                                latch.countDown();
                            }
                        });
                latch.await(8L, TimeUnit.SECONDS);
                cancellation.cancel();
                if (result[0] != null) {
                    return result[0];
                }
            }
        }
        return best;
    }

    private String readMunicipality(Location location) {
        try {
            if (!Geocoder.isPresent()) {
                return "";
            }
            List<Address> addresses = new Geocoder(this, Locale.JAPAN)
                    .getFromLocation(location.getLatitude(), location.getLongitude(), 1);
            if (addresses == null || addresses.isEmpty()) {
                return "";
            }
            Address address = addresses.get(0);
            String region = safe(address.getAdminArea()).trim();
            String municipality = safe(address.getLocality()).trim();
            if (municipality.length() == 0) {
                municipality = safe(address.getSubAdminArea()).trim();
            }
            if (municipality.length() == 0) {
                municipality = safe(address.getSubLocality()).trim();
            }
            if (region.length() == 0) {
                return municipality;
            }
            if (municipality.length() == 0 || region.equals(municipality)
                    || region.endsWith(municipality)) {
                return region;
            }
            return region + " " + municipality;
        } catch (Exception error) {
            DailyContextSync.LOG.failed("LOCATION/geocode", error);
            return "";
        }
    }

    private String weatherCondition(int code) {
        if (code == 0) return "快晴";
        if (code == 1) return "晴れ";
        if (code == 2) return "晴れ時々曇り";
        if (code == 3) return "曇り";
        if (code == 45 || code == 48) return "霧";
        if (code >= 51 && code <= 57) return "霧雨";
        if (code >= 61 && code <= 67) return "雨";
        if (code >= 71 && code <= 77) return "雪";
        if (code >= 80 && code <= 82) return "にわか雨";
        if (code == 85 || code == 86) return "にわか雪";
        if (code >= 95 && code <= 99) return "雷雨";
        return "天気不明";
    }

    private JSONObject buildHealthJson() throws Exception {
        String savedCompact = getPreferences().getString(KEY_HEALTH_COMPACT, "").trim();
        long savedTime = getPreferences().getLong(KEY_HEALTH_TIME, 0L);
        String today = LocalDate.now(ZoneId.systemDefault()).toString();
        String savedDate = getPreferences().getString(KEY_HEALTH_DATE, "");
        if (!today.equals(savedDate)) {
            savedCompact = "";
            savedTime = 0L;
            getPreferences().edit().remove(KEY_HEALTH_COMPACT).remove(KEY_HEALTH_TIME)
                    .putString(KEY_HEALTH_DATE, today).apply();
        }
        refreshHealthConnectSteps();
        String compact = savedCompact;
        long time = savedTime;
        JSONObject root = new JSONObject();
        root.put("ok", compact.length() > 0);
        root.put("compact", compact);
        root.put("time", time);
        root.put("source", getPreferences().getLong("health_connect_time", 0L) == savedTime
                ? "Health Connect" : "Step Counter / bridge");
        root.put("energy", HealbeSdkReader.preferred(this,HealbeEnergyStore.snapshot(this)));
        root.put("geminiMode",HealthGeminiSettings.mode(this));
        return root;
    }

    private void ensureHealthConnectPermission() {
        if (Build.VERSION.SDK_INT < 34) return;
        String permission = "android.permission.health.READ_STEPS";
        if (checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{permission}, 204);
        }
    }

    private void refreshHealthConnectSteps() {
        if (Build.VERSION.SDK_INT < 34) return;
        String permission = "android.permission.health.READ_STEPS";
        if (checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) return;
        try {
            HealthConnectManager manager = getSystemService(HealthConnectManager.class);
            if (manager == null) return;
            ZoneId zone = ZoneId.systemDefault();
            final String queryDate = LocalDate.now(zone).toString();
            Instant start = LocalDate.parse(queryDate).atStartOfDay(zone).toInstant();
            Instant end = Instant.now();
            TimeInstantRangeFilter range = new TimeInstantRangeFilter.Builder()
                    .setStartTime(start).setEndTime(end).build();
            AggregateRecordsRequest<Long> request = new AggregateRecordsRequest.Builder<Long>(range)
                    .addAggregationType(StepsRecord.STEPS_COUNT_TOTAL).build();
            manager.aggregate(request, getMainExecutor(),
                    new OutcomeReceiver<AggregateRecordsResponse<Long>, HealthConnectException>() {
                        @Override public void onResult(AggregateRecordsResponse<Long> response) {
                            if (!queryDate.equals(LocalDate.now(ZoneId.systemDefault()).toString())) {
                                return;
                            }
                            Long steps = response.get(StepsRecord.STEPS_COUNT_TOTAL);
                            if(steps==null)return;
                            long count = steps.longValue();
                            getPreferences().edit()
                                    .putLong("health_connect_steps",count).putLong("health_connect_sensor_total",getPreferences().getLong("sensor_step_latest",-1)).putString("health_source","Health Connect")
                                    .putString(KEY_HEALTH_COMPACT, "歩数 " + count)
                                    .putLong(KEY_HEALTH_TIME, System.currentTimeMillis())
                                    .putLong("health_connect_time", System.currentTimeMillis())
                                    .putString(KEY_HEALTH_DATE, queryDate).apply();
                        }
                        @Override public void onError(HealthConnectException error) {
                            DailyContextSync.LOG.failed("STEPS/HealthConnect", error);
                        }
                    });
        } catch (Exception error) {
            DailyContextSync.LOG.failed("STEPS/HealthConnect", error);
        }
    }

    private String queryGoBeBridgeHealth() {
        DatagramSocket socket = null;
        try {
            socket = new DatagramSocket();
            socket.setSoTimeout(7500);
            int replyPort = socket.getLocalPort();
            String request = "request=latest;replyPort=" + replyPort + ";source=ROKID_AI";
            byte[] requestBytes = request.getBytes(StandardCharsets.UTF_8);
            DatagramPacket outbound = new DatagramPacket(
                    requestBytes,
                    requestBytes.length,
                    InetAddress.getByName("127.0.0.1"),
                    45455);
            socket.send(outbound);
            byte[] buffer = new byte[2048];
            DatagramPacket inbound = new DatagramPacket(buffer, buffer.length);
            socket.receive(inbound);
            String payload = new String(inbound.getData(), inbound.getOffset(), inbound.getLength(), StandardCharsets.UTF_8);
            return compactGoBePayload(payload);
        } catch (Exception error) {
            Log.d(TAG, "GoBe bridge health unavailable: " + error.getMessage());
            return "";
        } finally {
            if (socket != null) {
                socket.close();
            }
        }
    }

    private String compactGoBePayload(String payload) {
        if (payload == null || payload.trim().length() == 0) {
            return "";
        }
        java.util.LinkedHashMap<String, String> values = new java.util.LinkedHashMap<String, String>();
        for (String part : payload.split("[;&\\n]")) {
            int equals = part.indexOf('=');
            if (equals <= 0) continue;
            values.put(part.substring(0, equals).trim(), part.substring(equals + 1).trim());
        }
        StringBuilder result = new StringBuilder("HEALBE");
        appendHealthPart(result, "水", firstHealthValue(values, "waterStatus", "water"));
        appendHealthPart(result, "E", suffixHealth(values.get("energy"), "kcal"));
        appendHealthPart(result, "歩", values.get("steps"));
        appendHealthPart(result, "HR", suffixHealth(values.get("pulse"), "bpm"));
        appendHealthPart(result, "S", values.get("stress"));
        appendHealthPart(result, "B", suffixHealth(values.get("battery"), "%"));
        String compact = result.toString();
        return "HEALBE".equals(compact) ? "" : shortInline(compact, 90);
    }

    private String firstHealthValue(java.util.Map<String, String> values, String first, String second) {
        String value = values.get(first);
        return value != null && value.length() > 0 ? value : values.get(second);
    }

    private String suffixHealth(String value, String suffix) {
        return value == null || value.trim().length() == 0 ? "" : value.trim() + suffix;
    }

    private JSONObject buildPostHealthResult(String bodyText) throws Exception {
        String compact = compactHealthFromBody(bodyText);
        JSONObject root = new JSONObject();
        if (compact.length() == 0) {
            root.put("ok", false);
            root.put("error", "empty_health");
            return root;
        }
        long now = System.currentTimeMillis();
        getPreferences().edit()
                .putString(KEY_HEALTH_COMPACT, compact)
                .putLong(KEY_HEALTH_TIME, now)
                .apply();
        root.put("ok", true);
        root.put("compact", compact);
        root.put("time", now);
        return root;
    }

    private String compactHealthFromBody(String bodyText) {
        String body = bodyText == null ? "" : bodyText.trim();
        if (body.length() == 0) {
            return "";
        }
        try {
            if (body.startsWith("{")) {
                JSONObject json = new JSONObject(body);
                String compact = json.optString("compact", "").trim();
                if (compact.length() > 0) {
                    return shortInline(compact, 74);
                }
                StringBuilder builder = new StringBuilder("HEALBE");
                appendHealthPart(builder, "歩", json.optString("steps", ""));
                appendHealthPart(builder, "kcal", json.optString("kcal", json.optString("calories", "")));
                appendHealthPart(builder, "水", json.optString("water", json.optString("hydration", "")));
                appendHealthPart(builder, "HR", json.optString("hr", json.optString("heartRate", "")));
                String built = builder.toString().trim();
                return "HEALBE".equals(built) ? "" : shortInline(built, 74);
            }
        } catch (Exception ignored) {
        }
        return shortInline(body, 74);
    }

    private void appendHealthPart(StringBuilder builder, String label, String value) {
        String text = value == null ? "" : value.trim();
        if (text.length() == 0) {
            return;
        }
        builder.append(' ').append(label).append(':').append(text);
    }

    private String shortInline(String value, int max) {
        String text = value == null ? "" : value
                .replace('\n', ' ')
                .replace('\r', ' ')
                .replaceAll("\\s+", " ")
                .trim();
        if (text.length() <= max) {
            return text;
        }
        return text.substring(0, Math.max(0, max - 1)) + "…";
    }

    private JSONObject buildLogResult(String request) throws Exception {
        String message = queryParam(request, "message");
        String kind = queryParam(request, "kind");
        if (message.length() > 0 && isAiLogKind(kind)) {
            addAiLog((kind.length() > 0 ? kind + ": " : "") + message);
            if (isConversationMemoryKind(kind) && !isFailedAnswer(message)) {
                appendConversationMemorySafely(kind, message);
            }
        }
        JSONObject root = new JSONObject();
        root.put("ok", true);
        return root;
    }

    private String queryParam(String request, String key) {
        try {
            int start = request.indexOf(' ');
            int end = request.indexOf(' ', start + 1);
            if (start < 0 || end < 0) return "";
            String path = request.substring(start + 1, end);
            int queryStart = path.indexOf('?');
            if (queryStart < 0) return "";
            String[] parts = path.substring(queryStart + 1).split("&");
            for (String part : parts) {
                int eq = part.indexOf('=');
                String name = eq < 0 ? part : part.substring(0, eq);
                if (key.equals(name)) {
                    String value = eq < 0 ? "" : part.substring(eq + 1);
                    return URLDecoder.decode(value, "UTF-8");
                }
            }
        } catch (Exception ignored) {
        }
        return "";
    }

    private JSONObject buildMailJson() throws Exception {
        JSONObject root = new JSONObject();
        root.put("ok", true);
        root.put("timezone", TimeZone.getDefault().getID());
        root.put("date", DateFormat.format("yyyy-MM-dd", System.currentTimeMillis()).toString());
        root.put("source", "android_notifications");
        root.put("note", "GmailなどのAndroid通知から取得したメール候補です。Gmail APIの未読状態とは一致しません。");
        JSONArray mails = MailNotificationService.recentMailJson();
        root.put("mails", mails);
        root.put("gmailUnread", GmailUnreadReader.read(this));
        return root;
    }

    private JSONObject buildNewsJson(String query) throws Exception {
        String safeQuery = safe(query).trim();
        String feedUrl;
        if (safeQuery.length() > 0) {
            feedUrl = "https://news.google.com/rss/search?q="
                    + URLEncoder.encode(safeQuery, "UTF-8")
                    + "&hl=ja&gl=JP&ceid=JP:ja";
        } else {
            feedUrl = "https://news.google.com/rss?hl=ja&gl=JP&ceid=JP:ja";
        }
        String xml = fetchText(feedUrl);
        JSONArray articles = parseNewsRss(xml, 8);
        JSONObject root = new JSONObject();
        root.put("ok", true);
        root.put("timezone", TimeZone.getDefault().getID());
        root.put("date", DateFormat.format("yyyy-MM-dd HH:mm", System.currentTimeMillis()).toString());
        root.put("source", "Google News RSS");
        root.put("query", safeQuery);
        root.put("articles", articles);
        return root;
    }

    private JSONArray parseNewsRss(String xml, int maxItems) throws Exception {
        JSONArray articles = new JSONArray();
        Matcher matcher = Pattern.compile("<item>(.*?)</item>", Pattern.DOTALL).matcher(safe(xml));
        while (matcher.find() && articles.length() < maxItems) {
            String item = matcher.group(1);
            String title = decodeXml(extractXml(item, "title"));
            String link = decodeXml(extractXml(item, "link"));
            String pubDate = decodeXml(extractXml(item, "pubDate"));
            String source = "";
            int sep = title.lastIndexOf(" - ");
            if (sep > 0 && sep < title.length() - 3) {
                source = title.substring(sep + 3).trim();
                title = title.substring(0, sep).trim();
            }
            JSONObject article = new JSONObject();
            article.put("title", shortText(title, 90));
            article.put("source", shortText(source, 30));
            article.put("published", shortText(pubDate, 40));
            article.put("link", shortText(link, 180));
            articles.put(article);
        }
        return articles;
    }

    private String extractXml(String text, String tag) {
        Matcher matcher = Pattern.compile("<" + tag + "[^>]*>(.*?)</" + tag + ">",
                Pattern.DOTALL).matcher(safe(text));
        if (!matcher.find()) {
            return "";
        }
        return matcher.group(1).replaceAll("<!\\[CDATA\\[(.*?)\\]\\]>", "$1").trim();
    }

    private String decodeXml(String value) {
        return safe(value)
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&apos;", "'");
    }

    private String fetchText(String urlText) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(urlText).openConnection();
        connection.setConnectTimeout(7000);
        connection.setReadTimeout(7000);
        connection.setRequestProperty("User-Agent", "RokidSecretary/1.0");
        int code = connection.getResponseCode();
        InputStream stream = code >= 200 && code < 300
                ? connection.getInputStream() : connection.getErrorStream();
        BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8));
        StringBuilder builder = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            builder.append(line).append('\n');
        }
        reader.close();
        connection.disconnect();
        if (code < 200 || code >= 300) {
            throw new IllegalStateException("news fetch failed: " + code);
        }
        return builder.toString();
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    private static String shortText(String value, int max) {
        String text = safe(value)
                .replace('\n', ' ')
                .replace('\r', ' ')
                .replaceAll("\\s+", " ")
                .trim();
        if (text.length() <= max) {
            return text;
        }
        return text.substring(0, max) + "…";
    }

    private int parseIntQuery(String request, String key, int fallback) {
        try {
            if (request == null) {
                return fallback;
            }
            int pathStart = request.indexOf(' ');
            int pathEnd = request.indexOf(' ', pathStart + 1);
            if (pathStart < 0 || pathEnd <= pathStart) {
                return fallback;
            }
            String path = request.substring(pathStart + 1, pathEnd);
            int queryIndex = path.indexOf('?');
            if (queryIndex < 0) {
                return fallback;
            }
            String[] pairs = path.substring(queryIndex + 1).split("&");
            for (String pair : pairs) {
                int eq = pair.indexOf('=');
                if (eq <= 0) {
                    continue;
                }
                String name = URLDecoder.decode(pair.substring(0, eq), "UTF-8");
                if (key.equals(name)) {
                    return Integer.parseInt(URLDecoder.decode(pair.substring(eq + 1), "UTF-8"));
                }
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }

    private long parseLongQuery(String request, String key, long fallback) {
        try {
            String value = parseStringQuery(request, key, "");
            return value.length() == 0 ? fallback : Long.parseLong(value);
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private String parseStringQuery(String request, String key, String fallback) {
        try {
            if (request == null) {
                return fallback;
            }
            int pathStart = request.indexOf(' ');
            int pathEnd = request.indexOf(' ', pathStart + 1);
            if (pathStart < 0 || pathEnd <= pathStart) {
                return fallback;
            }
            String path = request.substring(pathStart + 1, pathEnd);
            int queryIndex = path.indexOf('?');
            if (queryIndex < 0) {
                return fallback;
            }
            String[] pairs = path.substring(queryIndex + 1).split("&");
            for (String pair : pairs) {
                int eq = pair.indexOf('=');
                if (eq <= 0) {
                    continue;
                }
                String name = URLDecoder.decode(pair.substring(0, eq), "UTF-8");
                if (key.equals(name)) {
                    return URLDecoder.decode(pair.substring(eq + 1), "UTF-8");
                }
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }

    private long startOfTodayMillis() {
        return startOfDayOffsetMillis(0);
    }

    private long startOfDayOffsetMillis(int offsetDays) {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, offsetDays);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    private long endOfTodayMillis() {
        return endOfDayOffsetMillis(0);
    }

    private long endOfDayOffsetMillis(int offsetDays) {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, offsetDays);
        cal.set(Calendar.HOUR_OF_DAY, 23);
        cal.set(Calendar.MINUTE, 59);
        cal.set(Calendar.SECOND, 59);
        cal.set(Calendar.MILLISECOND, 999);
        return cal.getTimeInMillis();
    }

    private String getWifiIp() { return LocalShareNetwork.address(this); }

    private void updateStatus(String title, String message) {
        status.setText(title);
        details.setText(message + " / MAILで通知アクセス設定");
        refreshLogs();
    }

    private void refreshGlassStateView() {
        if (glassStateView == null) {
            return;
        }
        String state;
        String message;
        long waitUntil;
        synchronized (MainActivity.class) {
            state = glassRuntimeState;
            message = glassRuntimeMessage;
            waitUntil = glassWaitUntilMs;
        }
        long remainingSeconds = Math.max(0L,
                (Math.max(0L, waitUntil - System.currentTimeMillis()) + 999L) / 1000L);
        if ("WAIT".equals(state) && waitUntil > 0L && remainingSeconds == 0L) {
            glassStateView.setText("グラス: READY");
            glassStateView.setTextColor(Color.rgb(30, 130, 30));
        } else if ("WAIT".equals(state)) {
            glassStateView.setText("グラス: WAIT " + remainingSeconds + "秒"
                    + (message.length() == 0 ? "" : " / " + message));
            glassStateView.setTextColor(Color.rgb(180, 110, 0));
        } else if ("THINKING".equals(state)) {
            glassStateView.setText("グラス: 回答生成中"
                    + (message.length() == 0 ? "" : " / " + message));
            glassStateView.setTextColor(Color.rgb(30, 90, 160));
        } else if ("ERROR".equals(state)) {
            glassStateView.setText("グラス: エラー"
                    + (message.length() == 0 ? "" : " / " + message));
            glassStateView.setTextColor(Color.rgb(180, 30, 30));
        } else if ("READY".equals(state)) {
            glassStateView.setText("グラス: READY");
            glassStateView.setTextColor(Color.rgb(30, 130, 30));
        } else {
            glassStateView.setText("グラス: 接続待ち");
            glassStateView.setTextColor(Color.DKGRAY);
        }
    }

    private SharedPreferences getPreferences() {
        return getSharedPreferences(PREFS, MODE_PRIVATE);
    }

    public static void addLog(String message) {
        addAiLog(message);
    }

    public static void addAiLog(String message) {
        String time = new SimpleDateFormat("HH:mm:ss", Locale.JAPAN).format(new Date());
        String safeMessage = message == null ? "" : message;
        if (safeMessage.length() > MAX_LOG_ENTRY_CHARS) {
            safeMessage = safeMessage.substring(0, MAX_LOG_ENTRY_CHARS) + "\n…";
        }
        synchronized (LOGS) {
            LOGS.add(0, time + " " + safeMessage);
            while (LOGS.size() > MAX_LOGS) {
                LOGS.remove(LOGS.size() - 1);
            }
        }
        final MainActivity activity = activeActivity;
        if (activity != null) {
            activity.runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    activity.refreshLogs();
                }
            });
        }
    }

    private void restoreRecentConversationLogs() {
        synchronized (LOGS) {
            if (!LOGS.isEmpty()) {
                return;
            }
            ArrayList<JSONObject> entries = readConversationMemory();
            SimpleDateFormat timeFormat = new SimpleDateFormat("MM/dd HH:mm:ss", Locale.JAPAN);
            for (int i = entries.size() - 1; i >= 0 && LOGS.size() < MAX_LOGS; i--) {
                JSONObject entry = entries.get(i);
                long time = entry.optLong("time", 0L);
                String prefix = time > 0L ? timeFormat.format(new Date(time)) : "--/-- --:--:--";
                LOGS.add(prefix + " " + entry.optString("kind", "") + ": "
                        + entry.optString("message", ""));
            }
        }
    }

    private void clearConversationLogs() {
        synchronized (LOGS) {
            LOGS.clear();
        }
        synchronized (MEMORY_LOCK) {
            File file = conversationMemoryFile();
            if (file.exists() && !file.delete()) {
                Log.w(TAG, "conversation memory file could not be deleted");
            }
            File archive = conversationMemoryArchiveFile();
            if (archive.exists() && !archive.delete()) {
                Log.w(TAG, "conversation memory archive could not be deleted");
            }
        }
        refreshLogs();
    }

    private GeneratedImagePanel generatedImagePanel;
    private GeneratedVideoPanel generatedVideoPanel;
    private Button inboxButton;
    private boolean inboxSummaryBusy;
    private long inboxSummaryAt;
    void composeLocalReview(String text){
        if(imageComposer!=null&&(imageComposer.attached()||imageComposer.busy())){updateStatus("添付を保護しました","添付の準備完了・取り外し後に操作してください");return;}
        String before=commandInput.getText().toString();long revision=conversationDraftRevision;
        new AlertDialog.Builder(this).setTitle("会話入力へ戻す").setMessage(text+"\n入力中の本文を置き換えます。送信はしません。").setPositiveButton("入力へ",(d,w)->{if(revision!=conversationDraftRevision||!before.equals(commandInput.getText().toString())||(imageComposer!=null&&(imageComposer.attached()||imageComposer.busy()))){updateStatus("入力を保持しました","確認中に本文・添付が変わりました");return;}commandInput.setText(text);nativeConversationRequestId="";imageReferenceDraftKey="";imageReferenceDraftPrefix="";recoveryNeedsConfirm=true;commandInput.requestFocus();}).setNegativeButton("戻る",null).show();
    }
    void composeInboxResume(String id){
        if(!id.matches("[a-f0-9-]{36}"))return;
        if(imageComposer!=null&&imageComposer.attached()){updateStatus("送信前の添付があります","添付を外してから保留案件を選んでください");return;}
        String text="受信箱の案件ID:"+id+" を登録して";
        Runnable fill=()->{commandInput.setText(text);commandInput.requestFocus();updateStatus("案件を会話欄へ戻しました","送信後に登録内容を確認します。まだ送信・登録していません。");};
        if(commandInput.length()>0&&!commandInput.getText().toString().equals(text))new AlertDialog.Builder(this).setMessage("入力中の文章を、保留案件の確認依頼へ置き換えますか？").setPositiveButton("置き換える",(d,w)->fill.run()).setNegativeButton("戻る",null).show();else fill.run();
    }
    void refreshInboxSummaryNow(){inboxSummaryAt=0;refreshInboxSummary();}
    private void refreshInboxSummary(){
        if(inboxButton==null||inboxSummaryBusy||System.currentTimeMillis()-inboxSummaryAt<15000L)return;
        inboxSummaryBusy=true;inboxSummaryAt=System.currentTimeMillis();
        new Thread(()->{String label="秘書の受信箱（読み込み失敗・再確認）";
            try{JSONArray all=SecretaryInbox.list(this).getJSONArray("items");int pending=0,uncertain=0,review=0;
                for(int i=0;i<all.length();i++){JSONObject item=all.getJSONObject(i);if("pending".equals(item.optString("state")))pending++;if("needs_check".equals(item.optString("displayStage")))uncertain++;if("review_wait".equals(item.optString("displayStage")))review++;}
                label="秘書の受信箱：未完了 "+pending+"件"+(review>0?"・確認待ち "+review+"件":"")+(uncertain>0?"・結果要確認 "+uncertain+"件":"");
            }catch(Exception unavailable){}
            final String text=label;runOnUiThread(()->{inboxSummaryBusy=false;if(!isFinishing()&&!isDestroyed())inboxButton.setText(text);});
        },"InboxSummary").start();
    }
    void beginRecentCorrection(){try{JSONObject state=ConversationWorkspace.snapshot(this);JSONObject candidate=CorrectionDraft.select(state.optBoolean("connected")?state.optJSONObject("recognition"):null,new JSONArray(getSharedPreferences("loki_web_console",0).getString("outbox","[]")),System.currentTimeMillis());if(!candidate.optBoolean("available")){updateStatus("訂正対象がありません","15分以内の認識文・送信本文を確認できません。送信控えから対象を選んでください");return;}if(imageComposer!=null&&(imageComposer.attached()||imageComposer.busy())){updateStatus("添付を保護しました","添付のある依頼は送信控えから復元してください。現在の入力は変更していません");return;}String before=commandInput.getText().toString();long revision=conversationDraftRevision;String text=candidate.getString("text");new AlertDialog.Builder(this).setTitle("直近の入力を訂正").setMessage(candidate.getString("source")+"\n"+text+"\n入力欄へ戻します。過去の回答・登録を取り消す操作ではありません。まだ送信しません。").setPositiveButton("入力欄へ戻す",(dialog,which)->{if(revision!=conversationDraftRevision||!before.equals(commandInput.getText().toString())||(imageComposer!=null&&(imageComposer.attached()||imageComposer.busy()))){updateStatus("復元を止めました","確認中に本文・添付が変わりました。入力は残しています");return;}commandInput.setText(text);nativeConversationRequestId="";imageReferenceDraftKey="";imageReferenceDraftPrefix="";recoveryNeedsConfirm=true;commandInput.requestFocus();updateStatus("訂正用に戻しました","本文のみ復元しました。内容を修正して送信してください");}).setNegativeButton("閉じる",null).show();}catch(Exception error){updateStatus("訂正対象を確認できません","送信・履歴の変更はしていません");}}

    private void updateDeviceTuning(){if(!DeviceTuning.prefs(this).getBoolean("enabled",false)){DeviceTuning.tick(this,false,false);return;}try{JSONObject state=MeetingControl.status(this).getJSONObject("state");if(state.optBoolean("recording")&&!state.optBoolean("connected"))return;boolean meeting=state.optBoolean("connected")&&state.optBoolean("recording");boolean navigation=MailNotificationService.recentTransitJson().optBoolean("navigationActive")||confirmedSharedUntil>System.currentTimeMillis()&&!confirmedSharedDestination.isEmpty();DeviceTuning.tick(this,meeting,navigation);}catch(Exception ignored){}}

    private void refreshComposerReceipts(){updateDeviceTuning();if(composerReceipts==null)return;String value;try{value=ComposerReceiptSummary.describe(new JSONArray(getSharedPreferences("loki_web_console",0).getString("outbox","[]")));String waiting=ConversationWait.latest(this);if(!waiting.isEmpty())value+="\n待ち状況："+waiting;}catch(Exception e){value="送信記録を取得できません。自動再送はしていません";}if(!android.text.TextUtils.equals(composerReceipts.getText(),value))composerReceipts.setText(value);}
    private void refreshLogs() {
        refreshComposerReceipts();
        refreshInboxSummary();
        if(imageReferencePanel!=null)imageReferencePanel.refresh();
        if(generatedImagePanel!=null)generatedImagePanel.refresh();
        if(generatedVideoPanel!=null)generatedVideoPanel.refresh();
        if (logView == null) return;
        StringBuilder builder = new StringBuilder();
        builder.append("会話ログ（新しい順）\n");
        synchronized (LOGS) {
            if (LOGS.isEmpty()) {
                builder.append("まだログはありません。");
            } else {
                int count = LOGS.size();
                for (int i = 0; i < count; i++) {
                    builder.append(LOGS.get(i)).append('\n');
                }
            }
        }
        String text=builder.toString();
        if(!android.text.TextUtils.equals(logView.getText(),text)) {
            int previousY=logScroll==null?0:logScroll.getScrollY(),previousHeight=logView.getHeight();
            logView.setText(text);
            if(logScroll!=null)logScroll.post(()->logScroll.scrollTo(0,previousY==0?0:Math.max(0,previousY+logView.getHeight()-previousHeight)));
        }
    }

    private boolean isAiLogKind(String kind) {
        return "システム通知".equals(kind) || "ユーザー".equals(kind)
                || "ユーザー音声".equals(kind)
                || "Gemini".equals(kind)
                || "直接回答".equals(kind)
                || "カスタム指示".equals(kind)
                || "操作".equals(kind);
    }

    private static final class NavigationRouteData {
        static final NavigationRouteData EMPTY = new NavigationRouteData(
                new JSONArray(), new JSONArray(), -1.0, -1.0);
        final JSONArray route;
        final JSONArray maneuvers;
        final double distanceMeters;
        final double durationSeconds;

        NavigationRouteData(JSONArray route, JSONArray maneuvers,
                            double distanceMeters, double durationSeconds) {
            this.route = route == null ? new JSONArray() : route;
            this.maneuvers = maneuvers == null ? new JSONArray() : maneuvers;
            this.distanceMeters = distanceMeters;
            this.durationSeconds = durationSeconds;
        }
    }
}
