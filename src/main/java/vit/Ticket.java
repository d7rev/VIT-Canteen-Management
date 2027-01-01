package vit;

import jakarta.persistence.*;
import java.util.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;

@Entity
@Table(name="orders")
class Ticket {
    @Id @GeneratedValue(strategy=GenerationType.UUID) UUID id;
    UUID customer;
    String canteen, token, who, state, reason, feedback;
    long total, placedAt;
    Long scheduledFor, acceptedAt, readyAt, deliveredAt;
    Integer eta, rating;
    @JdbcTypeCode(SqlTypes.JSON) List<Canteen.Line> lines;

    // Queue estimates need preparation times, never another customer's identity.
    record View(UUID id, String canteen, String token, String who, String state,
                String reason, long total, long placedAt, Long scheduledFor,
                Long acceptedAt, Long readyAt, Long deliveredAt, Integer eta,
                Integer rating, String feedback, List<Canteen.Line> lines, String payMethod) {}

    View view(boolean own) {
        return new View(own ? id : null, canteen, own ? token : null, own ? who : null,
            state, own ? reason : null, own ? total : 0, placedAt, scheduledFor,
            acceptedAt, readyAt, deliveredAt, eta, own ? rating : null,
            own ? feedback : null, lines, "counter");
    }
}

interface Tickets extends JpaRepository<Ticket,UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Ticket> findLockedById(UUID id);
    List<Ticket> findByCanteenAndState(String canteen, String state);
    @Query("select t from Ticket t where t.placedAt >= ?1 or t.state in ('PLACED','ACCEPTED','READY') order by t.placedAt")
    List<Ticket> recent(long since);
}
