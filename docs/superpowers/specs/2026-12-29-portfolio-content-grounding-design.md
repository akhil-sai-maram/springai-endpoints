# Design: Portfolio content grounding for /ask

## Context

`skills-chatbot` is a Spring Boot 4.2 / Spring AI 2.1 application with two existing endpoints: `POST /evaluate` (`evaluator` package) and `POST /ask` (`ask` package). Both follow the same pattern: a `@RestController` with `@CrossOrigin(origins = "*")` delegates to a `@Service` that wraps a `ChatClient` built from the autoconfigured `ChatClient.Builder`.

`AskService` currently uses a generic system prompt ("You are a helpful assistant.") with no knowledge of Akhil Maram's background. This design adds a content-grounding layer so `/ask` answers questions using Akhil's actual resume, work experience, education, certifications, and project data.

The source of truth for that content lives in a separate, private GitHub repository, `portfolio-webpage` (a React portfolio site), not in `skills-chatbot`. This design fetches that content over HTTP at startup rather than duplicating it as static files in this repo, so a single source of truth is preserved.

No `docs/dev/architecture.md` exists in this project.

## References

- [Spring AI 2.1 ChatClient reference](https://docs.spring.io/spring-ai/reference/chatclient/basics.html) — confirms `ChatClient.Builder.defaultSystem(String)` and the `prompt().user(...).call().content()` fluent chain used by `AskService`.
- [GitHub REST API — Repository Contents](https://docs.github.com/en/rest/repos/contents?apiVersion=2022-11-28) — confirms `GET /repos/{owner}/{repo}/contents/{path}?ref={branch}` with `Accept: application/vnd.github.raw+json` returns raw file bytes directly (not base64-wrapped JSON), and that `ref` defaults to the repo's default branch if omitted.
- [Apache PDFBox 3.0.7 (Maven Central)](https://search.maven.org/artifact/org.apache.pdfbox/pdfbox) — confirms the current stable release used for PDF text extraction.
- Verified directly: `https://akhil-maram.vercel.app/Akhil_Maram_CV.pdf` returns HTTP 200 (publicly reachable despite the source repo being private, because Vercel serves the built `public/` folder independent of repo visibility).
- Verified directly: `portfolio-webpage` repo visibility is `PRIVATE` with default branch `main` (via `gh repo view`), confirming `raw.githubusercontent.com` URLs 404 for the JSON resource files (which live under `src/resources/`, not `public/`).

## Goals / Non-Goals

**Goals:**

- Fetch `Akhil_Maram_CV.pdf` from its public Vercel URL and extract its text
- Fetch four JSON resource files from the private `portfolio-webpage` repo via the GitHub Contents API, authenticated with a GitHub PAT: `experience_data.json`, `education_data.json`, `certifications_data.json`, `project_data.json`
- Combine all fetched content into a single cached context string, once, at application startup
- Use that cached context as part of `AskService`'s system prompt
- Degrade gracefully: if some or all fetches fail, the app still starts and `/ask` still works, just without grounding

**Non-Goals:**

- `tech_stack_data.json` and `blog_data.json` — excluded per explicit scope decision
- Periodic/scheduled re-fetching — content is fetched once at startup only; picking up changes requires an app restart
- A vector store / true RAG pipeline — content volume is small enough to fit directly in the system prompt
- Any new cloud infrastructure (e.g., S3/GCS bucket) — explicitly rejected in favor of the GitHub API + public Vercel URL approach
- Making the `portfolio-webpage` repo public — it stays private; access is via PAT

## Decisions

### D1: Fetch JSON resources via the GitHub Contents API with a PAT, fetch the PDF via its public Vercel URL

**Decision:** Two distinct fetch paths, because the two content types have different visibility:

- The PDF lives in `portfolio-webpage/public/`, which Vercel serves publicly regardless of the source repo's visibility. Fetched with a plain unauthenticated HTTP GET.
- The JSON files live in `portfolio-webpage/src/resources/`, which is bundled into the React JS build and never served as static files. These require the GitHub REST Contents API (`GET /repos/{owner}/{repo}/contents/{path}?ref={branch}`, `Accept: application/vnd.github.raw+json`) authenticated with a GitHub Personal Access Token, since the repo is private.

```java
// portfolio_ai/skills_chatbot/portfolio/PortfolioContentFetcher.java
package portfolio_ai.skills_chatbot.portfolio;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class PortfolioContentFetcher {

    private static final String GITHUB_API_VERSION = "2022-11-28";
    private static final MediaType GITHUB_RAW_MEDIA_TYPE =
            MediaType.parseMediaType("application/vnd.github.raw+json");

    private final RestClient restClient;
    private final PortfolioProperties properties;

    public PortfolioContentFetcher(RestClient.Builder restClientBuilder, PortfolioProperties properties) {
        this.restClient = restClientBuilder.build();
        this.properties = properties;
    }

    /**
     * Fetches the resume PDF from its public, unauthenticated URL.
     *
     * @return the raw PDF bytes
     * @throws PortfolioContentFetchException if the request fails or returns a non-2xx status
     */
    public byte[] fetchResumePdf() {
        try {
            return restClient.get()
                    .uri(properties.resumePdfUrl())
                    .accept(MediaType.APPLICATION_PDF)
                    .retrieve()
                    .body(byte[].class);
        } catch (Exception e) {
            throw new PortfolioContentFetchException("Failed to fetch resume PDF from " + properties.resumePdfUrl(), e);
        }
    }

    /**
     * Fetches one JSON resource file's raw text content from the private GitHub repository.
     *
     * @param filename the file name under {@code src/resources/} in the portfolio-webpage repo (e.g. "experience_data.json")
     * @return the raw JSON text
     * @throws PortfolioContentFetchException if the request fails or returns a non-2xx status
     */
    public String fetchJsonResource(String filename) {
        String uri = String.format(
                "https://api.github.com/repos/%s/%s/contents/src/resources/%s?ref=%s",
                properties.github().owner(),
                properties.github().repo(),
                filename,
                properties.github().branch());
        try {
            return restClient.get()
                    .uri(uri)
                    .accept(GITHUB_RAW_MEDIA_TYPE)
                    .header("Authorization", "Bearer " + properties.github().token())
                    .header("X-GitHub-Api-Version", GITHUB_API_VERSION)
                    .retrieve()
                    .body(String.class);
        } catch (Exception e) {
            throw new PortfolioContentFetchException("Failed to fetch " + filename + " from GitHub", e);
        }
    }
}
```

```java
// portfolio_ai/skills_chatbot/portfolio/PortfolioContentFetchException.java
package portfolio_ai.skills_chatbot.portfolio;

/**
 * Raised when a portfolio content source (PDF or JSON resource file) cannot be fetched.
 * Always caught by {@link PortfolioContentService} — never propagates to application startup.
 */
public class PortfolioContentFetchException extends RuntimeException {
    public PortfolioContentFetchException(String message, Throwable cause) {
        super(message, cause);
    }
}
```

**Alternatives considered:**

- *`raw.githubusercontent.com` for the JSON files* — rejected, confirmed via `curl` to 404 on this private repo; only works unauthenticated for public repos.
- *A shared cloud storage bucket (S3/GCS) populated by a CI step* — rejected per explicit decision: real new infrastructure (provisioning, cost, a new sync step in `portfolio-webpage`'s CI) for content that changes infrequently. GitHub API + existing public Vercel deployment achieves the same result with zero new infrastructure.
- *Making the repo public* — rejected per explicit decision; repo stays private.

**Rationale:** This keeps `portfolio-webpage` as the single source of truth with no duplication, and requires no new infrastructure — only a read-only, repo-scoped GitHub PAT.

**Trade-offs:** Couples `skills-chatbot` startup to GitHub API and Vercel availability. Mitigated by D3 (fail open).

---

### D2: PDF text extraction with Apache PDFBox 3.0.7

**Decision:** Use `org.apache.pdfbox:pdfbox:3.0.7` (current stable release, verified against Maven Central) to extract plain text from the fetched PDF bytes.

```java
// portfolio_ai/skills_chatbot/portfolio/PdfTextExtractor.java
package portfolio_ai.skills_chatbot.portfolio;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class PdfTextExtractor {

    /**
     * Extracts plain text from a PDF's raw bytes.
     *
     * @param pdfBytes the raw PDF file content
     * @return the extracted plain text
     * @throws PortfolioContentFetchException if the PDF cannot be parsed
     */
    public String extractText(byte[] pdfBytes) {
        try (PDDocument document = Loader.loadPDF(pdfBytes)) {
            return new PDFTextStripper().getText(document);
        } catch (IOException e) {
            throw new PortfolioContentFetchException("Failed to extract text from resume PDF", e);
        }
    }
}
```

Gradle dependency added to `build.gradle.kts`:

```kotlin
implementation("org.apache.pdfbox:pdfbox:3.0.7")
```

**Alternatives considered:**

- *Apache Tika* — more general-purpose (handles many formats), but pulls in a much larger dependency tree for a need that's exclusively "extract text from one known PDF." Rejected as unnecessary weight.
- *A lightweight/unmaintained PDF text library* — rejected; PDFBox is the de facto, actively maintained standard for PDF text extraction on the JVM (per "Prefer Existing Tools").

**Rationale:** PDFBox is purpose-built, maintained by the Apache Software Foundation, and its `PDFTextStripper` API is the simplest correct way to get plain text from a `PDDocument`.

---

### D3: Fetch once at startup, cache in memory, fail open

**Decision:** `PortfolioContentService` fetches all sources once during application startup (via `ApplicationRunner`), builds one combined context string, and caches it in an `AtomicReference<String>`. Any individual source that fails to fetch is logged and skipped — it does not prevent the other sources from being included, and it never prevents the application from starting. If every source fails, the cached context is an empty string, and `AskService` falls back to its original generic system prompt.

```java
// portfolio_ai/skills_chatbot/portfolio/PortfolioContentService.java
package portfolio_ai.skills_chatbot.portfolio;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

@Service
public class PortfolioContentService implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PortfolioContentService.class);

    private static final List<String> JSON_RESOURCE_FILES = List.of(
            "experience_data.json",
            "education_data.json",
            "certifications_data.json",
            "project_data.json"
    );

    private final PortfolioContentFetcher fetcher;
    private final PdfTextExtractor pdfTextExtractor;
    private final AtomicReference<String> cachedContext = new AtomicReference<>("");

    public PortfolioContentService(PortfolioContentFetcher fetcher, PdfTextExtractor pdfTextExtractor) {
        this.fetcher = fetcher;
        this.pdfTextExtractor = pdfTextExtractor;
    }

    @Override
    public void run(ApplicationArguments args) {
        cachedContext.set(buildContext());
    }

    /**
     * Returns the cached, combined portfolio context (resume text + JSON resource data).
     * Returns an empty string if fetching failed entirely or has not yet completed.
     */
    public String getContext() {
        return cachedContext.get();
    }

    private String buildContext() {
        StringBuilder context = new StringBuilder();

        appendSection(context, "Resume", this::fetchResumeText);
        for (String filename : JSON_RESOURCE_FILES) {
            appendSection(context, filename, () -> fetcher.fetchJsonResource(filename));
        }

        return context.toString();
    }

    private String fetchResumeText() {
        return pdfTextExtractor.extractText(fetcher.fetchResumePdf());
    }

    private void appendSection(StringBuilder context, String label, java.util.function.Supplier<String> fetch) {
        try {
            String content = fetch.get();
            context.append("=== ").append(label).append(" ===\n");
            context.append(content).append("\n\n");
        } catch (PortfolioContentFetchException e) {
            log.warn("Skipping portfolio content section '{}': {}", label, e.getMessage());
        }
    }
}
```

**Alternatives considered:**

- *Periodic background refresh* — rejected per explicit decision; content changes infrequently, and a restart is an acceptable way to pick up changes for a personal project.
- *Fail the application startup if any fetch fails* — rejected; would tie `skills-chatbot`'s availability to GitHub/Vercel uptime and PAT validity for a degraded-but-still-useful feature (the chatbot still works, just without grounding).

**Rationale:** `AtomicReference` is sufficient here — reads happen on every `/ask` request, the single write happens once at startup from `ApplicationRunner`, and there's no need for anything heavier (no scheduling, no persistence).

---

### D4: `AskService` uses the cached context in its system prompt, with a non-grounded fallback

**Decision:** `AskService`'s constructor-time `defaultSystem(...)` call is removed. Instead, the system prompt is now built per-request (so it always reflects the current cached context), falling back to the original generic prompt when the context is empty.

```java
// portfolio_ai/skills_chatbot/ask/AskService.java
package portfolio_ai.skills_chatbot.ask;

import org.springframework.ai.chat.client.ChatClient;
import portfolio_ai.skills_chatbot.portfolio.PortfolioContentService;
import org.springframework.stereotype.Service;

@Service
public class AskService {

    private static final String FALLBACK_SYSTEM_PROMPT = "You are a helpful assistant.";

    private final ChatClient chatClient;
    private final PortfolioContentService portfolioContentService;

    public AskService(ChatClient.Builder chatClientBuilder, PortfolioContentService portfolioContentService) {
        this.chatClient = chatClientBuilder.build();
        this.portfolioContentService = portfolioContentService;
    }

    public String ask(String question) {
        return chatClient.prompt()
                .system(buildSystemPrompt())
                .user(question)
                .call()
                .content();
    }

    private String buildSystemPrompt() {
        String context = portfolioContentService.getContext();
        if (context.isBlank()) {
            return FALLBACK_SYSTEM_PROMPT;
        }
        return "You are an assistant answering questions about Akhil Maram's professional background. "
                + "Use the following information:\n" + context;
    }
}
```

**Alternatives considered:**

- *Keep `defaultSystem(...)` at construction time* — rejected; `AskService` is constructed before `PortfolioContentService.run()` populates the cache (both are singleton beans, but `ApplicationRunner` executes after the context is fully refreshed), so a constructor-time read would always see the empty fallback. Building the system prompt per-request avoids this ordering dependency entirely.

**Rationale:** Per-request prompt construction is cheap (string concatenation) and removes any bean-initialization-order fragility.

## Data Storage

No persistence. The only "storage" is the in-memory `AtomicReference<String>` cache described in D3 — explicitly not backed by a database, file, or external cache, since content is small and re-fetched on every restart.

## Data Structures

### `PortfolioProperties` (configuration binding)

```java
// portfolio_ai/skills_chatbot/portfolio/PortfolioProperties.java
package portfolio_ai.skills_chatbot.portfolio;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "portfolio")
public record PortfolioProperties(
        String resumePdfUrl,
        GitHub github
) {
    public record GitHub(
            String owner,
            String repo,
            String branch,
            String token
    ) {
    }
}
```

`application.properties` additions:

```properties
portfolio.resume-pdf-url=https://akhil-maram.vercel.app/Akhil_Maram_CV.pdf
portfolio.github.owner=akhil-sai-maram
portfolio.github.repo=portfolio-webpage
portfolio.github.branch=main
portfolio.github.token=${GITHUB_TOKEN}
```

`SkillsChatbotApplication` needs `@ConfigurationPropertiesScan` (or an explicit `@EnableConfigurationProperties(PortfolioProperties.class)`) added, since this is the first `@ConfigurationProperties` class in the project.

No new request/response schema — `/ask`'s existing `AskRequest` (question in, plain text out) is unchanged.

## Interfaces

No new REST endpoints. The existing `/ask` endpoint's contract is unchanged; only `AskService`'s internal system prompt changes.

### REST API — unchanged

| Method | Path    | Request       | Response (text/plain)  | Description                                                   |
| ------ | ------- | ------------- | ----------------------- | --------------------------------------------------------------- |
| `POST` | `/ask`  | `AskRequest`  | AI-generated answer     | Now grounded in Akhil's resume, experience, education, certifications, and projects when available |

## Accessibility

Not applicable — this change is backend-only (a Spring Boot service), with no user-facing UI component. No frontend widget is introduced in this phase (per the earlier phase 1 decision to keep backend and frontend separate).

## Implementation Detail

Full service code for all four new classes (`PortfolioContentFetcher`, `PortfolioContentFetchException`, `PdfTextExtractor`, `PortfolioContentService`) and the modified `AskService` is given in full under Decisions D1–D4 above — no additional implementation detail beyond what's shown there. `PortfolioProperties` is given under Data Structures.

`build.gradle.kts` additions:

```kotlin
dependencies {
    // ...existing dependencies...
    implementation("org.apache.pdfbox:pdfbox:3.0.7")
}
```

`SkillsChatbotApplication.java` changes:

```java
package portfolio_ai.skills_chatbot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class SkillsChatbotApplication {

	public static void main(String[] args) {
		SpringApplication.run(SkillsChatbotApplication.class, args);
	}

}
```

## Migrations

Not applicable — no persistence layer exists or is introduced.

## Testing Philosophy

### `PdfTextExtractor`

Test against a small, real sample PDF fixture checked into `src/test/resources/` (e.g. a one-page PDF with known text content). No mocking — PDFBox's extraction is deterministic given the same input bytes, so a real fixture gives a real behavioral test rather than a mock-verification test.

### `PortfolioContentFetcher`

Use `MockRestServiceServer` bound to the same `RestClient.Builder` the fetcher uses, to stub HTTP responses without real network calls. Verify: the resume PDF request goes to the configured URL with no `Authorization` header; each JSON resource request goes to the correct GitHub Contents API URL (including `ref` and the specific filename), carries the `Authorization: Bearer <token>` and `X-GitHub-Api-Version` headers, and requests the `application/vnd.github.raw+json` media type. Verify that a non-2xx response (e.g. 404, 401) results in a `PortfolioContentFetchException` rather than a raw HTTP exception leaking out.

### `PortfolioContentService`

Unit test with a mocked `PortfolioContentFetcher` and `PdfTextExtractor` (both are simple collaborators, not worth hitting real I/O for this class's own logic). Verify: all five sources (resume + four JSON files) are combined into the context string when all fetches succeed; a failure in one source (mocked to throw `PortfolioContentFetchException`) is logged and skipped without preventing the other sources from being included; when every source fails, `getContext()` returns an empty string rather than throwing.

### `AskService` (updated)

Extend the existing manually-mocked `ChatClient` fluent-chain test (`AskServiceTest`) with a mocked `PortfolioContentService`. Verify: when `getContext()` returns non-blank content, the system prompt passed to `chatClient.prompt().system(...)` includes that content; when `getContext()` returns an empty string, the system prompt falls back to the original generic "You are a helpful assistant." text.

## Documentation Plan

No `docs/` developer documentation exists yet in this project beyond this spec, and this feature is small enough that the code's own Javadoc (present on every public method above) is the documentation. No additional doc files are planned for this phase.

## Risks / Trade-offs

### GitHub PAT management

**Risk:** A GitHub Personal Access Token with repo-scoped read access to a private repository is a sensitive credential. If leaked (e.g., committed to source control, logged), it grants read access to the private `portfolio-webpage` repository.

**Mitigation:** The token is read exclusively from the `GITHUB_TOKEN` environment variable (`portfolio.github.token=${GITHUB_TOKEN}`), never hardcoded, following the same pattern already established for `OPENAI_API_KEY`/`GOOGLE_AI_API_KEY`. It is never logged — `PortfolioContentFetcher` logs filenames and error messages only, never header values.

### External dependency at startup

**Risk:** `skills-chatbot` startup now depends on two external services (GitHub API, Vercel-hosted static PDF) it doesn't control. Either being slow or unavailable could slow down or degrade the quality of startup.

**Mitigation:** D3's fail-open design means a slow or failed fetch logs a warning and results in an empty (or partial) context, never a startup failure or a crashed `/ask` endpoint. `RestClient`'s default timeouts apply; no custom timeout tuning is in scope for this phase, but could be added later if startup fetch latency becomes a problem.

### Stale content between restarts

**Risk:** Because content is fetched once at startup only (D3), the chatbot's knowledge of Akhil's background can go stale if `portfolio-webpage`'s content changes and `skills-chatbot` isn't restarted.

**Mitigation:** Accepted trade-off per explicit scope decision — a personal project's resume content changes infrequently, and a restart is a reasonable way to refresh it. A scheduled refresh can be added later without changing the public `AskService`/`PortfolioContentService` interface.
