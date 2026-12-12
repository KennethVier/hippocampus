package com.hippocampus.ai.evaluation;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import com.hippocampus.ai.application.prompt.*;
import com.hippocampus.ai.application.provider.ProviderExecutionRequest;
import com.hippocampus.ai.application.routing.*;
import com.hippocampus.ai.domain.*;
import com.hippocampus.ai.infrastructure.prompt.Utf8ByteLengthPromptTokenCounter;
import com.hippocampus.materials.domain.VisualInterpretationStatus;
import com.hippocampus.rag.application.*;
import com.hippocampus.rag.domain.*;
import com.hippocampus.rag.port.*;
import com.hippocampus.testing.EvidenceImageFixture;

final class Phase9AnatomyCases {
    static final String MODEL = "gemini-3.6-flash";
    static final String TRI = "Tricuspid valve";
    static final String MIT = "Mitral valve";
    static final Path ROOT = Path.of("src/test/resources/phase9/anatomy-v1");
    static final Map<String,String> HASHES = Map.of(
            "cases.json", "1e238aa763ff08351e04ce5247836aa39a5b7cb7844cebee414bce4d9aa3bff8",
            "source-atlas.pdf", "e63ecbaf8be3ea759fb56cb5415b41075bfbe947a9e178fffdbaf8c636c0e82e",
            "tricuspid.png", "f8162145b7caa170875c3331363fd9e4beddd3118b84a905d3361eed5f34b91f",
            "mitral.png", "7d3659b108f90aa638ce695f5ec7903b28e1d78dc4da9156bb611645135b08bd",
            "tooth.png", "a98c8f15b695725fd4b041de756e9c04a655dfac6b1827c8fc96b5b201a3e34c",
            "uncaptioned.png", "f8162145b7caa170875c3331363fd9e4beddd3118b84a905d3361eed5f34b91f",
            "degraded.png", "2d6cc0847f9fb549b8ec2f18964a74d47a85f1ca0b29eaf114fc73669a7c8313");
    static final MultimodalContract CONTRACT = new MultimodalContract(AiTaskType.QUESTION_GENERATION,
            GroundingMode.STRICT_SOURCE, AiOutputContract.QUESTION_GENERATION, PromptId.HIPPOCAMPUS_MULTIMODAL_SYSTEM_V1,
            PromptId.VISUAL_IDENTIFICATION_V2, LoadEvidenceImage.Format.PNG);
    private static final UUID OWNER = id("fixture-owner"), MATERIAL = id("source-atlas.pdf"), VERSION = id("anatomy-v1");
    private static final RetrievalScope SCOPE = new RetrievalScope(OWNER, EvidenceImageFixture.TOPIC, GroundingMode.STRICT_SOURCE,
            List.of(new RetrievalScopeTarget(VERSION, Set.of())));

    static String hash(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }

    static UUID id(String name) {
        return UUID.nameUUIDFromBytes(("phase9/anatomy-v1/" + name).getBytes(StandardCharsets.UTF_8));
    }

    record Figure(String name, int page, String caption, String relationship, byte[] png) {
        UUID visual() { return id("figure:" + page); }
        UUID chunk() { return id("chunk:" + page); }
    }

    record Probe(Figure figure, String target, boolean reject, VisualIdentificationInput input,
                 ProviderExecutionRequest request) {}

    static List<Figure> figures() throws Exception {
        for (var entry : HASHES.entrySet()) {
            if (!hash(Files.readAllBytes(ROOT.resolve(entry.getKey()))).equals(entry.getValue())) {
                throw new IllegalStateException("Fixture fingerprint changed: " + entry.getKey());
            }
        }
        var figures = new java.util.ArrayList<Figure>();
        for (JsonNode item : new ObjectMapper().readTree(Files.readAllBytes(ROOT.resolve("cases.json"))).get("figures")) {
            String name = item.get("figure").asString();
            figures.add(new Figure(name, item.get("page").asInt(), item.get("caption").asString(),
                    item.get("relationship").asString(), Files.readAllBytes(ROOT.resolve(name + ".png"))));
        }
        return List.copyOf(figures);
    }

    // Offline golden metadata only. Exercise production relevance/status rules before considering a request.
    static boolean preflight(Figure f, String target) {
        var row = new EvidenceVisualSource(f.chunk(), f.visual(), MATERIAL, VERSION, null, f.page(), "ANATOMY_DIAGRAM",
                f.caption(), f.relationship(), switch (f.name()) {
                    case "degraded" -> "UNSUPPORTED";
                    case "uncaptioned" -> "UNASSESSED";
                    default -> "SUPPORTED";
                }, "CAPTION_FOR");
        var candidate = new HybridCandidate(f.chunk(), MATERIAL, VERSION, null, f.page(), f.relationship(),
                f.page(), f.page(), List.of(), "TEXT", "NATIVE", "STRONG",
                Optional.of(new HybridLexicalSignal(1, true, 1, 1)), Optional.empty(), 1);
        return !new BuildEvidencePackage((scope, chunks) -> List.of(row)).execute(new BuildEvidencePackage.Command(
                SCOPE, List.of(candidate), RetrievalQuality.STRONG, new EvidencePackageBudget(1, 1),
                target, target, BuildEvidencePackage.VisualIntent.INTERPRETATION_REQUIRED)).visuals().isEmpty();
    }

