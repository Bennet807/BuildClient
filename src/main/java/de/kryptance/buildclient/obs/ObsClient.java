package de.kryptance.buildclient.obs;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import de.kryptance.buildclient.BuildClient;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Talks to OBS on this computer through its built-in WebSocket server (protocol version 5).
 * Port and password are read from the settings file of OBS itself. Both stay on this computer.
 */
final class ObsClient {

    enum State {
        NO_OBS, SERVER_OFF, NOT_RUNNING, WRONG_PASSWORD, CONNECTING, CONNECTED
    }

    /** Result of a request. The comment is OBS's own explanation if it failed. */
    record Reply(boolean ok, int code, String comment, JsonObject data) {
    }

    private static final Gson GSON = new Gson();

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final Map<String, Consumer<Reply>> waiting = new ConcurrentHashMap<>();
    private final AtomicInteger nextId = new AtomicInteger();
    /** WebSocket allows only one send at a time, so each one waits for the one before. */
    private CompletableFuture<?> sending = CompletableFuture.completedFuture(null);

    private volatile WebSocket socket;
    private volatile long connectingSince;
    volatile State state = State.NOT_RUNNING;

    // What OBS told us last
    volatile boolean recording;
    volatile boolean paused;
    volatile String time = "00:00:00";
    volatile boolean buffering;
    volatile boolean droppingFrames;
    volatile double freeGigabytes = -1;
    /** Set when the recording ended without this client asking. Read and reset by {@link Obs}. */
    volatile boolean stoppedOutside;
    private volatile long stopAskedAt;
    volatile String scene = "";
    volatile List<String> scenes = List.of();
    private long lastSkipped = -1;
    private long lastTotal;

    private static Path configFile() {
        String custom = System.getProperty("buildclient.obsConfig");
        if (custom != null) {
            return Path.of(custom);
        }
        String appData = System.getenv("APPDATA");
        return appData == null ? null : Path.of(appData, "obs-studio", "plugin_config", "obs-websocket", "config.json");
    }

    boolean connected() {
        return state == State.CONNECTED;
    }

