package com.hippocampus.ai.evaluation;

import static java.nio.file.StandardOpenOption.*;

import com.google.genai.types.GenerateContentResponseUsageMetadata;
import com.hippocampus.ai.application.provider.ProviderExecutionException;
import com.hippocampus.ai.application.provider.ProviderExecutionRequest;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import org.springframework.ai.chat.model.ChatResponse;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Synthetic P7-09 qualification artifacts only. A hash chain detects corruption, not authorship.
 * The release custodian must retain the final artifact digest separately in protected storage. */
public final class P709QualificationEvidence implements AutoCloseable {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final ThreadLocal<Attempt> ACTIVE = new ThreadLocal<>();
    private final Path directory;
    private final FileChannel lockChannel;
    private final FileLock lock;
    private final List<Event> events = new ArrayList<>();
    private final String runId;
    private final GoldenAiQualification.Identity identity;
    private final Set<String> required;
    private volatile boolean broken;

    record Event(int sequence, String kind, String caseId, String attemptId, String stage,
                 String parentAttemptId, String timestamp, JsonNode data, String previous, String digest) {}
    record Snapshot(String runId, GoldenAiQualification.Identity identity, List<String> requiredCases,
                    String state, List<Event> events, String head) {}

    static P709QualificationEvidence create(Path directory, GoldenAiQualification.Identity identity,
                                           Set<String> required) throws IOException {
        Files.createDirectory(directory);
        return new P709QualificationEvidence(directory, identity, required, false);
    }

    static P709QualificationEvidence resume(Path directory, GoldenAiQualification.Identity identity,
                                           Set<String> required, String authorizedHead) throws IOException {
        var evidence = new P709QualificationEvidence(directory, identity, required, true);
        try {
            if (!evidence.head().equals(authorizedHead)) throw invalid("Resume checkpoint digest differs from authorization");
            var replay = replay(evidence.snapshot());
            // An in-flight invocation may already have been billed. Never replay it or finish its repair elsewhere.
            if (!replay.openCases.isEmpty() || replay.finished || replay.failed) {
                throw invalid("Interrupted/failed attempt requires a separately authorized linked recollection");
            }
            evidence.write("SESSION_RESUMED", null, null, null, null, Map.of());
            return evidence;
        } catch (RuntimeException failure) {
            evidence.close();
            throw failure;
        }
    }

    static P709QualificationEvidence openForExport(Path directory, GoldenAiQualification.Identity identity,
                                                  Set<String> required, String attestedHead) throws IOException {
        var evidence = new P709QualificationEvidence(directory, identity, required, true);
        if (!evidence.head().equals(attestedHead)) {
            evidence.close();
            throw invalid("Export checkpoint digest differs from attestation");
        }
        return evidence;
    }

    private P709QualificationEvidence(Path directory, GoldenAiQualification.Identity identity,
                                      Set<String> required, boolean resume) throws IOException {
        this.directory = directory.toAbsolutePath().normalize();
        if (!this.directory.toRealPath().equals(this.directory)) throw invalid("Indirect evidence directory");
        this.identity = Objects.requireNonNull(identity);
        this.required = Set.copyOf(required);
        if (required.isEmpty()) throw invalid("Required cases missing");
        lockChannel = FileChannel.open(this.directory.resolve("run.lock"), CREATE, WRITE, LinkOption.NOFOLLOW_LINKS);
        try { lock = lockChannel.tryLock(); }
        catch (RuntimeException | IOException failure) { lockChannel.close(); throw failure; }
        if (lock == null) { lockChannel.close(); throw invalid("Run already locked"); }
        try {
            if (resume) {
                try (var paths = Files.list(this.directory)) {
                    var retained = paths.toList();
                    if (retained.stream().anyMatch(p -> p.getFileName().toString().matches("[0-9]{6}\\.pending"))) throw invalid("Uncommitted checkpoint; preserve interrupted run");
                    for (Path path : retained.stream().filter(p -> p.getFileName().toString().matches("[0-9]{6}\\.json")).sorted().toList()) {
                        if (!path.getFileName().toString().equals(String.format(Locale.ROOT, "%06d.json", events.size()))) throw invalid("Checkpoint file sequence mismatch");
                        if (Files.isSymbolicLink(path)) throw invalid("Indirect checkpoint file");
                        events.add(JSON.readValue(Files.readAllBytes(path), Event.class));
                    }
                }
                if (events.isEmpty()) throw invalid("Missing initial checkpoint");
                runId = events.getFirst().data().path("runId").asText();
                replay(snapshot());
            } else {
                runId = UUID.randomUUID().toString();
                write("RUN_STARTED", null, null, null, null,
                        Map.of("runId", runId, "identity", identity, "requiredCases", required.stream().sorted().toList()));
            }
        } catch (IOException | RuntimeException failure) {
            close();
            throw failure;
        }
    }