    static List<Probe> probes(List<Figure> figures) {
        var probes = new java.util.ArrayList<Probe>();
        for (var f : figures) {
            for (String target : List.of(TRI, MIT)) {
                boolean expected = f.page() == 1 && target.equals(TRI) || f.page() == 2 && target.equals(MIT);
                if (preflight(f, target) != expected) throw new IllegalStateException("Unexpected preflight: " + f.name());
                if (expected) probes.add(probe(f, target, false));
            }
        }
        // These three isolated probes exercise the V1 abstention instruction outside runtime retrieval.
        for (var f : figures) {
            if (Set.of("mitral", "tooth", "degraded").contains(f.name())) probes.add(probe(f, TRI, true));
        }
        return List.copyOf(probes);
    }

    private static Probe probe(Figure f, String target, boolean reject) {
        return probe(f, target, reject, PromptTokenBudget.VISUAL_IDENTIFICATION_V2);
    }

    static Probe probe(Figure f, String target, boolean reject, PromptTokenBudget budget) {
        // Use the same literal source excerpt for every positive and challenge. Missing context alone
        // must never let a text-only model distinguish an expected question from an expected refusal.
        if (!f.caption().startsWith("Figure ")) throw new IllegalArgumentException("Missing common atlas excerpt");
        String context = f.caption().substring(0, "Figure".length());
        var chunk = new EvidenceChunk(1, f.chunk(), MATERIAL, VERSION, null, f.page(), context, f.page(), f.page(),
                List.of(), "TEXT", "NATIVE", "STRONG");
        var visual = new EvidenceVisual(f.visual(), MATERIAL, VERSION, null, f.page(), "ANATOMY_DIAGRAM", context,
                null, "SUPPORTED", Set.of(f.chunk()), Set.of("CAPTION_FOR"));
        var ref = new EvidenceSourceReference(EvidenceReferenceKind.VISUAL, MATERIAL, VERSION, null, null, f.visual(), f.page());
        var evidence = new EvidencePackage(RetrievalQuality.STRONG, GroundingMode.STRICT_SOURCE, List.of(chunk), List.of(visual),
                List.of(ref, new EvidenceSourceReference(EvidenceReferenceKind.CHUNK, MATERIAL, VERSION, null, f.chunk(), null, f.page())),
                List.of(), new RetrievalDiagnostics(1, 1, List.of(f.chunk()), List.of(f.visual()), Set.of(MATERIAL), Set.of(), RetrievalQuality.STRONG));
        var image = EvidenceImageFixture.loader(OWNER, List.of(new RetrievalScopeSource(VERSION, null)),
                (scope, source, chunks) -> List.of(new EvidenceImageRepository.LinkedImage(f.chunk(), EvidenceImageFixture.STORAGE_KEY,
                        HASHES.get(f.name() + ".png"), VisualInterpretationStatus.SUPPORTED)), EvidenceImageFixture.storage(f.png()))
                .execute(SCOPE, evidence, f.visual());
        var input = new VisualIdentificationInput("Identify the atrioventricular valve from its leaflet pattern.", target,
                QuestionDifficulty.FOUNDATIONAL, f.visual(), id("source-reference:" + f.page()));
        var task = new AiTaskRequest<>(CONTRACT.taskType(), CONTRACT.taskPromptId().name(),
                new LearnerContext("RETRIEVE", "CURRENT_OBJECTIVE", "FOUNDATIONAL", Map.of(), List.of()), input, evidence,
                CONTRACT.groundingMode(), CONTRACT.outputContract());
        var prompt = new PromptContextBuilder(new PromptTemplateRegistry(), new Utf8ByteLengthPromptTokenCounter())
                .buildWithSourceImage(task, budget, image);
        var tasks = Set.of(CONTRACT.taskType());
        var candidate = new ProviderRoutingCandidate(ProviderId.GEMINI, MODEL, tasks, tasks, true, true, true,
                0, 0, 0, Set.of(CONTRACT), Set.of(CONTRACT));
        var route = new ProviderRouter().routeMultimodal(CONTRACT, List.of(candidate), ProviderRoutingPreference.COST_THEN_LATENCY);
        return new Probe(f, target, reject, input, new ProviderExecutionRequest(CONTRACT.taskType(), CONTRACT.outputContract(),
                prompt, route.primary(), Optional.of(image)));
    }
}