    /** Safe to call again and again. Does nothing while connected or connecting. */
    void connect() {
        if (state == State.CONNECTING && System.currentTimeMillis() - connectingSince > 10_000) {
            // Something answered on this port, but it is not OBS.
            disconnect();
        }
        if (state == State.CONNECTED || state == State.CONNECTING) {
            return;
        }
        Path file = configFile();
        if (file == null || !Files.exists(file)) {
            state = State.NO_OBS;
            return;
        }
        String password;
        int port;
        try {
            JsonObject config = GSON.fromJson(Files.readString(file), JsonObject.class);
            if (!config.has("server_enabled") || !config.get("server_enabled").getAsBoolean()) {
                state = State.SERVER_OFF;
                return;
            }
            port = config.has("server_port") ? config.get("server_port").getAsInt() : 4455;
            password = config.has("server_password") ? config.get("server_password").getAsString() : "";
        } catch (Exception e) {
            // No details in the log, the file contains the password.
            BuildClient.LOGGER.warn("Could not read the OBS connection settings ({})", e.getClass().getSimpleName());
            state = State.NO_OBS;
            return;
        }
        state = State.CONNECTING;
        connectingSince = System.currentTimeMillis();
        http.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(3)).subprotocols("obswebsocket.json")
                .buildAsync(URI.create("ws://127.0.0.1:" + port), new Listener(password))
                .whenComplete((opened, error) -> {
                    if (error != null && state == State.CONNECTING) {
                        state = State.NOT_RUNNING;
                    }
                });
    }

    void disconnect() {
        WebSocket old = socket;
        closed(State.NOT_RUNNING);
        if (old != null) {
            old.abort();
        }
    }

    private void closed(State newState) {
        socket = null;
        state = newState;
        recording = false;
        paused = false;
        buffering = false;
        droppingFrames = false;
        lastSkipped = -1;
        waiting.clear();
    }

    private synchronized void send(int op, JsonObject data) {
        WebSocket target = socket;
        if (target == null) {
            return;
        }
        JsonObject message = new JsonObject();
        message.addProperty("op", op);
        message.add("d", data);
        String text = GSON.toJson(message);
        sending = sending.handle((r, e) -> null).thenCompose(r -> target.sendText(text, true));
    }

    /** Waits until everything is sent, at most one second. */
    void flush() {
        CompletableFuture<?> last;
        synchronized (this) {
            last = sending;
        }
        try {
            last.get(1, java.util.concurrent.TimeUnit.SECONDS);
        } catch (Exception e) {
            BuildClient.LOGGER.warn("OBS did not answer in time");
        }
    }

    void request(String type, JsonObject data, Consumer<Reply> then) {
        if ("StopRecord".equals(type)) {
            stopAskedAt = System.currentTimeMillis();
        }
        if (!connected()) {
            return;
        }
        String id = String.valueOf(nextId.incrementAndGet());
        waiting.put(id, then);
        JsonObject request = new JsonObject();
        request.addProperty("requestType", type);
        request.addProperty("requestId", id);
        if (data != null) {
            request.add("requestData", data);
        }
        send(6, request);
    }

    /** Asks OBS for its current state. Called about once a second. */
    void refresh() {
        request("GetRecordStatus", null, r -> {
            if (r.ok) {
                boolean active = r.data.get("outputActive").getAsBoolean();
                if (recording && !active && System.currentTimeMillis() - stopAskedAt > 5000) {
                    stoppedOutside = true;
                }
                recording = active;
                paused = r.data.get("outputPaused").getAsBoolean();
                time = r.data.get("outputTimecode").getAsString().replaceAll("\\..*$", "");
            }
        });
        // Fails while the replay buffer is switched off in the OBS settings.
        request("GetReplayBufferStatus", null, r -> buffering = r.ok && r.data.get("outputActive").getAsBoolean());
        request("GetStats", null, r -> {
            if (r.ok) {
                long skipped = r.data.get("outputSkippedFrames").getAsLong() + r.data.get("renderSkippedFrames").getAsLong();
                long total = r.data.get("outputTotalFrames").getAsLong();
                droppingFrames = recording && lastSkipped >= 0 && total > lastTotal && (skipped - lastSkipped) * 50 > total - lastTotal;
                lastSkipped = skipped;
                lastTotal = total;
                freeGigabytes = r.data.get("availableDiskSpace").getAsDouble() / 1024;
            }
        });
        request("GetSceneList", null, r -> {
            if (r.ok) {
                List<String> names = new ArrayList<>();
                // OBS sends the list from bottom to top.
                r.data.getAsJsonArray("scenes").forEach(s -> names.addFirst(s.getAsJsonObject().get("sceneName").getAsString()));
                scenes = List.copyOf(names);
                scene = r.data.get("currentProgramSceneName").getAsString();
            }
        });
    }

    private static String sha256(String text) throws Exception {
        return Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
    }

    private final class Listener implements WebSocket.Listener {

        private final String password;
        private final StringBuilder text = new StringBuilder();

        Listener(String password) {
            this.password = password;
        }

        @Override
        public void onOpen(WebSocket opened) {
            if (state != State.CONNECTING) {
                // Switched off in the meantime.
                opened.abort();
                return;
            }
            socket = opened;
            opened.request(1);
        }

        @Override
        public CompletionStage<?> onText(WebSocket from, CharSequence part, boolean last) {
            text.append(part);
            if (last) {
                String message = text.toString();
                text.setLength(0);
                try {
                    handle(GSON.fromJson(message, JsonObject.class));
                } catch (Exception e) {
                    BuildClient.LOGGER.error("Unexpected message from OBS", e);
                }
            }
            from.request(1);
            return null;
        }

        private void handle(JsonObject message) throws Exception {
            JsonObject d = message.getAsJsonObject("d");
            switch (message.get("op").getAsInt()) {
                case 0 -> {
                    JsonObject identify = new JsonObject();
                    identify.addProperty("rpcVersion", 1);
                    identify.addProperty("eventSubscriptions", 0);
                    if (d.has("authentication")) {
                        JsonObject auth = d.getAsJsonObject("authentication");
                        String secret = sha256(password + auth.get("salt").getAsString());
                        identify.addProperty("authentication", sha256(secret + auth.get("challenge").getAsString()));
                    }
                    send(1, identify);
                }
                case 2 -> state = State.CONNECTED;
                case 7 -> {
                    Consumer<Reply> then = waiting.remove(d.get("requestId").getAsString());
                    JsonObject status = d.getAsJsonObject("requestStatus");
                    if (then != null) {
                        then.accept(new Reply(status.get("result").getAsBoolean(), status.get("code").getAsInt(),
                                status.has("comment") ? status.get("comment").getAsString() : "",
                                d.has("responseData") && d.get("responseData").isJsonObject() ? d.getAsJsonObject("responseData") : new JsonObject()));
                    }
                }
                default -> {
                }
            }
        }

        @Override
        public CompletionStage<?> onClose(WebSocket from, int code, String reason) {
            if (from == socket) {
                closed(code == 4009 ? State.WRONG_PASSWORD : State.NOT_RUNNING);
            }
            return null;
        }

        @Override
        public void onError(WebSocket from, Throwable error) {
            if (from == socket) {
                closed(State.NOT_RUNNING);
            }
        }
    }
}