    String runId() { return runId; }
    synchronized String head() { return events.isEmpty() ? "ROOT" : events.getLast().digest(); }
    synchronized Snapshot snapshot() {
        return new Snapshot(runId, identity, required.stream().sorted().toList(), state(), List.copyOf(events), head());
    }
    private String state() {
        if (!events.isEmpty() && events.getLast().kind().equals("RUN_FINISHED")) {
            return events.getLast().data().path("state").asText();
        }
        return "INTERRUPTED"; // No durable finish is never interpreted as a complete run.
    }
    Set<String> completedCases() { return Set.copyOf(replay(snapshot()).completed); }
    boolean caseFailed(String caseId) { return replay(snapshot()).failedCases.contains(caseId); }

    void startCase(String caseId) {
        Replay replay = replay(snapshot());
        if (!required.contains(caseId) || replay.completed.contains(caseId) || !replay.openCases.isEmpty() || replay.finished) {
            throw invalid("Duplicate, concurrent or unknown case");
        }
        write("CASE_STARTED", caseId, null, null, null, Map.of());
    }

    Attempt startAttempt(String caseId, ProviderExecutionRequest request) {
        Replay replay = replay(snapshot());
        if (broken || !replay.openCases.contains(caseId) || ACTIVE.get() != null) throw invalid("No writable active case or nested invocation");
        String stage = request.taskType().name().equals("STRUCTURED_OUTPUT_REPAIR") ? "REPAIR" : "INITIAL";
        List<Event> prior = events.stream().filter(e -> e.kind().equals("ATTEMPT_STARTED") && caseId.equals(e.caseId())).toList();
        if (prior.size() >= 2 || (prior.isEmpty() != stage.equals("INITIAL"))
                || !request.target().modelId().equals(identity.inputs().get("model"))) throw invalid("Attempt limit or target mismatch");
        if (!prior.isEmpty() && events.stream().noneMatch(e -> e.kind().equals("ATTEMPT_FINISHED")
                && prior.getLast().attemptId().equals(e.attemptId()))) throw invalid("Previous attempt is incomplete");
        String attemptId = UUID.randomUUID().toString();
        String parent = prior.isEmpty() ? null : prior.getLast().attemptId();
        write("ATTEMPT_STARTED", caseId, attemptId, stage, parent,
                Map.of("configuredModel", request.target().modelId(), "provider", request.target().providerId().name(),
                        "prompt", request.promptContext().taskPromptId().name(), "transportAttempt", 1));
        Attempt attempt = new Attempt(caseId, attemptId, stage, parent);
        ACTIVE.set(attempt);
        return attempt;
    }

    static Attempt activeAttempt() {
        Attempt attempt = ACTIVE.get();
        if (attempt == null) throw invalid("Missing qualification recorder");
        return attempt;
    }

