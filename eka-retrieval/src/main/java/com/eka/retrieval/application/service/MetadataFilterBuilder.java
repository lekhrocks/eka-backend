package com.eka.retrieval.application.service;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds the WHERE clause fragment and its ordered parameter list for
 * metadata-filtered document_chunks queries.
 *
 * Usage:
 *   var fb = new MetadataFilterBuilder.Builder()
 *       .repository("payment-service")
 *       .language("java")
 *       .build();
 *   // fb.sql()    → "AND repository = ? AND language = ?"
 *   // fb.params() → ["payment-service", "java"]
 */
public class MetadataFilterBuilder {

    private final String sql;
    private final List<Object> params;

    private MetadataFilterBuilder(String sql, List<Object> params) {
        this.sql    = sql;
        this.params = params;
    }

    /** The SQL fragment to append after the base WHERE / ORDER BY clause. */
    public String sql()    { return sql; }

    /** Positional parameters matching the placeholders in {@link #sql()}. */
    public List<Object> params() { return params; }

    public boolean isEmpty() { return params.isEmpty(); }

    // -------------------------------------------------------------------------

    public static final class Builder {

        private String  repository;
        private String  language;
        private String  branch;
        private String  section;
        private String  fileType;
        private List<String> tags;

        public Builder repository(String v) { this.repository = v; return this; }
        public Builder language(String v)   { this.language   = v; return this; }
        public Builder branch(String v)     { this.branch     = v; return this; }
        public Builder section(String v)    { this.section    = v; return this; }
        public Builder fileType(String v)   { this.fileType   = v; return this; }
        public Builder tags(List<String> v) { this.tags       = v; return this; }

        public MetadataFilterBuilder build() {
            List<String> clauses = new ArrayList<>();
            List<Object> params  = new ArrayList<>();

            if (notBlank(repository)) { clauses.add("repository = ?"); params.add(repository); }
            if (notBlank(language))   { clauses.add("language = ?");   params.add(language);   }
            if (notBlank(branch))     { clauses.add("branch = ?");     params.add(branch);     }
            if (notBlank(section))    { clauses.add("section = ?");    params.add(section);    }
            // file_type is stored on the parent document; approximate via file_path suffix
            if (notBlank(fileType))   { clauses.add("file_path ILIKE ?"); params.add("%." + fileType); }
            if (tags != null && !tags.isEmpty()) {
                clauses.add("tags @> ?::text[]");
                params.add("{" + String.join(",", tags) + "}");
            }

            String sql = clauses.isEmpty() ? "" : " AND " + String.join(" AND ", clauses);
            return new MetadataFilterBuilder(sql, params);
        }

        private static boolean notBlank(String s) { return s != null && !s.isBlank(); }
    }
}
