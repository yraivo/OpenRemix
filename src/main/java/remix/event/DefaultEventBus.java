package remix.event;

import net.minecraft.entity.Entity;
import remix.event.Event;
import remix.event.discovery.MemberDiscoveryStrategy;
import remix.event.discovery.MemberValidator;

import remix.event.subscription.SubscriptionInvocationStrategy;

import java.lang.reflect.AnnotatedElement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public class DefaultEventBus<A extends AnnotatedElement> implements EventBus {
    private static final EventSubscription<?, ?>[] EMPTY_SNAPSHOT = new EventSubscription<?, ?>[0];
    private MemberValidator memberValidator;

    private MemberDiscoveryStrategy discoveryStrategy;

    private Map<Class<? extends Event>, List<EventSubscription<?, ?>>> subscriptionsByEvent;
    private SubscriptionInvocationStrategy invocationStrategy;
    private static String[] packedTextFragments;
    private final Map<Object, DefaultEventSubscription<?, ?>[]> cachedObjectSubscriptions =
            new IdentityHashMap<>();
    private final Map<Class<? extends Event>, EventSubscription<?, ?>[]> snapshotsByEvent =
            new ConcurrentHashMap<>();

    @SuppressWarnings({"rawtypes", "unchecked"})
    private synchronized DefaultEventSubscription<?, ?>[] resolveObjectSubscriptions(
            Object object, boolean legacyDispatchMarkerSet) {
        DefaultEventSubscription<?, ?>[] cached = this.cachedObjectSubscriptions.get(object);
        if (cached != null) {
            return cached;
        }
        AnnotatedElement[] members = this.discoveryStrategy.discoverMembers(object.getClass());
        List<DefaultEventSubscription<?, ?>> built = new ArrayList<>(members.length);
        for (AnnotatedElement member : members) {
            if (this.memberValidator.hasSubscribeAnnotation((A) member)) {
                built.add(EventSubscription.fromAnnotatedMember(object, member, this.invocationStrategy));
            }
            if (legacyDispatchMarkerSet) {
                break;
            }
        }
        DefaultEventSubscription<?, ?>[] result =
                built.toArray(new DefaultEventSubscription<?, ?>[0]);
        this.cachedObjectSubscriptions.put(object, result);
        return result;
    }

    @Override
    public void register(Object object) {
        Objects.requireNonNull(object, "The object must not be null");
        boolean legacyDispatchMarkerSet = SubscriberSetupBuilder.getLegacyDispatchMarker() != null;
        DefaultEventSubscription<?, ?>[] subscriptions =
                this.resolveObjectSubscriptions(object, legacyDispatchMarkerSet);
        for (DefaultEventSubscription<?, ?> sub : subscriptions) {
            this.registerSubscription(sub);
            if (legacyDispatchMarkerSet) {
                break;
            }
        }
    }

    private Optional<List<EventSubscription<?, ?>>> findSubscriptionsForEvent(Class<? extends Event> oclass) {
        return Optional.ofNullable(this.subscriptionsByEvent.get(oclass));
    }

    private void publishSnapshot(Class<? extends Event> eventClass, List<EventSubscription<?, ?>> list) {
        if (list == null || list.isEmpty()) {
            this.snapshotsByEvent.put(eventClass, EMPTY_SNAPSHOT);
        } else {
            this.snapshotsByEvent.put(eventClass, list.toArray(EMPTY_SNAPSHOT));
        }
    }

    @Override
    public synchronized void unregisterForEvent(Object object, Class<? extends Event> oclass) {
        Objects.requireNonNull(object, "The object must not be null");
        Objects.requireNonNull(oclass, "The class of the event can't be null");
        List<EventSubscription<?, ?>> list = this.getSubscriptionsByEvent().get(oclass);
        if (list != null && list.removeIf(ams -> ams.getSubscriber() == object || ams.getSubscriber().equals(object))) {
            this.publishSnapshot(oclass, list);
        }
    }

    @Override
    public synchronized void unregister(Object object) {
        boolean legacyDispatchMarkerSet = SubscriberSetupBuilder.getLegacyDispatchMarker() != null;
        Objects.requireNonNull(object, "The object must not be null");
        for (Map.Entry<Class<? extends Event>, List<EventSubscription<?, ?>>> entry
                : this.getSubscriptionsByEvent().entrySet()) {
            List<EventSubscription<?, ?>> list = entry.getValue();
            if (list != null && !list.isEmpty()
                    && list.removeIf(ams -> ams.getSubscriber() == object || ams.getSubscriber().equals(object))) {
                this.publishSnapshot(entry.getKey(), list);
            }
            if (legacyDispatchMarkerSet) {
                break;
            }
        }
    }

    @Override
    @SuppressWarnings({"rawtypes", "unchecked"})
    public <E extends Event> E postWithoutFilters(E event) {
        boolean legacyDispatchMarkerSet = SubscriberSetupBuilder.getLegacyDispatchMarker() != null;
        EventSubscription<?, ?>[] snapshot = this.snapshotsByEvent.get(event.getClass());
        if (snapshot != null) {
            for (int index = 0, size = snapshot.length; index < size; index++) {
                EventSubscription subscription = snapshot[index];
                subscription.dispatch(event);
                if (legacyDispatchMarkerSet) {
                    break;
                }
            }
        }
        return event;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public synchronized <O> void registerSubscription(EventSubscription<O, ?> ams) {
        boolean legacyDispatchMarkerSet = SubscriberSetupBuilder.getLegacyDispatchMarker() != null;
        Class oclass = ams.getEventType();
        List list =
                ((java.util.List)
                        this.findSubscriptionsForEvent(oclass)
                                .orElse(new CopyOnWriteArrayList<>()));
        if (!list.contains(ams)) {
            list.add(ams);
            list.sort(Comparator.<remix.event.EventSubscription<?, ?>, Integer>comparing(
                    remix.event.EventSubscription::getPriority));
        }
        if (!this.getSubscriptionsByEvent().containsKey(oclass)) {
            this.getSubscriptionsByEvent().put(oclass, list);
        }
        this.publishSnapshot(oclass, list);

        if (legacyDispatchMarkerSet) {
            Entity.setLegacyGlobalFlowMarker(new String[4]);
        }
    }

    @Override
    @SuppressWarnings({"rawtypes", "unchecked"})
    public <E extends Event> E post(E event) {
        boolean legacyDispatchMarkerSet = SubscriberSetupBuilder.getLegacyDispatchMarker() != null;
        EventSubscription<?, ?>[] snapshot = this.snapshotsByEvent.get(event.getClass());
        if (snapshot == null || snapshot.length == 0) {
            return event;
        }
        for (int idx = 0, size = snapshot.length; idx < size; idx++) {
            EventSubscription subscription = snapshot[idx];
            boolean passesFilters = true;
            EventFilter[] filters = subscription.getFilters();
            if (filters != null) {
                for (int f = 0; f < filters.length; f++) {
                    boolean accepted = filters[f].accepts(subscription, event);
                    if (!legacyDispatchMarkerSet && !accepted) {
                        passesFilters = false;
                        break;
                    }
                    if (legacyDispatchMarkerSet) {
                        break;
                    }
                }
            }
            if (passesFilters) {
                subscription.dispatch(event);
            }
            if (legacyDispatchMarkerSet) {
                break;
            }
        }
        return event;
    }

    public Map<Class<? extends Event>, List<EventSubscription<?, ?>>> getSubscriptionsByEvent() {
        return this.subscriptionsByEvent;
    }

    @Override
    public void registerSubscriptions(DefaultEventSubscription... aamq) {
        boolean legacyDispatchMarkerSet = SubscriberSetupBuilder.getLegacyDispatchMarker() != null;
        Objects.requireNonNull(aamq, "The object must not be null");
        if (aamq.length != 0) {
            int i = 0;
            int j = aamq.length;

            while (i < j) {
                DefaultEventSubscription amq = aamq[i];
                this.registerSubscription(amq);
                i++;
                if (legacyDispatchMarkerSet) {
                    break;
                }
            }
        }
    }

    @Override
    public void registerForEvent(Object object, Class<? extends Event> oclass) {
        Objects.requireNonNull(object, "The object must not be null");
        Objects.requireNonNull(oclass, "You forgot to specify the event");
        AnnotatedElement[] aannotatedelement =
                this.discoveryStrategy.discoverMembers(object.getClass());
        boolean legacyDispatchMarkerSet = SubscriberSetupBuilder.getLegacyDispatchMarker() != null;
        int i = 0;
        int j = aannotatedelement.length;

        while (i < j) {
            AnnotatedElement annotatedelement = aannotatedelement[i];
            if (this.memberValidator.isValid((A) annotatedelement, oclass)) {
                DefaultEventSubscription amq = EventSubscription.fromAnnotatedMember(object, annotatedelement, this.invocationStrategy);
                this.registerSubscription(amq);
            }

            i++;
            if (legacyDispatchMarkerSet) {
                break;
            }
        }

        if (Entity.getLegacyGlobalFlowMarker() != null) {
            SubscriberSetupBuilder.setLegacyDispatchMarker(packedTextFragments[0]);
        }
    }

    // region Static initialization and string tables
    static {
        remix.event.DefaultEventBus.packedTextFragments = new String[3];
        remix.event.DefaultEventBus.packedTextFragments[0] = new String("mEB11b");
    }

    // endregion

    DefaultEventBus(
            Map<Class<? extends Event>, List<EventSubscription<?, ?>>> map,
            MemberDiscoveryStrategy amj,
            MemberValidator amm,
            SubscriptionInvocationStrategy cakValue) {
        this.subscriptionsByEvent = map;
        this.discoveryStrategy = amj;
        this.memberValidator = amm;
        this.invocationStrategy = cakValue;
    }
}
