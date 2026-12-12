package com.hippocampus.bootstrap;

import java.nio.file.Path;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import com.hippocampus.materials.application.ReviewFigureInterpretation;
import com.hippocampus.materials.infrastructure.persistence.JdbcFigureApprovalRepository;
import com.hippocampus.materials.infrastructure.storage.filesystem.FileSystemBinaryObjectStore;
import com.hippocampus.materials.port.FigureApprovalRepository.Review;

/** One-shot local maintenance process; never starts a servlet container or the application context. */
public final class FigureReviewCommand {
    private FigureReviewCommand() {}

    public static void run(String[] args) {
        var db = new DriverManagerDataSource(required("FIGURE_REVIEW_JDBC_URL"),
                required("FIGURE_REVIEW_DB_USER"), required("FIGURE_REVIEW_DB_PASSWORD"));
        var operator = new ReviewFigureInterpretation(new JdbcFigureApprovalRepository(JdbcClient.create(db)),
                () -> new FileSystemBinaryObjectStore(Path.of(required("HIPPOCAMPUS_STORAGE_ROOT"))));
        if (args.length == 10 && args[0].equals("approve")) {
            System.out.println(operator.approve(new Review(id(args[1]), id(args[2]), id(args[3]), id(args[4]),
                    id(args[5]), args[6], args[7], args[8], args[9])));
        } else if (args.length == 3 && args[0].equals("revoke")) {
            operator.revoke(id(args[1]), id(args[2]));
        } else {
            throw new IllegalArgumentException("Expected approve OWNER MATERIAL VERSION FIGURE CHUNK SHA256 CONTEXT_SHA256 TARGET OBSERVATION or revoke OWNER APPROVAL");
        }
    }

    private static UUID id(String value) { return UUID.fromString(value); }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Missing " + name);
        return value;
    }
}
