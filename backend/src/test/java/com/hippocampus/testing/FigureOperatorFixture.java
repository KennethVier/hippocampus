package com.hippocampus.testing;

import org.springframework.jdbc.core.simple.JdbcClient;

public final class FigureOperatorFixture {
    private FigureOperatorFixture() {}

    public static void provision(JdbcClient jdbc, String operatorLogin, String password) {
        // This isolated Testcontainers cluster owns its roles. Production migrations grant no membership.
        jdbc.sql("""
                DO $$ BEGIN
                    IF to_regrole('hippocampus_figure_operator') IS NULL THEN
                        CREATE ROLE hippocampus_figure_operator NOLOGIN;
                    END IF;
                END $$
                """).update();
        jdbc.sql("CREATE ROLE " + operatorLogin + " LOGIN PASSWORD '" + password + "' IN ROLE hippocampus_figure_operator").update();
        jdbc.sql("GRANT USAGE ON SCHEMA public TO hippocampus_figure_operator").update();
        jdbc.sql("GRANT SELECT ON figure_review_sources TO hippocampus_figure_operator").update();
        jdbc.sql("GRANT EXECUTE ON FUNCTION record_figure_approval(uuid,uuid,uuid,uuid,uuid,text,text,text,text), revoke_figure_approval(uuid,uuid) TO hippocampus_figure_operator").update();
    }
}
