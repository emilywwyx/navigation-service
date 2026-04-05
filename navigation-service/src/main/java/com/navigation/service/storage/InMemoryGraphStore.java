package com.navigation.service.storage;

import com.navigation.proto.NavigationGraph;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Non-persistent, in-memory {@link GraphStore} used during development and
 * testing. Graphs are lost when the application restarts.
 *
 * <p>This bean is only activated when no other {@link GraphStore} bean is
 * present (e.g. the LMDB store is not yet wired in). To switch to the LMDB
 * implementation, declare {@link com.navigation.service.storage.lmdb.LmdbGraphStore}
 * as a Spring {@code @Component} and this bean will be automatically disabled.
 */
@Component
@ConditionalOnMissingBean(value = GraphStore.class, ignored = InMemoryGraphStore.class)
public class InMemoryGraphStore implements GraphStore {

    private final Map<String, NavigationGraph> store = new ConcurrentHashMap<>();

    @Override
    public void save(String regionName, NavigationGraph graph) {
        store.put(regionName, graph);
    }

    @Override
    public Optional<NavigationGraph> load(String regionName) {
        return Optional.ofNullable(store.get(regionName));
    }

    @Override
    public boolean exists(String regionName) {
        return store.containsKey(regionName);
    }

    @Override
    public void delete(String regionName) {
        store.remove(regionName);
    }

    @Override
    public Set<String> listRegions() {
        return Set.copyOf(store.keySet());
    }
}
