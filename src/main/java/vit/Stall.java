package vit;

import jakarta.persistence.*;
import java.util.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.jpa.repository.*;

@Entity
@Table(name="stalls")
class Stall {
    @Id String id;
    long counter;
    boolean paused, autoAccept;
    @JdbcTypeCode(SqlTypes.JSON) Map<String,Boolean> availability;
}

interface Stalls extends JpaRepository<Stall,String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Stall> findLockedById(String id);
}
