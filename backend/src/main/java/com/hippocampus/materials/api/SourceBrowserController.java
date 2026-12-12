package com.hippocampus.materials.api;

import java.io.IOException;
import java.util.UUID;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.web.bind.annotation.*;
import com.hippocampus.materials.application.BrowseSources;

@RestController
@ConditionalOnBean(BrowseSources.class)
public class SourceBrowserController {
    private final BrowseSources sources;
    public SourceBrowserController(BrowseSources sources) {
        this.sources = sources;
    }

    @GetMapping("/api/topics/{topic}/materials")
    BrowseSources.Mappings mappings(@PathVariable UUID topic) {
        return sources.mappings(topic);
    }

    @GetMapping("/api/materials/{material}/versions/{version}")
    BrowseSources.Version version(@PathVariable UUID material, @PathVariable UUID version) {
        return sources.version(material, version);
    }

    @PostMapping("/api/materials/{material}/versions/{version}/topics/{topic}")
    @org.springframework.web.bind.annotation.ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    void associate(@PathVariable UUID material, @PathVariable UUID version,
                   @PathVariable UUID topic, @RequestParam(required=false) UUID node) {
        sources.associate(topic, material, version, node);
    }

    @GetMapping("/api/materials/{material}/versions/{version}/original")
    void original(@PathVariable UUID material, @PathVariable UUID version, HttpServletResponse response) throws IOException {
        send(sources.original(material, version), response);
    }

    @GetMapping("/api/study-missions/{mission}/activities/{activity}/citations/{reference}")
    void citation(@PathVariable UUID mission, @PathVariable UUID activity, @PathVariable UUID reference,
                  HttpServletResponse response) throws IOException {
        send(sources.citation(mission, activity, reference), response);
    }

    private static void send(BrowseSources.File file, HttpServletResponse response) throws IOException {
        response.setHeader("Cache-Control", "private, no-store");
        response.setHeader("Content-Security-Policy", "sandbox");
        response.setHeader("Content-Disposition", "inline");
        response.setContentType(file.mediaType());
        file.write().accept(response.getOutputStream());
    }
}
