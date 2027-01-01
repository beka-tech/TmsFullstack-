package et.tms.api.realtime;

import java.util.Map;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

/**
 * Captures the student ID during the WebSocket handshake
 * and stores it in session attributes for subscription checks.
 *
 * Example: ws://localhost:8080/ws/tms?studentId=42
 *
 * In production, identity should come from an authenticated user.
 */

// HandshakeInterceptor ----------> Intercept initial WebScoket connection
// Spring - HandshakeHandler HTTP --> WebSocket 101 Switching Protocols
// WebSocket container performs upgrades
// Write session data
public class StudentHandshakeInterceptor
    implements HandshakeInterceptor {

  // Shared key for storing and retrieving the student ID.
  public static final String STUDENT_ID = "studentId";

  /**
   * Called before Spring completes the WebSocket handshake.
   * Attributes are copied into the new WebSocket session.
   */
  @Override
  public boolean beforeHandshake(
      ServerHttpRequest request,
      ServerHttpResponse response,
      WebSocketHandler handler,
      Map<String, Object> attributes) {

    // Access the underlying HTTP request.
    if (request instanceof ServletServerHttpRequest servlet) {

      // access the request
      var http = servlet.getServletRequest();

      // Extract studentId from the URL. Example: "42".
      String value = http.getParameter(STUDENT_ID);

      // Accept only numeric IDs containing 1 to 18 digits.
      // validate
      if (value != null && value.matches("\\d{1,18}")) {

        // Convert "42" into 42L.
        long studentId = Long.parseLong(value);

        // Remember the ID for this connection.
        // SubscriptionGuard retrieves it later.
        // Flow A write Session Transfer data into the WebSocket session
        attributes.put(STUDENT_ID, studentId);
      }
    }

    // Allow anonymous connections for public courses.
    return true;
    // Spring perfrom protocol upgrade HTTP 101 Swiching Protocols -->
    // WebSocketSession
  }

  /**
   * Called after handshake processing.
   * Can be used for logging or cleanup.
   */
  @Override
  public void afterHandshake(
      ServerHttpRequest request,
      ServerHttpResponse response,
      WebSocketHandler handler,
      Exception exception) {

    // No additional processing required.
  }
}