    /** Captures only output text and allow-listed metadata, never the unrestricted SDK response envelope. */
    public static void captureProviderResponse(com.google.genai.types.GenerateContentResponse response) {
        var attempt = activeAttempt();
        Map<String, Object> data = new TreeMap<>();
        data.put("returnedModel", response.modelVersion().orElse(""));
        data.put("responseId", response.responseId().orElse(""));
        data.put("identityOrigin", "SDK modelVersion; never configured-model fallback");
        List<Map<String, Object>> outputs = new ArrayList<>();
        for (var candidate : response.candidates().orElse(List.of())) {
            Map<String, Object> output = new TreeMap<>();
            List<Map<String, Object>> parts = new ArrayList<>();
            StringBuilder text = new StringBuilder();
            if (candidate.content().isPresent()) for (var part : candidate.content().get().parts().orElse(List.of())) {
                if (part.text().isPresent()) {
                    parts.add(Map.of("text", part.text().get(), "thought", part.thought().orElse(false)));
                    if (!part.thought().orElse(false)) text.append(part.text().get());
                }
            }
            output.put("textParts", parts);
            output.put("text", text.toString());
            output.put("judgments", judgments(text.toString()));
            output.put("finishReason", candidate.finishReason().map(Object::toString).orElse(""));
            outputs.add(output);
        }
        data.put("outputs", outputs);
        Map<String, Object> usage = new TreeMap<>();
        response.usageMetadata().ifPresent(observed -> {
            observed.promptTokenCount().ifPresent(value -> usage.put("inputTokens", value));
            observed.candidatesTokenCount().ifPresent(value -> usage.put("outputTokens", value));
            observed.totalTokenCount().ifPresent(value -> usage.put("totalTokens", value));
            observed.thoughtsTokenCount().ifPresent(value -> usage.put("thinkingTokens", value));
            observed.cachedContentTokenCount().ifPresent(value -> usage.put("cachedTokens", value));
        });
        data.put("usage", usage);
        data.put("unavailableTelemetry", "Absent fields not exposed; no HTTP envelope, headers, or thought signatures retained");
        attempt.recordResponse(data);
    }

    public static void captureProviderFailure(Throwable failure) {
        var attempt = activeAttempt();
        Map<String, Object> data = new TreeMap<>();
        data.put("category", "SDK_OR_CAPTURE_FAILURE");
        for (Throwable current = failure; current != null; current = current.getCause()) {
            if (current instanceof com.google.genai.errors.ApiException api) {
                data.put("httpStatus", api.code());
                data.put("category", "PROVIDER_HTTP_ERROR");
                break;
            }
        }
        data.put("usage", "unavailable; provider execution/billing may have occurred");
        // No provider exception text, request URL, response envelope, headers or credentials.
        attempt.error(data);
    }

    final class Attempt implements AutoCloseable {
        private final String caseId, id, stage, parent;
        private final long start = System.nanoTime();
        private boolean response, finished;
        Attempt(String caseId, String id, String stage, String parent) {
            this.caseId = caseId; this.id = id; this.stage = stage; this.parent = parent;
        }
        void response(ChatResponse result) {
            if (response || finished) throw invalid("Duplicate response");
            Map<String, Object> data = new TreeMap<>();
            var metadata = result == null ? null : result.getMetadata();
            data.put("returnedModel", metadata == null || metadata.getModel() == null ? "" : metadata.getModel());
            data.put("responseId", metadata == null || metadata.getId() == null ? "" : metadata.getId());
            data.put("identityOrigin", "provider-response-metadata; never configured-model fallback");
            List<Map<String, Object>> outputs = new ArrayList<>();
            if (result != null) for (var generation : result.getResults()) {
                Map<String, Object> output = new TreeMap<>();
                String text = generation.getOutput() == null ? null : generation.getOutput().getText();
                output.put("text", text);
                output.put("judgments", judgments(text));
                output.put("finishReason", generation.getMetadata() == null ? null : generation.getMetadata().getFinishReason());
                outputs.add(output);
            }
            data.put("outputs", outputs);
            Map<String, Object> usage = new TreeMap<>();
            if (metadata != null && metadata.getUsage() != null
                    && !(metadata.getUsage() instanceof org.springframework.ai.chat.metadata.EmptyUsage)) {
                var observed = metadata.getUsage();
                usage.put("inputTokens", observed.getPromptTokens());
                usage.put("outputTokens", observed.getCompletionTokens());
                usage.put("totalTokens", observed.getTotalTokens());
                if (observed.getNativeUsage() instanceof GenerateContentResponseUsageMetadata nativeUsage) {
                    nativeUsage.thoughtsTokenCount().ifPresent(value -> usage.put("thinkingTokens", value));
                    nativeUsage.cachedContentTokenCount().ifPresent(value -> usage.put("cachedTokens", value));
                }
            }
            data.put("usage", usage);
            data.put("unavailableTelemetry", "Absent fields were not exposed; no raw HTTP envelope/headers retained");
            recordResponse(data);
        }
        private void recordResponse(Map<String, Object> data) {
            if (response || finished) throw invalid("Duplicate response");
            write("RESPONSE", caseId, id, stage, parent, data);
            response = true;
        }
        private void error(Map<String, Object> data) {
            write("ERROR", caseId, id, stage, parent, data);
        }
        void finish(Throwable failure) {
            if (finished) throw invalid("Duplicate attempt completion");
            Map<String, Object> data = new TreeMap<>();
            data.put("status", failure == null ? "RETURNED" : "FAILED");
            data.put("responseCaptured", response);
            data.put("elapsedNanos", Math.max(0, System.nanoTime() - start));
            data.put("failure", failure instanceof ProviderExecutionException provider
                    ? provider.failureType().name() : failure == null ? "NONE" : "EXECUTION_FAILURE");
            write("ATTEMPT_FINISHED", caseId, id, stage, parent, data);
            finished = true;
        }
        @Override public void close() { ACTIVE.remove(); }
    }

