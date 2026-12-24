package et.tms.api.transcripts;

import et.tms.application.common.NotFoundException;
import et.tms.application.transcript.TranscriptState;
import et.tms.application.transcript.TranscriptStatus;
import et.tms.application.transcript.port.TranscriptStatusStore;
import et.tms.application.transcript.port.TranscriptStatusStore.Created;
import et.tms.application.transcript.request.RequestTranscriptCommand;
import et.tms.application.transcript.request.RequestTranscriptHandler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.MvcUriComponentsBuilder;

/**
 * Follow one transcript from request to download.
 *
 * <pre>
 * POST /api/v2/transcripts  --->  202 Accepted
 *          |
 *          | Follow the Location header
 *          v
 * GET /api/v2/transcripts/{id}/status
 *          |
 *          +-- QUEUED or PROCESSING  --->  Poll again
 *          +-- FAILED                --->  Read errorMessage
 *          +-- READY                 --->  Follow downloadUrl
 *                                               |
 *                                               v
 *                             GET /api/v2/transcripts/{id}/download
 * </pre>
 *
 */
@RestController
@RequestMapping("/api/{version}/transcripts")
@Tag(name = "Transcripts v2")
public class TranscriptsController {
  public record TranscriptBody(long studentId) {
  }

  private final RequestTranscriptHandler requestTranscript;
  private final TranscriptStatusStore store;

  public TranscriptsController(
      RequestTranscriptHandler requestTranscript,
      TranscriptStatusStore store) {
    this.requestTranscript = requestTranscript;
    this.store = store;
  }

  @PostMapping(version = "2.0")
  @Operation(summary = "Request a transcript (asynchronous)", description = "Returns 202 at once. Poll the Location URL. "
      + "Send an Idempotency-Key header to make retries safe.")
  public ResponseEntity<TranscriptStatus> request(
      @RequestBody TranscriptBody body,
      @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey) {

    // Combine the student ID from the JSON body with the optional retry key.
    RequestTranscriptCommand command = new RequestTranscriptCommand(body.studentId(), idempotencyKey);

    // A repeated key returns the existing report with its current status.
    Created result = requestTranscript.handle(command);
    TranscriptStatus status = result.status();
    String reportId = status.reportId();

    // Build the polling URL from the status() mapping below.
    URI statusUrl = MvcUriComponentsBuilder
        .fromMethodName(TranscriptsController.class, "status", reportId)
        .buildAndExpand("v2")
        .toUri();

    return ResponseEntity.accepted()
        .location(statusUrl)
        .header(HttpHeaders.RETRY_AFTER, "5")
        .body(status);
  }

  @GetMapping(path = "/{id}/status", version = "2.0")
  @Operation(summary = "Where is my transcript?")
  public TranscriptStatus status(@PathVariable String id) {
    return findStatusOrThrow(id);
  }

  @GetMapping(path = "/{id}/download", version = "2.0")
  @Operation(summary = "Download the finished transcript (stub)")
  public ResponseEntity<String> download(@PathVariable String id) {
    TranscriptStatus status = findStatusOrThrow(id);
    TranscriptState state = status.state();

    // The report exists, but only a READY report can be downloaded.
    if (state != TranscriptState.READY) {
      String message = "Transcript " + id + " is " + state;
      return ResponseEntity.status(HttpStatus.CONFLICT).body(message);
    }

    // This sample returns text until PDF generation is implemented.
    String transcript = "Transcript " + id + " for student " + status.studentId();
    return ResponseEntity.ok(transcript);
  }

  private TranscriptStatus findStatusOrThrow(String reportId) {
    return store.find(reportId)
        .orElseThrow(() -> new NotFoundException(
            "Transcript not found",
            "No transcript request with id '%s'.".formatted(reportId)));
  }
}
