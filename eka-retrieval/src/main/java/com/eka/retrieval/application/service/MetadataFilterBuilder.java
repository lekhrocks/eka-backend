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

    private final String repository;
    private final String language;
    private final String branch;
    private final String section;
    private final String fileType;
    private final List<String> tags;
    private final String teamName;
    private final String sql;
    private final List<Object> params;

    private MetadataFilterBuilder(String repository, String language, String branch,
                                   String section, String fileType, List<String> tags,
                                   String teamName, String sql, List<Object> params) {
        this.repository = repository;
        this.language   = language;
        this.branch     = branch;
        this.section    = section;
        this.fileType   = fileType;
        this.tags       = tags;
        this.teamName   = teamName;
        this.sql        = sql;
        this.params     = params;
    }

    /** Typed accessors — the source of truth for filtered queries. */
    public String   repository() { return repository; }
    public String   language()   { return language; }
    public String   branch()     { return branch; }
    public String   section()    { return section; }
    public String   fileType()   { return fileType; }
    public List<String> tags()  { return tags; }
    public String   teamName()  { return teamName; }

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
        private String  teamName;

        public Builder repository(String v) { this.repository = v; return this; }
        public Builder language(String v)   { this.language   = v; return this; }
        public Builder branch(String v)     { this.branch     = v; return this; }
        public Builder section(String v)    { this.section    = v; return this; }
        public Builder fileType(String v)   { this.fileType   = v; return this; }
        public Builder tags(List<String> v) { this.tags       = v; return this; }
        public Builder teamName(String v)   { this.teamName   = v; return this; }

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
            if (notBlank(teamName))   { clauses.add("team_name = ?"); params.add(teamName); }

            String sql = clauses.isEmpty() ? "" : " AND " + String.join(" AND ", clauses);
            return new MetadataFilterBuilder(repository, language, branch, section, fileType, tags, teamName, sql, params);
        }

        private static boolean notBlank(String s) { return s != null && !s.isBlank(); }
    }
}
