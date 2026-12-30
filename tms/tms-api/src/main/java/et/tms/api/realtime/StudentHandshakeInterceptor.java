package et.tms.api.realtime;

import java.util.Map;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

/**
 * Reads ?studentId= once, at connect time, and remembers it for the
 * life of the connection. A query string is a lab stand-in: with real
 * authentication the identity comes from the signed-in user instead.
 */
public class StudentHandshakeInterceptor implements HandshakeInterceptor {
  public static final String STUDENT_ID = "studentId";

  @Override
  public boolean beforeHandshake(ServerHttpRequest request,
      ServerHttpResponse response, WebSocketHandler handler,
      Map<String, Object> attributes) {
    if (request instanceof ServletServerHttpRequest servlet) {
      String value = servlet.getServletRequest()
          .getParameter(STUDENT_ID);
      if (value != null && value.matches("\\d{1,18}")) {
        attributes.put(STUDENT_ID, Long.parseLong(value));
      }
    }
    return true; // anonymous connections may still join courses
  }

  @Override
  public void afterHandshake(ServerHttpRequest request,
      ServerHttpResponse response, WebSocketHandler handler,
      Exception exception) {
    // nothing to do
  }
}
