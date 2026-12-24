package et.tms.api.error;

import et.tms.application.common.CapacityExceededException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ApiExceptionHandlerTests {
    @Test
    void fullQueueReturnsServiceUnavailableWithRetryAfter() throws Exception {
        var mvc = MockMvcBuilders.standaloneSetup(new FullQueueController())
                .setControllerAdvice(new ApiExceptionHandler())
                .build();

        mvc.perform(post("/transcripts"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().string(HttpHeaders.RETRY_AFTER, "5"))
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.title").value("Transcript queue is full"))
                .andExpect(jsonPath("$.detail").value("Try again in a few seconds."));
    }

    @RestController
    class FullQueueController {
        @PostMapping("/transcripts")
        void request() {
            throw new CapacityExceededException("Transcript queue is full", "Try again in a few seconds.");
        }
    }
}
