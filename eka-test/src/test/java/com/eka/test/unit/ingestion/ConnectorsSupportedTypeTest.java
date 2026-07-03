package com.eka.test.unit.ingestion;

import com.eka.common.domain.enums.SourceType;
import com.eka.common.domain.model.Source;
import com.eka.ingestion.infrastructure.connector.ConfluenceConnector;
import com.eka.ingestion.infrastructure.connector.GitHubConnector;
import com.eka.ingestion.infrastructure.connector.GitLabConnector;
import com.eka.ingestion.infrastructure.connector.JiraConnector;
import com.eka.ingestion.infrastructure.connector.MarkdownConnector;
import com.eka.ingestion.infrastructure.connector.PdfConnector;
import com.eka.ingestion.infrastructure.connector.SwaggerConnector;
import com.eka.ingestion.infrastructure.connector.WebConnector;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConnectorsSupportedTypeTest {

    @Test void webConnectorReturnsEmptyForNullConfig() {
        assertTrue(new WebConnector(new ObjectMapper()).fetch(
            Source.builder().type(SourceType.GITHUB).config("{}").build()).isEmpty());
    }

    @Test void webConnectorSupportedType() {
        assertEquals("WEB", new WebConnector(new ObjectMapper()).supportedType());
    }

    @Test void gitHubConnectorReturnsEmptyForNullConfig() {
        assertTrue(new GitHubConnector(new ObjectMapper()).fetch(
            Source.builder().type(SourceType.GITHUB).build()).isEmpty());
    }

    @Test void gitHubConnectorSupportedType() {
        assertEquals("GITHUB", new GitHubConnector(new ObjectMapper()).supportedType());
    }

    @Test void gitLabConnectorReturnsEmptyForNullConfig() {
        assertTrue(new GitLabConnector(new ObjectMapper()).fetch(
            Source.builder().type(SourceType.GITLAB).build()).isEmpty());
    }

    @Test void gitLabConnectorSupportedType() {
        assertEquals("GITLAB", new GitLabConnector(new ObjectMapper()).supportedType());
    }

    @Test void confluenceConnectorReturnsEmptyForNullConfig() {
        assertTrue(new ConfluenceConnector(new ObjectMapper()).fetch(
            Source.builder().type(SourceType.CONFLUENCE).build()).isEmpty());
    }

    @Test void confluenceConnectorSupportedType() {
        assertEquals("CONFLUENCE", new ConfluenceConnector(new ObjectMapper()).supportedType());
    }

    @Test void jiraConnectorReturnsEmptyForNullConfig() {
        assertTrue(new JiraConnector(new ObjectMapper()).fetch(
            Source.builder().type(SourceType.JIRA).build()).isEmpty());
    }

    @Test void jiraConnectorSupportedType() {
        assertEquals("JIRA", new JiraConnector(new ObjectMapper()).supportedType());
    }

    @Test void swaggerConnectorReturnsEmptyForNullUrl() {
        assertTrue(new SwaggerConnector().fetch(
            Source.builder().type(SourceType.SWAGGER).build()).isEmpty());
    }

    @Test void swaggerConnectorSupportedType() {
        assertEquals("SWAGGER", new SwaggerConnector().supportedType());
    }

    @Test void pdfConnectorSupportedType() { assertEquals("PDF", new PdfConnector().supportedType()); }
    @Test void markdownConnectorSupportedType() { assertEquals("MARKDOWN", new MarkdownConnector().supportedType()); }

    @Test void gitHubConnectorConfigParsingReturnsEmptyMapOnError() {
        assertTrue(new GitHubConnector(new ObjectMapper()).fetch(
            Source.builder().type(SourceType.GITHUB).config("not-json").build()).isEmpty());
    }

    @Test void webConnectorParseConfigBadJson() {
        assertTrue(new WebConnector(new ObjectMapper()).fetch(
            Source.builder().type(SourceType.GITHUB).config("bad-json").build()).isEmpty());
    }
}
