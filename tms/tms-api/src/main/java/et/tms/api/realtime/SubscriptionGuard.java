package et.tms.api.realtime;

import java.util.Map;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

/**
 * Authorizes incoming STOMP subscription requests
 * before they reach the message broker.
 */
@Component
public class SubscriptionGuard implements ChannelInterceptor {

  // Spring invokes this method before a message is sent
  // through the clientInboundChannel.
  @Override
  public Message<?> preSend(
      Message<?> message,
      MessageChannel channel) {

    // Step 1: Access STOMP message headers (metadata).
    StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(
        message, StompHeaderAccessor.class);

    // Step 2: Only inspect SUBSCRIBE commands.
    // Allow other commands to continue without inspection.
    if (accessor == null ||
        !StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
      return message;
    }

    // Step 3: Retrieve session attributes maintained by Spring.
    Map<String, Object> session = accessor.getSessionAttributes();

    // Read the student ID stored during the WebSocket handshake.
    Long studentId = session == null
        ? null
        : (Long) session.get(StudentHandshakeInterceptor.STUDENT_ID);

    // Step 4: Retrieve the destination the client wants to subscribe to.
    String destination = accessor.getDestination();

    // Step 5: Apply the subscription authorization policy.
    if (!SubscriptionPolicy.allows(studentId, destination)) {

      // Reject the subscription before it reaches the broker.
      throw new MessageDeliveryException(
          "Subscription to %s is not allowed."
              .formatted(destination));
    }

    // Step 6: Allow the authorized subscription to continue
    // toward the message broker for registration.
    return message;
  }
}