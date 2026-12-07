package io.github.nicompter.doorman.core.event;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * A small synchronous event bus. Listeners run on the thread that publishes, so a listener that
 * touches the game world must hand its work to the platform scheduler itself.
 */
public final class EventBus {

    private record Subscription<T extends DoormanEvent>(Class<T> type, Consumer<? super T> listener) {
        void dispatch(DoormanEvent event) {
            if (type.isInstance(event)) {
                listener.accept(type.cast(event));
            }
        }
    }

    private final List<Subscription<?>> subscriptions = new CopyOnWriteArrayList<>();
    private final Logger logger;

    public EventBus(Logger logger) {
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** Registers a listener and returns a handle that removes it again. */
    public <T extends DoormanEvent> Runnable subscribe(Class<T> type, Consumer<? super T> listener) {
        Subscription<T> subscription = new Subscription<>(type, listener);
        subscriptions.add(subscription);
        return () -> subscriptions.remove(subscription);
    }

    public void publish(DoormanEvent event) {
        for (Subscription<?> subscription : subscriptions) {
            try {
                subscription.dispatch(event);
            } catch (RuntimeException e) {
                logger.log(Level.WARNING, "A Doorman listener failed while handling " + event.getClass().getSimpleName(), e);
            }
        }
    }

    public void clear() {
        subscriptions.clear();
    }
}
