package cloud.nikishkinmilan.metelvisuals.events;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Minimal typed event bus. Handlers register with public methods annotated
 * {@link Subscribe}; dispatch is by the method's single parameter type.
 * Modules subscribe on enable and unsubscribe on disable, so disabled
 * features never observe game events.
 */
public final class EventBus {
    private final Map<Class<?>, List<Subscriber>> subscribersByType = new ConcurrentHashMap<>();

    private record Subscriber(Object owner, Method method) {
        void invoke(Object event) {
            try {
                method.invoke(owner, event);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Event listener failed: "
                        + owner.getClass().getSimpleName() + "." + method.getName(), e);
            }
        }
    }

    /** Registers every {@link Subscribe} method on the handler object. */
    public void register(Object handler) {
        for (Class<?> type = handler.getClass(); type != null && type != Object.class;
                type = type.getSuperclass()) {
            for (Method method : type.getDeclaredMethods()) {
                if (method.isAnnotationPresent(Subscribe.class)) {
                    registerMethod(handler, method);
                }
            }
        }
    }

    /** Removes every subscription owned by the handler object. */
    public void unregister(Object handler) {
        for (List<Subscriber> list : subscribersByType.values()) {
            list.removeIf(subscriber -> subscriber.owner() == handler);
        }
    }

    /** Dispatches the event to matching listeners; cancellables stop on cancel. */
    public void post(Object event) {
        List<Subscriber> list = subscribersByType.get(event.getClass());
        if (list == null) {
            return;
        }
        boolean cancellable = event instanceof Cancellable;
        for (Subscriber subscriber : list) {
            subscriber.invoke(event);
            if (cancellable && ((Cancellable) event).isCancelled()) {
                return;
            }
        }
    }

    private void registerMethod(Object handler, Method method) {
        Class<?>[] params = method.getParameterTypes();
        if (params.length != 1) {
            throw new IllegalArgumentException("@Subscribe method must take one event parameter: "
                    + handler.getClass().getName() + "." + method.getName());
        }
        method.setAccessible(true);
        List<Subscriber> list = subscribersByType.computeIfAbsent(params[0],
                type -> new CopyOnWriteArrayList<>());
        // Handlers of the same owner register once even if inherited hooks overlap.
        Subscriber candidate = new Subscriber(handler, method);
        if (list.stream().noneMatch(existing -> existing.owner() == handler
                && existing.method().getName().equals(method.getName()))) {
            List<Subscriber> merged = new ArrayList<>(list);
            merged.add(candidate);
            list.clear();
            list.addAll(merged);
        }
    }
}