    private static JsonNode judgments(String text) {
        if (text != null) try {
            JsonNode parsed = JSON.readTree(text);
            return parsed != null && parsed.has("judgments") ? parsed.get("judgments") : JSON.getNodeFactory().nullNode();
        }
        catch (tools.jackson.core.JacksonException ignored) { /* Preserve malformed text, without parser diagnostics. */ }
        return JSON.getNodeFactory().nullNode();
    }

    void finishCase(GoldenAiLiveEvaluationRunner.ReportEntry entry) {
        write("CASE_FINISHED", entry.caseId(), null, null, null, entry);
        replay(snapshot());
    }
    void finishRun() {
        Replay replay = replay(snapshot());
        if (!replay.openCases.isEmpty() || !replay.completed.equals(required)) throw invalid("Incomplete case set");
        write("RUN_FINISHED", null, null, null, null, Map.of("state", replay.failed ? "PARTIAL_FAILED" : "COMPLETE"));
    }

    private synchronized void write(String kind, String caseId, String attempt, String stage, String parent, Object data) {
        if (broken) throw new IllegalStateException("Evidence persistence previously failed");
        Event unsigned = new Event(events.size(), kind, caseId, attempt, stage, parent, Instant.now().toString(),
                JSON.valueToTree(data), head(), "");
        Event event = new Event(unsigned.sequence(), kind, caseId, attempt, stage, parent, unsigned.timestamp(),
                unsigned.data(), unsigned.previous(), digest(unsigned));
        Path pending = directory.resolve(String.format(Locale.ROOT, "%06d.pending", events.size()));
        Path target = directory.resolve(String.format(Locale.ROOT, "%06d.json", events.size()));
        try {
            byte[] bytes = JSON.writeValueAsBytes(event);
            try (FileChannel channel = FileChannel.open(pending, CREATE_NEW, WRITE)) {
                ByteBuffer buffer = ByteBuffer.wrap(bytes);
                while (buffer.hasRemaining()) channel.write(buffer);
                channel.force(true);
            }
            Files.move(pending, target, StandardCopyOption.ATOMIC_MOVE);
            events.add(event);
        } catch (IOException failure) {
            broken = true;
            throw new IllegalStateException("Qualification checkpoint could not be persisted; stop invocation", failure);
        }
    }

