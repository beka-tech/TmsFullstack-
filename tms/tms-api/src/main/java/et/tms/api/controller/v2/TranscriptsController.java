package et.tms.api.controller.v2;

import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/{version}/transcripts")
public class TranscriptsController {
  @PostMapping(version = "2.0")
  public ResponseEntity<Map<String, String>> request(
      @RequestBody Map<String, Object> body)
      throws InterruptedException {
    // Stub: pretend the PDF takes two seconds, on the request thread.
    // Exercise 5 replaces this with "queue it and return 202".
    Thread.sleep(2_000);
    return ResponseEntity.ok(Map.of("status", "done"));
  }
}