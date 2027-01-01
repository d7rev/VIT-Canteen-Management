package vit;

import jakarta.servlet.http.HttpSession;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
@Transactional
public class Ordering {
    private final Tickets tickets;
    private final Stalls stalls;
    private final Canteen catalogue;
    private final Map<String,Canteen.Item> items;
    private final ApplicationEventPublisher events;

    Ordering(Tickets tickets, Stalls stalls, Canteen catalogue, ApplicationEventPublisher events) {
        this.tickets = tickets;
        this.stalls = stalls;
        this.catalogue = catalogue;
        this.events = events;
        items = catalogue.menu().stream().collect(Collectors.toMap(Canteen.Item::id, Function.identity()));
    }

    private static void check(boolean ok) {
        if (!ok) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    }
    private static void require(boolean ok) {
        if (!ok) throw new ResponseStatusException(HttpStatus.CONFLICT);
    }
    private void changed() { events.publishEvent(new LiveUpdates.Changed()); }
    private UUID customer(HttpSession session) {
        synchronized (session) {
            if (session.getAttribute("customer") == null)
                session.setAttribute("customer", UUID.randomUUID());
            return (UUID) session.getAttribute("customer");
        }
    }

    @GetMapping("/csrf")
    public Map<String,String> csrf(CsrfToken token, HttpSession session) {
        customer(session);
        return Map.of("token",token.getToken());
    }

    @GetMapping("/state")
    public Object state(HttpSession session) { return snapshot(customer(session), false); }

    @GetMapping("/vendor/state")
    public Object kitchen() { return snapshot(null, true); }

    private Object snapshot(UUID customer, boolean vendor) {
        Map<String,Boolean> stock = new HashMap<>();
        items.forEach((id,i) -> stock.put(id,i.stock()));
        Map<String,Object> settings = new HashMap<>();
        for (var stall : stalls.findAll()) {
            stock.putAll(stall.availability);
            settings.put(stall.id, Map.of("paused",stall.paused, "autoAccept",stall.autoAccept));
        }
        var orders = tickets.recent(System.currentTimeMillis()-86400000L).stream()
            .map(t -> t.view(vendor || t.customer.equals(customer))).toList();
        return Map.of("stock",stock, "settings",settings, "orders",orders);
    }

    record Request(String canteen, List<Canteen.Line> lines, String who, Long scheduledFor, long expectedTotal) {}
    @PostMapping("/orders")
    public Ticket.View place(@RequestBody Request request, HttpSession session) {
        long total = catalogue.quote(new Canteen.Cart(request.canteen(),request.lines())).total();
        require(total == request.expectedTotal());
        check(request.who()!=null && !request.who().isBlank() && request.who().length()<=80);
        var stall = lock(request.canteen());
        require(!stall.paused);
        for (var line : request.lines())
            require(stall.availability.getOrDefault(line.id(),items.get(line.id()).stock()));
        Ticket t = new Ticket();
        t.placedAt = System.currentTimeMillis();
        t.scheduledFor = request.scheduledFor();
        check(t.scheduledFor == null || (t.scheduledFor > t.placedAt && t.scheduledFor <= t.placedAt+7200000));
        t.customer = customer(session);
        t.canteen = stall.id;
        t.token = String.format(Locale.ROOT,"#%03d",++stall.counter);
        t.who = request.who().strip();
        t.total = total;
        t.lines = request.lines();
        t.state = "PLACED";
        if (stall.autoAccept) accept(t);
        tickets.save(t);
        changed();
        return t.view(true);
    }

    private int prep(Ticket t) {
        return t.lines.stream().mapToInt(l -> items.get(l.id()).prep()).max().orElseThrow();
    }
    private void accept(Ticket t) {
        long now = System.currentTimeMillis();
        int load = tickets.findByCanteenAndState(t.canteen,"ACCEPTED").stream()
            .filter(o -> o.scheduledFor == null || o.scheduledFor < now+1200000)
            .mapToInt(this::prep).sum();
        t.eta = (load+1)/2 + prep(t);
        t.acceptedAt = now;
        t.state = "ACCEPTED";
    }

    private Stall lock(String id) {
        return stalls.findLockedById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
    private Ticket ticket(UUID id) {
        return tickets.findLockedById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    record Action(String state, String reason) {}
    @PostMapping("/vendor/orders/{id}")
    public void update(@PathVariable UUID id, @RequestBody Action action) {
        Ticket t = ticket(id);
        check(action.state()!=null);
        switch (action.state()) {
            case "ACCEPTED" -> {
                require(t.state.equals("PLACED"));
                lock(t.canteen);
                accept(t);
            }
            case "REJECTED" -> {
                require(t.state.equals("PLACED"));
                check(action.reason()!=null && Set.of("Item ran out","Too much rush right now","Canteen is closing").contains(action.reason()));
                t.reason = action.reason();
                if (t.reason.equals("Item ran out")) {
                    Stall stall = lock(t.canteen);
                    t.lines.forEach(l -> stall.availability.put(l.id(),false));
                }
            }
            case "READY" -> {
                require(t.state.equals("ACCEPTED"));
                t.readyAt = System.currentTimeMillis();
            }
            case "DELIVERED" -> {
                require(t.state.equals("READY"));
                t.deliveredAt = System.currentTimeMillis();
            }
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        t.state = action.state();
        changed();
    }

    record Rating(int rating, String feedback) {}
    @PostMapping("/orders/{id}/rating")
    public void rate(@PathVariable UUID id, @RequestBody Rating rating, HttpSession session) {
        Ticket t = ticket(id);
        if (!t.customer.equals(customer(session))) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        require(t.state.equals("DELIVERED") && t.rating==null);
        check(rating.rating()>=1 && rating.rating()<=5 && (rating.feedback()==null || rating.feedback().length()<=500));
        t.rating = rating.rating();
        t.feedback = rating.feedback();
        changed();
    }

    record Option(String key, Boolean enabled) {}
    @PostMapping("/vendor/stalls/{id}")
    public void configure(@PathVariable String id, @RequestBody Option option) {
        Stall stall = lock(id);
        check(option.enabled()!=null && option.key()!=null);
        switch (option.key()) {
            case "paused" -> stall.paused = option.enabled();
            case "autoAccept" -> stall.autoAccept = option.enabled();
            default -> {
                var item = items.get(option.key());
                check(item!=null && item.c().equals(id));
                stall.availability.put(item.id(),option.enabled());
            }
        }
        changed();
    }
}