    static String sha256(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
    static void verifyArtifactDigest(byte[] bytes, String attestedDigest) {
        if (attestedDigest == null || !attestedDigest.matches("[0-9a-f]{64}") || !sha256(bytes).equals(attestedDigest)) {
            throw invalid("Retained report digest differs from custodian attestation");
        }
    }
    static void writeArtifact(Path target, byte[] bytes) throws IOException {
        Path pending = target.resolveSibling(target.getFileName() + ".pending");
        if (Files.exists(target)) throw invalid("Evidence artifact already exists");
        try (FileChannel channel = FileChannel.open(pending, CREATE_NEW, WRITE)) {
            ByteBuffer buffer = ByteBuffer.wrap(bytes);
            while (buffer.hasRemaining()) channel.write(buffer);
            channel.force(true);
        }
        Files.move(pending, target, StandardCopyOption.ATOMIC_MOVE);
    }
    private static String digest(Event event) {
        return GoldenAiQualification.outputIdentity(new Event(event.sequence(), event.kind(), event.caseId(),
                event.attemptId(), event.stage(), event.parentAttemptId(), event.timestamp(), event.data(), event.previous(), ""));
    }

    static void verifyComplete(Snapshot snapshot, GoldenAiLiveEvaluationRunner.EvaluationReport report, Set<String> required) {
        Replay replay = replay(snapshot);
        if (!snapshot.identity().equals(report.qualificationIdentity()) || !snapshot.runId().equals(report.runId())
                || !Set.copyOf(snapshot.requiredCases()).equals(required) || !snapshot.state().equals("COMPLETE")
                || !replay.finished || replay.failed || !replay.completed.equals(required)) throw invalid("Incomplete qualification capture");
        if (report.cases() == null || report.cases().size() != required.size()
                || !report.cases().stream().map(GoldenAiLiveEvaluationRunner.ReportEntry::caseId)
                        .collect(java.util.stream.Collectors.toSet()).equals(required)) throw invalid("Incomplete or duplicate report cases");
        for (var entry : report.cases()) {
            JsonNode saved = replay.caseResults.get(entry.caseId());
            if (saved == null || !Objects.equals(saved.path("outputIdentity").asText(), entry.outputIdentity())
                    || !saved.path("contractStatus").asText().equals(entry.contractStatus().name())
                    || !saved.path("evidenceCollectionStatus").asText().equals(entry.evidenceCollectionStatus().name())
                    || !GoldenAiQualification.outputIdentity(saved.path("validatedStructuredOutput"))
                            .equals(GoldenAiQualification.outputIdentity(entry.validatedStructuredOutput()))) {
                throw invalid("Case output differs from durable checkpoint");
            }
        }
    }

    private static final class Replay {
        final Set<String> openCases = new HashSet<>(), completed = new HashSet<>();
        final Set<String> failedCases = new HashSet<>();
        final Map<String, JsonNode> caseResults = new HashMap<>();
        boolean finished, failed;
        void fail(String caseId) { failed = true; failedCases.add(caseId); }
    }

    private static Replay replay(Snapshot snapshot) {
        if (snapshot == null || snapshot.events() == null || snapshot.events().isEmpty() || snapshot.identity() == null
                || snapshot.requiredCases() == null || snapshot.requiredCases().isEmpty()
                || new HashSet<>(snapshot.requiredCases()).size() != snapshot.requiredCases().size()) throw invalid("Missing capture manifest");
        var state = new Replay();
        Map<String, Event> starts = new HashMap<>();
        Set<String> responses = new HashSet<>(), ends = new HashSet<>(), errors = new HashSet<>();
        Map<String, List<String>> cases = new HashMap<>();
        String previous = "ROOT";
        int sequence = 0;
        for (Event event : snapshot.events()) {
            if (event == null || event.sequence() != sequence++ || !previous.equals(event.previous())
                    || !digest(event).equals(event.digest()) || event.data() == null || state.finished) throw invalid("Corrupt or duplicate checkpoint");
            Instant.parse(event.timestamp());
            previous = event.digest();
            switch (event.kind()) {
                case "RUN_STARTED" -> {
                    if (event.sequence() != 0 || !event.data().path("runId").asText().equals(snapshot.runId())
                            || !JSON.treeToValue(event.data().path("identity"), GoldenAiQualification.Identity.class).equals(snapshot.identity())
                            || !JSON.treeToValue(event.data().path("requiredCases"), List.class).equals(snapshot.requiredCases())) throw invalid("Manifest mismatch");
                }
                case "CASE_STARTED" -> {
                    if (!snapshot.requiredCases().contains(event.caseId()) || !state.openCases.isEmpty()
                            || state.completed.contains(event.caseId())) throw invalid("Duplicate or unknown case");
                    state.openCases.add(event.caseId());
                    cases.put(event.caseId(), new ArrayList<>());
                }
                case "ATTEMPT_STARTED" -> {
                    List<String> prior = cases.get(event.caseId());
                    if (!state.openCases.contains(event.caseId()) || prior == null || prior.size() >= 2
                            || starts.containsKey(event.attemptId()) || event.attemptId() == null || event.attemptId().isBlank()
                            || !event.data().path("configuredModel").asText().equals(snapshot.identity().inputs().get("model"))
                            || !event.data().path("provider").asText().equals(snapshot.identity().inputs().get("provider"))
                            || event.data().path("transportAttempt").asInt() != 1
                            || !event.data().path("prompt").asText().equals("REPAIR".equals(event.stage())
                                    ? "STRUCTURED_OUTPUT_REPAIR_V1" : snapshot.identity().inputs().get("prompt"))
                            || (prior.isEmpty() ? !"INITIAL".equals(event.stage()) || event.parentAttemptId() != null
                                    : !"REPAIR".equals(event.stage()) || !prior.getLast().equals(event.parentAttemptId()) || !ends.contains(prior.getLast()))) {
                        throw invalid("Duplicate attempt, target mismatch or retry limit");
                    }
                    starts.put(event.attemptId(), event); prior.add(event.attemptId());
                }
                case "RESPONSE", "ATTEMPT_FINISHED", "ERROR" -> {
                    Event start = starts.get(event.attemptId());
                    if (start == null || !state.openCases.contains(event.caseId()) || !Objects.equals(start.caseId(), event.caseId())
                            || !Objects.equals(start.stage(), event.stage()) || !Objects.equals(start.parentAttemptId(), event.parentAttemptId())
                            || ends.contains(event.attemptId())) throw invalid("Invalid attempt lineage");
                    if (event.kind().equals("ERROR")) {
                        if (!errors.add(event.attemptId())) throw invalid("Duplicate provider failure");
                        state.fail(event.caseId());
                    } else if (event.kind().equals("RESPONSE")) {
                        if (!responses.add(event.attemptId())) throw invalid("Duplicate response");
                        String model = event.data().path("returnedModel").asText();
                        if (!model.equals(snapshot.identity().inputs().get("model"))) state.fail(event.caseId());
                        JsonNode outputs = event.data().path("outputs");
                        if (!outputs.isArray() || outputs.size() != 1 || !outputs.get(0).path("text").isTextual()
                                || outputs.get(0).path("text").asText().isBlank()) state.fail(event.caseId());
                        if (outputs.isArray()) for (JsonNode output : outputs) {
                            if (!Objects.equals(output.path("judgments"), judgments(output.path("text").isTextual() ? output.path("text").asText() : null))) {
                                throw invalid("Structured judgments differ from exact response");
                            }
                        }
                    } else {
                        ends.add(event.attemptId());
                        if (!event.data().path("status").asText().equals("RETURNED") || !responses.contains(event.attemptId())
                                || !event.data().path("responseCaptured").asBoolean()) state.fail(event.caseId());
                    }
                }
                case "CASE_FINISHED" -> {
                    List<String> attempts = cases.get(event.caseId());
                    if (!state.openCases.remove(event.caseId()) || attempts == null || attempts.isEmpty()
                            || !ends.containsAll(attempts) || !state.completed.add(event.caseId())
                            || !event.data().path("caseId").asText().equals(event.caseId())) throw invalid("Incomplete case checkpoint");
                    state.caseResults.put(event.caseId(), event.data());
                    if (!event.data().path("evidenceCollectionStatus").asText().equals("PASS")) state.fail(event.caseId());
                }
                case "RUN_FINISHED" -> {
                    if (!state.openCases.isEmpty() || !state.completed.equals(Set.copyOf(snapshot.requiredCases()))
                            || !event.data().path("state").asText().equals(state.failed ? "PARTIAL_FAILED" : "COMPLETE")) throw invalid("Invalid final checkpoint");
                    state.finished = true;
                }
                case "SESSION_RESUMED" -> {
                    if (!state.openCases.isEmpty() || state.failed) throw invalid("Unsafe resumption");
                }
                default -> throw invalid("Unknown checkpoint event");
            }
            if (event.sequence() == 0 && !event.kind().equals("RUN_STARTED")) throw invalid("Missing initial checkpoint");
        }
        if (!previous.equals(snapshot.head()) || (!state.finished && !snapshot.state().equals("INTERRUPTED"))) throw invalid("Checkpoint head/state mismatch");
        return state;
    }

    private static IllegalArgumentException invalid(String message) { return new IllegalArgumentException(message); }
    @Override public synchronized void close() {
        broken = true;
        try { if (lock != null && lock.isValid()) lock.release(); }
        catch (IOException failure) { throw new IllegalStateException("Cannot release evidence lock", failure); }
        finally { try { lockChannel.close(); } catch (IOException failure) { throw new IllegalStateException(failure); } }
    }
}
