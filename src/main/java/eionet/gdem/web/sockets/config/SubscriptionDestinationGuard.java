package eionet.gdem.web.sockets.config;

import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;

/**
 * Refuses a STOMP SUBSCRIBE whose destination is a matching pattern (contains
 * '*', '?' or '{'). The workqueue page only ever subscribes to the fixed
 * destination "/websocket", so a legitimate client is never affected.
 *
 * <p>The simple broker keeps each subscription destination and later feeds it
 * to AntPathMatcher as the <em>pattern</em> for every delivered message. A
 * crafted pattern makes that match run for seconds (ReDoS), so a client that
 * may subscribe freely can drive the server's CPU with a single message. This
 * guard keeps such patterns out of the registry; plain destinations are
 * untouched.
 */
public class SubscriptionDestinationGuard implements ChannelInterceptor {

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor != null && StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
            String destination = accessor.getDestination();
            if (destination != null && isPattern(destination)) {
                throw new MessageDeliveryException(message, "Subscription destination must not be a pattern");
            }
        }
        return message;
    }

    private static boolean isPattern(String destination) {
        return destination.indexOf('*') != -1
                || destination.indexOf('?') != -1
                || destination.indexOf('{') != -1;
    }
}
