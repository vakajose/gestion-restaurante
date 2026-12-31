package com.restaurant.app.core.recovery.internal.infrastructure;

import com.restaurant.app.core.recovery.internal.application.PendingEvents;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.modulith.events.IncompleteEventPublications;
import org.springframework.modulith.events.core.EventSerializer;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Lee el registro de eventos de Spring Modulith, cuya API no dice a qué oyente pertenece cada publicación. */
@Component
class ModulithPendingEvents implements PendingEvents {

    private final NamedParameterJdbcTemplate jdbc;
    private final EventSerializer serializer;
    private final IncompleteEventPublications publications;

    ModulithPendingEvents(
        NamedParameterJdbcTemplate jdbc, EventSerializer serializer, IncompleteEventPublications publications
    ) {
        this.jdbc = jdbc;
        this.serializer = serializer;
        this.publications = publications;
    }

    @Override
    public List<PendingEvent> of(Set<String> listenerIds) {
        if (listenerIds.isEmpty()) {
            return List.of();
        }
        return jdbc.query("""
            SELECT id, listener_id, serialized_event, status, publication_date
            FROM event_publication
            WHERE completion_date IS NULL AND listener_id IN (:listenerIds)
            ORDER BY publication_date
            """,
            Map.of("listenerIds", listenerIds),
            (row, index) -> new PendingEvent(
                row.getObject("id", UUID.class),
                row.getString("listener_id"),
                row.getString("serialized_event"),
                "FAILED".equals(row.getString("status")),
                row.getTimestamp("publication_date").toInstant()
            ));
    }

    @Override
    public void resubmit(Collection<UUID> publicationIds) {
        Set<UUID> ids = Set.copyOf(publicationIds);
        // Un apagado justo tras el reenvío deja el estado RESUBMITTED, y Modulith no reenvía dos veces ese estado.
        jdbc.update("""
            UPDATE event_publication SET status = 'FAILED'
            WHERE status = 'RESUBMITTED' AND completion_date IS NULL AND id IN (:ids)
            """, new MapSqlParameterSource("ids", ids));
        publications.resubmitIncompletePublications(publication -> ids.contains(publication.getIdentifier()));
    }

    @Override
    public <E> E read(PendingEvent pending, Class<E> eventType) {
        return serializer.deserialize(pending.payload(), eventType);
    }
}
